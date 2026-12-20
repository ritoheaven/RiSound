package com.risound.extension.ui.settings.storage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;

/** What "Reset data" keeps, what it clears and how it reports what it could not clear. */
public class DataResetTest {
    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    private static File create(File root, String path) throws IOException {
        File file = new File(root, path);
        File folder = file.getParentFile();
        if (folder != null && !folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Could not create " + folder);
        }
        if (!file.createNewFile()) throw new IOException("Could not create " + file);
        return file;
    }

    /** Creates a link, or skips the test where links are not available (Windows without the privilege). */
    private static void assumeSymlink(File link, File target) throws IOException {
        File folder = link.getParentFile();
        if (folder != null && !folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Could not create " + folder);
        }
        try {
            Files.createSymbolicLink(link.toPath(), target.toPath());
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            Assume.assumeNoException(e);
        }
    }

    private static boolean existsNoFollow(File file) {
        return Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS);
    }

    @Test
    public void keepsUserFilesAndAccountsAndClearsSoundCloudData() throws IOException {
        File data = temporary.newFolder("data");

        File imported = create(data, "files/arsound/imported/song.mp3");
        File wallpaper = create(data, "files/arsound/wallpaper/current.jpg");
        File theme = create(data, "files/arsound/theme/table.json");
        File history = create(data, "files/arsound/listening.tsv");
        File riSoundFiles = create(data, "files/risound/keep.txt");
        File lyricsCache = create(data, "cache/risound/lyrics/cache.txt");
        File transfer = create(data, "files/RiSound-transfer/like-queue-user.json");
        File avatar = create(data, "files/RiSound_accounts/avatar.png");
        File streamCache = create(data, "files/soundcloud-cache/stream.mp3");

        File settings = create(data, "shared_prefs/risound_settings.xml");
        File revanced = create(data, "shared_prefs/revanced_settings.xml");
        File accounts = create(data, "shared_prefs/RiSound_accounts.xml");
        File accountWatch = create(data, "shared_prefs/RiSound_accounts_watch.xml");
        File recovery = create(data, "shared_prefs/risound_recovery.xml");
        File preload = create(data, "shared_prefs/risound_playlist_preload.xml");
        File soundCloud = create(data, "shared_prefs/com.soundcloud.android_preferences.xml");

        File recoveryMarker = create(data, "no_backup/risound-recovery-pending");
        File sdkToken = create(data, "no_backup/com.soundcloud.sdk/token");

        File database = create(data, "databases/soundcloud.db");
        File cache = create(data, "cache/artwork.bin");
        File webViewCache = create(data, "app_webview/Default/Cache/x");
        File nativeLibrary = create(data, "lib/arm64/libfoo.so");
        File codeCache = create(data, "code_cache/x");

        DataReset.Result result = DataReset.reset(data);

        assertTrue(result.listed());
        assertEquals(0, result.failures());
        assertTrue(result.complete());
        assertTrue(result.failedPaths().isEmpty());

        assertTrue(imported.exists());
        assertTrue(wallpaper.exists());
        assertTrue(theme.exists());
        assertTrue(history.exists());
        assertTrue(riSoundFiles.exists());
        assertTrue(transfer.exists());
        assertTrue(avatar.exists());
        assertTrue(settings.exists());
        assertTrue(revanced.exists());
        assertTrue(accounts.exists());
        assertTrue(accountWatch.exists());
        assertTrue(recovery.exists());
        assertTrue(recoveryMarker.exists());
        assertTrue(nativeLibrary.exists());
        assertTrue(codeCache.exists());

        assertFalse(streamCache.exists());
        assertFalse(preload.exists());
        assertFalse(soundCloud.exists());
        assertFalse(sdkToken.exists());
        assertFalse(database.exists());
        assertFalse(cache.exists());
        assertFalse(lyricsCache.exists());
        assertFalse(webViewCache.exists());
    }

    @Test
    public void keepsScrobbleCredentialsExactly() throws IOException {
        File data = temporary.newFolder("data");
        File scrobble = create(data, "shared_prefs/RiSound_scrobble.xml");
        File similar = create(data, "shared_prefs/RiSound_scrobble_old.xml");

        DataReset.Result result = DataReset.reset(data);

        assertTrue(result.complete());
        assertTrue(scrobble.exists());
        assertFalse(similar.exists());
    }

    @Test
    public void missingOrUnlistableFolderIsReported() throws IOException {
        File missing = new File(temporary.getRoot(), "missing");
        DataReset.Result absent = DataReset.reset(missing);
        assertFalse(absent.listed());
        assertFalse(absent.complete());
        assertEquals(0, absent.failures());

        File plainFile = create(temporary.getRoot(), "not-a-folder");
        DataReset.Result unlistable = DataReset.reset(plainFile);
        assertFalse(unlistable.listed());
        assertFalse(unlistable.complete());
    }

    @Test
    public void failedDeleteIsReportedThenRetryCompletes() throws IOException {
        File data = temporary.newFolder("data");
        File stuck = create(data, "stuck.bin");
        File other = create(data, "other.bin");

        DataReset.Result failed = DataReset.reset(data,
                file -> !file.getName().equals("stuck.bin") && file.delete());

        assertTrue(failed.listed());
        assertFalse(failed.complete());
        assertEquals(1, failed.failures());
        assertEquals(java.util.Collections.singletonList("stuck.bin"), failed.failedPaths());
        assertTrue(stuck.exists());
        assertFalse(other.exists());

        DataReset.Result retried = DataReset.reset(data);
        assertTrue(retried.complete());
        assertEquals(0, retried.failures());
        assertFalse(stuck.exists());

        DataReset.Result again = DataReset.reset(data);
        assertTrue(again.complete());
        assertEquals(0, again.failures());
    }

    @Test
    public void failedPathsAreLimitedButCountIsComplete() throws IOException {
        File data = temporary.newFolder("data");
        for (int i = 0; i < 8; i++) create(data, "child-" + i);

        DataReset.Result result = DataReset.reset(data, file -> false);

        assertTrue(result.listed());
        assertFalse(result.complete());
        assertEquals(8, result.failures());
        assertEquals(5, result.failedPaths().size());
        for (String path : result.failedPaths()) {
            assertFalse(path, new File(path).isAbsolute());
        }
    }

    @Test
    public void symlinkIsUnlinkedWithoutTouchingItsTarget() throws IOException {
        File data = temporary.newFolder("data");
        File outside = temporary.newFolder("outside");
        File sentinel = create(outside, "keep.txt");
        File link = new File(data, "cache");
        assumeSymlink(link, outside);

        DataReset.Result result = DataReset.reset(data);

        assertTrue(result.complete());
        assertTrue(sentinel.exists());
        assertFalse(existsNoFollow(link));
    }

    @Test
    public void nestedSymlinkIsNotFollowed() throws IOException {
        File data = temporary.newFolder("data");
        File outside = temporary.newFolder("outside");
        File sentinel = create(outside, "keep.txt");
        create(data, "databases/soundcloud.db");
        File link = new File(data, "databases/link");
        assumeSymlink(link, outside);

        DataReset.Result result = DataReset.reset(data);

        assertTrue(result.complete());
        assertTrue(sentinel.exists());
        assertFalse(new File(data, "databases").exists());
    }

    @Test
    public void symlinkedDataFolderIsUnlinkedInsteadOfCleared() throws IOException {
        File data = temporary.newFolder("data");
        File outside = temporary.newFolder("outside");
        File sentinel = create(outside, "keep.txt");
        File filesLink = new File(data, "files");
        assumeSymlink(filesLink, outside);

        DataReset.Result result = DataReset.reset(data);

        assertTrue(result.complete());
        assertTrue(sentinel.exists());
        assertFalse(existsNoFollow(filesLink));
    }

    @Test
    public void symlinksAtKeptPathsAreNotFollowed() throws IOException {
        File data = temporary.newFolder("data");
        File outside = temporary.newFolder("outside");
        File sentinel = create(outside, "keep.txt");
        create(data, "files/risound/keep.txt");

        File keptLink = new File(data, "files/arsound");
        assumeSymlink(keptLink, outside);

        File clearedLink = new File(data, "files/soundcloud-cache");
        assumeSymlink(clearedLink, outside);

        DataReset.Result result = DataReset.reset(data);

        assertTrue(result.listed());
        assertEquals(0, result.failures());
        assertTrue(sentinel.exists());
        assertTrue(Files.isSymbolicLink(keptLink.toPath()));
        assertFalse(existsNoFollow(clearedLink));
    }

    @Test
    public void nestedFailureCountsTheChildNotTheBlockedParent() throws IOException {
        File data = temporary.newFolder("data");
        File stuck = create(data, "databases/soundcloud.db");
        File sibling = create(data, "databases/other.db");

        DataReset.Result result = DataReset.reset(data, file -> !file.equals(stuck) && file.delete());

        assertTrue(result.listed());
        assertEquals(1, result.failures());
        assertEquals(java.util.Collections.singletonList(new File("databases", "soundcloud.db").getPath()),
                result.failedPaths());
        assertTrue(stuck.exists());
        assertFalse(sibling.exists());
        assertTrue(new File(data, "databases").isDirectory());
    }

    @Test
    public void failedFolderItselfIsCountedOnce() throws IOException {
        File data = temporary.newFolder("data");
        File empty = new File(data, "empty-folder");
        assertTrue(empty.mkdir());
        create(data, "blocked/ok.txt");

        DataReset.Result result = DataReset.reset(data, file ->
                !file.getName().equals("empty-folder") && !file.getName().equals("blocked") && file.delete());

        assertEquals(2, result.failures());
        assertEquals(2, result.failedPaths().size());
        assertTrue(result.failedPaths().contains(new File("blocked").getPath()));
        assertTrue(result.failedPaths().contains(new File("empty-folder").getPath()));
        assertTrue(empty.isDirectory());
        assertFalse(new File(data, "blocked/ok.txt").exists());
    }

    @Test
    public void unlistableNestedContainerIsCountedOnce() throws IOException {
        File data = temporary.newFolder("data");
        File container = new File(data, "databases");
        create(container, "soundcloud.db");

        try {
            container.setReadable(false, false);
            container.setExecutable(false, false);
            Assume.assumeTrue("Cannot make a folder unlistable here", container.listFiles() == null);

            DataReset.Result result = DataReset.reset(data);

            assertTrue(result.listed());
            assertEquals(1, result.failures());
            assertEquals(java.util.Collections.singletonList("databases"), result.failedPaths());
            assertTrue(container.isDirectory());
        } finally {
            container.setReadable(true, false);
            container.setExecutable(true, false);
        }
    }

    @Test
    public void keptEntriesAreNeverCountedOrRemoved() throws IOException {
        File data = temporary.newFolder("data");
        File imported = create(data, "files/arsound/song.mp3");
        File settings = create(data, "shared_prefs/risound_settings.xml");
        File marker = create(data, "no_backup/risound-recovery-pending");
        File library = create(data, "lib/arm64/libfoo.so");
        File cache = create(data, "cache/artwork.bin");

        DataReset.Result result = DataReset.reset(data, file -> false);

        assertEquals(1, result.failures());
        assertEquals(java.util.Collections.singletonList(new File("cache", "artwork.bin").getPath()),
                result.failedPaths());
        assertTrue(imported.exists());
        assertTrue(settings.exists());
        assertTrue(marker.exists());
        assertTrue(library.exists());
        assertTrue(cache.exists());
    }

    @Test
    public void repeatedResetIsIdempotent() throws IOException {
        File data = temporary.newFolder("data");
        File kept = create(data, "files/arsound/song.mp3");
        File accounts = create(data, "shared_prefs/RiSound_accounts.xml");
        File cache = create(data, "cache/artwork.bin");

        DataReset.Result first = DataReset.reset(data);
        DataReset.Result second = DataReset.reset(data);

        assertTrue(first.complete());
        assertTrue(second.complete());
        assertEquals(0, second.failures());
        assertTrue(kept.exists());
        assertTrue(accounts.exists());
        assertFalse(cache.exists());
    }
}
