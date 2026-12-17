package com.risound.extension.audio.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import org.junit.Test;

public class AudioLevelTest {
    private static final int RATE = 44100;

    private static ByteBuffer shorts(int count, short value) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(count * 2).order(ByteOrder.nativeOrder());
        for (int i = 0; i < count; i++) buffer.putShort(value);
        buffer.flip();
        return buffer;
    }

    private static ByteBuffer tone(int count, float hz, float amplitude) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(count * 2).order(ByteOrder.nativeOrder());
        for (int i = 0; i < count; i++) {
            float value = amplitude * (float) Math.sin(2.0 * Math.PI * hz * i / RATE);
            buffer.putShort((short) Math.round(value * 32767f));
        }
        buffer.flip();
        return buffer;
    }

    private static int bandOf(float hz) {
        for (int b = 0; b < AudioLevel.BANDS; b++) {
            if (hz >= AudioLevel.BAND_EDGES_HZ[b] && hz < AudioLevel.BAND_EDGES_HZ[b + 1]) return b;
        }
        return -1;
    }

    @Test
    public void silenceIsZeroAndAnEmptyBufferToo() {
        assertEquals(0f, AudioLevel.rms(shorts(1024, (short) 0), false), 0f);
        assertEquals(0f, AudioLevel.rms(ByteBuffer.allocateDirect(0), false), 0f);
    }

    @Test
    public void aConstantHalfScaleSignalHasHalfRms() {
        assertEquals(0.5f, AudioLevel.rms(shorts(2048, (short) 16384), false), 1e-3f);
    }

    @Test
    public void floatSamplesAreRead() {
        ByteBuffer buffer = ByteBuffer.allocateDirect(64 * 4).order(ByteOrder.nativeOrder());
        for (int i = 0; i < 64; i++) buffer.putFloat(-0.25f);
        buffer.flip();
        assertEquals(0.25f, AudioLevel.rms(buffer, true), 1e-4f);
    }

    @Test
    public void theBufferPositionIsLeftAlone() {
        ByteBuffer buffer = shorts(256, (short) 1000);
        AudioLevel.rms(buffer, false);
        assertEquals(0, buffer.position());
        assertEquals(512, buffer.remaining());
    }

    @Test
    public void aKilohertzToneLandsInItsBand() {
        AudioLevel.feed(tone(1024, 1000f, 0.5f), false);
        float[] bands = new float[AudioLevel.BANDS];
        AudioLevel.bands(bands);

        int expected = bandOf(1000f);
        int loudest = 0;
        for (int b = 1; b < AudioLevel.BANDS; b++) {
            if (bands[b] > bands[loudest]) loudest = b;
        }
        assertEquals("1 kHz belongs to one band", expected, loudest);
        assertTrue("1 kHz band is loud", bands[expected] > 0.6f);
    }

    @Test
    public void silenceLightsNoBand() {
        ByteBuffer silent = shorts(256, (short) 0);
        for (int i = 0; i < 400; i++) AudioLevel.feed(silent, false);

        float[] bands = new float[AudioLevel.BANDS];
        AudioLevel.bands(bands);
        for (int b = 0; b < AudioLevel.BANDS; b++) {
            assertEquals("band " + b, 0f, bands[b], 0f);
        }
    }

    @Test
    public void scaleIsDbSpreadAndClamped() {
        assertEquals(0f, AudioLevel.scale(0f), 0f);
        assertEquals(1f, AudioLevel.scale(1f), 0f);
        assertEquals(0.63f, AudioLevel.scale(0.1f), 0.02f);
        assertTrue("quiet passages still move", AudioLevel.scale(0.01f) > 0f);
    }
}
