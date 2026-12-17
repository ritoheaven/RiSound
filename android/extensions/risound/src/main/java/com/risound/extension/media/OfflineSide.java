package com.risound.extension.media;

import android.content.Context;

import com.risound.extension.offline.offline.NativeOffline;
import com.risound.extension.offline.offline.PlaylistPreloader;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** The offline side of {@link Media}: the existing offline entry points, unchanged, behind {@link OfflineLibrary}. */
final class OfflineSide implements OfflineLibrary {
    @Override
    public Map<String, String> libraryStates() {
        return NativeOffline.libraryStates();
    }

    @Override
    public boolean isWaitingForWifi() {
        return NativeOffline.isWaitingForWifi();
    }

    @Override
    public OfflineProgress progressOf(String trackId) {
        switch (NativeOffline.progressOf(trackId)) {
            case RUNNING:
                return OfflineProgress.RUNNING;
            case WAITING_FOR_WIFI:
                return OfflineProgress.WAITING_FOR_WIFI;
            default:
                return OfflineProgress.NONE;
        }
    }

    @Override
    public String offlineState(String trackId) {
        return NativeOffline.offlineState(trackId);
    }

    @Override
    public boolean isJustRequested(String trackId) {
        return NativeOffline.isJustRequested(trackId);
    }

    @Override
    public boolean isInLibrary(String trackId) {
        return NativeOffline.isInLibrary(trackId);
    }

    @Override
    public boolean isDownloaded(String trackId) {
        return NativeOffline.isDownloaded(trackId);
    }

    @Override
    public boolean isDownloading(String trackId) {
        return NativeOffline.isDownloading(trackId);
    }

    @Override
    public void makeAvailable(Context context, String trackId) {
        NativeOffline.makeAvailable(context, trackId);
    }

    @Override
    public void makeAvailableAll(Context context, List<String> trackIds) {
        NativeOffline.makeAvailableAll(context, trackIds);
    }

    @Override
    public void cancel(Context context, String trackId) {
        NativeOffline.cancel(context, trackId);
    }

    @Override
    public void cancelAll(Context context, Collection<String> trackIds) {
        NativeOffline.cancelAll(context, trackIds);
    }

    @Override
    public List<Object> libraryItems(String strategy) {
        return PlaylistPreloader.libraryItems(strategy);
    }

    @Override
    public boolean syncAndWait(Object playlistOperations, Object playlistUrn) throws Exception {
        return PlaylistPreloader.syncAndWait(playlistOperations, playlistUrn);
    }
}
