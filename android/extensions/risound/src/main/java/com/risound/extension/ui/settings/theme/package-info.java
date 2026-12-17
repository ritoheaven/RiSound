/**
 * The custom theme editor and its widgets: choosing a colour, drawing a preview of the theme, and applying it.
 *
 * <p>User view: "Appearance" -> "Theme" opens the editor: the drawing of the app stays pinned on top, the mode and
 * the three colours scroll below (each opens a colour picker with ready-made colours and recent ones), and a bar at
 * the bottom offers "Reset"/"Undo" and "Apply".
 *
 * <p>Entry points: none from Kotlin patches. {@code CustomThemeScreen} is opened by {@code screens.AppearanceScreen}
 * and listed by {@code framework.SettingsScreens}.
 *
 * <p>Classes:
 * <ul>
 * <li>{@code CustomThemeScreen} - the editor itself; {@code ThemeApplyBar} - the pinned bottom bar;
 * {@code ThemeModeChips} - always dark / always light / as the phone; {@code ThemeColorTile} - one colour of the
 * theme; {@code ThemeEffectStrip} - the background animation; {@code ThemePreviewPair} - the pinned drawing, dark and
 * light side by side when the theme follows the phone; {@code ThemePreviewView} - one drawing of the app in a theme.
 * </li>
 * <li>{@code ColorPickerSheet} - the bottom sheet that picks one colour: the colour square ({@code HsvColorPicker}),
 * the ready colours ({@code ColorPreset}) and the recent ones ({@code RecentColours} through {@code SwatchGrid} of
 * {@code ThemeSwatch}). {@code ColorRole} - what each named colour of the theme is (where it sits, what it offers,
 * which part of the square suits it ({@code ColorRange})).</li>
 * <li>{@code ThemeSheet} - the themed bottom sheet all of these rise in; {@code ThemeDropdown} - the theme picker as a
 * drop-down.</li>
 * </ul>
 *
 * <p>Settings: the theme keys kept next to the theme feature, through {@code com.risound.extension.settings}.
 *
 * <p>Gotchas: the preview is drawn from the theme's colours on every change, so it can follow a finger on the picker;
 * the real screens read their colours once. {@code ColorRange} is pure geometry and is tested on the JVM.
 */
package com.risound.extension.ui.settings.theme;
