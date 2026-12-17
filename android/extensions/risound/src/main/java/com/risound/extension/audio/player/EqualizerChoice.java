package com.risound.extension.audio.player;

/**
 * What the band levels of the equalizer came from, as the player's side reads it: {@code "p:<id>"} for a built-in
 * preset, {@code "u:<name>"} for one of the user's presets, and an empty text for the user's own levels. The forms and
 * their reading are kept in {@link com.risound.extension.ui.settings.EqualizerChoice}, the one place that owns them.
 */
final class EqualizerChoice {
    static final String BUILT_IN_PREFIX = com.risound.extension.ui.settings.EqualizerChoice.BUILT_IN_PREFIX;

    private EqualizerChoice() {
    }

    /** The choice for one of the user's presets. */
    static String userPreset(String name) {
        return com.risound.extension.ui.settings.EqualizerChoice.user(name).toStored();
    }

    /** Whether the choice is this user preset. */
    static boolean isUserPreset(String choice, String name) {
        return com.risound.extension.ui.settings.EqualizerChoice.parse(choice)
                .equals(com.risound.extension.ui.settings.EqualizerChoice.user(name));
    }
}
