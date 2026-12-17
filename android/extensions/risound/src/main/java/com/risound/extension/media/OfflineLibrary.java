package com.risound.extension.media;

import android.content.Context;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The offline side as the download side sees it: SoundCloud's own offline library and the playlist preloader.
 * Implemented by the offline package and reached through {@link Media#offline()}, so the download package never
 * imports the offline package.
 */
public interface OfflineLibrary {
    /** The state of every track of SoundCloud's offline library that counts as a download, by track id. */
    Map<String, String> libraryStates();

    /** Whether SoundCloud's requests only wait for Wi-Fi: no progress to show until it comes. */
    boolean isWaitingForWifi();

    /** What the offline library does with the track, as far as the progress shown to the user goes. */
    OfflineProgress progressOf(String trackId);

    /** SoundCloud's own offline state of the track, or null. */
    String offlineState(String trackId);

    /** Whether the track was handed to the offline library a moment ago, before its state shows it. */
    boolean isJustRequested(String trackId);

    /** Whether the track is in the offline library: downloaded, waiting, or downloading. */
    boolean isInLibrary(String trackId);

    /** Whether the track is fully downloaded in the offline library. */
    boolean isDownloaded(String trackId);

    /** Whether the track is queued or being downloaded in the offline library. */
    boolean isDownloading(String trackId);

    /** Requests the native offline download of one track. */
    void makeAvailable(Context context, String trackId);

    /** Requests the native offline download of several tracks, starting the worker once. */
    void makeAvailableAll(Context context, List<String> trackIds);

    /** Takes back the native offline request of one track. */
    void cancel(Context context, String trackId);

    /** Takes back the native offline requests of several tracks, starting the worker once. */
    void cancelAll(Context context, Collection<String> trackIds);

    /** The {@code PlaylistItem}s of the library, loaded with the given {@code LoadStrategy} name. */
    List<Object> libraryItems(String strategy);

    /** Loads a playlist from SoundCloud into its database and waits until that is done; blocks. */
    boolean syncAndWait(Object playlistOperations, Object playlistUrn) throws Exception;
}
