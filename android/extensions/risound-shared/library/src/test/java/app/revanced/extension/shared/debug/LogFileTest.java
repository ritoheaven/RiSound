package app.revanced.extension.shared.debug;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The writer runs on its own thread, so read, clear and size must be ordered with the queued
 * lines instead of racing them.
 */
public class LogFileTest {

    private File directory;

    @Before
    public void setUp() throws Exception {
        directory = Files.createTempDirectory("risound-log-test").toFile();
        LogFile.directory = directory;
        LogFile.setEnabledForTests(true);
    }

    @After
    public void tearDown() {
        // Finish the queued writes before their directory goes away.
        LogFile.size();
        LogFile.setEnabledForTests(false);
        LogFile.directory = null;

        delete(directory);
    }

    private static void delete(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) delete(child);
        }
        file.delete();
    }

    @Test
    public void readSeesEveryLineQueuedBeforeIt() {
        for (int i = 0; i < 200; i++) {
            LogFile.append("I", "Test", "line-" + i);
        }

        String log = LogFile.read();
        int expected = 0;
        for (String line : log.split("\n")) {
            int index = line.lastIndexOf("line-");
            assertTrue(line, index >= 0);
            assertEquals(expected, Integer.parseInt(line.substring(index + "line-".length())));
            expected++;
        }
        assertEquals(200, expected);
    }

    @Test
    public void clearDrainsQueuedWrites() {
        for (int i = 0; i < 100; i++) {
            LogFile.append("I", "Test", "old-" + i);
        }

        LogFile.clear();
        assertEquals(0, LogFile.size());
        assertEquals("", LogFile.read());

        LogFile.append("I", "Test", "new");
        String log = LogFile.read();
        assertTrue(log, log.contains("new\n"));
        assertFalse(log, log.contains("old-"));
        assertEquals(1, log.split("\n").length);
    }

    @Test
    public void sizeMatchesReadAcrossRotation() {
        String chunk = "x".repeat(4000);
        for (int i = 0; i < 300; i++) {
            LogFile.append("I", "Test", i + "-" + chunk);
        }

        String log = LogFile.read();
        assertEquals((long) log.getBytes(StandardCharsets.UTF_8).length, LogFile.size());

        int expected = 0;
        for (String line : log.split("\n")) {
            int index = line.indexOf("Test: ");
            assertTrue(line, index >= 0);
            int number = Integer.parseInt(line.substring(index + "Test: ".length(), line.indexOf('-', index)));
            assertEquals(expected, number);
            expected++;
        }
        assertEquals(300, expected);
    }

    @Test
    public void oversizedFirstLineIsTruncatedWithoutExceedingBudget() {
        String marker = "oversized-marker";
        LogFile.append("I", "Test", marker + "-" + "y".repeat(1_000_001));

        String log = LogFile.read();
        assertTrue(log, log.contains(marker));
        assertTrue(log.contains("truncated"));
        assertTrue(LogFile.size() <= 1_000_000);
    }

    @Test
    public void failedRotationRetainsNewestWithinBudget() throws Exception {
        // A non-empty directory cannot be deleted, so rotation can never complete.
        File previous = new File(directory, "risound-log.1.txt");
        assertTrue(previous.mkdir());
        assertTrue(new File(previous, "blocker").createNewFile());

        LogFile.append("I", "Test", "before");

        String chunk = "z".repeat(4000);
        for (int i = 0; i < 300; i++) {
            LogFile.append("I", "Test", "filler-" + i + "-" + chunk);
        }

        for (int i = 0; i < 5; i++) {
            LogFile.append("I", "Test", "after-failure-" + i);
        }

        String log = LogFile.read();
        assertFalse(log, log.contains("before"));
        for (int i = 0; i < 5; i++) {
            assertTrue(log, log.contains("after-failure-" + i + "\n"));
        }
        assertTrue(LogFile.size() <= 1_000_000);
        assertTrue(new File(previous, "blocker").isFile());
    }

    @Test
    public void oversizedOldFileReadsAtMostCapAndCompactsOnWrite() throws Exception {
        File file = new File(directory, "risound-log.txt");
        Files.write(file.toPath(), ("old line\n".repeat(300_000)).getBytes(StandardCharsets.UTF_8));
        assertTrue(LogFile.read().getBytes(StandardCharsets.UTF_8).length <= 1_000_000);
        LogFile.append("I", "Test", "newest");
        assertTrue(LogFile.size() <= 2_000_000);
        assertTrue(LogFile.read().contains("newest"));
    }

    @Test
    public void blockedWriterDropsExcessRecordsInsteadOfUnboundedQueue() throws Exception {
        java.lang.reflect.Field field = LogFile.class.getDeclaredField("writer");
        field.setAccessible(true);
        java.util.concurrent.ThreadPoolExecutor executor = (java.util.concurrent.ThreadPoolExecutor) field.get(null);
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch unblock = new CountDownLatch(1);
        executor.execute(() -> {
            blocked.countDown();
            try { unblock.await(); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        });
        try {
            assertTrue(blocked.await(2, java.util.concurrent.TimeUnit.SECONDS));
            for (int i = 0; i < 2000; i++) LogFile.append("I", "Test", "bounded-" + i);
            assertTrue(executor.getQueue().size() <= 512);
        } finally {
            unblock.countDown();
        }
        String text = LogFile.read();
        assertTrue(text.contains("dropped"));
        assertTrue(LogFile.size() <= 2_000_000);
    }

    @Test
    public void concurrentReadsSeeWholeLinesInOrder() throws Exception {
        int total = 400;
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread producer = new Thread(() -> {
            try {
                start.await();
                for (int i = 0; i < total; i++) {
                    LogFile.append("I", "Test", "seq-" + i);
                }
            } catch (Throwable throwable) {
                failure.set(throwable);
            }
        });
        producer.start();
        start.countDown();

        while (producer.isAlive()) {
            assertWholeLines(LogFile.read(), total);
        }
        producer.join();

        assertNull(failure.get());
        String log = LogFile.read();
        assertWholeLines(log, total);
        assertEquals(total, log.split("\n").length);
    }

    /** Every line is complete and the lines are a prefix of the sequence, with no gaps or repeats. */
    private static void assertWholeLines(String log, int total) {
        if (log.isEmpty()) return;

        assertTrue("Last line is cut: " + log, log.endsWith("\n"));
        int expected = 0;
        for (String line : log.split("\n")) {
            int index = line.lastIndexOf("seq-");
            assertTrue(line, index >= 0);
            assertEquals(expected, Integer.parseInt(line.substring(index + "seq-".length())));
            expected++;
        }
        assertTrue("Read more lines than were written", expected <= total);
    }
}
