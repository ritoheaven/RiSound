package com.risound.extension.audio.player;

import java.lang.ref.WeakReference;
import app.revanced.extension.shared.Logger;

/**
 * Retains the active SoundCloud PlayQueueManager instance for queue manipulation and preloading.
 */
public final class PlayModeButton {
    public static final String ACTION = "app.risound.action.PLAY_MODE";
    public static final String LEGACY_ACTION = "app.arsound.action.PLAY_MODE";
    public static final String DISLIKE_ACTION = "app.risound.action.DISLIKE";
    public static final String LEGACY_DISLIKE_ACTION = "app.arsound.action.DISLIKE";

    private static volatile WeakReference<Object> queueManager = new WeakReference<>(null);

    private PlayModeButton() {
    }

    /** Injection point. The end of the play queue manager's constructor; the app has one. */
    public static void setQueueManager(Object manager) {
        queueManager = new WeakReference<>(manager);
    }

    /** SoundCloud's queue manager, or null before it is made. */
    public static Object queueManager() {
        return queueManager.get();
    }

    /** Moves to the next play mode on the main thread if requested. */
    public static void cycle() {
        Object manager = queueManager.get();
        if (manager == null) return;
        try {
            PlayMode current = PlayMode.of(manager);
            if (current == null) return;
            PlayMode next = current.next();
            next.applyTo(manager);
            Logger.printDebug(() -> "Play mode: " + current + " -> " + next);
        } catch (Throwable ex) {
            Logger.printException(() -> "Play mode: could not change the mode", ex);
        }
    }
}
