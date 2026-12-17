/**
 * The screens of the settings: the main screen with the search and the sections, one class per section, and the small
 * helpers only screens use.
 *
 * <p>User view: "RiSound" opens the main screen - a search field and the sections in groups (Navigation & Interface,
 * Local Music & Streaming, Network & Privacy, Data & Storage, About, Support, and a last quiet group); tapping a
 * section opens it. Each section is a list of rows under its own title.
 *
 * <p>Entry points: {@code LanguageChoice} is the language row of SoundCloud's own settings (Kotlin:
 * {@code misc/settings/SettingsPatch.kt}); {@code WaveScreenLauncher} opens the "My Wave" settings from the gear of
 * the "My Wave" tab ({@code recommendations.WavePage}). The rest are opened by {@code framework.SettingsScreens} and
 * listed by {@code framework.SettingsLayout}.
 *
 * <p>Classes: {@code MainScreen}; the section screens {@code AppearanceScreen}, {@code CustomThemeScreen},
 * {@code BottomBarScreen}, {@code PlaybackScreen}, {@code EqualizerScreen}, {@code MusicScreen},
 * {@code RecommendationsScreen}, {@code WaveScreen}, {@code StatsScreen}, {@code ScrobbleScreen},
 * {@code StorageScreen}, {@code NetworkScreen}, {@code AccountScreen}, {@code AdsScreen}, {@code PrivacyScreen},
 * {@code UpdatesScreen}, {@code SupportScreen}, {@code AboutScreen}, {@code DeveloperScreen},
 * {@code AppIconScreen}, {@code WidgetSettingsScreen}; helpers {@code LanguageChoice} (the language dialog shared
 * with SoundCloud's settings) and {@code WaveScreenLauncher}.
 *
 * <p>Settings: every screen reads and writes through {@code com.risound.extension.settings} (or the keys kept next to
 * its feature).
 *
 * <p>Gotchas: a screen that wants a row on the main screen must be listed in {@code framework.SettingsLayout}, or it
 * falls into the last group. {@code ID} is what the Activity is asked to open the section by; it must not change.
 */
package com.risound.extension.ui.settings.screens;
