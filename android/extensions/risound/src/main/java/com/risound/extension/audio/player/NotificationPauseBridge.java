package com.risound.extension.audio.player;

import android.os.SystemClock;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;

import app.revanced.extension.shared.Logger;

/**
 * Eliminates notification pause delay and prevents accidental track skips on the last second of playback.
 */
public final class NotificationPauseBridge {
    private static volatile long lastPauseRequestTime = 0;
    private static final long COMPLETION_INTERCEPT_WINDOW_MS = 2500;
    private static final int STATE_PAUSED = 2;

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
            // By type, not by name: the SoundCloud-bundled classes rename their fields per release.
            Field managerField = findFieldByType(callback.getClass(),
                    Class.forName("com.soundcloud.android.playback.players.playback.PlaybackManager"), "g");
            Object manager = managerField.get(callback);
            if (manager != null) {
                publishPausedState(manager);
            }
        } catch (Throwable t) {
            Logger.printException(() -> "NotificationPauseBridge: could not immediately post paused state", t);
        }
    }

    /**
     * Immediately pushes PlaybackStateCompat.STATE_PAUSED to the service's state setter.
     * The bundled Builder has no setState: copy the current PlaybackState, flip its state field
     * (2/3 → STATE_PAUSED), rebuild, publish — position/actions ride along from the copy.
     */
    private static void publishPausedState(Object manager) {
        try {
            Field serviceField = findFieldByType(manager.getClass(),
                    Class.forName("com.soundcloud.android.playback.players.MediaService"), "a");
            Object mediaService = serviceField.get(manager);
            if (mediaService == null) return;

            Object currentState = findCurrentState(mediaService, manager);
            if (currentState == null) return;
            Class<?> stateClass = currentState.getClass();
            Class<?> builderClass = Class.forName(stateClass.getName() + "$Builder");
            Constructor<?> copyCtor = null;
            for (Constructor<?> c : builderClass.getDeclaredConstructors()) {
                if (c.getParameterCount() == 1 && c.getParameterTypes()[0].isAssignableFrom(stateClass)) {
                    c.setAccessible(true);
                    copyCtor = c;
                    break;
                }
            }
            if (copyCtor == null) return;
            Object builder = copyCtor.newInstance(currentState);

            boolean flipped = false;
            for (Field f : builderClass.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getType() != int.class) continue;
                f.setAccessible(true);
                int value = f.getInt(builder);
                if (value == 2 || value == 3) { // STATE_PAUSED / STATE_PLAYING by shape, not by name
                    f.setInt(builder, STATE_PAUSED);
                    flipped = true;
                }
            }
            if (!flipped) return;

            Object pausedState = null;
            for (Method m : builderClass.getDeclaredMethods()) {
                if (m.getParameterCount() == 0 && m.getReturnType() == stateClass
                        && !Modifier.isStatic(m.getModifiers())) {
                    m.setAccessible(true);
                    pausedState = m.invoke(builder);
                    break;
                }
            }
            if (pausedState == null) return;

            for (Method m : mediaService.getClass().getMethods()) {
                if (m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == stateClass) {
                    m.invoke(mediaService, pausedState);
                    break;
                }
            }
        } catch (Throwable t) {
            Logger.printException(() -> "NotificationPauseBridge: publishPausedState failed", t);
        }
    }

    /** The current PlaybackState from the service (or manager): any 0-arg method returning one. */
    private static Object findCurrentState(Object... sources) {
        for (Object source : sources) {
            if (source == null) continue;
            for (Class<?> c = source.getClass(); c != null; c = c.getSuperclass()) {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
                    if (!m.getReturnType().getName().endsWith("PlaybackStateCompat")) continue;
                    try {
                        m.setAccessible(true);
                        Object state = m.invoke(source);
                        if (state != null) return state;
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return null;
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
                    Object playback = findPlayback(manager);
                    if (playback != null) {
                        findMethodBySignature(playback.getClass(), "pause").invoke(playback);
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

    /** The first non-static field assignable to {@code type} (the "preferred" name wins when present). */
    private static Field findFieldByType(Class<?> owner, Class<?> type, String preferredName)
            throws NoSuchFieldException {
        Field fallback = null;
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !type.isAssignableFrom(f.getType())) continue;
                if (preferredName != null && preferredName.equals(f.getName())) {
                    f.setAccessible(true);
                    return f;
                }
                if (fallback == null) fallback = f;
            }
        }
        if (fallback != null) {
            fallback.setAccessible(true);
            return fallback;
        }
        throw new NoSuchFieldException(owner.getName() + " field of " + type.getName());
    }

    /** The public method with exactly these parameter types (the "preferred" name wins when present). */
    private static Method findMethodBySignature(Class<?> owner, String preferredName, Class<?>... params)
            throws NoSuchMethodException {
        Method fallback = null;
        for (Method m : owner.getMethods()) {
            if (!Arrays.equals(m.getParameterTypes(), params)) continue;
            if (preferredName != null && preferredName.equals(m.getName())) return m;
            if (fallback == null) fallback = m;
        }
        if (fallback != null) return fallback;
        throw new NoSuchMethodException(owner.getName() + Arrays.toString(params));
    }

    /**
     * The Playback the manager pauses on completion: its field by the current name first, then by shape —
     * a field whose value exposes a public no-arg {@code pause}.
     */
    private static Object findPlayback(Object manager) throws Exception {
        for (Class<?> c = manager.getClass(); c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object value = f.get(manager);
                if (value == null) continue;
                if ("d".equals(f.getName())) return value;
                try {
                    findMethodBySignature(value.getClass(), "pause");
                    return value;
                } catch (NoSuchMethodException ignored) {
                }
            }
        }
        return null;
    }
}
