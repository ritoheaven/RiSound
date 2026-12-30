package app.revanced.extension.shared.debug;

import static org.junit.Assert.*;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Test;

public class BoundedLogFilesTest {
    @Test public void utf8TruncationDoesNotSplitSurrogatesOrCodePoints() throws Exception {
        File dir = Files.createTempDirectory("bounded-log").toFile();
        BoundedLogFiles log = new BoundedLogFiles(dir, "current", "previous", 133);
        assertTrue(log.append("marker-" + "🚀".repeat(100)));
        String value = log.read();
        assertTrue(value.startsWith("marker-"));
        assertTrue(value.contains("[truncated]"));
        assertFalse(value.contains("\uFFFD"));
        assertTrue(value.endsWith("\n"));
        assertTrue(log.size() <= 133);
    }

    @Test public void competingProcessLockDoesNotBlockOrModifyDiagnosticFiles() throws Exception {
        File dir = Files.createTempDirectory("bounded-log").toFile();
        BoundedLogFiles log = new BoundedLogFiles(dir, "current", "previous", 256);
        assertTrue(log.append("before\n"));
        try (RandomAccessFile file = new RandomAccessFile(new File(dir, "current.lock"), "rw");
             FileLock lock = file.getChannel().lock()) {
            assertFalse(log.append("rejected\n"));
            assertFalse(log.clear());
        }
        assertTrue(log.append("after\n"));
        assertTrue(log.read().contains("before\n"));
        assertTrue(log.read().contains("after\n"));
        assertFalse(log.read().contains("rejected"));
    }

    @Test public void clearLeavesUnrelatedFilesAndNonRegularPathsAlone() throws Exception {
        File dir = Files.createTempDirectory("bounded-log").toFile();
        File untouched = new File(dir, "user-data");
        Files.write(untouched.toPath(), new byte[]{7});
        File blocked = new File(dir, "previous");
        assertTrue(blocked.mkdir());
        File inside = new File(blocked, "keep");
        assertTrue(inside.createNewFile());
        BoundedLogFiles log = new BoundedLogFiles(dir, "current", "previous", 256);
        assertTrue(log.append("one\n"));
        assertTrue(log.clear());
        assertTrue(untouched.isFile());
        assertTrue(inside.isFile());
        assertEquals(0, log.size());
    }

    @Test public void legacyOversizedLogsAreCompactedOnNextWriteAndReadableWithinBudget() throws Exception {
        File dir = Files.createTempDirectory("bounded-log").toFile();
        File active = new File(dir, "current");
        File previous = new File(dir, "previous");
        Files.write(active.toPath(), "old\n".repeat(400).getBytes(StandardCharsets.UTF_8));
        Files.write(previous.toPath(), "older\n".repeat(400).getBytes(StandardCharsets.UTF_8));
        BoundedLogFiles log = new BoundedLogFiles(dir, "current", "previous", 256);
        assertTrue(log.read().getBytes(StandardCharsets.UTF_8).length <= 512);
        assertTrue(log.append("newest\n"));
        assertTrue(log.read().contains("newest"));
        assertTrue(active.length() <= 256);
        assertTrue(previous.length() <= 256);
    }
}
