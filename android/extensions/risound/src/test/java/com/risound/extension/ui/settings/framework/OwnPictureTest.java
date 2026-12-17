package com.risound.extension.ui.settings.framework;

import org.junit.Test;

import java.io.IOException;

import com.risound.extension.ui.wallpaper.WallpaperStore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OwnPictureTest {
    private static final long MB = 1024L * 1024;

    @Test
    public void fitsWhenSpaceCoversFileAndReserve() {
        assertTrue(OwnPicture.hasRoom(10 * MB, 10 * MB + OwnPicture.RESERVE_BYTES));
        assertFalse(OwnPicture.hasRoom(10 * MB, 10 * MB + OwnPicture.RESERVE_BYTES - 1));
    }

    @Test
    public void whatIsNotKnownIsLetThrough() {
        assertTrue(OwnPicture.hasRoom(-1, 50 * MB));
        assertTrue(OwnPicture.hasRoom(10 * MB, -1));
        assertTrue(OwnPicture.hasRoom(-1, -1));
    }

    @Test
    public void aMissingFolderHasNoKnownFreeSpace() {
        assertEquals(-1, OwnPicture.usableOf(null));
        assertEquals(-1, OwnPicture.usableOf(new java.io.File("/no/such/folder/for/risound")));
    }

    @Test
    public void detectsNoSpaceErrorsInCauseChain() {
        assertTrue(OwnPicture.isNoSpace(new IOException("write failed: ENOSPC (No space left on device)")));
        assertTrue(OwnPicture.isNoSpace(new RuntimeException("x", new IOException("No space left on device"))));
        assertFalse(OwnPicture.isNoSpace(new IOException("Permission denied")));
        assertFalse(OwnPicture.isNoSpace(null));
        assertEquals(WallpaperStore.MAX_OWN_BYTES / MB, OwnPicture.limitMegabytes());
    }
}
