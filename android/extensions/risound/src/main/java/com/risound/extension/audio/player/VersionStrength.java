package com.risound.extension.audio.player;

import static com.risound.extension.system.shared.text.Lang.text;

/**
 * How strong the reverb or the bass boost of a version of a track is: off, weak, medium, strong. The numbers are the
 * ones Android's effects take. Used by {@link TrackVersions} and the software effects of the player ({@code player/dsp}).
 */
public enum VersionStrength {
    OFF("off", "Выкл", "Off"),
    LOW("low", "Слабо", "Weak"),
    MID("mid", "Средне", "Medium"),
    HIGH("high", "Сильно", "Strong");

    /** What is stored in the setting. */
    public final String key;
    private final String russian, english;

    VersionStrength(String key, String russian, String english) {
        this.key = key;
        this.russian = russian;
        this.english = english;
    }

    public String label() {
        return text(russian, english);
    }

    public boolean isOn() {
        return this != OFF;
    }

    /** The gain of the bass shelf in decibels: 4, 7 and 10 for the three strengths. */
    public float bassShelfDb() {
        return this == OFF ? 0f : this == LOW ? 4f : this == MID ? 7f : 10f;
    }

    /** The strength stored under the key; off for a key that is not known. */
    public static VersionStrength of(String key) {
        for (VersionStrength strength : values()) if (strength.key.equals(key)) return strength;
        return OFF;
    }
}
