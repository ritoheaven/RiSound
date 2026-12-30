package com.risound.extension.download.local.library;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

/** Bounded, path-keyed cache for decoded tags; callers still enumerate every local file. */
final class BoundedFileMetadataCache<T> {
    private final int limit;
    private final Predicate<T> retain;
    private final LinkedHashMap<String, Entry<T>> entries = new LinkedHashMap<>(16, .75f, true);
    private long generation;

    BoundedFileMetadataCache(int limit, Predicate<T> retain) {
        if (limit < 1) throw new IllegalArgumentException("limit");
        this.limit = limit;
        this.retain = retain;
    }

    private static final class Stamp {
        final boolean exists;
        final long modified;
        final long size;

        Stamp(File file) {
            exists = file.isFile();
            modified = file.lastModified();
            size = file.length();
        }

        boolean matches(Stamp other) {
            return exists && other.exists && modified == other.modified && size == other.size;
        }
    }

    private static final class Entry<T> {
        final Stamp stamp;
        final T value;
        Entry(Stamp stamp, T value) {
            this.stamp = stamp;
            this.value = value;
        }
    }

    /**
     * Bulk scans admit records only while there is room. Explicit single-track lookups may
     * replace the oldest entry. No filesystem or tag-reader call runs under the cache lock.
     */
    T get(File file, boolean evict, Function<File, T> reader) {
        final String path = file.getAbsolutePath();
        final long started;
        synchronized (this) {
            started = generation;
        }
        Stamp before = new Stamp(file);
        synchronized (this) {
            if (started == generation) {
                Entry<T> kept = entries.get(path);
                if (kept != null && kept.stamp.matches(before)) return kept.value;
                if (kept != null) entries.remove(path);
            }
        }

        T value = reader.apply(file);
        if (value == null || !retain.test(value) || !before.matches(new Stamp(file))) return value;

        synchronized (this) {
            if (started != generation) return value;
            Entry<T> existing = entries.get(path);
            if (existing != null) {
                // A concurrent reader may have published a newer version. Do not overwrite it.
                return existing.stamp.matches(before) ? existing.value : value;
            }
            if (entries.size() == limit) {
                if (!evict) return value;
                entries.remove(entries.keySet().iterator().next());
            }
            entries.put(path, new Entry<>(before, value));
        }
        return value;
    }

    synchronized void forget(File file) {
        generation++;
        entries.remove(file.getAbsolutePath());
    }

    synchronized int size() {
        return entries.size();
    }
}
