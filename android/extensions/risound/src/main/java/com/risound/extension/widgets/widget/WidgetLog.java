package com.risound.extension.widgets.widget;

import android.content.Context;
import android.os.Process;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import app.revanced.extension.shared.debug.BoundedLogFiles;

/**
 * A small log of its own for the player widget, kept in the app's private storage whatever the log settings are.
 * <p>
 * The playback log keeps two days and can be turned off, and the mod log is off by default; a user who sends the logs a
 * week after the widget stopped answering would send neither of them with the widget's lines in. This log holds only
 * the widget's events (a process start and why it started, a tap and what came of it, the buttons built), a few lines a
 * day, so two files of {@link #MAX_FILE_BYTES} cover weeks. Lines are written in order on one background thread, so a
 * tap never waits for the disk.
 */
public final class WidgetLog {
    static final int MAX_FILE_BYTES = 96 * 1024;
    private static final String FILE_NAME = "risound-widget-log.txt";
    private static final String PREVIOUS_FILE_NAME = "risound-widget-log.1.txt";

    private static volatile WidgetLog shared;

    private final BoundedLogFiles files;
    private final SimpleDateFormat time = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);

    /** Public to the tests: any directory will do. */
    WidgetLog(File directory) {
        this.files = new BoundedLogFiles(directory, FILE_NAME, PREVIOUS_FILE_NAME, MAX_FILE_BYTES);
    }

    /** The log of the app, in its private storage. */
    private static WidgetLog of(Context context) {
        WidgetLog known = shared;
        if (known != null) return known;
        synchronized (WidgetLog.class) {
            if (shared == null) shared = new WidgetLog(context.getApplicationContext() == null
                    ? context.getFilesDir() : context.getApplicationContext().getFilesDir());
            return shared;
        }
    }

    private static final AtomicLong DROPPED = new AtomicLong();
    private static final ThreadPoolExecutor LOG_EXECUTOR = new ThreadPoolExecutor(
            1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(128), r -> {
        Thread t = new Thread(r, "risound-widget-log");
        t.setDaemon(true);
        return t;
    });

    /** Appends one line, with the time and the process it came from. Never throws. */
    public static void append(Context context, String message) {
        try {
            if (context == null) return;
            final Context appContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            final long now = System.currentTimeMillis();
            final int pid = Process.myPid();
            final String bounded = BoundedLogFiles.boundedText(message);
            LOG_EXECUTOR.execute(() -> {
                try {
                    WidgetLog log = of(appContext);
                    long dropped = DROPPED.getAndSet(0);
                    if (dropped > 0 && !log.writeRecord(now, pid, "dropped " + dropped + " diagnostic records")) {
                        DROPPED.addAndGet(dropped);
                    }
                    if (!log.writeRecord(now, pid, bounded)) DROPPED.incrementAndGet();
                } catch (Throwable ignored) {
                    DROPPED.incrementAndGet();
                }
            });
        } catch (Throwable ignored) {
            // The log must never be the reason a tap or a start fails.
            DROPPED.incrementAndGet();
        }
    }

    /** The whole log, oldest line first; empty when nothing was written. */
    public static String read(Context context) {
        try {
            return context == null ? "" : of(context).readAll();
        } catch (Throwable ex) {
            return "";
        }
    }

    synchronized void write(long now, int pid, String message) {
        writeRecord(now, pid, message);
    }

    private synchronized boolean writeRecord(long now, int pid, String message) {
        return files.append(time.format(new Date(now)) + " [" + pid + "] "
                + BoundedLogFiles.boundedText(message) + "\n");
    }

    synchronized String readAll() {
        return files.read();
    }
}
