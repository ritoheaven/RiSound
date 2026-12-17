package com.risound.extension.ui.recommendations;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

import app.revanced.extension.shared.Logger;
import com.risound.extension.download.download.DownloadTrackPatch;

/** Asks SoundCloud for the titles and lengths of the tracks of a system playlist that are not known yet. */
final class SystemPlaylistTitles {
    private static final int TRACKS_PER_REQUEST = 50;

    private SystemPlaylistTitles() {
    }

    /**
     * The list of the playlist, and the start of its playback, wait for the titles at most this long: a playlist of a
     * thousand tracks took twenty requests one after another.
     */
    private static final long WAIT_MS = 1_500;

    /**
     * Learns the titles of the tracks not known yet: as many as fit in {@link #WAIT_MS} now, the rest in the
     * background, after which the playlist is read again and filtered with all of them.
     *
     * @param playlistUrn The playlist, read again when the rest of the titles is known.
     * @param urns        The track urns of the playlist.
     */
    static void learn(String playlistUrn, List<Object> urns) {
        List<String> missing = KnownTracks.unknownIds(urns);
        if (missing.isEmpty()) return;
        int chunks = (missing.size() + TRACKS_PER_REQUEST - 1) / TRACKS_PER_REQUEST;
        Object done = new Object();
        int[] learned = {0};
        boolean[] stopped = {false};
        boolean[] gaveUp = {false};
        // A request may wait for a rate-limit slot, retry the connection or wait out a 429: the learning runs on its
        // own thread, and the caller waits for the titles only as long as WAIT_MS, never for a request.
        app.revanced.extension.shared.Utils.runOnBackgroundThread(() -> {
            for (int from = 0; from < missing.size(); from += TRACKS_PER_REQUEST) {
                boolean ok = learnChunk(missing, from);
                synchronized (done) {
                    if (ok) learned[0]++;
                    else stopped[0] = true;
                    done.notifyAll();
                }
                if (!ok) return;
            }
            synchronized (done) {
                // Everything was learned while the caller waited: it filters with them itself.
                if (!gaveUp[0]) return;
            }
            app.revanced.extension.shared.Utils.runOnMainThread(
                    () -> com.risound.extension.download.local.LocalAdditions.notifyPlaylistChanged(playlistUrn));
        });
        long deadline = System.currentTimeMillis() + WAIT_MS;
        synchronized (done) {
            while (learned[0] < chunks && !stopped[0]) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0) {
                    gaveUp[0] = true;
                    return;
                }
                try {
                    done.wait(left);
                } catch (InterruptedException ex) {
                    gaveUp[0] = true;
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    /** Asks for the titles of one request's worth of ids. @return False when it failed (offline): no more are asked. */
    private static boolean learnChunk(List<String> ids, int start) {
        try {
            String[] response = DownloadTrackPatch.apiGet("https://api-v2.soundcloud.com/tracks?ids="
                    + String.join(",", ids.subList(start, Math.min(ids.size(), start + TRACKS_PER_REQUEST))));
            if (response[1] == null) return false;
            JSONArray array = new JSONArray(response[1]);
            for (int i = 0; i < array.length(); i++) {
                JSONObject track = array.getJSONObject(i);
                KnownTracks.remember(TrackUrn.TRACKS + track.getLong("id"),
                        new SongRef(track.optString("title"), track.optLong("full_duration", track.optLong("duration"))));
            }
            return true;
        } catch (Exception ex) {
            // Offline: the playlist is shown as it is.
            Logger.printInfo(() -> "No titles for the system playlist check: " + ex);
            return false;
        }
    }
}
