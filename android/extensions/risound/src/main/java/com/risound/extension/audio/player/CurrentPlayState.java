package com.risound.extension.audio.player;

import com.soundcloud.android.playback.session.PlayState;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

import app.revanced.extension.shared.Utils;

/**
 * A track's page in the player starts from the play state that is current when the page is bound.
 */
@SuppressWarnings("unused")
public final class CurrentPlayState {
    public interface Listener {
        void onPlayStateChanged(boolean playing, String urn);
    }

    /** The newest state of the media session, position updates included. */
    private static volatile PlayState latest;
    private static volatile boolean lastPlaying;
    private static volatile String lastUrn;
    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private CurrentPlayState() {
    }

    public static void addListener(Listener listener) {
        if (listener != null) LISTENERS.addIfAbsent(listener);
    }

    public static void removeListener(Listener listener) {
        if (listener != null) LISTENERS.remove(listener);
    }

    /** Injection point. The start of the method that takes every state of the media session. */
    public static void onState(PlayState state) {
        latest = state;
        if (LISTENERS.isEmpty()) return;
        boolean playing = isPlaying(state);
        Object urnObj = getUrn(state);
        String urn = urnObj == null ? null : urnObj.toString();
        if (playing == lastPlaying && (urn == null ? lastUrn == null : urn.equals(lastUrn))) return;
        lastPlaying = playing;
        lastUrn = urn;
        Utils.runOnMainThread(() -> {
            for (Listener listener : LISTENERS) {
                try {
                    listener.onPlayStateChanged(playing, urn);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    /** Whether the player plays or is about to (buffering), as the media session said last. */
    public static boolean isPlaying() {
        if (isPlaying(latest)) return true;
        if (com.risound.extension.network.lyrics.LyricsClock.isPlaying()) return true;
        return PlaybackEvents.isRecentlyProgressing();
    }

    static void notifyPlaybackActive(boolean playing, String urn) {
        if (LISTENERS.isEmpty()) return;
        Utils.runOnMainThread(() -> {
            for (Listener listener : LISTENERS) {
                try {
                    listener.onPlayStateChanged(playing, urn);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private static boolean isPlaying(PlayState now) {
        if (now == null) return false;
        try {
            return now.a() || now.h();
        } catch (Throwable ignored) {
            for (Method m : now.getClass().getMethods()) {
                if (m.getParameterTypes().length == 0 && (m.getReturnType() == boolean.class || m.getReturnType() == Boolean.class)) {
                    String name = m.getName().toLowerCase(Locale.ROOT);
                    if (name.contains("play") || name.contains("buffer")) {
                        try {
                            Object res = m.invoke(now);
                            if (Boolean.TRUE.equals(res)) return true;
                        } catch (Throwable t) {
                            // continue
                        }
                    }
                }
            }
            return false;
        }
    }

    /** Returns current track URN string, or null if unknown. */
    public static String currentUrnString() {
        PlayState now = latest;
        if (now == null) return null;
        Object urn = getUrn(now);
        return urn == null ? null : urn.toString();
    }

    /**
     * Injection point. The play state a track's page is bound with.
     *
     * @return The newest state of the session if it is about the same track, else the given one.
     */
    public static PlayState forPage(PlayState bound) {
        PlayState now = latest;
        if (bound == null || now == null || now == bound) return bound;
        try {
            Object nowUrn = getUrn(now);
            Object boundUrn = getUrn(bound);
            if (nowUrn == null || !nowUrn.equals(boundUrn)) return bound;
            return now;
        } catch (Throwable t) {
            return bound;
        }
    }

    private static Object getUrn(PlayState state) {
        if (state == null) return null;
        try {
            return state.o();
        } catch (Throwable ignored) {
            for (Method m : state.getClass().getMethods()) {
                if (m.getParameterTypes().length == 0 && m.getReturnType().getSimpleName().equals("Urn")) {
                    try {
                        return m.invoke(state);
                    } catch (Throwable t) {
                        return null;
                    }
                }
            }
        }
        return null;
    }
}
