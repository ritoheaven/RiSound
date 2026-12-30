package app.revanced.extension.shared.debug;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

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

    private static final int MAX_PENDING_LOGS = 512;
    private static final Semaphore PENDING = new Semaphore(MAX_PENDING_LOGS);
    private static final AtomicLong DROPPED = new AtomicLong();
    private static final long CONTROL_TIMEOUT_MS = 3000;

    /** Bounded log records, with spare queue slots for read/clear/size operations. */
    private static final ThreadPoolExecutor writer = new ThreadPoolExecutor(
            1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(MAX_PENDING_LOGS + 8), runnable -> {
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
        } catch (RuntimeException | OutOfMemoryError ignored) {
            // Diagnostics must not break the app even if formatting or storage is unavailable.
        } finally {
            inside.set(Boolean.FALSE);
        }
    }

    private static void appendInternal(String level, String tag, String message) {
        if (!isEnabled()) return;

        if (!PENDING.tryAcquire()) {
            DROPPED.incrementAndGet();
            return;
        }
        try {
            // Do not retain oversized strings while the writer is busy.
            String safeLevel = BoundedLogFiles.boundedText(level);
            String safeTag = BoundedLogFiles.boundedText(tag);
            String safeMessage = BoundedLogFiles.boundedText(message);
            long now = System.currentTimeMillis();
            writer.execute(() -> {
                try {
                    BoundedLogFiles files = files();
                    if (files == null) return;
                    long dropped = DROPPED.getAndSet(0);
                    if (dropped > 0 && !files.append(TIME.format(new Date(now))
                            + " W LogFile: dropped " + dropped + " diagnostic records\n")) {
                        DROPPED.addAndGet(dropped);
                    }
                    if (!files.append(TIME.format(new Date(now)) + " " + safeLevel + " "
                            + safeTag + ": " + safeMessage + "\n")) DROPPED.incrementAndGet();
                } catch (RuntimeException | OutOfMemoryError ignored) {
                    DROPPED.incrementAndGet();
                } finally {
                    PENDING.release();
                }
            });
        } catch (RuntimeException | OutOfMemoryError ignored) {
            PENDING.release();
            DROPPED.incrementAndGet();
        }
    }

    /** @return The whole log, oldest lines first, or an empty string if nothing was written. */
    public static String read() {
        return callOnWriter(LogFile::readNow, "");
    }

    public static void clear() {
        callOnWriter(() -> {
            BoundedLogFiles files = files();
            if (files != null && files.clear()) DROPPED.set(0);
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
     * Other callers wait at most CONTROL_TIMEOUT_MS, rather than hanging on a stalled disk.
     */
    private static <T> T callOnWriter(Callable<T> operation, T fallback) {
        if (Thread.currentThread() == writerThread) {
            try {
                return operation.call();
            } catch (Exception ignored) {
                return fallback;
            }
        }

        Future<T> future = null;
        try {
            future = writer.submit(operation);
            return future.get(CONTROL_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            if (future != null) future.cancel(false);
            Thread.currentThread().interrupt();
            return fallback;
        } catch (TimeoutException timeout) {
            if (future != null) future.cancel(false);
            return fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static String readNow() {
        BoundedLogFiles files = files();
        return files == null ? "" : files.read();
    }

    private static long sizeNow() {
        BoundedLogFiles files = files();
        return files == null ? 0L : files.size();
    }

    private static BoundedLogFiles files() {
        File dir = directory;
        if (dir == null) {
            Context context = Utils.peekContext();
            if (context == null) return null;
            dir = context.getFilesDir();
        }
        return new BoundedLogFiles(dir, FILE_NAME, PREVIOUS_FILE_NAME, MAX_FILE_BYTES);
    }

    private static SharedPreferences getPreferences() {
        Context context = Utils.peekContext();
        return context == null ? null : context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }
}
