package com.risound.extension.system.shared.work;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;

import app.revanced.extension.shared.Logger;
import com.risound.extension.system.shared.text.Lang;

/**
 * Keeps the app alive while long work runs that the user started and may leave the app during, such as a transfer
 * from Yandex Music that takes twenty minutes: a foreground service with a quiet notification that says what runs.
 * Without it a phone that kills apps in the background (TECNO, vivo) ended the work half way, with no word of it.
 * <p>
 * One piece of work at a time; {@link #begin} with another title takes the notification over. Added to the manifest
 * by the local music patch, with the type "dataSync".
 */
public final class ForegroundWork extends Service {
    private static final String CHANNEL = "risound_work";
    private static final int NOTIFICATION_ID = 0x41525357;
    private static final String EXTRA_GENERATION = "generation";
    /** The notification is changed at most this often: Android drops updates that come faster than five a second. */
    private static final long UPDATE_MS = 1_000;

    private static volatile String title = "";
    private static volatile String line = "";
    private static volatile boolean running;
    private static long generation;
    private static long lastUpdateAt;
    private long serviceGeneration;

    /** Starts keeping the app alive, with a title and a line about the progress in the notification. */
    public static synchronized long begin(Context context, String workTitle, String progress) {
        long token = ++generation;
        lastUpdateAt = SystemClock.uptimeMillis() - UPDATE_MS;
        title = workTitle;
        line = progress;
        running = true;
        try {
            Intent intent = new Intent(context, ForegroundWork.class);
            intent.putExtra(EXTRA_GENERATION, token);
            context.startForegroundService(intent);
        } catch (Exception ex) {
            // Started from the background, where Android 12 and later refuse it: the work runs on without the notification.
            if (isCurrentGeneration(generation, token)) running = false;
            try {
                context.stopService(new Intent(context, ForegroundWork.class));
            } catch (Exception stopEx) {
                Logger.printException(() -> "Foreground work: could not stop after start failure", stopEx);
            }
            Logger.printException(() -> "Foreground work: could not start", ex);
        }
        return token;
    }

    /** A new line about the progress; shown at most once a second. */
    public static synchronized void update(Context context, String progress) {
        line = progress;
        if (!running) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastUpdateAt < UPDATE_MS) return;
        lastUpdateAt = now;
        if (!canPostUpdate(Build.VERSION.SDK_INT, isNotificationPermissionGranted(context))) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) manager.notify(NOTIFICATION_ID, notification(context));
    }

    /** Whether a progress update may be posted: before Android 13 notifications need no permission. */
    static boolean canPostUpdate(int sdkInt, boolean notificationPermissionGranted) {
        return sdkInt < Build.VERSION_CODES.TIRAMISU || notificationPermissionGranted;
    }

    static boolean isCurrentGeneration(long active, long requested) {
        return requested != 0 && active == requested;
    }

    /** The permission exists from Android 13; asking for it earlier would be denied. */
    private static boolean isNotificationPermissionGranted(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** The work is over: the notification goes and the app may be ended in the background again. */
    public static synchronized void end(Context context, long token) {
        if (!isCurrentGeneration(generation, token)) return;
        running = false;
        try {
            context.stopService(new Intent(context, ForegroundWork.class));
        } catch (Exception ex) {
            Logger.printException(() -> "Foreground work: could not stop", ex);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        long token = intent == null ? 0 : intent.getLongExtra(EXTRA_GENERATION, 0);
        synchronized (ForegroundWork.class) {
            if (!running || !isCurrentGeneration(generation, token)) {
                stopSelf(startId);
                return START_NOT_STICKY;
            }
            serviceGeneration = token;
        }
        try {
            createChannel(this);
            Notification notification = notification(this);
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            // The work ended before the service came up.
            if (!running) stopSelf(startId);
        } catch (Exception ex) {
            synchronized (ForegroundWork.class) {
                if (isCurrentGeneration(generation, token)) running = false;
            }
            Logger.printException(() -> "Foreground work: could not go to the foreground", ex);
            stopSelf(startId);
        }
        // The work lives in this process: a service brought back after the process died would have nothing to do.
        return START_NOT_STICKY;
    }

    /**
     * Android 15 and later give a "dataSync" service six hours a day; when they are used up it calls this and closes
     * the app unless the service stops within a few seconds. The work itself runs on without the notification. Not
     * marked as an override: the method is newer than the Android this is built against.
     */
    @SuppressWarnings({"unused", "MissingOverride"})
    public void onTimeout(int startId, int fgsType) {
        Logger.printInfo(() -> "Foreground work: out of time for today, the notification goes");
        synchronized (ForegroundWork.class) {
            if (isCurrentGeneration(generation, serviceGeneration)) running = false;
            stopSelf(startId);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        synchronized (ForegroundWork.class) {
            if (isCurrentGeneration(generation, serviceGeneration)) running = false;
        }
        super.onDestroy();
    }

    private static void createChannel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || manager.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL, Lang.text("Фоновая работа RiSound", "RiSound background work"),
                NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
    }

    private static Notification notification(Context context) {
        Notification.Builder builder = new Notification.Builder(context, CHANNEL);
        builder.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(line)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false);
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (launch != null) {
            builder.setContentIntent(android.app.PendingIntent.getActivity(context, 0, launch,
                    android.app.PendingIntent.FLAG_IMMUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT));
        }
        return builder.build();
    }
}
