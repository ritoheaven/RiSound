package com.risound.extension.system.debug;

import android.content.Context;
import android.net.Uri;

import java.io.IOException;
import java.io.OutputStream;

import com.risound.extension.system.shared.text.Lang;

/** Where the log file goes. Nothing is created until {@link #open()}, so a failed attempt can be undone. */
interface LogDestination {
    OutputStream open() throws IOException;

    /** Where the file is, for the user: a path in words. */
    String shownPath();

    /** Makes the written file visible. Returns the address to share it with, or null if it cannot be shared. */
    Uri finish();

    /** Removes a half-written file, so failed attempts do not pile up. */
    void discard();

    /**
     * Removes earlier reports of the same kind after the new one has been written.
     */
    void removeEarlier(String prefix);

    static LogDestination create(Context context, String fileName) {
        return new DownloadsDestination(context, fileName);
    }

    /** Download folder through MediaStore: needs no permission. */
    final class DownloadsDestination implements LogDestination {
        private final Context context;
        private final String fileName;
        private Uri uri;

        DownloadsDestination(Context context, String fileName) {
            this.context = context;
            this.fileName = fileName;
        }

        @Override
        public OutputStream open() throws IOException {
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_DOWNLOADS);
            // Hidden from Downloads until the whole file is written.
            values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1);
            uri = context.getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("The file could not be created");
            OutputStream output = context.getContentResolver().openOutputStream(uri);
            if (output == null) throw new IOException("The file could not be opened");
            return output;
        }

        @Override
        public String shownPath() {
            return Lang.text("Загрузки/", "Downloads/") + fileName;
        }

        @Override
        public Uri finish() {
            android.content.ContentValues done = new android.content.ContentValues();
            done.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0);
            context.getContentResolver().update(uri, done, null, null);
            return uri;
        }

        @Override
        public void discard() {
            try {
                if (uri != null) context.getContentResolver().delete(uri, null, null);
            } catch (Exception ex) {
                app.revanced.extension.shared.Logger.printInfo(() -> "Could not remove the unfinished log file: " + ex);
            }
        }

        @Override
        public void removeEarlier(String prefix) {
            // The media store lets the app see and remove only the files it made itself.
            try {
                context.getContentResolver().delete(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        "(" + android.provider.MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ? OR "
                                + android.provider.MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?) AND "
                                + android.provider.MediaStore.MediaColumns.DISPLAY_NAME + " != ?",
                        new String[]{prefix + "%.txt", "arsound-logs-%.txt", fileName});
            } catch (Exception ex) {
                app.revanced.extension.shared.Logger.printInfo(() -> "Could not remove the earlier log files: " + ex);
            }
        }
    }
}
