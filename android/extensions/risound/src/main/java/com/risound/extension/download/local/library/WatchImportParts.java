package com.risound.extension.download.local.library;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** Sweeps identifiable user-selected import cache files; never user audio or general parts. */
final class WatchImportParts {
    static final long AGE_MS = 6 * 60 * 60 * 1000L;
    private static final long INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(30);
    private static final AtomicLong lastSweep = new AtomicLong(Long.MIN_VALUE);
    private static final Set<Path> active = ConcurrentHashMap.newKeySet();
    private WatchImportParts() {}

    static void markActive(File file) { active.add(file.toPath().toAbsolutePath().normalize()); }
    static void unmarkActive(File file) { active.remove(file.toPath().toAbsolutePath().normalize()); }

    private static boolean claimSweep() {
        long now = System.nanoTime();
        long prior = lastSweep.get();
        if (prior != Long.MIN_VALUE && now - prior < INTERVAL_NANOS) return false;
        return lastSweep.compareAndSet(prior, now);
    }

    static void sweepOccasionally(File directory) {
        if (claimSweep()) sweep(directory, System.currentTimeMillis() - AGE_MS);
    }

    /** Activity resume also checks leftovers when watching is disabled; no repeating background service. */
    static void scheduleSweep(File directory, java.util.function.Consumer<Runnable> executor) {
        if (!claimSweep()) return;
        try {
            executor.accept(() -> sweep(directory, System.currentTimeMillis() - AGE_MS));
        } catch (RuntimeException rejected) {
            lastSweep.set(Long.MIN_VALUE);
        }
    }

    static void sweep(File directory, long olderThan) {
        try {
            if (!Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) return;
            File[] candidates = directory.listFiles((dir, name) -> name.startsWith("watch-") && name.endsWith(".part"));
            if (candidates == null) return;
            for (File candidate : candidates) {
                try {
                    Path path = candidate.toPath().toAbsolutePath().normalize();
                    if (active.contains(path)) continue;
                    BasicFileAttributes before = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                    if (!before.isRegularFile() || before.lastModifiedTime().toMillis() >= olderThan) continue;
                    try (FileChannel channel = FileChannel.open(path, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
                         FileLock lock = channel.tryLock()) {
                        if (lock == null || active.contains(path)) continue;
                        BasicFileAttributes after = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                        if (!after.isRegularFile() || after.lastModifiedTime().toMillis() >= olderThan
                                || before.size() != after.size() || !before.lastModifiedTime().equals(after.lastModifiedTime())
                                || !Objects.equals(before.fileKey(), after.fileKey())) continue;
                        Files.deleteIfExists(path);
                    }
                } catch (IOException | RuntimeException ignored) {
                    // Active/unsupported/inaccessible file: leave it alone, retry later.
                }
            }
        } catch (RuntimeException ignored) {
            // Cleanup is optional and cannot prevent importing.
        }
    }
}
