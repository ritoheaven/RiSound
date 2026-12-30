package app.revanced.extension.shared.debug;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;

/** A disposable two-file diagnostic log. Never touches paths other than its own files. */
public final class BoundedLogFiles {
    private static final int MAX_MESSAGE_CHARS = 8192;
    private static final int MAX_RECORD_BYTES = 32 * 1024;
    private static final String TRUNCATED = " [truncated]";

    private final File active;
    private final File previous;
    private final File lockFile;
    private final int cap;

    public BoundedLogFiles(File directory, String activeName, String previousName, int bytesPerFile) {
        active = new File(directory, activeName);
        previous = new File(directory, previousName);
        lockFile = new File(directory, activeName + ".lock");
        if (bytesPerFile < 128) throw new IllegalArgumentException("log capacity too small");
        cap = bytesPerFile;
    }

    /** Bound strings before they are retained by a background queue. */
    public static String boundedText(String text) {
        String value = String.valueOf(text);
        if (value.length() <= MAX_MESSAGE_CHARS) return value;
        int end = MAX_MESSAGE_CHARS - TRUNCATED.length();
        if (Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return value.substring(0, end) + TRUNCATED;
    }

    /** All readers/writers cooperate across processes; diagnostics never wait for the OS lock. */
    private <T> T locked(Callable<T> action, T fallback) {
        try {
            if (Files.isSymbolicLink(lockFile.toPath())
                    || (lockFile.exists() && !lockFile.isFile())) return fallback;
            try (RandomAccessFile lock = new RandomAccessFile(lockFile, "rw");
                 FileLock held = lock.getChannel().tryLock()) {
                return held == null ? fallback : action.call();
            }
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static boolean regular(File file) {
        return !Files.isSymbolicLink(file.toPath()) && file.isFile();
    }

    private static boolean available(File file) {
        return !Files.isSymbolicLink(file.toPath()) && (!file.exists() || file.isFile());
    }

    private byte[] record(String text) {
        // Format at most three bounded fields, then trim by UTF-8 bytes without splitting a code point.
        byte[] bytes = boundedText(text).getBytes(StandardCharsets.UTF_8);
        int limit = Math.min(cap, MAX_RECORD_BYTES);
        if (bytes.length <= limit && bytes.length > 0 && bytes[bytes.length - 1] == '\n') return bytes;
        byte[] suffix = (TRUNCATED + "\n").getBytes(StandardCharsets.UTF_8);
        if (bytes.length < limit) {
            byte[] result = java.util.Arrays.copyOf(bytes, bytes.length + 1);
            result[result.length - 1] = '\n';
            return result;
        }
        int end = Math.min(bytes.length, limit - suffix.length);
        while (end > 0 && end < bytes.length && (bytes[end] & 0xC0) == 0x80) end--;
        byte[] result = java.util.Arrays.copyOf(bytes, end + suffix.length);
        System.arraycopy(suffix, 0, result, end, suffix.length);
        return result;
    }

    public boolean append(String line) {
        byte[] record = record(line);
        return locked(() -> {
            if (!available(active)) return false;
            // Migrate old oversized logs conservatively. A failure cannot justify further growth.
            if (regular(previous) && previous.length() > cap && !retainTail(previous, cap)) return false;
            if (regular(active) && active.length() > cap && !retainTail(active, cap)) return false;
            if (active.exists() && active.length() > cap - record.length) {
                boolean rotated = available(previous)
                        && (!previous.exists() || previous.delete()) && active.renameTo(previous);
                // Even if rename is denied, keep the newest complete lines without exceeding the cap.
                if (!rotated && !retainTail(active, cap - record.length)) return false;
            }
            if (!available(active) || active.length() > cap - record.length) return false;
            try (FileOutputStream stream = new FileOutputStream(active, true)) {
                stream.write(record);
            }
            return true;
        }, false);
    }

    /** Read no more than limit bytes and discard an incomplete line at the beginning of a truncated tail. */
    private static byte[] tail(File file, int limit) throws java.io.IOException {
        try (RandomAccessFile input = new RandomAccessFile(file, "r")) {
            long length = input.length();
            long start = Math.max(0, length - limit);
            byte[] bytes = new byte[(int) (length - start)];
            boolean split = false;
            if (start > 0) {
                input.seek(start - 1);
                split = input.read() != '\n';
            }
            input.seek(start);
            input.readFully(bytes);
            if (!split) return bytes;
            int first = 0;
            while (first < bytes.length && bytes[first] != '\n') first++;
            if (first < bytes.length) first++;
            return java.util.Arrays.copyOfRange(bytes, first, bytes.length);
        }
    }

    /** In-place compaction of our own disposable diagnostic file, not any user media. */
    private static boolean retainTail(File file, int limit) {
        if (!regular(file)) return false;
        try {
            byte[] bytes = tail(file, limit);
            try (RandomAccessFile output = new RandomAccessFile(file, "rw")) {
                output.seek(0);
                output.write(bytes);
                output.setLength(bytes.length);
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public String read() {
        return locked(() -> {
            StringBuilder result = new StringBuilder();
            for (File file : new File[]{previous, active}) {
                if (regular(file)) {
                    try {
                        result.append(new String(tail(file, cap), StandardCharsets.UTF_8));
                    } catch (java.io.IOException ignored) {
                        // One unreadable file does not discard the other.
                    }
                }
            }
            return result.toString();
        }, "");
    }

    public long size() {
        return locked(() -> (regular(active) ? active.length() : 0L)
                + (regular(previous) ? previous.length() : 0L), 0L);
    }

    public boolean clear() {
        return locked(() -> {
            boolean success = true;
            for (File file : new File[]{previous, active}) {
                if (regular(file) && !file.delete()) success = false;
            }
            return success;
        }, false);
    }
}
