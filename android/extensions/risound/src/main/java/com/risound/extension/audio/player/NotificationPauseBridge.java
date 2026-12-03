package com.risound.extension.audio.player;

import android.os.SystemClock;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import app.revanced.extension.shared.Logger;

/**
 * Eliminates notification pause delay and prevents accidental track skips on the last second of playback.
 */
public final class NotificationPauseBridge {
    private static volatile long lastPauseRequestTime = 0;
    private static final long COMPLETION_INTERCEPT_WINDOW_MS = 2500;
    private static final int STATE_PAUSED = 2;
    private static final long DEFAULT_ACTIONS = 0x22fL; // PLAY, PAUSE, PLAY_PAUSE, SKIP_NEXT, SKIP_PREV, SEEK_TO

    private NotificationPauseBridge() {
    }

    /**
     * Called at the start of PlaybackManager$MediaSessionCallback.e() (onPause).
     */
    public static void onMediaSessionPause(Object callback) {
        lastPauseRequestTime = SystemClock.uptimeMillis();
        Logger.printInfo(() -> "NotificationPauseBridge: onMediaSessionPause at " + lastPauseRequestTime);
        if (callback == null) return;
        try {
            Field managerField = callback.getClass().getDeclaredField("g");
            managerField.setAccessible(true);
            Object manager = managerField.get(callback);
            if (manager != null) {
                publishPausedState(manager);
            }
        } catch (Throwable t) {
            Logger.printException(() -> "NotificationPauseBridge: could not immediately post paused state", t);
        }
    }

    /**
     * Immediately pushes PlaybackStateCompat.STATE_PAUSED to MediaService.p().
     */
    private static void publishPausedState(Object manager) {
        try {
            Field serviceField = manager.getClass().getDeclaredField("a");
            serviceField.setAccessible(true);
            Object mediaService = serviceField.get(manager);
            if (mediaService == null) return;

            Class<?> builderClass = Class.forName("android.support.v4.media.session.PlaybackStateCompat$Builder");
            Object builder = builderClass.getDeclaredConstructor().newInstance();
            Method setStateMethod = builderClass.getMethod("setState", int.class, long.class, float.class);
            setStateMethod.invoke(builder, STATE_PAUSED, -1L, 1.0f);

            Method setActionsMethod = builderClass.getMethod("setActions", long.class);
            setActionsMethod.invoke(builder, DEFAULT_ACTIONS);

            Method buildMethod = builderClass.getMethod("build");
            Object pausedState = buildMethod.invoke(builder);

            for (Method m : mediaService.getClass().getMethods()) {
                if (m.getName().equals("p") && m.getParameterTypes().length == 1
                        && m.getParameterTypes()[0].getName().endsWith("PlaybackStateCompat")) {
                    m.invoke(mediaService, pausedState);
                    break;
                }
            }
        } catch (Throwable t) {
            Logger.printException(() -> "NotificationPauseBridge: publishPausedState failed", t);
        }
    }

    /**
     * Called at the start of PlaybackManager.k(PlaybackStateCompat) (onCompletion).
     *
     * @return true to intercept completion (prevent skipToNext), false to allow normal completion.
     */
    public static boolean onTrackCompletion(Object manager, Object playbackStateCompat) {
        long now = SystemClock.uptimeMillis();
        long diff = now - lastPauseRequestTime;
        if (diff >= 0 && diff < COMPLETION_INTERCEPT_WINDOW_MS) {
            Logger.printInfo(() -> "NotificationPauseBridge: intercepting track completion (paused " + diff + "ms ago)");
            try {
                if (manager != null) {
                    Field playbackField = manager.getClass().getDeclaredField("d");
                    playbackField.setAccessible(true);
                    Object playback = playbackField.get(manager);
                    if (playback != null) {
                        Method pauseMethod = playback.getClass().getMethod("pause");
                        pauseMethod.invoke(playback);
                    }
                    publishPausedState(manager);
                }
            } catch (Throwable t) {
                Logger.printException(() -> "NotificationPauseBridge: failed to pause on intercepted completion", t);
            }
            return true;
        }
        return false;
    }
}
