package com.risound.extension.audio.player;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.ui.settings.Settings;

/**
 * Origin Island (SuperX) for Vivo OriginOS: the data SoundCloud already puts into its media notification
 * (metadata, session state, cover) is mirrored into {@code notification.superx.*} extras of that very
 * notification, so OriginOS can draw its island without a second player card. Pause never tears anything
 * down (SimpMusic #2074): the extras stay and the wave simply stops. Only extras are touched — MediaStyle,
 * actions and the session token are left exactly as SoundCloud built them.
 */
public final class OriginIslandBridge {
    public static final int AUTO = 0;
    public static final int ON = 1;
    public static final int OFF = 2;

    private static final String PREFIX = "notification.superx.";
    private static final String[] SUPERX_KEYS = {
            PREFIX + "operation", PREFIX + "showNotify", PREFIX + "template",
            PREFIX + "scene", PREFIX + "versionCode", PREFIX + "changedRecord",
            PREFIX + "baseInfos", PREFIX + "infos", PREFIX + "island", PREFIX + "capsule",
    };
    private static final int ACCENT = 0xFF4C9BFF;

    private static final AtomicInteger CHANGED_RECORD = new AtomicInteger();
    private static volatile WeakReference<Notification> lastNotification;
    private static volatile int vivoChecked; // 0 = unknown, 1 = Vivo/iQOO, -1 = other

    private OriginIslandBridge() {
    }

    /** Hook: the notification SoundCloud built, on its way to notify(). Returns the same instance. */
    public static Object applyIsland(Object notificationObj) {
        try {
            if (notificationObj instanceof Notification) {
                Notification notification = (Notification) notificationObj;
                lastNotification = new WeakReference<>(notification);
                if (enabled()) inject(notification);
                else strip(notification);
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "Origin Island: could not mirror notification extras", ex);
        }
        return notificationObj;
    }

    /** The settings toggle changed: re-apply to the notification SoundCloud is currently showing, if any. */
    public static void onSettingChanged() {
        try {
            WeakReference<Notification> ref = lastNotification;
            Notification notification = ref == null ? null : ref.get();
            if (notification == null) return;
            if (enabled()) inject(notification);
            else strip(notification);
        } catch (Throwable ignored) {
        }
    }

    static boolean enabled() {
        int mode = (int) Settings.getLong(Settings.ORIGIN_ISLAND_MODE, AUTO);
        return mode == ON || (mode == AUTO && isVivoDevice());
    }

    private static boolean isVivoDevice() {
        int cached = vivoChecked;
        if (cached != 0) return cached > 0;
        boolean vivo = false;
        try {
            String brand = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT);
            vivo = brand.contains("vivo") || brand.contains("iqoo");
            if (!vivo) {
                Method get = Class.forName("android.os.SystemProperties").getMethod("get", String.class);
                for (String prop : new String[]{"ro.vivo.os.version", "ro.build.version.originos"}) {
                    Object value = get.invoke(null, prop);
                    if (value != null && !value.toString().isEmpty()) {
                        vivo = true;
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        vivoChecked = vivo ? 1 : -1;
        return vivo;
    }

    private static void inject(Notification notification) {
        Bundle extras = notification.extras;
        Bitmap cover = NotificationArtwork.getActiveArtwork();

        String title = extras.getString(Notification.EXTRA_TITLE);
        String artist = extras.getString(Notification.EXTRA_TEXT);
        long duration = 0;
        Object metadataObj = extras.get("android.media.metadata");
        if (metadataObj != null) {
            // Reflective: the bundled support-v4 metadata class is not on the compile classpath, and both
            // MediaMetadataCompat and framework MediaMetadata expose getString/getLong by these names.
            try {
                Method getString = metadataObj.getClass().getMethod("getString", String.class);
                String t = firstNonEmpty((String) getString.invoke(metadataObj, "android.media.metadata.DISPLAY_TITLE"),
                        (String) getString.invoke(metadataObj, "android.media.metadata.TITLE"));
                if (t != null) title = t;
                String a = (String) getString.invoke(metadataObj, "android.media.metadata.ARTIST");
                if (a != null && !a.isEmpty()) artist = a;
                duration = ((Number) metadataObj.getClass().getMethod("getLong", String.class)
                        .invoke(metadataObj, "android.media.metadata.DURATION")).longValue();
            } catch (Throwable ignored) {
            }
        }
        if (title == null) title = "";
        if (artist == null) artist = "";

        boolean playing = false;
        long position = 0;
        Object tokenObj = extras.get("android.media.session");
        if (tokenObj != null) {
            Context context = Utils.getContext();
            if (context != null) {
                try {
                    Class<?> controllerClass = Class.forName("android.support.v4.media.session.MediaControllerCompat");
                    Object controller = controllerClass.getConstructor(Context.class, tokenObj.getClass())
                            .newInstance(context, tokenObj);
                    Object state = controllerClass.getMethod("getPlaybackState").invoke(controller);
                    if (state != null) {
                        playing = ((Number) state.getClass().getMethod("getState").invoke(state)).intValue() == 3;
                        position = ((Number) state.getClass().getMethod("getPosition").invoke(state)).longValue();
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        int progress = duration > 0 ? (int) Math.min(100, Math.max(0, position * 100 / duration)) : 0;


        Bundle baseInfos = new Bundle();
        if (cover != null) baseInfos.putParcelable("icon", cover);
        baseInfos.putString("title", title);
        baseInfos.putString("content", artist);
        baseInfos.putInt("subInfo", 5);
        baseInfos.putInt("subProgress", progress);

        Bundle infos = new Bundle();
        if (cover != null) infos.putParcelable("image", cover);
        infos.putInt("progress", progress);
        infos.putInt("progressColor", ACCENT);

        Bundle leftInfo = new Bundle();
        if (cover != null) leftInfo.putParcelable("icon", cover);
        leftInfo.putString("content", title);
        Bundle rightInfo = new Bundle();
        rightInfo.putInt("waveState", playing ? 1 : 0);
        rightInfo.putInt("waveColor", ACCENT);
        Bundle island = new Bundle();
        island.putInt("island.superx.leftTemplate", 1);
        island.putBundle("island.superx.leftInfo", leftInfo);
        island.putInt("island.superx.rightTemplate", 1);
        island.putBundle("island.superx.rightInfo", rightInfo);

        Bundle capsule = new Bundle();
        capsule.putInt("state", playing ? 1 : 0);
        if (cover != null) capsule.putParcelable("icon", cover);
        capsule.putString("content", title);

        extras.putInt(PREFIX + "operation", 0);
        extras.putBoolean(PREFIX + "showNotify", true);
        extras.putInt(PREFIX + "template", 2);
        extras.putString(PREFIX + "scene", "NAVIGATION");
        extras.putInt(PREFIX + "versionCode", 1);
        extras.putInt(PREFIX + "changedRecord", CHANGED_RECORD.incrementAndGet());
        extras.putBundle(PREFIX + "baseInfos", baseInfos);
        extras.putBundle(PREFIX + "infos", infos);
        extras.putBundle(PREFIX + "island", island);
        extras.putBundle(PREFIX + "capsule", capsule);
    }

    private static void strip(Notification notification) {
        Bundle extras = notification.extras;
        for (String key : SUPERX_KEYS) extras.remove(key);
    }

    private static String firstNonEmpty(String a, String b) {
        return a != null && !a.isEmpty() ? a : (b != null && !b.isEmpty() ? b : null);
    }
}
