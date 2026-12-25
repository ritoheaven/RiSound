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
    private static final java.util.concurrent.atomic.AtomicLong generation = new java.util.concurrent.atomic.AtomicLong();

    private CacheSize() {
    }

    /** Blocks while counting. Callers at the same time wait for the one count instead of walking the folder too. */
    static synchronized long get() {
        count();
        return bytes;
    }

    private static void count() {
        long now = SystemClock.elapsedRealtime();
        if (bytes >= 0 && now - countedAt <= FRESH_MS) return;
        // The caches may be emptied while they are counted (forget() does not take the lock): the answer is old
        // already. Walked again once; a clear during every walk would otherwise keep this thread walking.
        for (int attempt = 0; attempt < 2; attempt++) {
            long seen = generation.get();
            long used = StreamCache.usedBytes() + StreamCache.otherCachesBytes();
            if (generation.get() != seen) continue;
            countedAt = now;
            bytes = used;
            return;
        }
        bytes = -1;  // emptied again and again: unknown until the next ask
    }

    /**
     * The caches were emptied: the next ask counts again. Not under the lock of {@link #get}: this is called on the main
     * thread (the "Clear cache" row), which would wait there for a count under way to walk the whole cache folder.
     */
    public static void forget() {
        generation.incrementAndGet();
        bytes = -1;
    }
}
