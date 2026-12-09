package com.risound.extension.system.debug;

import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/** Private, cross-process markers. The launcher can open diagnostics even if the player process dies during startup. */
public final class RecoveryStartup {
    private static final String ATTEMPT = "risound-launch-pending";
    private static final String CRASH = "risound-recovery-pending";
    private static boolean diagnostics;

    private RecoveryStartup() {}

    // Called immediately after ContextWrapper.attachBaseContext, before SoundCloud builds its application graph.
    public static boolean attach(Context context) {
        String process = Build.VERSION.SDK_INT >= 28 ? Application.getProcessName() : legacyProcessName();
        diagnostics = (context.getApplicationInfo().processName + ":risound_logs").equals(process);
        if (!diagnostics) {
            try {
                CrashLog.install(context);
            } catch (RuntimeException ignored) {
                // An unavailable files directory must not prevent a normal start.
            }
        }
        return diagnostics;
    }

    private static String legacyProcessName() {
        try (FileInputStream in = new FileInputStream("/proc/self/cmdline")) {
            StringBuilder name = new StringBuilder();
            int b;
            while ((b = in.read()) > 0) name.append((char) b);
            return name.toString();
        } catch (IOException ignored) {
            return "";
        }
    }

    public static boolean isDiagnostics() {
        return diagnostics;
    }

    /** The last main-process exit on Android 11+. A native crash or ANR cannot call our Java handler. */
    static long unacknowledgedExit(Context context) {
        if (Build.VERSION.SDK_INT < 30) return 0;
        try {
            for (ApplicationExitInfo exit : context.getSystemService(ActivityManager.class)
                    .getHistoricalProcessExitReasons(context.getPackageName(), 0, 12)) {
                if (!context.getApplicationInfo().processName.equals(exit.getProcessName())) continue;
                int reason = exit.getReason();
                if (reason != ApplicationExitInfo.REASON_CRASH_NATIVE && reason != ApplicationExitInfo.REASON_ANR
                        && reason != ApplicationExitInfo.REASON_CRASH) return 0;
                long timestamp = exit.getTimestamp();
                long installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
                long acknowledged = context.getSharedPreferences("risound_recovery", Context.MODE_PRIVATE).getLong("exit", 0);
                return timestamp >= installed && timestamp > acknowledged ? timestamp : 0;
            }
        } catch (Exception ignored) {
            // The private startup marker also works when the firmware withholds exit history.
        }
        return 0;
    }

    /**
     * Whether the last start ended in a crash our handler recorded. The ATTEMPT marker alone (the app was
     * killed or closed during startup) does not open diagnostics: an ordinary launch goes straight to the player.
     */
    static boolean crashed(Context context) {
        return marker(context, CRASH).exists();
    }

    static void recordCrash(Context context) throws IOException {
        marker(context, CRASH).createNewFile();
    }

    static void launching(Context context) throws IOException {
        marker(context, ATTEMPT).createNewFile();
        marker(context, CRASH).delete();
    }

    public static void screenReady(android.app.Activity activity) {
        if (!activity.getClass().getName().equals("com.soundcloud.android.launcher.LauncherActivity")) {
            marker(activity, ATTEMPT).delete();
        }
    }

    private static File marker(Context context, String name) {
        return new File(context.getNoBackupFilesDir(), name);
    }
}
