package com.risound.extension.download.local.likes;

import app.revanced.extension.shared.Logger;
import com.risound.extension.system.shared.reflect.Rx;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;


/**
 * Likes SoundCloud tracks for RiSound's own features, through {@code LikeToggler.toggleTrackLike}, the method the heart
 * calls: the like is written to the database first and sent to the server after, so one that could not be sent stays
 * pending and goes with the next like or sync. Blocks: off the main thread.
 */
public final class SoundCloudLikes {
    private static final String URN = "com.soundcloud.android.foundation.domain.Urn";
    /** A like waits for the server's answer. */
    private static final long ANSWER_SECONDS = 30;

    private static volatile Object toggler;

    private SoundCloudLikes() {
    }

    /** Called from the constructor of {@code LikeToggler}. */
    public static void setToggler(Object instance) {
        toggler = instance;
        DailyLikeQueue.onLikeServiceReady();
    }

    /** False until the app has made its {@code LikeToggler}. */
    public static boolean isReady() {
        return toggler != null;
    }

    /**
     * @param urns URN strings of tracks, as {@code "soundcloud:tracks:123"}.
     * @return Those that are already liked, or null when the likes cannot be read yet.
     */
    public static Set<String> alreadyLiked(List<String> urns) throws Exception {
        Object statuses = HeartRefresh.latestStatuses();
        if (statuses == null) return null;
        Set<String> liked = new HashSet<>();
        Class<?> urnClass = Class.forName(URN, false, statuses.getClass().getClassLoader());
        Method isLiked = statuses.getClass().getMethod("isLiked", urnClass);
        for (String urn : urns) {
            if (Boolean.TRUE.equals(isLiked.invoke(statuses, trackUrn(urnClass, urn)))) liked.add(urn);
        }
        return liked;
    }

    /**
     * Likes one track, the way a tap on its heart does.
     *
     * @param urn The urn of the track, as {@code "soundcloud:tracks:123"}.
     * @return Null when it went through; what went wrong otherwise.
     */
    public static Throwable like(String urn) throws Exception {
        return setLiked(urn, true);
    }

    /** Toggles like state for a track URN and returns the new liked state. */
    public static boolean toggle(String urn) throws Exception {
        Set<String> existing = alreadyLiked(java.util.Collections.singletonList(urn));
        boolean target = existing == null || !existing.contains(urn);
        Throwable err = setLiked(urn, target);
        if (err != null) throw new RuntimeException(err);
        return target;
    }

    /**
     * Asks for the local like without waiting for its write to the server: the app writes the like to its database
     * first, so the heart and "Your likes" show it at once. The request to the server is the daily queue's to hold and
     * send (see {@code DailyLikeQueue}). Off the main thread.
     *
     * @return False when the request could not even be made (no like service yet).
     */
    public static boolean requestLocalLike(String urn) {
        try {
            Object answer = toggled(urn, true);
            Rx.subscribeIgnoringErrors(answer, failure ->
                    Logger.printInfo(() -> "Like queue: the local like of " + urn + " ended: " + failure));
            return true;
        } catch (Exception ex) {
            Logger.printInfo(() -> "Like queue: could not ask for the local like of " + urn + ": " + ex);
            return false;
        }
    }

    private static Throwable setLiked(String urn, boolean liked) throws Exception {
        return Rx.awaitCompletable(toggled(urn, liked), ANSWER_SECONDS, TimeUnit.SECONDS);
    }

    /** The Completable of SoundCloud's own like toggle for the track: it writes the database and sends to the server. */
    private static Object toggled(String urn, boolean liked) throws Exception {
        Object current = toggler;
        if (current == null) throw new IllegalStateException("No LikeToggler yet");
        Class<?> urnClass = Class.forName(URN, false, current.getClass().getClassLoader());
        return current.getClass().getMethod("toggleTrackLike", urnClass, boolean.class)
                .invoke(current, trackUrn(urnClass, urn), liked);
    }

    private static Object trackUrn(Class<?> urnClass, String urn) throws Exception {
        return urnClass.getMethod("forTrack", String.class).invoke(null, urn.substring(urn.lastIndexOf(':') + 1));
    }
}
