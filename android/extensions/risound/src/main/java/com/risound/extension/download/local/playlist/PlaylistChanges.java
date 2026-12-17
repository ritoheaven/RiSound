package com.risound.extension.download.local.playlist;

import app.revanced.extension.shared.Logger;
import com.risound.extension.download.local.core.LocalCovers;
import java.io.File;


/** Telling the screens that a playlist, or a track in it, changed on this phone. */
public final class PlaylistChanges {
    private PlaylistChanges() {
    }

    /**
     * Tells open playlist screens to reload their track list, and the library to show the new number
     * of tracks. SoundCloud's library list does not draw its cells again for a change that only the
     * local additions know about, so the numbers are read and drawn here.
     */
    public static void playlistChanged(String playlistUrn) {
        PlaylistTracks.refreshLater(playlistUrn);
        LocalCovers.onPlaylistChanged(playlistUrn);
        PlaylistOps operations = PlaylistOps.current();
        if (operations == null) return;
        try {
            operations.notifyUpdated(operations.playlistUrn(playlistUrn));
        } catch (Exception ex) {
            Logger.printException(() -> "Could not refresh playlist " + playlistUrn, ex);
        }
    }

    /** Tells the open playlists that show an imported file to load its track again, with a new cover. */
    static void trackChanged(File audio) {
        for (String playlist : PlaylistTracks.playlistsWithImportedTracks()) playlistChanged(playlist);
    }
}
