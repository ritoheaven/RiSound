package com.risound.extension.widgets.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The cover file names: one per address, and two addresses that share a Java hash still differ. */
public class CoverFilesTest {
    @Test
    public void theSameAddressAlwaysGetsTheSameName() {
        assertEquals(CoverFiles.fileName("https://i1.sndcdn.com/artworks-1-large.jpg"),
                CoverFiles.fileName("https://i1.sndcdn.com/artworks-1-large.jpg"));
        assertEquals(40, CoverFiles.fileName("https://i1.sndcdn.com/artworks-1-large.jpg").length());
    }

    @Test
    public void addressesThatCollideInStringHashDoNotShareACover() {
        // "Aa" and "BB" have the same String.hashCode, and so do these two whole addresses.
        String first = "https://i1.sndcdn.com/Aa-large.jpg";
        String second = "https://i1.sndcdn.com/BB-large.jpg";
        assertEquals(first.hashCode(), second.hashCode());
        assertNotEquals(CoverFiles.fileName(first), CoverFiles.fileName(second));
    }

    @Test
    public void trimOnlyCountsAndDeletesWholeCovers() throws Exception {
        java.io.File folder = java.nio.file.Files.createTempDirectory("covers").toFile();
        long base = System.currentTimeMillis() - 100_000;
        for (int i = 0; i < CoverFiles.MAX_FILES + 2; i++) {
            java.io.File cover = new java.io.File(folder, "cover" + i + ".img");
            assertTrue(cover.createNewFile());
            assertTrue(cover.setLastModified(base + i));
        }
        java.io.File part = new java.io.File(folder, "download.part");
        assertTrue(part.createNewFile());
        java.io.File miss = new java.io.File(folder, "cover.miss");
        assertTrue(miss.createNewFile());

        CoverFiles.trim(folder);

        int covers = 0;
        for (java.io.File file : folder.listFiles()) if (file.getName().endsWith(".img")) covers++;
        assertEquals(CoverFiles.MAX_FILES, covers);
        assertTrue("a download in flight was deleted", part.isFile());
        assertTrue("a refusal mark was deleted", miss.isFile());
        // The oldest covers went, the newest stayed.
        assertFalse(new java.io.File(folder, "cover0.img").isFile());
        assertTrue(new java.io.File(folder, "cover" + (CoverFiles.MAX_FILES + 1) + ".img").isFile());
    }
}
