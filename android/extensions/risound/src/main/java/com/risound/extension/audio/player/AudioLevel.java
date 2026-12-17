package com.risound.extension.audio.player;

import java.nio.ByteBuffer;

/**
 * How loud the music is right now, read from the audio the player's own sound chain
 * ({@link SoftEqualizerProcessor}) passes on, for the radial multi-layered visualizer
 * of the "My Wave" tab. The processor offers every buffer; it is turned into an overall
 * loudness and an 8-band spectrum by a 256-point real FFT with tables computed once at
 * class load, so the audio thread allocates nothing, locks nothing and boxes nothing.
 * Both loudnesses are dB-scaled, so quiet passages still move the lines.
 * <p>
 * The bands leave as one lock-free snapshot (a volatile {@code long} holding eight 8-bit
 * values), the overall loudness as a volatile {@code float}; the UI reads them without
 * touching the audio thread's working state.
 */
public final class AudioLevel {
    /** A value older than this is not the music of now (paused, or the chain does not run). */
    private static final long STALE_MS = 500;
    /** One value out of this many is looked at for the overall loudness. */
    private static final int STRIDE = 16;
    /** How much of the level is kept from one buffer to the next when the new buffer is quieter. */
    private static final float FALL = 0.85f;
    /** Number of harmonic energy bands for radial deformation. */
    public static final int BANDS = 8;

    /** dB range the levels are spread over: -54 dB (near silence) to 0 dB (full scale). */
    private static final float DB_FLOOR = 54f;
    /** Size of one analysis block, a power of two. */
    private static final int FFT_SIZE = 256;
    /** Number of non-negative frequency bins of a real FFT of {@link #FFT_SIZE}. */
    private static final int FFT_BINS = FFT_SIZE / 2;
    /** The stream is treated as one signal; this is only the nominal rate the band edges assume. */
    private static final float NOMINAL_HZ = 44100f;
    /** How much of a band is kept from one analysis block to the next. */
    private static final float BAND_FALL = 0.98f;
    /** Normalizes a windowed bin sum to the RMS of the tone in it. */
    private static final float BAND_NORM = (float) Math.sqrt(8.0) / FFT_SIZE;

    /** Lower edges of the bands in Hz; the last band ends at the top edge. */
    static final float[] BAND_EDGES_HZ = {40f, 100f, 200f, 400f, 800f, 1600f, 3200f, 6400f, 12800f};

    private static final float[] WINDOW = new float[FFT_SIZE];
    private static final float[] TWIDDLE_COS = new float[FFT_SIZE / 2];
    private static final float[] TWIDDLE_SIN = new float[FFT_SIZE / 2];
    private static final int[] BIT_REVERSE = new int[FFT_SIZE];
    private static final int[] BAND_START = new int[BANDS];
    private static final int[] BAND_END = new int[BANDS];

    // Audio-thread working state, never read from another thread.
    private static final float[] REAL = new float[FFT_SIZE];
    private static final float[] IMAG = new float[FFT_SIZE];
    private static final float[] BAND_SMOOTH = new float[BANDS];

    private static volatile float level;
    private static volatile long bandsPacked;
    private static volatile long stamp;

    static {
        for (int n = 0; n < FFT_SIZE; n++) {
            WINDOW[n] = 0.5f - 0.5f * (float) Math.cos(2.0 * Math.PI * n / FFT_SIZE);
        }
        for (int k = 0; k < FFT_SIZE / 2; k++) {
            double angle = -2.0 * Math.PI * k / FFT_SIZE;
            TWIDDLE_COS[k] = (float) Math.cos(angle);
            TWIDDLE_SIN[k] = (float) Math.sin(angle);
        }
        int bits = Integer.numberOfTrailingZeros(FFT_SIZE);
        for (int i = 0; i < FFT_SIZE; i++) {
            BIT_REVERSE[i] = Integer.reverse(i) >>> (32 - bits);
        }
        int next = 1;
        for (int b = 0; b < BANDS; b++) {
            int start = bin(BAND_EDGES_HZ[b]);
            int end = bin(BAND_EDGES_HZ[b + 1]);
            start = Math.max(start, next);
            end = Math.max(end, start + 1);
            BAND_START[b] = start;
            BAND_END[b] = end;
            next = end;
        }
    }

    private AudioLevel() {
    }

    private static int bin(float hz) {
        return Math.max(1, Math.min(FFT_BINS, Math.round(hz * FFT_SIZE / NOMINAL_HZ)));
    }

