package com.risound.extension.download.local.library;

import static com.risound.extension.system.shared.text.Lang.text;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.widget.Toast;
import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.download.download.DownloadIndex;
import com.risound.extension.download.local.core.FileIo;
import com.risound.extension.download.local.core.LocalPrefs;
import com.risound.extension.download.local.playlist.PlaylistChanges;
import com.risound.extension.download.local.playlist.SavedPlaylist;
import com.risound.extension.system.shared.ui.Toasts;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;




/**
 * A folder on the phone chosen by the user: audio files that appear in it are imported by
 * themselves, the same way as files picked by hand. Checked when the app comes to the screen, at
 * most once a minute, and from the settings.
 * <p>
 * Files already seen are remembered by their document id, so a file removed from the imported
 * music is not imported again while it stays in the folder.
 */
@SuppressWarnings("unused")
public final class WatchFolder {
    private static final String PREFERENCES_NAME = "risound_watch_folder";
    private static final String ENABLED = "enabled";
    private static final String FOLDER = "folder";
    private static final String SEEN = "seen";
    private static final long CHECK_INTERVAL_MS = 60_000;
    /** How long a file must stay untouched before it is imported. */
    private static final long SETTLE_MS = 15_000;
    private static final int MAX_DEPTH = 4;
    private static final String[] AUDIO_EXTENSIONS = {".mp3", ".m4a", ".aac", ".flac", ".ogg", ".opus", ".wav", ".wma"};

    private static volatile long lastCheck;
    private static final WatchFolderJobs JOBS = new WatchFolderJobs();
    /** Document id to its size at the previous check, for files of a provider that does not tell when they changed. */
    private static final Map<String, Long> PENDING_SIZES = new ConcurrentHashMap<>();

    private WatchFolder() {
    }

    /** The failed copies of each file, by document id: {"id": count}. */
    private static final String FAILURES = "watch_folder_failures";
    /** Below this much free space the folder is not copied from at all. */
    private static final long MIN_FREE_BYTES = 100L * 1024 * 1024;

    private static org.json.JSONObject readFailures(SharedPreferences preferences) {
        try {
            return new org.json.JSONObject(preferences.getString(FAILURES, "{}"));
        } catch (Exception ex) {
            return new org.json.JSONObject();
        }
    }

    private static SharedPreferences preferences() {
        return LocalPrefs.open(PREFERENCES_NAME);
    }

    public static boolean isEnabled() {
        SharedPreferences preferences = preferences();
        return preferences != null && preferences.getBoolean(ENABLED, false) && preferences.getString(FOLDER, null) != null;
    }

    public static void setEnabled(boolean enabled) {
        synchronized (JOBS) {
            SharedPreferences preferences = preferences();
            if (preferences == null || preferences.getBoolean(ENABLED, false) == enabled) return;
            preferences.edit().putBoolean(ENABLED, enabled).apply();
            JOBS.invalidate();
            PENDING_SIZES.clear();
            lastCheck = 0;
        }
        if (enabled && Utils.getContext() != null) check(Utils.getContext().getApplicationContext(), false);
    }

    public static Uri getFolder() {
        SharedPreferences preferences = preferences();
        String folder = preferences == null ? null : preferences.getString(FOLDER, null);
        return folder == null ? null : Uri.parse(folder);
    }

    /** A readable name of the chosen folder, or null. */
    public static String folderName() {
        Uri folder = getFolder();
        if (folder == null) return null;
        String id = DocumentsContract.getTreeDocumentId(folder);
        // "primary:Music/RiSound" is shown as "Music/RiSound".
        int colon = id.indexOf(':');
        return colon >= 0 && colon < id.length() - 1 ? id.substring(colon + 1) : id;
    }

