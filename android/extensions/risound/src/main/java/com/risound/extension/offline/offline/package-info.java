/**
 * Offline behaviour: stored data first, downloaded files played from disk, retry on a flaky connection.
 *
 * <p>User view: playlists, albums, tracks, profiles and the Following list open at once from what is stored on the
 * phone and refresh quietly in the background; a track downloaded by RiSound plays from its file (no network, no
 * mobile data); a timeout while streaming is retried instead of showing "Track cannot be streamed".
 *
 * <p>Entry points (Kotlin side: {@code offline/*Patch.kt}):
 * <ul>
 * <li>{@code OfflineFirstPatch.isEnabled/syncInBackground/detachPlaylistSync/localTracksFirst/localUsersFirst} - the
 * three places where SoundCloud waited for the server (playlists of others, the 24 hour full sync, one missing
 * track) plus the track and user repositories.</li>
 * <li>{@code DownloadedPlaybackPatch.playableFilePath(Object track)} - the file (or media store row) to play, or null
 * to stream. It asks the download side through {@code media.Media.downloads()}.</li>
 * <li>{@code InstantFilePlayback.deferredPlaybackItem} - builds the playback item of a downloaded track wrapped so
 * it only runs once SoundCloud subscribes for playback (the same chain is also subscribed to for notification metadata,
 * where its playback item is discarded). It locates the deferred factory of the resolved io.reactivex.rxjava3.core.Maybe
 * API by what its argument takes and returns, proxies that functional argument and invokes the factory, so the shrunk
 * Supplier and MaybeDefer class names never appear here.</li>
 * <li>{@code InstantFilePlayback.deferredFactory} - the static one-argument factory of {@code Maybe} that creates the
 * deferred wrapper: a static method whose single parameter is a functional interface exposing a no-arg get(), returning a
 * Maybe. It is found by shape, never by a shrunk name.</li>
 * <li>{@code PlaybackRetryPatch.onPlaybackError(Object player, boolean connected)} - true when the error was handled by
 * a retry.</li>
 * <li>{@code PlaylistPreloader.setMyPlaylistOperations(Object)} - captures SoundCloud's playlist operations; the
 * preloader then saves titles and artwork links of every library playlist ahead of time (no audio).</li>
 * <li>{@code FollowingsCache.begin/wrap/beginStatuses/wrapStatuses} - remembers loaded pages of the Following screen
 * and answers from them when the network fails.</li>
 * </ul>
 *
 * <p>Settings: {@code offline_first} (default on), {@code playback_retry} (default on), {@code playlist_preload}
 * (default on), all in {@code settings.Settings}. Own preference files: {@code risound_followings},
 * {@code risound_playlist_preload}.
 *
 * <p>Gotchas: all these methods take {@code Object} and use reflection because SoundCloud's classes are obfuscated
 * and not on the compile path; never rename the patched ones. Playlist covers saved by the preloader are kept as files
 * by {@code download.local.core.LocalCovers}.
 */
package com.risound.extension.offline.offline;