    private static long millis() {
        return System.nanoTime() / 1_000_000L;
    }

    /** One sample of the buffer, by sample index, leaving buffer position intact. */
    private static float sample(ByteBuffer samples, int index, boolean floats) {
        return floats ? samples.getFloat(index * 4) : samples.getShort(index * 2) / 32768f;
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
            float value = sample(samples, start + i, floats);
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
        for (int i = 0; i < count; i += STRIDE) {
            float value = sample(samples, start + i, floats);
            sum += (double) value * value;
            used++;
        }
        if (used == 0) return;

        float now = scale((float) Math.sqrt(sum / used));
        level = Math.max(now, level * FALL);

        int blocks = count / FFT_SIZE;
        for (int block = 0; block < blocks; block++) {
            int offset = start + block * FFT_SIZE;
            for (int n = 0; n < FFT_SIZE; n++) {
                REAL[n] = sample(samples, offset + n, floats) * WINDOW[n];
                IMAG[n] = 0f;
            }
            fft();
            analyze();
        }
        if (blocks > 0) bandsPacked = pack();

        stamp = millis();
    }

    /** In-place radix-2 complex FFT of {@link #REAL}/{@link #IMAG}, tables precomputed. */
    private static void fft() {
        for (int i = 0; i < FFT_SIZE; i++) {
            int j = BIT_REVERSE[i];
            if (j <= i) continue;
            float t = REAL[i];
            REAL[i] = REAL[j];
            REAL[j] = t;
            t = IMAG[i];
            IMAG[i] = IMAG[j];
            IMAG[j] = t;
        }
        for (int len = 2; len <= FFT_SIZE; len <<= 1) {
            int half = len >> 1;
            int step = FFT_SIZE / len;
            for (int i = 0; i < FFT_SIZE; i += len) {
                for (int k = 0; k < half; k++) {
                    int t = k * step;
                    float wr = TWIDDLE_COS[t];
                    float wi = TWIDDLE_SIN[t];
                    int a = i + k;
                    int b = a + half;
                    float xr = REAL[b] * wr - IMAG[b] * wi;
                    float xi = REAL[b] * wi + IMAG[b] * wr;
                    REAL[b] = REAL[a] - xr;
                    IMAG[b] = IMAG[a] - xi;
                    REAL[a] += xr;
                    IMAG[a] += xi;
                }
            }
        }
    }

    /** Band energies of the last FFT, dB-scaled and smoothed into {@link #BAND_SMOOTH}. */
    private static void analyze() {
        for (int b = 0; b < BANDS; b++) {
            float power = 0f;
            for (int k = BAND_START[b]; k < BAND_END[b]; k++) {
                power += REAL[k] * REAL[k] + IMAG[k] * IMAG[k];
            }
            float bandRms = (float) Math.sqrt(power) * BAND_NORM;
            float previous = BAND_SMOOTH[b] * BAND_FALL;
            BAND_SMOOTH[b] = Math.max(scale(bandRms), previous);
        }
    }

    private static long pack() {
        long packed = 0;
        for (int b = 0; b < BANDS; b++) {
            int quantized = Math.round(BAND_SMOOTH[b] * 255f);
            packed |= ((long) quantized) << (8 * b);
        }
        return packed;
    }

    /**
     * The 8 band levels, 0 to 1, into {@code out} (extra entries are zeroed).
     * One volatile read, no locks; all zero when no audio went through the chain lately.
     */
    public static void bands(float[] out) {
        long packed = millis() - stamp > STALE_MS ? 0L : bandsPacked;
        int known = Math.min(out.length, BANDS);
        for (int b = 0; b < known; b++) {
            out[b] = ((packed >>> (8 * b)) & 0xFF) / 255f;
        }
        for (int b = known; b < out.length; b++) {
            out[b] = 0f;
        }
    }

    /** @return The loudness of the music, 0 to 1, or -1 when no audio went through the chain lately. */
    public static float current() {
        if (millis() - stamp > STALE_MS) return -1f;
        return level;
    }

    /** From a loudness (RMS, 0 to 1 of full scale) to the 0..1 the lines use, spread over -54..0 dB. */
    static float scale(float rms) {
        if (rms <= 1e-6f) return 0f;
        float db = 20f * (float) Math.log10(rms);
        return Math.max(0f, Math.min(1f, (db + DB_FLOOR) / DB_FLOOR));
    }
}
