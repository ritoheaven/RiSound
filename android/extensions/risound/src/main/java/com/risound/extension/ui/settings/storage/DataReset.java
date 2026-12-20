package com.risound.extension.ui.settings.storage;

import android.content.Context;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.revanced.extension.shared.Logger;

/**
 * Clears the SoundCloud app data like "Clear data" in Android, but keeps what is worth keeping.
 * <p>
 * The login survives because SoundCloud keeps its tokens in the Android account manager,
 * which lives outside the app data directory. RiSound preference files survive: settings, the
 * downloaded tracks list, the playlist order, local additions, the "Imported" playlist, the kept
 * accounts (RiSound_accounts) and the scrobble credentials, session and queue (RiSound_scrobble);
 * so do the user's own files in files/arsound (imports, wallpaper, themes, covers, history), the
 * transfer state in files/RiSound-transfer, the account avatars in files/RiSound_accounts and the
 * startup recovery markers in no_backup. files/risound is kept conservatively for other RiSound
 * files; the lyrics cache lives in cache/risound/lyrics (cacheDir) and is cleared with the cache.
 * Only the playlist preload marks are removed, so the emptied database is filled again on the
 * next start instead of a day later.
 * <p>
 * Symlinks are only unlinked, never followed, so nothing outside the data directory is removed.
 */
public final class DataReset {
    private static final String[] KEPT_PREFERENCES_PREFIXES = {"revanced_", "risound_"};
    /** The kept accounts: capitalized, so it does not match the "risound_" prefix. */
    private static final String KEPT_ACCOUNTS_PREFERENCES = "RiSound_accounts";
    /** Scrobble credentials, session and queue: exact name, the lowercase prefix does not match it. */
    private static final String KEPT_SCROBBLE_PREFERENCES = "RiSound_scrobble.xml";
    private static final String PRELOAD_PREFERENCES = "risound_playlist_preload.xml";
    /** Inside "files": the user's own data, caches, transfers and accounts worth keeping. */
    private static final String[] KEPT_FILES_FOLDERS = {
            "arsound", "risound", "RiSound-transfer", "RiSound_accounts"
    };
    /** Inside "no_backup": the startup recovery markers ("risound-recovery-pending"). */
    private static final String KEPT_NO_BACKUP_PREFIX = "risound";

    /**
     * Folders the app needs to run, which are rebuilt by Android and must not be removed.
     */
    private static final String[] KEPT_FOLDERS = {"lib", "code_cache", "app_revanced", "app_risound_scrobble"};

    /** The failed paths a {@link Result} lists; the count still says how many failed. */
    private static final int MAXIMUM_LISTED_FAILURES = 5;

    /** What a reset removed, what it could not remove, and whether the data folder could be listed. */
    public static final class Result {
        private final boolean listed;
        private final int failures;
        private final List<String> failedPaths;

        private Result(boolean listed, int failures, List<String> failedPaths) {
            this.listed = listed;
            this.failures = failures;
            this.failedPaths = failedPaths;
        }

        /** Whether the data folder could be listed. False means nothing was removed. */
        public boolean listed() {
            return listed;
        }

        /** How many entries could not be removed. */
        public int failures() {
            return failures;
        }

        /** The first few failed entries, relative to the data folder; at most five. */
        public List<String> failedPaths() {
            return failedPaths;
        }

        /** Whether everything that had to go was removed. */
        public boolean complete() {
            return listed && failures == 0;
        }
    }

    /** Deletes one entry; a test can replace it to make a known path fail without file permissions. */
    @FunctionalInterface
    interface Deleter {
        boolean delete(File file);
    }

    public static Result resetKeepingLogin(Context context) {
        Result result = reset(context.getDataDir());
        if (!result.listed()) {
            Logger.printInfo(() -> "SoundCloud data reset: the data folder could not be listed");
        } else if (result.failures() > 0) {
            Logger.printInfo(() -> "SoundCloud data reset incomplete: " + result.failures()
                    + " entries could not be removed " + result.failedPaths());
        } else {
            Logger.printInfo(() -> "SoundCloud data reset");
        }
        return result;
    }

    /**
     * Clears the data directory; separate from the context so it can be tested on a plain folder.
     *
     * @return whether the directory could be listed and how many entries could not be removed.
     */
    static Result reset(File dataDir) {
        return reset(dataDir, File::delete);
    }

