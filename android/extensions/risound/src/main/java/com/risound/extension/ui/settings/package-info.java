/**
 * The RiSound settings screens, split into subpackages by concern. The stored values and their keys live in
 * {@code com.risound.extension.settings}; almost every other package reads its switches there.
 *
 * <p>User view: an "RiSound" row at the top of SoundCloud's own settings opens its own settings activity with a
 * searchable main screen (groups Main, Music, Data, App) and one screen per section; the look follows the SoundCloud
 * resources and the chosen RiSound theme.
 *
 * <p>Entry points (Kotlin: {@code misc/settings/SettingsPatch.kt}, {@code local/ImportEntryPatch.kt}):
 * <ul>
 * <li>{@link SettingsEntry} - adds the "RiSound" row to SoundCloud's Compose settings list and the rows "Import files
 * from this phone" and "Transfer from Yandex Music, VK and YouTube Music" on "Import my music". It calls SoundCloud's
 * own row composable, so the rows look native.</li>
 * <li>{@link ReVancedSettingsActivity} - declared in the manifest by the patch; only a shell that shows the
 * {@code SettingsScreen} named by the intent.</li>
 * <li>{@code transfer.TransferTiles} - the tiles of Yandex Music, VK Music and YouTube Music among the apps of
 * SoundCloud's "Import from another app"; {@code screens.LanguageChoice} - the language row of SoundCloud's settings.
 * </li>
 * </ul>
 *
 * <p>The subtree:
 * <ul>
 * <li>{@code framework} - the screens' base classes, the row and card views, {@code SettingsUi}, the search of the main
 * screen, the layout registry and the shared text helpers.</li>
 * <li>{@code screens} - one class per section, the main screen, and small screen-only helpers.</li>
 * <li>{@code theme} - the custom theme editor and its widgets (colour picker, swatches, preview, apply bar).</li>
 * <li>{@code preview} - the live preview cards shown next to appearance settings.</li>
 * <li>{@code transfer} - the transfer from other services and the settings backup/restore file.</li>
 * <li>{@code rows} - row builders shared by screens and the link rows.</li>
 * <li>{@code storage} - the storage screen with its cache, usage and reset rows.</li>
 * <li>{@code equalizer} - the equalizer screen, panel, curve and preset thumbnails.</li>
 * <li>{@code stats} - the listening statistics screen and its bar chart.</li>
 * <li>{@code controls} - the pure-code Material 3 Expressive switch, checkbox and slider.</li>
 * <li>{@code search} - the pure-Java search engine behind the main screen's search.</li>
 * </ul>
 *
 * <p>Gotchas: saved keys must never change; users already have them. A section that is not listed in
 * {@code SettingsLayout} falls into the last group. Texts are written in Russian and English through
 * {@code shared.text.Lang.text}. Labels other packages quote ({@code region.RegionHintText}) must follow renames here.
 */
package com.risound.extension.ui.settings;
