package com.risound.extension.download.download;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;

/**
 * How a failed HLS write is told apart from a full storage: the system's own ENOSPC message, also when the selected
 * destination is full while the cache is not.
 */
public class HlsDownloaderSpaceTest {
    private static final long ROOMY_CACHE = HlsDownloader.MIN_FREE_BYTES * 4;

    @Test
    public void aFullDestinationIsNoSpaceEvenWithARoomyCache() {
        IOException write = new IOException("write failed", new IOException("ENOSPC (No space left on device)"));
        assertTrue(HlsDownloader.isNoSpace(write, ROOMY_CACHE));
    }

    @Test
    public void noSpaceLeftInTheMessageIsEnough() {
        assertTrue(HlsDownloader.isNoSpace(new IOException("No space left on device"), ROOMY_CACHE));
    }

    @Test
    public void aFullCacheIsNoSpaceWithoutAMessage() {
        assertTrue(HlsDownloader.isNoSpace(new IOException("write failed"), 1));
    }

    @Test
    public void anotherFailureWithRoomIsNotNoSpace() {
        assertFalse(HlsDownloader.isNoSpace(new IOException("connection reset"), ROOMY_CACHE));
    }
}
