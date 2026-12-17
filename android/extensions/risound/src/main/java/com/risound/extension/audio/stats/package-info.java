/**
 * Listening statistics, kept only on this phone: the time listened and the plays, by track and artist, the bars of the
 * chart by day, month or year, the year in review, and the titles found for the tracks. The player reports the listens
 * through the hooks of {@code ListeningStats}; the windows that show them are the settings screen's
 * ({@code ui.settings.stats.StatsScreen}, {@code StatsChart}) and the review cards here.
 *
 * <p>User view: a "Listening statistics" section in the settings with the time listened, the top tracks and artists,
 * a bar chart and a year in review card that can be shared as a picture.
 *
 * <p>Entry points: {@code ListeningStats.onPlaybackItem/onPlayerState} (Kotlin: {@code player/ListeningStatsPatch.kt});
 * {@code ReviewDialogs} from the statistics screen; {@code TrackTitleResolver.storedTitles/fetchTracks} from My Wave
 * ({@code ui.recommendations.WavePage}) and {@code player.SlowedPlayback}.
 *
 * <p>Main classes: {@code ListeningStats} (the hooks, the summary, the review), {@code ListenSession} (the listen in
 * progress), {@code ListenRecord} (one listen, the line format of the history), {@code HistoryFile} (the history file),
 * {@code ListenBuckets} (the bars of the chart), {@code TrackTitleResolver} (title and artist of a track),
 * {@code YearReview} (the counting of a year or any period), {@code ReviewCard}/{@code ReviewDialogs}/{@code ReviewShare}
 * (the card drawn into a picture, its window and its sharing).
 *
 * <p>Storage: the preferences file {@code risound_listening_stats} (the switch and the listen in progress) and the
 * history file {@code arsound/listening.tsv}, one listen per line. The line format is a file format already on
 * phones: it must not change.
 *
 * <p>Gotchas: the hooks run on the player thread, so the session is guarded by {@code ListeningStats} itself and no file
 * is read there; a damaged line of the history must never hide the rest; with the statistics off the listen is still
 * followed for My Wave, only the history is not kept.
 */
package com.risound.extension.audio.stats;
