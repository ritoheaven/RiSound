/**
 * The pure-code Material 3 Expressive controls the settings draw themselves: a switch, a checkbox and a slider.
 *
 * <p>User view: the switches, ticks and sliders of the settings have the expressive look (thick track, capsule thumb,
 * spring animation) without Material Components: SoundCloud's own resources are used where they exist.
 *
 * <p>Entry points: none from Kotlin patches. Made by {@code framework.SettingsUi}.
 *
 * <p>Classes: {@code M3ExpressiveSwitch}, {@code M3ExpressiveCheckBox}, {@code M3ExpressiveSlider}.
 *
 * <p>Settings: none.
 *
 * <p>Gotchas: these are plain {@code View}s drawn by hand - no XML, no Compose, no Material dependency - so they must
 * stay crash-free without any theme attribute Material might provide.
 */
package com.risound.extension.ui.settings.controls;
