/**
 * The playback engine: equalizer, the running sleep timer, play mode, stream cache, mixing with other apps, notification
 * cover, the transition between tracks, loading the next track ahead, comments and the hooks SoundCloud's player calls.
 * The player's windows and views are in {@code player.ui}; its listening statistics are in {@code audio.stats}; the
 * software filters are in {@code player.dsp}.
 *
 * <p>User view: an equalizer with presets and preamp; a sleep timer in the player's menu ("in 30 minutes" or "at 23:30");
 * a repeat/shuffle button in the media notification; a stream cache with a size chosen by the user; "mix with other
 * apps" (play without audio focus); the right cover in the notification; RiSound in the music card of vivo OriginOS; a
 * track that ends fades out and the next fades in; the next streamed track is fetched whole while the current one plays;
 * no pop-up comments.
 *
 * <p>Entry points (Kotlin: {@code player/*Patch.kt}; {@code SleepTimerScheduler} is hooked from
 * {@code download/DownloadTrackPatch.kt} through {@code ui.SleepTimer}):
 * <ul>
 * <li>{@code SoftEqualizer.withProcessor} puts {@code SoftEqualizerProcessor} first in the audio chain of the player: the
 * equalizer and the preamp are shaped in software (filters in {@code player/dsp}), {@code SoftEqualizer.publish} hands it
 * new settings; {@code AudioEqualizer.onAudioSession(int)} is kept empty; {@code stats.ListeningStats.onPlaybackItem/onPlayerState};
 * {@code MixWithOtherApps.skipAudioFocus(Object)}; {@code StreamCache.beforeOpen/customSize/hasCustomSize};
 * {@code DrmLicenseGuard.restorable(byte[])/storeLosesLicences()} (player/DrmLicenseGuardPatch.kt): an encrypted track whose
 * saved licence is gone from the phone's DRM store plays with a new licence instead of pausing itself.</li>
 * <li>{@code PlayModeButton.setQueueManager/queueManager/cycle}; the manifest receivers
 * {@code PlayModeReceiver} and {@code VivoMusicCardReceiver} (names written by the patches).</li>
 * <li>{@code NotificationArtwork.imageProviderPackage/style/remember}; {@code ui.SleepTimer.onTrackMenu/setMenuConsumer};
 * {@code ui.PlayerSheet.onSheetState}; {@code ui.PlayerArtworkLayers.created/round/skipSlide/square}.</li>
 * <li>{@code PlaybackEvents.onPlay/onProgress} (player/TrackTransitionsPatch.kt), handed on to {@code Crossfade} and
 * {@code NextTrackPreload}; {@code PlayerComments.setPlayerSettings/showPopups} (player/PlayerCommentsPatch.kt).</li>
 * <li>Screen hook (no patch): {@code VivoMusicCard.onActivityResumed}.</li>
 * <li>Versions of a track: {@code TrackVersions} (the choice: {@code VersionSpeed}, reverb and bass as {@code VersionStrength}),
 * {@code SlowedPlayback} sets the speed (pitch follows) on the Media3 player, {@code SoftEqualizerProcessor} (in the audio
 * chain of the player, filters in {@code player/dsp}) shapes the equalizer, the preamp, the bass boost and the reverb in
 * software ({@code AudioEqualizer.onVersionsChanged}, {@code SoftEqualizer.publish}); the round buttons of the top row of
 * the full player (versions, "Not for me") and their small window are {@code ui.VersionsButton} and {@code ui.VersionsPopup}.
 * "Not for me" also stands in the media notification and the lock screen as a custom action of {@code PlayModeButton}
 * ({@code DISLIKE_ACTION}, {@code PlayModeReceiver} for Android 12L and older) and in the 2 x 2 widget; the work is
 * {@code wave.DislikeAction}.</li>
 * </ul>
 *
 * <p>Main classes: sound - {@code AudioEqualizer}, {@code SoftEqualizer}, {@code SoftEqualizerProcessor}, {@code GraphicCurve},
 * {@code UserPresetStore}, {@code dsp.EqualizerChoice}; timer - {@code SleepTimerScheduler} (the running timer),
 * {@code SleepFade}, {@code TimerFormat} (the window and its two modes are {@code ui.SleepTimerDialog}, {@code ui.TimerMode});
 * queue - {@code PlayQueueApi} (the one place that knows the obfuscated queue methods), {@code PlayMode}, {@code PlayModeButton},
 * {@code PlayNext}; focus - {@code MixWithOtherApps}, {@code CallWatcher}; vivo - {@code VivoMusicCard},
 * {@code VivoPlayerList}, {@code VivoMusicCardReceiver}; transitions - {@code PlaybackEvents}, {@code Crossfade},
 * {@code NextTrackPreload} (the copies themselves are {@code download.download.PrefetchedTracks}); comments -
 * {@code PlayerComments}; cover and playback state - {@code NotificationArtwork}, {@code CurrentPlayState}, {@code MediaKeys},
 * {@code AudioLevel}; foreground - {@code MediaForegroundGuard}.
 *
 * <p>Settings: keys live next to the feature - {@code equalizer_enabled/levels/preamp/choice/user_presets}
 * ({@code AudioEqualizer}), {@code fx_speed}, {@code fx_reverb}, {@code fx_bass}, {@code fx_speedup_percent}
 * ({@code TrackVersions}); in {@code settings.Settings}: {@code mix_with_other_apps}, {@code stream_cache_size},
 * {@code stream_cache_days}, {@code smooth_player_collapse}, {@code crossfade}, {@code crossfade_seconds},
 * {@code slowed_percent}, {@code preload_next}, {@code hide_player_comments}. Own preference files:
 * {@code risound_sleep_timer} (the timer), {@code risound_listening_stats} (in {@code audio.stats}).
 *
 * <p>Gotchas: SoundCloud's queue manager and player classes are reached by reflection under their short obfuscated
 * names, so a SoundCloud update can break {@code PlayQueueApi}; fix it there only. With "mix with other apps" on,
 * {@code CallWatcher} must pause the music for phone calls. {@code VivoMusicCard} needs WRITE_SECURE_SETTINGS (granted
 * once over adb) and only touches the vivo player's own whitelist.
 */
package com.risound.extension.audio.player;
