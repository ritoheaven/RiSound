package com.risound.extension.download.local.library;

import static org.junit.Assert.*;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

public class WatchImportPartsTest {
    @Test public void sweepsOnlyExpiredUnlockedOwnPart() throws Exception {
        Path path=Files.createTempDirectory("watch-parts");
        File dir=path.toFile();
        File old = new File(dir, "watch-old.part");
        File active = new File(dir, "watch-active.part");
        File fresh = new File(dir, "watch-fresh.part");
        File unrelated = new File(dir, "other.part");
        File committed = new File(dir, "watch-music.wav");
        try {
            for (File file : new File[]{old, active, fresh, unrelated, committed}) assertTrue(file.createNewFile());
            long now = System.currentTimeMillis();
            long aged = now - WatchImportParts.AGE_MS - 60_000;
            for (File file : new File[]{old, unrelated, committed}) assertTrue(file.setLastModified(aged));
            WatchImportParts.markActive(active);
            try (FileOutputStream stream = new FileOutputStream(active);
                 FileLock lease = stream.getChannel().lock()) {
                assertTrue(active.setLastModified(aged));
                WatchImportParts.sweep(dir, now - WatchImportParts.AGE_MS);
                assertFalse(old.exists());
                assertTrue(active.exists());
                assertTrue(fresh.exists());
                assertTrue(unrelated.exists());
                assertTrue(committed.exists());
            } finally { WatchImportParts.unmarkActive(active); }
            WatchImportParts.sweep(dir, now - WatchImportParts.AGE_MS);
            assertFalse(active.exists());
        } finally {
            for (File file : new File[]{old, active, fresh, unrelated, committed}) Files.deleteIfExists(file.toPath());
            Files.delete(path);
        }
    }

    @Test public void symlinkAndTargetAreNeverRemoved() throws Exception {
        Path dir=Files.createTempDirectory("watch-symlink");
        Path target=Files.createTempFile("real-user-file",".bin");
        Path link=dir.resolve("watch-link.part");
        try {
            assertTrue(target.toFile().setLastModified(System.currentTimeMillis() - WatchImportParts.AGE_MS - 60_000));
            Files.createSymbolicLink(link, target);
            WatchImportParts.sweep(dir.toFile(), System.currentTimeMillis() - WatchImportParts.AGE_MS);
            assertTrue(Files.isSymbolicLink(link));
            assertTrue(Files.exists(target));
        } finally {
            Files.deleteIfExists(link); Files.deleteIfExists(target); Files.delete(dir);
        }
    }

    @Test public void independentlyLockedPartIsNotSwept() throws Exception {
        Path dir=Files.createTempDirectory("watch-lock");
        File file=dir.resolve("watch-externally-active.part").toFile();
        try {
            try (FileOutputStream stream=new FileOutputStream(file);
                 FileLock lock=stream.getChannel().lock()) {
                assertTrue(file.setLastModified(System.currentTimeMillis()-WatchImportParts.AGE_MS-60_000));
                WatchImportParts.sweep(dir.toFile(),System.currentTimeMillis()-WatchImportParts.AGE_MS);
                assertTrue(file.exists());
            }
            WatchImportParts.sweep(dir.toFile(),System.currentTimeMillis()-WatchImportParts.AGE_MS);
            assertFalse(file.exists());
        } finally {
            Files.deleteIfExists(file.toPath()); Files.delete(dir);
        }
    }
}