    /** Called after the user picked a folder: the files already in it are imported as well. */
    static void setFolder(Context context, Uri folder) {
        synchronized (JOBS) {
            SharedPreferences preferences = preferences();
            if (preferences == null) return;
            preferences.edit().putString(FOLDER, folder.toString()).remove(SEEN).remove(FAILURES).putBoolean(ENABLED, true).apply();
            JOBS.invalidate();
            PENDING_SIZES.clear();
            lastCheck = 0;
        }
        Logger.printInfo(() -> "Watch folder set: " + folder);
        check(context, true);
    }

    /** Injection point through the activity callbacks. */
    public static void onActivityResumed(Activity activity) {
        WatchImportParts.scheduleSweep(new File(activity.getCacheDir(), "risound-watch-import-parts"),
                Utils::runOnBackgroundThread);
        if (!isEnabled() || SystemClock.elapsedRealtime() - lastCheck < CHECK_INTERVAL_MS) return;
        check(activity.getApplicationContext(), false);
    }

    /**
     * Imports the audio files of the folder that were not seen before. Runs in the background.
     *
     * @param report Shows a message even if nothing new was found.
     */
    public static void check(Context context, boolean report) {
        final Uri folder;
        final WatchFolderJobs.Ticket ticket;
        synchronized (JOBS) {
            if (!isEnabled()) return;
            folder = getFolder();
            if (folder == null) return;
            ticket = JOBS.request(report);
            if (ticket == null) return;
            lastCheck = SystemClock.elapsedRealtime();
        }
        Runnable worker = () -> {
            List<File> files = new ArrayList<>();
            try {
                final SharedPreferences preferences;
                final Set<String> seen;
                final org.json.JSONObject failures;
                final Map<String, Long> pendingSizes;
                synchronized (JOBS) {
                    if (!JOBS.isCurrent(ticket)) return;
                    preferences = preferences();
                    if (preferences == null) return;
                    seen = new HashSet<>(preferences.getStringSet(SEEN, new HashSet<>()));
                    failures = readFailures(preferences);
                    pendingSizes = new java.util.HashMap<>(PENDING_SIZES);
                }
                WatchImportParts.sweepOccasionally(new File(context.getCacheDir(), "risound-watch-import-parts"));
                // Older versions permanently marked failed copies as seen. Reconsider them.
                for (java.util.Iterator<String> ids = failures.keys(); ids.hasNext();) seen.remove(ids.next());
                // Same name/size is only a candidate, not proof of identity.
                Map<String, File> imported = new java.util.HashMap<>();
                for (File file : LocalMusic.getFiles(context)) imported.put(file.getName() + '/' + file.length(), file);
                // The tracks the app downloaded, and the folders it downloads to, when they lie in the watched folder:
                // they are tracks already, and would be copied a second time as new files.
                Set<String> downloads = new HashSet<>(DownloadIndex.downloadedDocumentIds());
                downloads.addAll(DownloadIndex.downloadFolderDocumentIds());
                Scan scan = new Scan(context.getContentResolver(), folder, seen, imported, downloads,
                        pendingSizes, () -> JOBS.isCurrent(ticket));
                scan.collect(DocumentsContract.getTreeDocumentId(folder), 0);
                if (!JOBS.isCurrent(ticket)) return;
                List<Uri> found = scan.found;
                List<String> foundIds = scan.foundIds;

                // One by one, to know which file failed: only that one is tried again.
                Set<String> failed = new HashSet<>();
                Set<String> skipped = new HashSet<>();
                for (Uri uri : found) {
                    if (!JOBS.isCurrent(ticket)) return;
                    String id = DocumentsContract.getDocumentId(uri);
                    org.json.JSONObject previous = failures.optJSONObject(id);
                    long now = System.currentTimeMillis();
                    long retryAt = previous == null ? 0 : previous.optLong("retryAt", 0);
                    // A wall-clock correction must not leave the retry blocked forever.
                    if (WatchFolderJobs.retryBlocked(now, retryAt)) {
                        failed.add(id);
                        continue;
                    }
                    File match = scan.matches.get(id);
                    Long declaredSize = scan.sizes.get(id);
                    if (match != null && declaredSize != null && sameLocalContents(context, uri, match, declaredSize, ticket)) {
                        failures.remove(id);
                        continue;
                    }
                    if (!JOBS.isCurrent(ticket)) return;
                    // A nearly full phone, or a file that would make it so: nothing is copied, and nothing counts as a
                    // failure of the file. Without the size of the file a big one filled the phone to the last byte
                    // before the copy failed, and after three such failures the file was given up on.
                    Long size = scan.sizes.get(id);
                    if (context.getFilesDir().getUsableSpace() - (size == null ? 0 : size) < MIN_FREE_BYTES) {
                        skipped.add(id);
                        continue;
                    }
                    File copied = LocalMusic.importSelectedFile(context, uri, () -> JOBS.isCurrent(ticket), JOBS);
                    if (copied != null) files.add(copied);
                    if (!JOBS.isCurrent(ticket)) return;
                    if (copied == null) {
                        int count = WatchFolderJobs.nextFailureCount(previous == null ? failures.optInt(id) : previous.optInt("count"));
                        long delay = WatchFolderJobs.retryDelay(count);
                        failed.add(id);
                        failures.put(id, new org.json.JSONObject().put("count", count)
                                .put("retryAt", System.currentTimeMillis() + delay));
                    } else {
                        failures.remove(id);
                    }
                }
                seen.addAll(foundIds);
                // A file that could not be copied is tried again at the next check, not forgotten.
                seen.removeAll(failed);
                seen.removeAll(skipped);
                synchronized (JOBS) {
                    if (!JOBS.isCurrent(ticket)) return;
                    if (!preferences.edit().putStringSet(SEEN, seen).putString(FAILURES, failures.toString()).commit()) {
                        Logger.printInfo(() -> "Watch folder ledger could not be persisted; completed local files kept");
                        return;
                    }
                    PENDING_SIZES.clear();
                    PENDING_SIZES.putAll(pendingSizes);
                }
                Logger.printInfo(() -> "Watch folder: " + found.size() + " new, imported " + files.size());
                if (files.isEmpty() && !report) return;

                String saved = SavedPlaylist.getUrn();
                Utils.runOnMainThread(() -> {
                    if (!JOBS.sameGeneration(ticket)) return;
                    if (saved != null) PlaylistChanges.playlistChanged(saved);
                    Toast.makeText(context, files.isEmpty()
                            ? text("В папке нет новых треков", "No new tracks in the folder")
                            : text("Импортировано из папки: ", "Imported from the folder: ") + files.size(), Toast.LENGTH_SHORT).show();
                });
            } catch (SecurityException ex) {
                // The folder was removed or its access was taken back.
                Logger.printInfo(() -> "Watch folder is not readable: " + ex);
                if (report && JOBS.sameGeneration(ticket)) Toasts.showLongOnMainThread(context,
                        text("Нет доступа к папке — выберите её заново", "No access to the folder, pick it again"));
            } catch (Exception ex) {
                Logger.printException(() -> "Watch folder check failure", ex);
            } finally {
                int next = JOBS.finish(ticket);
                try {
                    // A copy committed before selection changed still belongs to the local library.
                    if (!files.isEmpty()) LocalMusic.onFileAdded();
                } finally {
                    if (next != 0) check(context, next == 2);
                }
            }
        };
        try {
            Utils.runOnBackgroundThread(worker);
        } catch (RuntimeException ex) {
            JOBS.finish(ticket);
            Logger.printException(() -> "Could not schedule watch folder check", ex);
        }
    }

