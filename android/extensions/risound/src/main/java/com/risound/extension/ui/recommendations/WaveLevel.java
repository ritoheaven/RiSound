package com.risound.extension.ui.recommendations;

/**
 * The numbers behind the moving lines of the "My Wave" tab: the level {@code L} from 0 (quiet) to 1 (loud) and what it
 * does to the lines. No Android here, so tests can run it.
 */
final class WaveLevel {
    private WaveLevel() {
    }

    /**
     * What the level heads for. Paused: 0. Playing: the already dB-scaled loudness of the music with a faint drift, so a
     * steady tone still breathes; without a loudness ({@code signal < 0}) the preview's volume with the mockup's soft
     * shiver.
     *
     * @param signal  The loudness of the music, 0 to 1, or -1 when it is not known.
     * @param volume  The player's volume, 0 to 1, used by previews when the loudness is not known.
     * @param seconds A clock for the drift.
     */
    static float target(boolean playing, float signal, float volume, double seconds) {
        if (!playing) return 0f;
        if (signal < 0f) {
            return clamp(volume * (float) (0.72 + 0.18 * Math.sin(1.7 * seconds) + 0.1 * Math.sin(0.6 * seconds + 1)));
        }
        return clamp((float) (0.05 + 0.85 * signal + 0.04 * Math.sin(1.7 * seconds)));
    }

    /** The gentle breathing of the whole shape while there is no music to show. */
    static float idle(double seconds) {
        return clamp((float) (0.10 + 0.05 * Math.sin(1.3 * seconds) + 0.02 * Math.sin(0.53 * seconds + 1)));
    }

    /** The gentle breathing of one ray while there is no music to show. */
    static float idleRay(int ray, float phase) {
        return clamp((float) (0.10 + 0.06 * Math.sin(phase * 0.8 + ray * 0.35)));
    }

    /** One step of the level towards its target: faster up than down. */
    static float follow(float level, float target, float seconds) {
        float rate = target > level ? 3.5f : 2f;
        return level + (target - level) * (1f - (float) Math.exp(-seconds * rate));
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
