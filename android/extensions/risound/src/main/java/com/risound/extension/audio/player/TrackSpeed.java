package com.risound.extension.audio.player;

/**
 * The speed one track always plays at, kept by {@link TrackSpeeds}: one of the versions of the common choice
 * ({@link VersionSpeed}: normal, slowed, speed up), or an exact percent of the track's speed ("this one at 110 %").
 * The versions follow the percents chosen for all tracks; an exact percent is a choice of its own.
 */
public final class TrackSpeed {
    /** Exact speeds are kept in this range, the one the versions use too. */
    public static final int MIN_PERCENT = 50;
    public static final int MAX_PERCENT = 200;

    private static final String PERCENT_PREFIX = "p:";

    /** The version, or null for an exact percent. */
    private final VersionSpeed version;
    /** The exact percent; 100 for a version. */
    private final int percent;

    private TrackSpeed(VersionSpeed version, int percent) {
        this.version = version;
        this.percent = percent;
    }

    /** A version; null for no speed of its own. */
    public static TrackSpeed of(VersionSpeed version) {
        return version == null ? null : new TrackSpeed(version, 100);
    }

    /** An exact percent of the track's speed, kept between {@link #MIN_PERCENT} and {@link #MAX_PERCENT}. */
    public static TrackSpeed percent(int percent) {
        return new TrackSpeed(null, Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, percent)));
    }

    /** The speed stored under this text, or null if there is none or it is not known. */
    static TrackSpeed ofKey(String key) {
        if (key == null || key.isEmpty()) return null;
        if (key.startsWith(PERCENT_PREFIX)) {
            try {
                return percent(Integer.parseInt(key.substring(PERCENT_PREFIX.length())));
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        for (VersionSpeed speed : VersionSpeed.values()) if (speed.key.equals(key)) return of(speed);
        return null;
    }

    /** The text it is stored as. */
    String key() {
        return version != null ? version.key : PERCENT_PREFIX + percent;
    }

    /** The version, or null for an exact percent. */
    public VersionSpeed version() {
        return version;
    }

    /** The speed as a factor of the track's own. */
    public float factor() {
        return version != null ? TrackVersions.factorOf(version) : percent / 100f;
    }

    /** Whether it is the normal speed, so the track plays as it was made. */
    public boolean isNormal() {
        return version != null ? version == VersionSpeed.NORMAL : percent == 100;
    }

    /** The name in the app language. */
    public String label() {
        return version != null ? version.label() : percent + "%";
    }
}