    /** Clears the data directory with a replaceable delete operation for the failure tests. */
    static Result reset(File dataDir, Deleter deleter) {
        File[] entries = dataDir.listFiles();
        if (entries == null) return new Result(false, 0, Collections.emptyList());

        Removal removal = new Removal(dataDir, deleter);
        for (File entry : entries) {
            String name = entry.getName();
            if (isKeptFolder(name)) continue;

            // A link named like a folder below is unlinked, never treated as that folder.
            if (isSymlink(entry)) {
                removal.delete(entry);
                continue;
            }

            if (name.equals("files")) {
                File[] files = listOrFail(entry, removal);
                if (files == null) continue;
                for (File file : files) {
                    if (!isKeptFilesFolder(file.getName())) removal.delete(file);
                }
                continue;
            }

            if (name.equals("shared_prefs")) {
                File[] preferences = listOrFail(entry, removal);
                if (preferences == null) continue;
                for (File preference : preferences) {
                    if (!isKeptPreference(preference.getName())) removal.delete(preference);
                }
                continue;
            }

            if (name.equals("no_backup")) {
                File[] markers = listOrFail(entry, removal);
                if (markers == null) continue;
                for (File marker : markers) {
                    if (!isKeptNoBackupMarker(marker.getName())) removal.delete(marker);
                }
                continue;
            }

            removal.delete(entry);
        }
        return removal.result();
    }

    /** Lists a folder to clear; an unlistable folder is a failure, a plain file is removed. */
    private static File[] listOrFail(File container, Removal removal) {
        File[] children = container.listFiles();
        if (children != null) return children;
        if (container.isDirectory()) {
            removal.failed(container);
        } else {
            removal.delete(container);
        }
        return null;
    }

    private static boolean isKeptPreference(String name) {
        if (name.equals(PRELOAD_PREFERENCES)) return false;
        if (name.equals(KEPT_SCROBBLE_PREFERENCES)) return true;
        if (name.startsWith(KEPT_ACCOUNTS_PREFERENCES)) return true;
        for (String prefix : KEPT_PREFERENCES_PREFIXES) {
            if (name.startsWith(prefix)) return true;
        }
        return false;
    }

    private static boolean isKeptFilesFolder(String name) {
        for (String kept : KEPT_FILES_FOLDERS) {
            if (kept.equals(name)) return true;
        }
        return false;
    }

    private static boolean isKeptNoBackupMarker(String name) {
        return name.startsWith(KEPT_NO_BACKUP_PREFIX);
    }

    private static boolean isKeptFolder(String name) {
        for (String kept : KEPT_FOLDERS) {
            if (kept.equals(name)) return true;
        }
        return false;
    }

    private static boolean isSymlink(File file) {
        return Files.isSymbolicLink(file.toPath());
    }

    /** Deletes a tree, counting what could not be removed; a symlink is unlinked, never followed. */
    private static final class Removal {
        private final File dataDir;
        private final Deleter deleter;
        private final List<String> failedPaths = new ArrayList<>();
        private int failures;

        Removal(File dataDir, Deleter deleter) {
            this.dataDir = dataDir;
            this.deleter = deleter;
        }

        /** Deletes one tree and says whether it is gone; a parent left behind by a child is not counted again. */
        boolean delete(File file) {
            if (isSymlink(file)) {
                boolean deleted = deleter.delete(file);
                if (!deleted) failed(file);
                return deleted;
            }
            File[] children = file.listFiles();
            boolean childrenRemoved = true;
            if (children != null) {
                for (File child : children) {
                    if (!delete(child)) childrenRemoved = false;
                }
            }
            boolean deleted = deleter.delete(file);
            // A parent that only failed because a child stayed behind is that child's failure, not another one.
            if (!deleted && childrenRemoved) failed(file);
            return deleted;
        }

        void failed(File file) {
            failures++;
            if (failedPaths.size() < MAXIMUM_LISTED_FAILURES) failedPaths.add(relativePath(file));
        }

        Result result() {
            return new Result(true, failures, Collections.unmodifiableList(failedPaths));
        }

        private String relativePath(File file) {
            String root = dataDir.getAbsolutePath();
            String path = file.getAbsolutePath();
            if (path.equals(root)) return ".";
            return path.startsWith(root + File.separator) ? path.substring(root.length() + 1) : path;
        }
    }
}
