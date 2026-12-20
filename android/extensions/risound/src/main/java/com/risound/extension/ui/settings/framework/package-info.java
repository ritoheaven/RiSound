/**
 * The framework the settings screens are built on: the base classes of a screen, the row and card views, the factory
 * that makes them, and the search of the main screen.
 *
 * <p>User view: every settings screen is a list of cards of rows under a toolbar. This package is what they all share,
 * so a change here shows on every screen at once.
 *
 * <p>Entry points: none from Kotlin patches. {@code SettingsScreens} opens a screen by its id and
 * {@code SettingsLayout} says how the main screen groups the sections; {@code ReVancedSettingsActivity} (the parent
 * package) drives the screens through {@code SettingsScreen}.
 *
 * <p>Classes:
 * <ul>
 * <li>{@code SettingsScreen} - one screen; the Activity only shows it and passes on back, resume and results.
 * {@code ScrollingScreen} - a screen that is a list under a toolbar, and the one shared gate for the two data-reset
 * entrypoints; {@code SectionScreen} - a screen of rows under its own title, also read by the search off screen.</li>
 * <li>{@code SettingsUi} - the views the screens are made of (rows, sliders, buttons, the toolbar); every look is
 * taken from the SoundCloud resources by name. {@code SettingsPage} - the list of a screen: puts every run of
 * {@code CardItem}s into a {@code SettingsGroup} card. {@code SettingsGroup} - the card itself; {@code CardSurface}
 * - its surface.</li>
 * <li>{@code SettingRow} - one row (icon tile, title, summary, a value at the end), the base of {@code ActionRow} (a
 * row you tap) and {@code ToggleRow} (a row with a switch); {@code SubRows} - the options under a switch;
 * {@code GroupHeading} - the small accent title above a card.</li>
 * <li>{@code SettingsSearch} - the search of the main screen; {@code SearchResults} - what it shows under the field;
 * {@code SearchRecorder} - collects the rows while the screens are built off screen; {@code SearchGlyph} - the
 * magnifier and cross, drawn from lines. The matching engine is in {@code search}.</li>
 * <li>{@code SettingsIcons} - the icon of a row by a short key; {@code ScreenDecor} - the decoration the theme gives
 * the screens; {@code LogoMark} - the RiSound logo mark.</li>
 * <li>{@code SettingText} - cuts a description into a short summary and the full text (pure); {@code Numerals} -
 * counts with their words in the form Russian wants; {@code OwnPicture} - the rules of picking an own wallpaper file.
 * </li>
 * <li>{@code WhatsNewDialog} - the "What's New" dialog once per version.</li>
 * </ul>
 *
 * <p>Settings: read through {@code com.risound.extension.settings}; this package only lays them out.
 *
 * <p>Gotchas: {@code CardItem} is the marker that keeps a run of rows in one card - any other view ends the card.
 * {@code SettingRow} skips icons and help sheets while the search is only indexing. Texts go through
 * {@code shared.text.Lang.text} in Russian and English.
 */
package com.risound.extension.ui.settings.framework;