    /** One walk through the watched folder: what is new in it, and what the walk needs to tell what is new. */
    private static final class Scan {
        private final ContentResolver resolver;
        private final Uri tree;
        /** Document ids seen at an earlier check. */
        private final Set<String> seen;
        /** Name and size of the files in the imported music. */
        private final Map<String, File> imported;
        /** Document ids of the app's own downloads and download folders. */
        private final Set<String> downloads;
        private final Map<String, Long> pendingSizes;
        private final java.util.function.BooleanSupplier current;
        /** The new files. */
        final List<Uri> found = new ArrayList<>();
        /** Their document ids. */
        final List<String> foundIds = new ArrayList<>();
        /** The sizes of the new files by document id, where the provider tells them. */
        final java.util.Map<String, Long> sizes = new java.util.HashMap<>();
        final Map<String, File> matches = new java.util.HashMap<>();

        Scan(ContentResolver resolver, Uri tree, Set<String> seen, Map<String, File> imported, Set<String> downloads,
             Map<String, Long> pendingSizes, java.util.function.BooleanSupplier current) {
            this.resolver = resolver;
            this.tree = tree;
            this.seen = seen;
            this.imported = imported;
            this.downloads = downloads;
            this.pendingSizes = pendingSizes;
            this.current = current;
        }

