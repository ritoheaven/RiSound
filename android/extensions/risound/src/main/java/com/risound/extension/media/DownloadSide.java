package com.risound.extension.media;

import android.content.Context;

import com.risound.extension.download.download.DownloadIndex;
import com.risound.extension.download.download.DownloadProgress;
import com.risound.extension.download.download.DownloadTrackPatch;
import com.risound.extension.download.download.UnplayedDownloads;
import com.risound.extension.download.local.core.LocalCovers;
import com.risound.extension.download.local.playlist.PlaylistTracks;
import com.risound.extension.download.local.playlist.RemovedTracks;
import com.risound.extension.download.local.playlist.SavedPlaylist;

import java.util.List;

/** The download side of {@link Media}: the existing download entry points, unchanged, behind {@link Downloads}. */
final class DownloadSide implements Downloads {
    @Override
    public String parseTrackId(Object trackUrn) {
        return DownloadTrackPatch.parseTrackId(trackUrn);
    }

    @Override
    public String playableSource(String trackId) {
        return DownloadTrackPatch.playableSource(trackId);
    }

    @Override
    public String text(String russian, String english) {
        return DownloadTrackPatch.text(russian, english);
    }

    @Override
    public void showToast(Context context, String message) {
        DownloadTrackPatch.showToast(context, message);
    }

    @Override
    public void onNativeChanged() {
        DownloadProgress.onNativeChanged();
    }

    @Override
    public void onNativeWaitChanged() {
        DownloadProgress.onNativeWaitChanged();
    }

    @Override
    public void redrawNow() {
        DownloadProgress.redrawNow();
    }

    @Override
    public int rememberOldFileNames() {
        return DownloadTrackPatch.rememberOldFileNames();
    }

    @Override
    public void runUnplayedAtStart() {
        UnplayedDownloads.runAtStart();
    }

    @Override
    public int adoptEarlierDownloads(Context context) {
        return DownloadIndex.adoptAtStart(context);
    }

    @Override
    public void sweepCutOffDownloads(Context context) {
        DownloadIndex.sweepAtStart(context);
    }

    @Override
    public void keepOfflineCovers(List<Object> playlists) {
        LocalCovers.keepOfflineCopies(playlists);
    }

    @Override
    public void recordPlaylistTracks(List<String> playlistUrns) {
        PlaylistTracks.recordAll(playlistUrns);
    }

    @Override
    public void sweepRemovedTracks() {
        RemovedTracks.sweepDownloads();
    }

    @Override
    public Object playlistOperations() {
        return SavedPlaylist.playlistOperations();
    }

    @Override
    public boolean isSavedPlaylist(Object urn) {
        return SavedPlaylist.isSavedPlaylist(urn);
    }
}
