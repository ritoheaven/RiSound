package com.risound.extension.download.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The parts of the download races that can be decided without Android: the lock that makes a deletion and the
 * record of an assembly one after the other, and the filter adoption applies to the tracks on their way.
 */
public class DownloadTrackPatchRaceTest {
    @Test
    public void aDeletedAssemblyWritesNoRecord() {
        AtomicBoolean written = new AtomicBoolean();
        assertTrue(DownloadTrackPatch.cancelAssembly("race-deleted", () -> true));

        assertTrue(DownloadTrackPatch.finishAssembly("race-deleted", () -> written.set(true)));
        assertFalse(written.get());

        // The mark is taken once: the next assembly of the track is not cancelled by it.
        assertFalse(DownloadTrackPatch.finishAssembly("race-deleted", () -> written.set(true)));
        assertTrue(written.get());
    }

    @Test
    public void anAssemblyNotDeletedWritesItsRecord() {
        AtomicBoolean written = new AtomicBoolean();
        assertFalse(DownloadTrackPatch.finishAssembly("race-kept", () -> written.set(true)));
        assertTrue(written.get());
    }

    @Test
    public void aTrackThatIsNotAssemblingIsNotMarked() {
        assertFalse(DownloadTrackPatch.cancelAssembly("race-idle", () -> false));

        AtomicBoolean written = new AtomicBoolean();
        assertFalse(DownloadTrackPatch.finishAssembly("race-idle", () -> written.set(true)));
        assertTrue(written.get());
    }

    @Test
    public void aDeletionWaitsForTheRecordWriteAndMarksAfterIt() throws Exception {
        CountDownLatch writing = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch deletionStarted = new CountDownLatch(1);
        CountDownLatch deletionDone = new CountDownLatch(1);
        AtomicBoolean recordWritten = new AtomicBoolean();
        AtomicBoolean marked = new AtomicBoolean();

        Thread assembly = new Thread(() -> DownloadTrackPatch.finishAssembly("race-locked", () -> {
            writing.countDown();
            try {
                release.await();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            recordWritten.set(true);
        }), "race-assembly");
        Thread deletion = new Thread(() -> {
            deletionStarted.countDown();
            marked.set(DownloadTrackPatch.cancelAssembly("race-locked", () -> true));
            deletionDone.countDown();
        }, "race-deletion");
        // A broken assertion must not leave a thread waiting for ever: the test JVM would not end.
        assembly.setDaemon(true);
        deletion.setDaemon(true);

        try {
            assembly.start();
            assertTrue(writing.await(5, TimeUnit.SECONDS));

            deletion.start();
            assertTrue(deletionStarted.await(5, TimeUnit.SECONDS));
            // The deletion cannot mark the track between the check of the assembly and its write: it waits for the
            // monitor the write holds. Its own state says so, without a fixed wait.
            awaitBlocked(deletion);
        } finally {
            release.countDown();
            assembly.interrupt();
            deletion.interrupt();
            assembly.join(5_000);
            deletion.join(5_000);
        }
        assertFalse(assembly.isAlive());
        assertFalse(deletion.isAlive());
        assertTrue(deletionDone.await(5, TimeUnit.SECONDS));
        assertTrue(recordWritten.get());
        assertTrue(marked.get());

        // Marked after the write: the mark is for the next end of this track.
        AtomicBoolean next = new AtomicBoolean();
        assertTrue(DownloadTrackPatch.finishAssembly("race-locked", () -> next.set(true)));
        assertFalse(next.get());
    }

    /**
     * Waits until the thread is blocked entering a monitor. The state is the condition; the deadline is only the
     * guard that keeps a deadlock from hanging the test for ever.
     */
    private static void awaitBlocked(Thread thread) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (thread.getState() != Thread.State.BLOCKED && System.nanoTime() < deadline) {
            Thread.yield();
        }
        assertEquals("the deletion must wait for the record write", Thread.State.BLOCKED, thread.getState());
    }

    @Test
    public void adoptionLeavesATrackThatHasItsOwnRecord() {
        Map<String, String> files = new HashMap<>();
        files.put("1", "assembling");
        files.put("2", "job");
        files.put("3", "file");
        files.put("4", "none");

        Set<String> assembling = new HashSet<>(Arrays.asList("1"));
        Set<String> jobs = new HashSet<>(Arrays.asList("2"));
        Set<String> withContent = new HashSet<>(Arrays.asList("3"));
        Map<String, String> accepted = DownloadTrackPatch.adoptable(files, trackId ->
                DownloadTrackPatch.hasRecordOfItsOwn(trackId, assembling.contains(trackId), jobs.contains(trackId),
                        withContent::contains));

        assertEquals(new HashSet<>(Arrays.asList("4")), accepted.keySet());
    }

    @Test
    public void adoptionLeavesTheTracksOnTheirWay() {
        Map<String, String> files = new HashMap<>();
        files.put("1", "first");
        files.put("2", "second");
        files.put("3", "third");

        Map<String, String> accepted = DownloadTrackPatch.adoptable(files,
                new HashSet<>(Arrays.asList("2"))::contains);

        assertEquals(new HashSet<>(Arrays.asList("1", "3")), accepted.keySet());
        assertEquals("third", accepted.get("3"));
    }

    @Test
    public void twoTracksAskingForOneNameAtOnceTakeDifferentOnes() throws Exception {
        String location = "race-reserve-loc";
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        String firstName = null;
        String secondName = null;
        try {
            Callable<String> first = () -> {
                ready.countDown();
                go.await();
                return DownloadTrackPatch.reserveName(location, "Song.m4a", "1", name -> false);
            };
            Callable<String> second = () -> {
                ready.countDown();
                go.await();
                return DownloadTrackPatch.reserveName(location, "Song.m4a", "2", name -> false);
            };
            Future<String> one = pool.submit(first);
            Future<String> two = pool.submit(second);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();
            firstName = one.get(5, TimeUnit.SECONDS);
            secondName = two.get(5, TimeUnit.SECONDS);

            assertFalse(firstName.equals(secondName));
            assertTrue(firstName.equals("Song.m4a") || secondName.equals("Song.m4a"));
            assertTrue(firstName.matches("Song(-[12])?\\.m4a"));
            assertTrue(secondName.matches("Song(-[12])?\\.m4a"));
        } finally {
            if (firstName != null) DownloadTrackPatch.releaseName(location, firstName, "1");
            if (secondName != null) DownloadTrackPatch.releaseName(location, secondName, "2");
            pool.shutdownNow();
        }
    }

    @Test
    public void aReservedNameIsTakenUntilItIsReleased() {
        String location = "race-release-loc";
        String first = DownloadTrackPatch.reserveName(location, "Song.m4a", "1", name -> false);
        String second = DownloadTrackPatch.reserveName(location, "Song.m4a", "2", name -> false);
        assertEquals("Song.m4a", first);
        assertEquals("Song-2.m4a", second);

        DownloadTrackPatch.releaseName(location, first, "1");
        String third = DownloadTrackPatch.reserveName(location, "Song.m4a", "2", name -> false);
        assertEquals("Song.m4a", third);

        DownloadTrackPatch.releaseName(location, second, "2");
        DownloadTrackPatch.releaseName(location, third, "2");
    }

    @Test
    public void aNameTakenByAFileIsSkipped() {
        String location = "race-taken-loc";
        String name = DownloadTrackPatch.reserveName(location, "Song.m4a", "7", "Song.m4a"::equals);
        assertEquals("Song-7.m4a", name);
        DownloadTrackPatch.releaseName(location, name, "7");
    }
}
