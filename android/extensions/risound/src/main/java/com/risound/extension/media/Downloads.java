package com.risound.extension.media;

import android.content.Context;

import java.util.List;

/**
 * The download side as the offline side sees it: the entry points of the downloader and of the local library that
 * offline behaviour calls. Implemented by the download package and reached through {@link Media#downloads()}, so
 * the offline package never imports the download package.
 */
public interface Downloads {
    /** The numeric track id of a SoundCloud track urn, or null. */
    String parseTrackId(Object trackUrn);

    /** The path of the downloaded file of the track, or the address of its media store row; null if none. */
    String playableSource(String trackId);

    /** The message in the user's language: the Russian one, or the English one. */
    String text(String russian, String english);

    void showToast(Context context, String message);

    /** Called when SoundCloud's own offline library changed: the icons and the counter follow. */
    void onNativeChanged();

    /** Called when its requests start or stop waiting for Wi-Fi: the counter and the polling follow. */
    void onNativeWaitChanged();

    /** Draws the lists on screen again. */
    void redrawNow();

    /** Renames files of earlier downloads to the current names; returns how many changed. */
    int rememberOldFileNames();

    /** Clean-up of played downloads, at start. */
    void runUnplayedAtStart();

    /** Takes over files of downloads the app lost the record of; returns how many. */
    int adoptEarlierDownloads(Context context);

    /** Removes half-written and unremovable files at start. */
    void sweepCutOffDownloads(Context context);

    /** Keeps offline copies of the covers of the playlists. */
    void keepOfflineCovers(List<Object> playlists);

    /** Remembers the tracks of the playlists. */
    void recordPlaylistTracks(List<String> playlistUrns);

    /** Removes downloaded tracks that SoundCloud deleted from their playlists. */
    void sweepRemovedTracks();

    /** SoundCloud's playlist operations, captured by the patch; null before. */
    Object playlistOperations();

    /** Whether the urn is the "Imported" playlist of this phone. */
    boolean isSavedPlaylist(Object urn);
}