        void collect(String parentId, int depth) {
            if (depth > MAX_DEPTH || !current.getAsBoolean()) return;
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
            try (Cursor cursor = resolver.query(children, new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED}, null, null, null)) {
                if (cursor == null) return;
                while (current.getAsBoolean() && cursor.moveToNext()) {
                    String id = cursor.getString(0);
                    String name = cursor.getString(1);
                    String mime = cursor.getString(2);
                    if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                        if (!downloads.contains(id)) collect(id, depth + 1);
                    } else if (!seen.contains(id) && !downloads.contains(id) && isAudio(name, mime)) {
                        long modified = cursor.isNull(4) ? 0 : cursor.getLong(4);
                        long size = cursor.isNull(3) ? -1 : cursor.getLong(3);
                        if (modified > 0) {
                            // A file written a moment ago may still be growing (a download, a copy): it waits for the next check.
                            if (System.currentTimeMillis() - modified < SETTLE_MS) continue;
                        } else if (size >= 0) {
                            // The provider does not tell when the file changed: it waits until its size is the same at two checks.
                            Long before = pendingSizes.put(id, size);
                            if (before == null || before != size) continue;
                        }
                        pendingSizes.remove(id);
                        File candidate = imported.get(storedName(name) + '/' + size);
                        if (candidate != null && size >= 0) matches.put(id, candidate);
                        found.add(DocumentsContract.buildDocumentUriUsingTree(tree, id));
                        foundIds.add(id);
                        if (size >= 0) sizes.put(id, size);
                    }
                }
            }
        }
    }

    /** Compare only the user-selected source and its local import candidate. */
    private static boolean sameLocalContents(Context context, Uri uri, File candidate, long size,
                                             WatchFolderJobs.Ticket ticket) {
        long modified = candidate.lastModified();
        if (!candidate.isFile() || candidate.length() != size || !JOBS.isCurrent(ticket)) return false;
        try (java.io.InputStream source = context.getContentResolver().openInputStream(uri);
             java.io.InputStream local = new java.io.FileInputStream(candidate)) {
            return source != null && LocalFileIdentity.same(source, local, size, () -> JOBS.isCurrent(ticket))
                    && candidate.isFile() && candidate.length() == size && candidate.lastModified() == modified;
        } catch (java.io.IOException | RuntimeException ex) {
            // A failed comparison is not proof of a duplicate. The normal copy path can retry.
            return false;
        }
    }

    /** The name an imported copy of the file gets, as the library holds it. */
    private static String storedName(String name) {
        return name == null ? "" : FileIo.safeName(name);
    }

    private static boolean isAudio(String name, String mime) {
        if (mime != null && mime.startsWith("audio/")) return true;
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        for (String extension : AUDIO_EXTENSIONS) if (lower.endsWith(extension)) return true;
        return false;
    }
}
