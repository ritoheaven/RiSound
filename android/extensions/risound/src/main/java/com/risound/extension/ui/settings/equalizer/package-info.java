/**
 * The equalizer of the settings: the screen, the panel of presets, the curve that is dragged and the small preset
 * thumbnails.
 *
 * <p>User view: "Playback" -> "Equalizer" opens the ten bands of the software equalizer with a preamp, a list of
 * presets (shipped and the user's own) and a curve with a handle per band; a handle is dragged up and down, and a new
 * preset morphs the curve into its shape.
 *
 * <p>Entry points: none from Kotlin patches. {@code EqualizerScreen} is opened by {@code framework.SettingsScreens}
 * and listed by {@code framework.SettingsLayout}.
 *
 * <p>Classes: {@code EqualizerScreen} (the section of rows), {@code EqualizerPanel} (presets over the curve, the
 * user's own presets in the same list), {@code EqualizerGraph} (the curve view), {@code CurveThumbnail} (a small
 * picture of a preset's curve for the list).
 *
 * <p>Settings: the equalizer keys kept next to the feature, and the player's software equalizer
 * ({@code audio.player.AudioEqualizer}).
 *
 * <p>Gotchas: the bands are applied in software by the player; this package only edits the values.
 */
package com.risound.extension.ui.settings.equalizer;
