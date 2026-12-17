/**
 * The listening statistics of the settings: what was listened to and for how long, kept on this phone only.
 *
 * <p>User view: the "Statistics" section shows three cards - the totals with a bar chart of the time by day, month
 * or year, the top tracks and the top artists - each top a ranked list whose thin bar shows the plays against the
 * most played.
 *
 * <p>Entry points: none from Kotlin patches. {@code StatsScreen} is opened by {@code framework.SettingsScreens} and
 * listed by {@code framework.SettingsLayout}.
 *
 * <p>Classes: {@code StatsScreen} (the section and its cards), {@code StatsChart} (the bar chart; the line above the
 * bars names the bar under the finger, the last one until it is touched).
 *
 * <p>Settings: none; the numbers come from {@code com.risound.extension.audio.stats}.
 *
 * <p>Gotchas: the statistics never leave the phone.
 */
package com.risound.extension.ui.settings.stats;
