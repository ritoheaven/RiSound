package com.risound.extension.wave;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import app.revanced.extension.shared.Utils;
import com.risound.extension.system.login.AccountStore;

/**
 * Where the disliked tracks are kept on this phone: urn to title for the list in the settings, and urn to the song
 * (title and length) for catching re-uploads. Callers that change both hold the {@link TrackDislikes} class monitor.
 * <p>
 * Kept for each SoundCloud account apart, under the key of {@link AccountStore} (the account's name in the account
 * manager): one account's verdicts are not another's. The data of older versions, kept for every account at once, is
 * taken over by the first account once, see {@link AccountStore}.
 */
final class DislikeStore {
    private static final String PREFERENCES_NAME = "risound_dislikes";
    /** Track urn to the title and length of the song, for its re-uploads. Kept apart: the list above holds titles. */
    private static final String SONGS_NAME = "risound_dislike_songs";

    /** The disliked tracks of one account, kept as one value: never a list of one with the account of another. */
    private static final class TitleList {
        final String owner;
        final Map<String, String> titles;

        TitleList(String owner, Map<String, String> titles) {
            this.owner = owner;
            this.titles = titles;
        }
    }

    /** Track urn to its title, read once per account. */
    private static volatile TitleList titles;

    private DislikeStore() {
    }

    private static SharedPreferences preferences(String name) {
        Context context = Utils.getContext();
        return context == null ? null : context.getSharedPreferences(name, Context.MODE_PRIVATE);
    }

    private static Map<String, String> titles() {
        return titles(AccountStore.currentKey());
    }

    private static Map<String, String> titles(String owner) {
        TitleList current = titles;
        if (current != null && java.util.Objects.equals(owner, current.owner)) return current.titles;
        // Made once, under the lock: two first callers each made a map, and what one added the other never saw.
        synchronized (DislikeStore.class) {
            current = titles;
            if (current != null && java.util.Objects.equals(owner, current.owner)) return current.titles;
            return loadTitles(owner);
        }
    }

    private static Map<String, String> loadTitles(String owner) {
        Map<String, String> result = new ConcurrentHashMap<>();
        if (owner != null) {
            SharedPreferences preferences = preferences(PREFERENCES_NAME);
            if (preferences != null) {
                AccountStore.takeOver(preferences, owner);
                for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
                    if (!AccountStore.belongsTo(entry.getKey(), owner)) continue;
                    result.put(AccountStore.nameOf(entry.getKey(), owner), String.valueOf(entry.getValue()));
                }
            }
        }
        titles = new TitleList(owner, result);
        return result;
    }

    static boolean isEmpty() {
        return titles().isEmpty();
    }

    static boolean contains(String urn) {
        return titles().containsKey(urn);
    }

    /** A copy of the disliked tracks, urn to title. */
    static Map<String, String> copy() {
        return new LinkedHashMap<>(titles());
    }

    /** Remembers a track at once under its urn; the title comes later, see {@link #setTitle}. */
    static void add(String urn) {
        // Disliked again: the title it has stays, the phone may be offline now.
        if (!contains(urn)) setTitle(urn, urn);
    }

    static void setTitle(String urn, String title) {
        String owner = AccountStore.currentKey();
        if (owner == null) return;
        titles(owner).put(urn, title);
        SharedPreferences preferences = preferences(PREFERENCES_NAME);
        if (preferences != null) preferences.edit().putString(AccountStore.key(owner, urn), title).apply();
    }

    static void remove(String urn) {
        String owner = AccountStore.currentKey();
        if (owner == null) return;
        titles(owner).remove(urn);
        String key = AccountStore.key(owner, urn);
        SharedPreferences preferences = preferences(PREFERENCES_NAME);
        if (preferences != null) preferences.edit().remove(key).apply();
        SharedPreferences songs = preferences(SONGS_NAME);
        if (songs != null) songs.edit().remove(key).apply();
    }

    static void saveSong(String urn, String title, long duration) throws Exception {
        String owner = AccountStore.currentKey();
        if (owner == null) return;
        SharedPreferences songs = preferences(SONGS_NAME);
        if (songs != null) songs.edit()
                .putString(AccountStore.key(owner, urn), new JSONObject().put("title", title).put("dur", duration).toString())
                .apply();
    }

    /**
     * The title and length in milliseconds of each disliked track, so a re-upload of the same song is not
     * recommended either. Tracks disliked before the length was kept have none.
     */
    static List<SongRef> songs() {
        List<SongRef> result = new ArrayList<>();
        String owner = AccountStore.currentKey();
        SharedPreferences songs = owner == null ? null : preferences(SONGS_NAME);
        if (songs == null) return result;
        AccountStore.takeOver(songs, owner);
        for (Map.Entry<String, ?> entry : songs.getAll().entrySet()) {
            if (!AccountStore.belongsTo(entry.getKey(), owner)) continue;
            String urn = AccountStore.nameOf(entry.getKey(), owner);
            if (!contains(urn)) continue;
            try {
                JSONObject song = new JSONObject(String.valueOf(entry.getValue()));
                long duration = song.optLong("dur");
                String title = song.optString("title");
                if (duration > 0 && !title.isEmpty()) result.add(new SongRef(title, duration));
            } catch (Exception ignored) {
                // A damaged entry: only its re-uploads are not caught.
            }
        }
        return result;
    }
}
