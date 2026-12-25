package com.risound.extension.widgets.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** The failed-cover map stays strictly bounded, and expired entries are the first to go. */
public class CoverDownloaderTest {
    private static final long RETRY_AFTER_MS = 10 * 60 * 1000L;

    @After
    public void clearFailureMap() throws Exception {
        failedAt();
    }

    private static Method rememberFailure() throws Exception {
        Method method = CoverDownloader.class.getDeclaredMethod("rememberFailure", String.class, long.class);
        method.setAccessible(true);
        return method;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Long> failedAt() throws Exception {
        Field field = CoverDownloader.class.getDeclaredField("failedAt");
        field.setAccessible(true);
        Map<String, Long> map = (Map<String, Long>) field.get(null);
        map.clear();
        return map;
    }

    @Test
    public void theMapIsStrictlyCapped() throws Exception {
        Method remember = rememberFailure();
        Map<String, Long> failed = failedAt();
        long now = 1_000_000L;
        for (int i = 0; i < 2000; i++) remember.invoke(null, "url" + i, now + i);
        assertTrue("grew to " + failed.size(), failed.size() <= 512);
    }

    @Test
    public void concurrentFailuresKeepTheMapBounded() throws Exception {
        Method remember = rememberFailure();
        Map<String, Long> failed = failedAt();
        int callers = 8;
        int failuresPerCaller = 160;
        CountDownLatch ready = new CountDownLatch(callers);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(callers);
        AtomicReference<Throwable> error = new AtomicReference<>();
        AtomicInteger maxSize = new AtomicInteger();
        for (int caller = 0; caller < callers; caller++) {
            int id = caller;
            Thread thread = new Thread(() -> {
                ready.countDown();
                try {
                    if (!start.await(5, TimeUnit.SECONDS)) throw new AssertionError("start timed out");
                    for (int i = 0; i < failuresPerCaller; i++) {
                        remember.invoke(null, "parallel-" + id + '-' + i, 1_000_000L + i);
                        maxSize.accumulateAndGet(failed.size(), Math::max);
                    }
                } catch (Throwable ex) {
                    error.compareAndSet(null, ex);
                } finally {
                    done.countDown();
                }
            }, "cover-failure-" + caller);
            thread.setDaemon(true);
            thread.start();
        }
        try {
            assertTrue("workers did not become ready", ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            assertTrue("workers did not finish", done.await(10, TimeUnit.SECONDS));
        } finally {
            start.countDown();
        }
        if (error.get() != null) throw new AssertionError(error.get());
        assertEquals(512, failed.size());
        assertTrue("grew to " + failed.size(), failed.size() <= 512);
        assertTrue("an intermediate sample exceeded 512: " + maxSize.get(), maxSize.get() <= 512);
    }

    @Test
    public void expiredEntriesGoBeforeFreshOnes() throws Exception {
        Method remember = rememberFailure();
        Map<String, Long> failed = failedAt();
        long now = 1_000_000L;
        for (int i = 0; i < 512; i++) remember.invoke(null, "old" + i, now + i);
        assertEquals(512, failed.size());
        remember.invoke(null, "new", now + RETRY_AFTER_MS + 1000);
        assertEquals(1, failed.size());
        assertNotNull(failed.get("new"));
    }

    @Test
    public void withEveryEntryFreshTheOldestGoes() throws Exception {
        Method remember = rememberFailure();
        Map<String, Long> failed = failedAt();
        long now = 1_000_000L;
        for (int i = 0; i < 512; i++) remember.invoke(null, "fresh" + i, now + i);
        remember.invoke(null, "newest", now + 1000);
        assertEquals(512, failed.size());
        assertNull("the oldest fresh entry was kept", failed.get("fresh0"));
        assertNotNull(failed.get("newest"));
    }
}
