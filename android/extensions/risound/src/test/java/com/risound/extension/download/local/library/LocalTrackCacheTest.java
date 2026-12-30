package com.risound.extension.download.local.library;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class LocalTrackCacheTest {
    private final LocalTrackCache cache = new LocalTrackCache();
    private File directory;

    @Before
    public void createDirectory() throws Exception {
        directory = Files.createTempDirectory("ri-cache-test").toFile();
    }

    @After
    public void removeDirectory() {
        File[] children = directory == null ? null : directory.listFiles();
        if (children != null) {
            for (File child : children) child.delete();
        }
        if (directory != null) directory.delete();
    }

    private File file(String name) throws Exception {
        File f = new File(directory, name);
        Files.write(f.toPath(), new byte[] {1, 2, 3});
        return f;
    }

    @Test
    public void clearWhileAReadIsInFlightRejectsItsResult() throws Exception {
        File f = file("a");
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch cleared = new CountDownLatch(1);
        FutureTask<Boolean> read = new FutureTask<>(() -> {
            LocalTrackCache.Read token = cache.begin("a", f, true);
            started.countDown();
            assertTrue(cleared.await(5, TimeUnit.SECONDS));
            return cache.publish(token, "old");
        });
        Thread worker = new Thread(read);
        worker.setDaemon(true);
        worker.start();
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            cache.clear();
        } finally {
            cleared.countDown();
        }
        assertFalse(read.get(5, TimeUnit.SECONDS));
        assertNull(cache.get("a"));
        assertTrue(cache.publish(cache.begin("a", f, true), "new"));
        assertSame("new", cache.get("a"));
    }

    @Test
    public void forgetKeepsOtherRowsAndRejectsLateMetadata() throws Exception {
        File a = file("a");
        File b = file("b");
        Object other = new Object();
        assertTrue(cache.publish(cache.begin("b", b, true), other));
        LocalTrackCache.Read old = cache.begin("a", a, true);
        cache.forget(a);
        assertFalse(cache.publish(old, "old"));
        assertNull(cache.get("a"));
        assertSame(other, cache.get("b"));
    }

    @Test
    public void changedFileDuringReadCannotBecomeCurrentMetadata() throws Exception {
        File f = file("a");
        LocalTrackCache.Read read = cache.begin("a", f, true);
        Files.write(f.toPath(), new byte[] {1, 2, 3, 4});
        assertFalse(cache.publish(read, new Object()));
        assertNull(cache.get("a"));
        assertTrue(cache.publish(cache.begin("a", f, true), "new"));
    }

    @Test
    public void deletedFileIsNotReturnedAndPlaceholderCannotBeCached() throws Exception {
        File f = file("a");
        assertTrue(cache.publish(cache.begin("a", f, true), "old"));
        LocalTrackCache.Read read = cache.begin("b", f, true);
        assertTrue(f.delete());
        assertNull(cache.get("a"));
        assertFalse(cache.publish(read, "placeholder"));
        assertNull(cache.begin("a", f, true));
        assertNull(cache.begin("missing", null, true));
    }

    @Test
    public void forgetStaleDoesNotEvictUnchangedCachedRows() throws Exception {
        File a = file("a");
        File b = file("b");
        assertTrue(cache.publish(cache.begin("a", a, true), "a"));
        assertTrue(cache.publish(cache.begin("b", b, true), "b"));
        assertTrue(a.delete());
        cache.forgetStale();
        assertNull(cache.get("a"));
        assertSame("b", cache.get("b"));
    }

    @Test
    public void obsoleteFailureCannotRestoreCooldown() throws Exception {
        File f = file("a");
        long oldGeneration = cache.generation();
        cache.recordFailure("a", oldGeneration, 1000);
        assertFalse(cache.retryAllowed("a", 1001, 30_000));
        cache.forget(f);
        cache.recordFailure("a", oldGeneration, 1100);
        assertTrue(cache.retryAllowed("a", 1101, 30_000));
        cache.recordFailure("a", cache.generation(), 1200);
        assertFalse(cache.retryAllowed("a", 1201, 30_000));
        assertTrue(cache.retryAllowed("a", 31_200, 30_000));
        assertTrue(cache.publish(cache.begin("a", f, true), "new"));
        cache.recordFailure("a", cache.generation(), 31_201);
        assertTrue(cache.retryAllowed("a", 31_202, 30_000));
    }

    @Test
    public void preservesNonFileEntriesWithoutAStamp() {
        Object track = new Object();
        assertTrue(cache.publish(cache.begin("remote", null, false), track));
        cache.forgetStale();
        assertSame(track, cache.get("remote"));
    }
}
