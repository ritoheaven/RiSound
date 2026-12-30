package com.risound.extension.download.local.library;

import static org.junit.Assert.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.FutureTask;
import org.junit.Test;

public class WatchFolderJobsTest {
    @Test public void folderChangeDiscardsOldTicketAndQueuesExactlyOneNewScan() {
        WatchFolderJobs gate = new WatchFolderJobs();
        WatchFolderJobs.Ticket a = gate.request(false);
        assertTrue(gate.isCurrent(a));
        gate.invalidate();
        assertFalse(gate.isCurrent(a));
        assertFalse(gate.sameGeneration(a));
        assertNull(gate.request(false));
        assertNull(gate.request(true));
        assertNull(gate.request(true));
        assertEquals(2, gate.finish(a));
        WatchFolderJobs.Ticket b = gate.request(true);
        assertNotNull(b);
        assertTrue(gate.isCurrent(b));
        assertEquals(0, gate.finish(a));
        assertTrue(gate.isCurrent(b));
        assertEquals(0, gate.finish(b));
    }
    @Test public void disableCancelsPreviouslyQueuedScan() {
        WatchFolderJobs gate = new WatchFolderJobs();
        WatchFolderJobs.Ticket a = gate.request(false);
        assertNull(gate.request(true));
        gate.invalidate();
        assertFalse(gate.isCurrent(a));
        assertEquals(0, gate.finish(a));
    }
    @Test public void periodicTickWhileSameScanRunningDoesNotCreateBacklog() {
        WatchFolderJobs gate = new WatchFolderJobs();
        WatchFolderJobs.Ticket a = gate.request(false);
        for (int i=0; i<100; i++) assertNull(gate.request(false));
        assertEquals(0, gate.finish(a));
        assertTrue(gate.sameGeneration(a));
        assertFalse(gate.isCurrent(a));
    }
    @Test public void cancelledCopyCannotPublishAfterStaging() throws Exception {
        WatchFolderJobs gate = new WatchFolderJobs();
        WatchFolderJobs.Ticket a = gate.request(false);
        CountDownLatch staged = new CountDownLatch(1), resume = new CountDownLatch(1);
        FutureTask<Boolean> commit = new FutureTask<>(() -> {
            staged.countDown();
            if (!resume.await(5, TimeUnit.SECONDS)) throw new AssertionError("timeout");
            synchronized (gate) { return gate.isCurrent(a); }
        });
        Thread thread = new Thread(commit);
        thread.setDaemon(true);
        thread.start();
        assertTrue(staged.await(5, TimeUnit.SECONDS));
        synchronized (gate) { gate.invalidate(); }
        resume.countDown();
        assertFalse(commit.get(5, TimeUnit.SECONDS));
        assertFalse(gate.sameGeneration(a));
        assertEquals(0, gate.finish(a));
    }
    @Test public void retriesAreBoundedAndFutureClockCorrectionDoesNotBlockForever() {
        assertEquals(1, WatchFolderJobs.nextFailureCount(-1));
        assertEquals(7, WatchFolderJobs.nextFailureCount(Integer.MAX_VALUE));
        assertEquals(60_000L, WatchFolderJobs.retryDelay(1));
        assertEquals(120_000L, WatchFolderJobs.retryDelay(2));
        assertEquals(3_600_000L, WatchFolderJobs.retryDelay(7));
        long now = 100_000L;
        assertTrue(WatchFolderJobs.retryBlocked(now, now+60_000));
        assertFalse(WatchFolderJobs.retryBlocked(now, now));
        assertFalse(WatchFolderJobs.retryBlocked(now, now+3_600_001));
    }
}
