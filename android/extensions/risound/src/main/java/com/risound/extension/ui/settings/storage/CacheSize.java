package com.risound.extension.ui.settings.storage;

import android.os.SystemClock;

import com.risound.extension.audio.player.StreamCache;

/**
 * The space the caches take, counted at most once a minute. The main screen, the storage bar and the cache row each
 * walked the whole cache folder, on every opening of the settings.
 */
public final class CacheSize {
    private static final long FRESH_MS = 60_000;
    private static volatile long bytes = -1;
    private static long countedAt;
    /** Bumped by {@link #forget}: a count that started before it is stale and not kept. */
    private static volatile long generation;

    private CacheSize() {
    }

    /** Blocks while counting. Callers at the same time wait for the one count instead of walking the folder too. */
    static synchronized long get() {
        long now = SystemClock.elapsedRealtime();
        long known = bytes;
        if (known < 0 || now - countedAt > FRESH_MS) {
            long countGeneration = generation;
            known = StreamCache.usedBytes() + StreamCache.otherCachesBytes();
            // The caches were emptied while this counted: its size is of the old files, the next ask counts again.
            if (countGeneration == generation) {
                bytes = known;
                countedAt = now;
            }
        }
        return known;
    }

    /**
     * The caches were emptied: the next ask counts again. Not under the lock of {@link #get}: this is called on the main
     * thread (the "Clear cache" row), which would wait there for a count under way to walk the whole cache folder.
     */
    public static void forget() {
        generation++;
        bytes = -1;
    }
}
