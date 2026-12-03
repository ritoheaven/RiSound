package com.risound.extension.audio.player;

import android.os.SystemClock;

import java.nio.ByteBuffer;

/**
 * How loud the music is right now, read from the audio the player's own sound chain
 * ({@link SoftEqualizerProcessor}) passes on, for the radial multi-layered visualizer
 * of the "My Wave" tab. The processor offers every buffer; samples are extracted
 * without allocations, maintaining overall loudness and an 8-band harmonic spectrum.
 */
public final class AudioLevel {
    /** A value older than this is not the music of now (paused, or the chain does not run). */
    private static final long STALE_MS = 500;
    /** One value out of this many is looked at. */
    private static final int STRIDE = 16;
    /** Where a typical loud track lands: its loudness (RMS) times this reaches 1. */
    private static final float GAIN = 3.2f;
    /** How much of the level is kept from one buffer to the next when the new buffer is quieter. */
    private static final float FALL = 0.85f;
    /** Number of harmonic energy bands for radial deformation. */
    public static final int BANDS = 8;

    private static volatile float level;
    private static final float[] bandLevels = new float[BANDS];
    private static volatile long stamp;

    private AudioLevel() {
    }

    /** Root-mean-square amplitude of the samples, leaving buffer position intact. */
    static float rms(ByteBuffer samples, boolean floats) {
        int width = floats ? 4 : 2;
        int start = samples.position();
        int count = samples.remaining() / width;
        if (count == 0) return 0f;

        double sum = 0;
        int used = 0;
        for (int i = 0; i < count; i += STRIDE) {
            float value = floats ? samples.getFloat(start + i * 4) : samples.getShort(start + i * 2) / 32768f;
            sum += (double) value * value;
            used++;
        }
        return used == 0 ? 0f : (float) Math.sqrt(sum / used);
    }

    /** Called by the sound chain with a buffer ready to go on; the buffer's position is left as it was. */
    static void feed(ByteBuffer samples, boolean floats) {
        int width = floats ? 4 : 2;
        int start = samples.position();
        int count = samples.remaining() / width;
        if (count == 0) return;

        double sum = 0;
        int used = 0;
        double[] bandSums = new double[BANDS];
        int[] bandCounts = new int[BANDS];

        int subCount = count / BANDS;
        if (subCount <= 0) subCount = 1;

        for (int i = 0; i < count; i += STRIDE) {
            float value = floats ? samples.getFloat(start + i * 4) : samples.getShort(start + i * 2) / 32768f;
            double sq = value * value;
            sum += sq;
            used++;

            int b = Math.min(BANDS - 1, i / subCount);
            bandSums[b] += sq;
            bandCounts[b]++;
        }

        if (used == 0) return;

        float now = scale((float) Math.sqrt(sum / used));
        float previous = level;
        level = Math.max(now, previous * FALL);

        synchronized (bandLevels) {
            for (int b = 0; b < BANDS; b++) {
                float bRms = bandCounts[b] > 0 ? (float) Math.sqrt(bandSums[b] / bandCounts[b]) : 0f;
                float bNow = scale(bRms);
                bandLevels[b] = Math.max(bNow, bandLevels[b] * FALL);
            }
        }

        stamp = SystemClock.uptimeMillis();
    }

    /** @return The loudness of the music, 0 to 1, or -1 when no audio went through the chain lately. */
    public static float current() {
        if (SystemClock.uptimeMillis() - stamp > STALE_MS) return -1f;
        return level;
    }

    /** @return Harmonic level at band index [0..7], 0 to 1, or 0 when stale. */
    public static float band(int index) {
        if (SystemClock.uptimeMillis() - stamp > STALE_MS) return 0f;
        if (index < 0 || index >= BANDS) return level;
        synchronized (bandLevels) {
            return bandLevels[index];
        }
    }

    /** Copies the current 8 harmonic band levels into out. */
    public static void getBands(float[] out) {
        if (out == null || out.length < BANDS) return;
        if (SystemClock.uptimeMillis() - stamp > STALE_MS) {
            java.util.Arrays.fill(out, 0, BANDS, 0f);
            return;
        }
        synchronized (bandLevels) {
            System.arraycopy(bandLevels, 0, out, 0, BANDS);
        }
    }

    /** From a loudness (RMS, 0 to 1 of full scale) to the 0..1 the lines use. */
    static float scale(float rms) {
        return Math.max(0f, Math.min(1f, rms * GAIN));
    }
}
