package com.risound.extension.ui.recommendations;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The cover decode sampling: the picture is never decoded far beyond the size the widget shows. */
public class WaveCoversSamplingTest {
    @Test
    public void aSmallCoverIsDecodedWhole() {
        assertEquals(1, WaveCovers.Sampling.size(100, 100));
        assertEquals(1, WaveCovers.Sampling.size(512, 512));
    }

    @Test
    public void aLargeCoverIsSampledDown() {
        assertEquals(2, WaveCovers.Sampling.size(513, 100));
        assertEquals(4, WaveCovers.Sampling.size(2048, 1024));
        // A small compressed picture that decodes to a huge bitmap: bounded all the same.
        int sample = WaveCovers.Sampling.size(20000, 20000);
        assertTrue(20000 / sample <= 512);
    }
}
