/**
 * Recommendations UI: the "My Wave" tab page and the views it is drawn from, and the Feed reposts switch.
 *
 * <p>User view: the bottom bar's "My Wave" tab shows the wave's tracks with their covers, the moving lines with the
 * play button, the source chips and the menu of the whole list; the Feed shows only the posts of the artists
 * themselves when the reposts are hidden.
 *
 * <p>The wave itself - the queue, the taste memory, the dislikes, the sources and the recommendation filters - is in
 * {@code com.risound.extension.wave}. This package only draws it and opens its screens.
 *
 * <p>Main classes: {@code WavePage} (a fragment of the bottom bar's "My Wave" tab,
 * {@code navbar.WaveNavigationTarget}): {@code WaveLines} draws the moving lines with the button ({@code WaveLevel} is
 * the numbers behind them), {@code WaveChip} is a source chip, {@code WaveIconButton} is a round button of the tab,
 * {@code WaveMenu} is the menu of its "⋮", {@code WaveCovers} loads the small covers, {@code TrackMenuLauncher} opens
 * SoundCloud's own track menu for a track of the wave. {@code StreamReposts} hides reposts in the Feed (called from
 * {@code recommendations/StreamRepostsPatch.kt}).
 *
 * <p>The settings screens are {@code settings.WaveScreen} and {@code settings.RecommendationsScreen}.
 */
package com.risound.extension.ui.recommendations;
