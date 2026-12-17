/**
 * The windows and views of the player: the bottom sheet and its slide, the status bar icons over it, the layers of the
 * artwork, the versions and speed windows, the sleep timer window, the press highlight of the mini player and the swipe
 * of a queue row. The playback engine they draw and drive is {@code audio.player}; this package may use it, and it must
 * not be needed by it.
 *
 * <p>User view: a player sheet that does not stutter when pulled down; status bar icons that turn dark over a light
 * cover; the round buttons of the top row of the full player (versions, "Not for me") and the small window of the
 * versions; "Set up playback…" in the menu of a track; the sleep timer in the player's menu ("in 30 minutes" or "at
 * 23:30"); the round press highlight of the follow and like buttons of the mini player; a swipe on a queue row that puts
 * the track next or saves the queue.
 *
 * <p>Entry points (Kotlin: {@code player/SmoothSheetPatch.kt}, {@code player/QueueSwipePatch.kt},
 * {@code download/DownloadTrackPatch.kt}, plus the screen hook of {@code update.UpdateChecker}):
 * {@code PlayerSheet.onSheetState}, {@code PlayerArtworkLayers.created/round/square/skipSlide},
 * {@code PlayerStatusBar} through the sheet, {@code VersionsButton.attach}, {@code QueueSwipe.onBind},
 * {@code SleepTimer.onTrackMenu/setMenuConsumer}, {@code TrackSpeedPanel.addTrackMenuRow},
 * {@code MiniPlayerRipple.onActivityResumed}.
 *
 * <p>Main classes: sheet - {@code PlayerSheet}, {@code PlayerStatusBar}, {@code PlayerArtworkLayers}; speed and versions -
 * {@code VersionsButton}, {@code VersionsPopup}, {@code PopupParts}, {@code TrackSpeedPanel}; sleep timer -
 * {@code SleepTimer} (the menu row), {@code SleepTimerDialog} (the window), {@code TimerMode} with {@code InTimeMode} and
 * {@code AtClockMode}, {@code TimerWheel}; elsewhere - {@code MiniPlayerRipple}, {@code QueueSwipe}.
 *
 * <p>Settings: read through {@code settings.Settings} ({@code smooth_player_collapse}, the player button switches of
 * {@code settings.BoolSettings}, {@code cover_double_tap}, {@code cover_long_press}); the sleep timer keeps its own
 * {@code risound_sleep_timer} preferences through {@code player.SleepTimerScheduler}.
 *
 * <p>Gotchas: the slide is per frame, so nothing here may build views or read files while {@code PlayerSheet.isBusy()};
 * the sheet's state constants are those of the material BottomSheetBehavior.
 */
package com.risound.extension.audio.player.ui;
