package com.risound.extension.offline.offline;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import app.revanced.extension.shared.Logger;
import com.risound.extension.media.Downloads;
import com.risound.extension.media.Media;
import com.risound.extension.system.shared.reflect.Reflect;

/**
 * Starts downloaded tracks from their file without waiting for SoundCloud.
 */
@SuppressWarnings("unused")
public final class InstantFilePlayback {
    private InstantFilePlayback() {
    }

    /** The path of the downloaded file of the track, or the address of its media store row; null if none can be opened. */
    private static String downloadedSource(Object trackUrn) {
        if (trackUrn == null) return null;
        Downloads downloads = Media.downloads();
        return downloads.playableSource(downloads.parseTrackId(trackUrn));
    }

    /**
     * Injection point. Called with the playback item SoundCloud is about to wait for.
     *
     * @param maybe           {@code Maybe<PlaybackItem>} built by SoundCloud.
     * @param trackSourceInfo The {@code TrackSourceInfo} of the queue item.
     * @param position        The start position in milliseconds.
     * @param trackUrn        The {@code TrackUrn}.
     * @return A {@code Maybe} with a file playback item, or the original one.
     */
    public static Object playbackItem(Object maybe, Object trackSourceInfo, long position, Object trackUrn) {
        String source = downloadedSource(trackUrn);
        if (source == null) return maybe;
        // The smooth transition already plays its beginning in a second player: it goes on from there.
        position = com.risound.extension.audio.player.CrossfadeOverlap.startPosition(
                Media.downloads().parseTrackId(trackUrn), position);
        try {
            ClassLoader loader = maybe.getClass().getClassLoader();
            Class<?> streamClass = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Stream");
            Class<?> fileStreamClass = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Stream$FileStream");
            Class<?> knownClass = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Metadata$Known");
            Class<?> streamsClass = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Streams");
            Class<?> itemClass = Reflect.type(loader, "com.soundcloud.android.playback.AudioPlaybackItem");

            // Same arguments as SoundCloud uses for imported files: no metadata, default flags.
            Object fileStream = fileStreamClass.getConstructor(String.class, knownClass, int.class)
                    .newInstance(source, null, 14);
            Object none = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Stream$None")
                    .getConstructor().newInstance();
            Object streams = streamsClass.getConstructor(streamClass, streamClass).newInstance(fileStream, none);
            Object item = itemClass.getConstructor(streamsClass, long.class, long.class,
                            Reflect.type(loader, "com.soundcloud.android.playback.core.PlaybackItem$FadeOut"),
                            Reflect.type(loader, "com.soundcloud.android.foundation.attribution.TrackSourceInfo"),
                            Reflect.type(loader, "com.soundcloud.android.foundation.domain.TrackUrn"))
                    .newInstance(streams, position, 0L, null, trackSourceInfo, trackUrn);

            Class<?> maybeClass = Reflect.type(loader, "io.reactivex.rxjava3.core.Maybe");
            for (Method method : maybeClass.getMethods()) {
                if (Modifier.isStatic(method.getModifiers())
                        && method.getReturnType().getSimpleName().equals("MaybeJust")) {
                    Logger.printInfo(() -> "Playing downloaded file right away: " + trackUrn + " via "
                            + DownloadedPlaybackPatch.route(source));
                    return method.invoke(null, item);
                }
            }
            throw new IllegalStateException("Maybe.just not found");
        } catch (Exception ex) {
            Logger.printException(() -> "Could not play downloaded file right away", ex);
            return maybe;
        }
    }
}
