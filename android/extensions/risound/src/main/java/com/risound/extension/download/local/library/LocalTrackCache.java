package com.risound.extension.download.local.library;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Cache for imported-file metadata. Invalidations and publication are serialized,
 * but tag reads happen outside this lock. An invalidation invalidates outstanding
 * reads without evicting unrelated already-loaded tracks.
 */
final class LocalTrackCache {
    private final Map<String, Entry> entries = new HashMap<>();
    private final Map<String, Long> failedAt = new HashMap<>();
    private long generation;

    private static final class Stamp {
        final File file;
        final long modified;
        final long size;

        Stamp(File file) {
            this.file = file;
            modified = file.lastModified();
            size = file.length();
        }

        boolean matches() {
            return file.isFile() && file.lastModified() == modified && file.length() == size;
        }
    }

    private static final class Entry {
        final Object track;
        final Stamp stamp;

        Entry(Object track, Stamp stamp) {
            this.track = track;
            this.stamp = stamp;
        }
    }

    static final class Read {
        private final String key;
        private final long generation;
        private final Stamp stamp;

        private Read(String key, long generation, Stamp stamp) {
            this.key = key;
            this.generation = generation;
            this.stamp = stamp;
        }
    }

    synchronized long generation() {
        return generation;
    }

    /** Snapshot the backing file before the asynchronous reader touches its tags. */
    Read begin(String key, File file, boolean localFile) {
        long started = generation();
        if (localFile && (file == null || !file.isFile())) return null;
        return new Read(key, started, file == null ? null : new Stamp(file));
    }

    /**
     * Publish only if the cache and file still represent the read we started.
     * Returning false must not cause the caller to return the stale metadata.
     */
    boolean publish(Read read, Object track) {
        if (read == null || track == null || (read.stamp != null && !read.stamp.matches())) return false;
        synchronized (this) {
            if (read.generation != generation) return false;
            entries.put(read.key, new Entry(track, read.stamp));
            failedAt.remove(read.key);
            return true;
        }
    }

    Object get(String key) {
        final Entry entry;
        synchronized (this) {
            entry = entries.get(key);
        }
        if (entry == null) return null;
        // A filesystem stat may block (for example on a removable volume).
        // Do not hold the shared lock while checking it.
        final boolean current = entry.stamp == null || entry.stamp.matches();
        synchronized (this) {
            if (entries.get(key) != entry) return null;
            if (!current) {
                entries.remove(key);
                failedAt.remove(key);
                return null;
            }
            return entry.track;
        }
    }

    synchronized void clear() {
        generation++;
        entries.clear();
        failedAt.clear();
    }

    synchronized void forget(File file) {
        generation++;
        entries.entrySet().removeIf(entry ->
                entry.getValue().stamp != null && entry.getValue().stamp.file.equals(file));
        failedAt.clear();
    }

    void forgetStale() {
        final Map<String, Entry> snapshot;
        synchronized (this) {
            generation++;
            snapshot = new HashMap<>(entries);
            failedAt.clear();
        }
        for (Map.Entry<String, Entry> old : snapshot.entrySet()) {
            Entry entry = old.getValue();
            if (entry.stamp != null && !entry.stamp.matches()) {
                synchronized (this) {
                    if (entries.get(old.getKey()) == entry) entries.remove(old.getKey());
                }
            }
        }
    }

    synchronized boolean retryAllowed(String key, long now, long retryMs) {
        Long previous = failedAt.get(key);
        return previous == null || now - previous >= retryMs;
    }

    /** A failed obsolete queued read must not reinstate the cooldown after invalidation. */
    synchronized void recordFailure(String key, long readGeneration, long now) {
        if (generation == readGeneration && !entries.containsKey(key)) failedAt.put(key, now);
    }
}
