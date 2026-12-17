/**
 * The storage screen and the pieces that count, show and clear what the app keeps on the phone.
 *
 * <p>User view: "Storage" shows the space downloads, the stream cache and the saved lyrics take, a bar with the
 * legend, the folder of the downloads, and the rows that find, clean or remove them; "Reset data" clears SoundCloud's
 * data without losing the login or the RiSound settings.
 *
 * <p>Entry points: none from Kotlin patches. {@code StorageScreen} is opened by {@code framework.SettingsScreens},
 * listed by {@code framework.SettingsLayout} and reached from {@code SettingsEntry}.
 *
 * <p>Classes: {@code StorageScreen} (downloads: space, folder, finding, cleaning, removing), {@code CacheRows} (size,
 * age and clear of the caches), {@code CacheSize} (the space the caches take, counted at most once a minute),
 * {@code StorageUsage} (the card at the top: the bar and the legend), {@code UsageBar} (the rounded bar cut into
 * coloured parts), {@code MediaDeleteConsent} (Android's own confirmation for deleting files), {@code DataReset}
 * (clears the app data but keeps logins, settings and imports).
 *
 * <p>Settings: the download and cache keys through {@code com.risound.extension.settings}.
 *
 * <p>Gotchas: counting the files is slow, so sizes are counted in the background and cached; {@code DataReset} must
 * keep the RiSound preference files and the Android account, or the user loses their login.
 */
package com.risound.extension.ui.settings.storage;
