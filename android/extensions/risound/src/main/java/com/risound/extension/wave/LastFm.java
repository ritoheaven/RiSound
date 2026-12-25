package com.risound.extension.wave;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

import com.risound.extension.network.network.StreamText;

/**
 * Last.fm: which songs people listen to together. Only names are sent, no account.
 * All calls block: run them off the main thread.
 */
final class LastFm {
    private static final String API = "https://ws.audioscrobbler.com/2.0/";
    /** Last.fm asks clients to stay under five requests a second. */
    private static final long REQUEST_GAP_MS = 250;
    private static long lastRequest;

    static final class Song {
        final String artist;
        final String title;
        /** How close it is to the song asked about, 0..1. */
        final double match;

        Song(String artist, String title, double match) {
            this.artist = artist;
            this.title = title;
            this.match = match;
        }
    }

    private LastFm() {
    }

    static boolean hasKey() {
        return !LastFmKey.API_KEY.isEmpty();
    }

    /** Songs people play together with this one. Empty if Last.fm does not know it. */
    static List<Song> similarTracks(String artist, String title, int limit) throws Exception {
        JSONObject response = call("track.getsimilar", "artist", artist, "track", title,
                "autocorrect", "1", "limit", String.valueOf(limit));
        List<Song> songs = new ArrayList<>();
        JSONObject similar = response.optJSONObject("similartracks");
        JSONArray tracks = similar == null ? null : similar.optJSONArray("track");
        for (int i = 0; tracks != null && i < tracks.length(); i++) {
            JSONObject track = tracks.getJSONObject(i);
            JSONObject trackArtist = track.optJSONObject("artist");
            if (trackArtist == null) continue;
            songs.add(new Song(trackArtist.optString("name"), track.optString("name"), track.optDouble("match", 0)));
        }
        return songs;
    }

    private static JSONObject call(String method, String... parameters) throws Exception {
        StringBuilder url = new StringBuilder(API).append("?method=").append(method)
                .append("&format=json&api_key=").append(LastFmKey.API_KEY);
        for (int i = 0; i + 1 < parameters.length; i += 2) {
            url.append('&').append(parameters[i]).append('=').append(URLEncoder.encode(parameters[i + 1], "UTF-8"));
        }
        synchronized (LastFm.class) {
            long wait = lastRequest + REQUEST_GAP_MS - System.currentTimeMillis();
            if (wait > 0) Thread.sleep(wait);
            lastRequest = System.currentTimeMillis();
        }
        HttpURLConnection connection = (HttpURLConnection) new URL(url.toString()).openConnection();
        try {
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(15_000);
            connection.setRequestProperty("User-Agent", "RiSound");
            int code = connection.getResponseCode();
            InputStream stream = code / 100 == 2 ? connection.getInputStream() : connection.getErrorStream();
            String body = "";
            if (stream != null) {
                try (InputStream input = stream) {
                    body = StreamText.readUtf8(input);
                }
            }
            JSONObject json;
            try {
                json = body.isEmpty() ? new JSONObject() : new JSONObject(body);
            } catch (JSONException ex) {
                // A page from a proxy or a captive portal instead of an answer: one lost request, not a lost run.
                throw new IOException("Last.fm sent a reply that is not JSON, HTTP " + code);
            }
            // Unknown songs come back as error 6 ("not found"): no similar songs, not a failure.
            if (json.has("error") && json.optInt("error") != 6) {
                throw new IOException("Last.fm error " + json.optInt("error") + ": " + json.optString("message"));
            }
            if (code / 100 != 2 && !json.has("error")) throw new IOException("Last.fm HTTP " + code);
            return json;
        } finally {
            connection.disconnect();  // also on the error paths and on a timeout
        }
    }
}
