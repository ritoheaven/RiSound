package app.revanced.extension.shared.debug;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.revanced.extension.shared.Utils;

/**
 * Writes the log to a file inside the app storage, so a problem that happens once in a few days
 * can be looked at afterwards. Logcat is not enough for that: it is cleared on reboot and is not
 * reachable without a computer.
 * <p>
 * The file is written only while the setting is on. Two files of {@link #MAX_FILE_BYTES} are kept,
 * so the log never grows past about two megabytes.
 */
public final class LogFile {
    /** The preferences of the SoundCloud patches. Read directly to keep this class free of their settings. */
    private static final String PREFERENCES_NAME = "revanced_soundcloud";
    private static final String ENABLED_KEY = "file_logging";

    private static final String FILE_NAME = "risound-log.txt";
    private static final String PREVIOUS_FILE_NAME = "risound-log.1.txt";
    private static final int MAX_FILE_BYTES = 1_000_000;

    private static volatile Thread writerThread;

    /** A single thread keeps the lines in order and off the thread that logged them. */
    private static final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "risound-log");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        writerThread = thread;
        return thread;
    });

    private static final SimpleDateFormat TIME = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);

    /** Test seam: the directory the log files live in; null uses the app storage. */
    static volatile File directory;

    private static volatile Boolean enabled;

    /**
     * Guards against logging about logging: reading the context logs an error while the app is still
     * starting, and that error would come back here, and so on until the stack runs out.
     */
    private static final ThreadLocal<Boolean> inside = new ThreadLocal<>();

    private LogFile() {
    }

    public static boolean isEnabled() {
        Boolean cached = enabled;
        if (cached != null) return cached;

        SharedPreferences preferences = getPreferences();
        boolean value = preferences != null && preferences.getBoolean(ENABLED_KEY, false);
        // Without a context the value cannot be read yet, so it is not cached either.
        if (preferences != null) enabled = value;
        return value;
    }

    public static void setEnabled(boolean value) {
        SharedPreferences preferences = getPreferences();
        if (preferences == null) return;

        preferences.edit().putBoolean(ENABLED_KEY, value).apply();
        enabled = value;
    }

    /** Test seam: sets the cached setting when there is no Android context. */
    static void setEnabledForTests(boolean value) {
        enabled = value;
    }

    /**
     * Appends one line. Does nothing while the setting is off, and never throws:
     * logging must not be able to break the app it logs.
     */
    public static void append(String level, String tag, String message) {
        if (Boolean.TRUE.equals(inside.get())) return;

        inside.set(Boolean.TRUE);
        try {
            appendInternal(level, tag, message);
        } finally {
            inside.set(Boolean.FALSE);
        }
    }

    private static void appendInternal(String level, String tag, String message) {
        if (!isEnabled()) return;

        try {
            // Formatted on the single writer thread: SimpleDateFormat breaks when threads share it.
            long now = System.currentTimeMillis();
            writer.execute(() -> write(TIME.format(new Date(now)) + " " + level + " " + tag + ": " + message + "\n"));
        } catch (Exception ignored) {
        }
    }

    /** @return The whole log, oldest lines first, or an empty string if nothing was written. */
    public static String read() {
        return callOnWriter(LogFile::readNow, "");
    }

    public static void clear() {
        callOnWriter(() -> {
            clearNow();
            return null;
        }, null);
    }

    /** @return The size of the stored log in bytes. */
    public static long size() {
        return callOnWriter(LogFile::sizeNow, 0L);
    }

    /**
     * Runs the operation on the writer thread, so it is ordered with the queued lines and with
     * rotation instead of racing them. Waits for the queued lines, so a clear cannot be followed
     * by writes that were queued before it, and a read never sees half a rotation.
     * <p>
     * Called from the writer thread itself it runs inline: waiting there would deadlock.
     */
    private static <T> T callOnWriter(Callable<T> operation, T fallback) {
        if (Thread.currentThread() == writerThread) {
            try {
                return operation.call();
            } catch (Exception ignored) {
                return fallback;
            }
        }

        try {
            return writer.submit(operation).get();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static String readNow() {
        StringBuilder text = new StringBuilder();
        for (String name : new String[]{PREVIOUS_FILE_NAME, FILE_NAME}) {
            File file = getFile(name);
            if (file == null || !file.exists()) continue;

            try {
                byte[] bytes = new byte[(int) file.length()];
                try (java.io.InputStream input = new java.io.FileInputStream(file)) {
                    int read = 0;
                    while (read < bytes.length) {
                        int count = input.read(bytes, read, bytes.length - read);
                        if (count < 0) break;
                        read += count;
                    }
                    text.append(new String(bytes, 0, read, StandardCharsets.UTF_8));
                }
            } catch (Exception ignored) {
            }
        }
        return text.toString();
    }

    private static void clearNow() {
        for (String name : new String[]{PREVIOUS_FILE_NAME, FILE_NAME}) {
            File file = getFile(name);
            if (file != null && file.exists() && !file.delete()) {
                // Keep going: the current log is cleared even when the rotated file is locked.
                android.util.Log.w("risound", "Could not delete log file: " + file);
            }
        }
    }

    private static long sizeNow() {
        long size = 0;
        for (String name : new String[]{PREVIOUS_FILE_NAME, FILE_NAME}) {
            File file = getFile(name);
            if (file != null && file.exists()) size += file.length();
        }
        return size;
    }

    private static void write(String line) {
        try {
            File file = getFile(FILE_NAME);
            if (file == null) return;

            // Rotate only an existing file. A first line larger than the cap has nothing to
            // rotate, and renaming a missing file would fail and drop the line.
            if (file.exists() && file.length() + line.getBytes(StandardCharsets.UTF_8).length > MAX_FILE_BYTES) {
                File previous = getFile(PREVIOUS_FILE_NAME);
                if (previous != null && (!previous.exists() || previous.delete())) {
                    // Rotation is best effort: if the rename fails, the line is still appended
                    // to the active file below. Retention may briefly exceed the cap, but
                    // nothing is lost.
                    file.renameTo(previous);
                }
            }

            try (Writer output = new OutputStreamWriter(
                    new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
                output.write(line);
            }
        } catch (Exception ignored) {
        }
    }

    private static File getFile(String name) {
        File override = directory;
        if (override != null) return new File(override, name);

        Context context = Utils.peekContext();
        return context == null ? null : new File(context.getFilesDir(), name);
    }

    private static SharedPreferences getPreferences() {
        Context context = Utils.peekContext();
        return context == null ? null : context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }
}
