/**
 * My Wave: the wave queue, the taste memory, the dislikes, the sources and the recommendation filters.
 *
 * <p>User view: the bottom bar's "My Wave" tab plays an endless wave built from what the user likes and plays
 * (SoundCloud related, Last.fm, Deezer; names only, no account, matched back to SoundCloud tracks); re-uploads of the
 * same song and tracks marked "Not for me" disappear from the home screen and autoplay.
 *
 * <p>Entry points:
 * <ul>
 * <li>{@code MyWave.start/onTrackChanged} - the wave, called by the page and by {@code player.PlaybackEvents}.</li>
 * <li>{@code WaveMemory.onTrackStarted/onProgress/onListen} - the taste memory, called by {@code stats.ListeningStats}
 * and {@code player.PlaybackEvents}.</li>
 * <li>{@code DislikeAction.run} - the broken-heart button of the player, the notification and the widget.</li>
 * <li>{@code AutoplayQueue.setQueueManager/removeUpcomingRecommendations} and
 * {@code DuplicateFilter.filterAutoplay/filterHomeViews/filterSectionEntities} - called by
 * {@code recommendations/DuplicateFilterPatch.kt}; {@code DuplicateFilter.filterSystemPlaylist} is called by
 * {@code local.LocalAdditions}.</li>
 * <li>{@code TrackDislikes.addTrackMenuRow(Dialog, Object trackUrn)} - the "Not for me" row; called from the
 * track-menu hook in {@code download/DownloadTrackPatch.java}. {@code isDisliked} is used by the filters.</li>
 * </ul>
 *
 * <p>Main classes: wave - {@code MyWave} (start, stop, refill when four tracks are left), {@code WaveBuilder} (taste,
 * sources, matching to SoundCloud), {@code WaveMixer} (order and the never-again rules), {@code WaveSource}
 * (SoundCloud related / Last.fm / Deezer, ticked in the settings), {@code DeezerApi}, {@code LastFm},
 * {@code WaveSession} (the last wave kept on the phone), {@code WaveBatch} (the plain rules of the actions on the
 * whole list), {@code WaveLikes} (like all in the list); memory - {@code WaveMemory}/{@code WaveLedger} (skipped and
 * heard tracks, fed by {@code stats.ListeningStats} also when the statistics are off; the hooks never wait for the
 * disk: {@code WaveLearner} holds the track lengths and the verdicts, a background thread loads and fills the
 * ledger), {@code ListenVerdict} (under 15 s skipped, 45 s or most of the track heard, judged by the real length of
 * the track); dislikes - {@code TrackDislikes}, {@code DislikeStore}, {@code DislikeTitles}, {@code DislikeMenuRow},
 * {@code DislikeAction}; names - {@code SongNames}; filters - {@code DuplicatePass} (one pass over a list),
 * {@code SongKeys}/{@code SongFingerprint}/{@code SongRef} (what makes two titles the same song), {@code KnownTracks},
 * {@code TrackItems}, {@code SystemPlaylistTitles}, {@code AutoplayQueue} (SoundCloud's queue as autoplay sees it),
 * {@code DuplicateFilter} (the injection points), {@code TrackUrn} (both urn kinds as one).
 *
 * <p>The page that shows it all is {@code ui.recommendations.WavePage}; the settings are {@code settings.WaveScreen}
 * and {@code settings.RecommendationsScreen}.
 *
 * <p>Settings: {@code duplicate_filter} and {@code merge_edited_versions} ({@code settings.Settings}),
 * {@code dislikes_enabled} ({@code TrackDislikes.ENABLED}, default on), {@code wave_src_soundcloud/lastfm/deezer}
 * ({@code WaveSource}). Preference files: {@code risound_dislikes}, {@code risound_dislike_songs},
 * {@code risound_wave_session}, {@code risound_wave}. The dislikes and the wave memory are kept per SoundCloud
 * account, under keys of {@code system.login.AccountStore} ({@code <account>/<key>}).
 *
 * <p>Gotchas: dislikes never touch likes, playlists or search. My Wave sends only names to Last.fm; all {@code LastFm}
 * calls block, run them off the main thread. This package must not import {@code com.risound.extension.ui}: the views
 * are on top of it, not under it.
 */
package com.risound.extension.wave;
