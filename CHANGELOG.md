# RiSound — Release Notes

User-facing history of the Android RiSound mod for SoundCloud, from the published
**v3.7.5** (published patch release) through the proposed/unpublished **v3.7.6**.
This document covers the cumulative Android changes since the published v3.7.5
release; v3.7.6 is proposed/prepared and pending publication, and no intermediate
3.7.x release was published.

Every entry targets **SoundCloud 2026.12.04-release** (versionCode 384070), arm64,
Android 11 (API 30) and newer, patched package `com.risound.app`.

Versioning follows SemVer: `VERSION_CODE = MAJOR×10000 + MINOR×100 + PATCH`, and
the release manifest versionCode is `380000 + VERSION_CODE`. For `3.7.6` this gives `VERSION_CODE=30706` and manifest versionCode
`410706`. The version files (`android/version.properties`: MAJOR=3, MINOR=7, PATCH=6, VERSION_NAME=3.7.6, VERSION_CODE=30706), `VERSION_CODE` and the manifest are synchronized to 3.7.6 / 30706 / 410706; v3.7.6 is proposed/prepared and pending publication, and `android/gradle.properties` and `android/patches.json` carry the same version.

Verification evidence recorded for the published v3.7.5 release: the unit-test suites (`InstantFilePlaybackTest`, `CrossfadeOverlapTest`, `NextTrackPreloadTest`, and the ported review-change tests) form part of the passing v3.7.5 build pipeline, and the patch CLI completed successfully against the local SoundCloud 2026.12.04-release (versionCode 384070) APK; the previously recorded combined `test lint :patches:buildAndroid` evidence (235 actionable tasks) remains passing for that published release.

Device checks completed for this sync on Galaxy S25 (SM-S931B): equal-size/different-content SAF WAV imports passed; WatchFolder enabled with the Music path preserved across force-stop; the current 2×2 widget rendered cover, title and transport controls; the custom cover was set from a synthetic image then removed and reverted; test files and track were deleted and no matching RiSound/AndroidRuntime errors appeared. The previously published final signed APK was installed as an in-place update (`adb install -r`) on the Galaxy S25 (SM-S931B) without uninstalling the app or clearing its data. Device check for the Instant downloaded-file handoff: a downloaded track was started after the fix and remained in the PLAYING state; the filtered logcat check found no matching `InstantFilePlayback` runtime error. The v3.7.5 published release record is unchanged.

### Deferred — these must not be claimed as verified until a device check confirms them

1. **Crossfade** (smooth transition between tracks, Settings → RiSound → Playback, off by default): the previous track fades out and the next fades in over 2–12 s (6 s default), only on the player's volume and only when a track plays to the end; the handover uses the player's own position and unit tests pass (`CrossfadeOverlapTest`). A temporary S25 trial enabled it and played from Downloads; the media-session position later reset, but that does not prove a track change or audible overlap. There was no crossfade-specific log or reliable overlap measurement; playback UI updates prevented a safe UIAutomator read during the transition. Crossfade was restored to its original Off state. Device timing/parity remains unverified.
2. **Instant Playback**: the downloaded-file handoff now resolves the R8-renamed `Maybe` factories by shape (`InstantFilePlayback` locates the static one-argument `Maybe.just` factory and the deferred factory by the shape of the class hierarchy, so no obfuscated literal name is relied upon). The final patched APK was installed as an in-place update on the Galaxy S25 (SM-S931B); with a downloaded track the playback stayed in PLAYING and no `InstantFilePlayback` error appeared in the filtered logcat — the device check passed. The next-network pre-load ("Load the next track ahead" / `NextTrackPreload`, Wi-Fi after 8 s of the current track, mobile data within the last 90 s, Wi-Fi only / Never selectable) is ported and covered by `NextTrackPreloadTest`, but its timing has not been specifically verified on device — device check pending.
3. **Origin Island**: static review only. `OriginIslandPatch` mirrors SoundCloud's own media notification extras (cover, title, progress, template 8 mirroring the first three media actions with a template 2 fallback, and the paused-state copy) into the player notification, toggled under Settings → RiSound → Playback → "Origin Island (Vivo)" with AUTO = Vivo/iQOO only, On, Off, implemented by `OriginIslandBridge` and `VivoMusicCard`. No compatible Vivo/iQOO OriginOS SuperX device was run for this release, and there is no confirmed defect, so it does not block publication. A Vivo/iQOO device test is outstanding and tests will be updated after it.

**Scope note:** Desktop-only changes are excluded from the Android release notes
below. No commits have been created or staged by this document preparation.

## v3.7.5 — patch

### User-facing changes (cumulative since public v3.6.0)

- **Downloads**
  - Downloads pace API requests, respect Retry-After and answer caps.
  - Failed downloads are reported honestly — the download pill counts failures
    instead of showing everything as done. Tracks the server could not answer
    about (rate limit, network or server error) are shown as "could not be
    checked" and are not remembered; unavailable tracks are remembered for 12
    hours. Region-blocked tracks are reported as "unavailable", and Go+ or
    region-blocked tracks are explained in a window instead of being offered
    for download.
  - Playlists over 500 tracks: tracks added on the phone stay on the phone only;
    on first use RiSound explains this in a themed dialog with an optional
    "Do not show again".
  - DRM tracks: RiSound declines the file offer and says "protected by DRM".
    HLS tracks are assembled into one `.m4a` file per playlist, two tracks at a
    time; protected tracks removed from a playlist are undone in one go.

- **Library / playlists**
  - The library opens fully offline: playlists, albums, likes and followings are
    read from the phone's memory, with covers stored as files (covers also for
    downloaded and imported tracks, up to 150 MB); playlist tracks added on the
    phone survive SoundCloud's database cleanup.
  - The Downloads row of the Library opens without a subscription and shows both
    old and new Download screens with search/filter/sort; deleting downloads also
    clears protected tracks from SoundCloud's offline library in one pass.

- **Player**
  - "Load the next track ahead" is on by default: after 8 s on Wi-Fi, or in the
    last 90 s on mobile data; "Wi-Fi only" and "Never" are selectable. The next
    network track starts right away instead of waiting for the notification
    cover.
  - Track versions on the fly: Slowed (90–65 %, usual 85 %), Speed up (110–140 %,
    usual 125 %), Reverb, Bass Boost (weak/medium/strong), optional Pitch Lock,
    plus per-track fixed speeds saved in the backup (up to 500 tracks).
  - Sleep timer with "Fade out over the last 45 seconds" (on by default), two
    modes ("In time" / "At a time").
  - Play modes cycle repeat queue → repeat track → shuffle, incl. after autoplay /
    "Play next"; left-swipe "Next up" plays the track, long swipe saves the queue
    to the phone-only "Saved queue" playlist; pop-up comments can be hidden.
  - Smooth transition between tracks ("Crossfade", Settings → RiSound →
    Playback) is **off by default**: the previous track fades out, the next fades
    in over 2–12 s (6 s default). Unit tests pass; the S25 trial was inconclusive
    and the switch has been restored to Off (see open device checks below).

- **Library / search**
  - RiSound search on the Search tab (YouTube Music results with covers and album
    pages), "SoundCloud / RiSound" switch, import into the "Imported" playlist,
    search/sort over imported files (lossless filter, order by title/artist/album/
    year/bit rate, covers read from tags once in the background).
  - Settings search is forgiving: typos, word endings, wrong keyboard layouts,
    "hello"/"greeting", "background", "internet"/"VPN" — with a line saying which
    word matched; styled in the theme colours.

- **My Wave**
  - Own bottom-bar tab right after Home: dual pulsing ring visualizer, ring
    Play/Pause, tracks with per-track Download and "⋮" menus, three sources
    (SoundCloud, Last.fm, Deezer — at least one stays on), sources as colour
    chips, "Add all tracks to a playlist" / "Like all in the list" (likes one at a
    time, already-liked skipped, end shows "In likes: N of M"), seed from likes +
    tracks played ≥ 45 s (track switched off in the first 15 s rests 3 days and
    is not a seed), queue cleared of old manual/wave entries on start, six-track
    auto-fill without pauses.
  - The My Wave tab can be removed from the Bottom bar screen.

- **Widgets**
  - Adaptive widgets (1×2, 1×4, 2×2, 2×4) with live "Next up" queue and working
    like heart, plus the real widget-layout preview and premium visuals; widget
    hearts take the playing track's cover colour and update when the phone
    changes day/night look.

- **Themes & settings**
  - Real dark/light/system mode; premium settings design pass — own controls,
    one modal spec, preview base, wave hero, animated subrows, nested radii;
    palette-driven ink helpers for light mode.
  - Settings backup export/import via the system file picker (`risound-settings-*.json`),
    covering every setting but not sign-ins, tokens, keys or phone-bound data.
  - Telemetry is turned off.

- **Security / stability**
  - Broken system proxies no longer break every request; long tokens without a
    digit are masked; batched preferences are flushed to disk before restart;
    the update checker caps the GitHub answer; per-file caches drop stale
    entries; input streams are closed on every path; the "Not for me: don't
    recommend" list is stored locally and editable in Recommendations.

### Deferred — must not be claimed as verified until a device check confirms them

These changes are implemented and covered by unit tests; the remaining device checks are listed separately below and are not claimed as working:

1. **Crossfade** (smooth transition between tracks, Settings → RiSound → Playback, off by default): the previous track fades out and the next fades in over 2–12 s (6 s default), only on the player's volume and only when a track plays to the end; the handover uses the player's own position and unit tests pass (`CrossfadeOverlapTest`). A temporary S25 trial enabled it and played from Downloads; the media-session position later reset, but that does not prove a track change or audible overlap. There was no crossfade-specific log or reliable overlap measurement; playback UI updates prevented a safe UIAutomator read during the transition. Crossfade was restored to its original Off state. Device timing/parity remains unverified.
2. **Instant Playback**: the downloaded-file handoff finds the R8-renamed `Maybe` factories by shape (`InstantFilePlayback` resolves the static one-argument `Maybe.just` factory and the deferred factory by the shape of the class hierarchy, never by literal names). The final patched APK was installed as an in-place update on the Galaxy S25 (SM-S931B); a downloaded track started and remained in PLAYING with no matching `InstantFilePlayback` error in the filtered logcat — the device check passed. The separate next-network pre-load path ("Load the next track ahead" / `NextTrackPreload`: Wi-Fi after 8 s of the current track, mobile data within the last 90 s, Wi-Fi only / Never selectable) is ported and unit-tested (`NextTrackPreloadTest` covers the Wi-Fi-after-8-s / last-90-s mobile-data thresholds), but its timing has not been specifically verified on device — device check pending.
3. **Origin Island**: Vivo OriginOS SuperX island mirroring cover art, title and progress into the notification extras, with media action buttons mirrored from a template (template 8, falling back to template 2) and the paused-state copy behaviour; toggled under Settings → RiSound → Playback → "Origin Island (Vivo)" with AUTO = Vivo/iQOO only, On, Off. Static review only: no compatible Vivo/iQOO OriginOS SuperX device was tested for this release, and there is no confirmed defect, so it does not block publication — device validation outstanding, tests to update after a Vivo device test.

## v3.7.6 — patch

v3.7.5 is the published release. The proposed/unpublished v3.7.6 adds stability packet v3 on top of it; no new user features were introduced in this patch. The changes below are the user-visible effects of the stability packet (cumulative since the public v3.6.0 release).

### User-visible changes

- **Downloads & storage (ENOSPC):** the system's own `ENOSPC (No space left on device)` message is recognised for download and HLS write failures (`HlsDownloaderSpaceTest`); bounded caches (`BoundedFileMetadataCache`, `LocalTrackCache`) and capped logs (`BoundedLogFiles`; playback log kept for two days, detailed mod log at most 2 MB) keep repeated work and logging from exhausting storage.
- **Covers & import identity:** `CoverCommitGuard` commits a cover file only after verification; `LocalCovers` and `LocalFileIdentity` keep imported cover identities consistent across reinstalls.
- **Local/manual import and cache:** `ImportActivity`, `LocalTrackCache`, `LocalTrackLoader`, `WatchImportParts` and `LocalMusic` harden import so import files are staged safely and a killed process mid-copy cannot publish a partial import; damaged, foreign, newer or oversized import files are refused. Stale leftover parts are subject only to age-based cleanup (completion-time removal is not claimed); device behavior when a process is killed mid-copy during an import on Galaxy S25 (SM-S931B) remains unverified.
- **Watch folder:** the watched folder is followed across an A→B switch (`WatchFolder`, `WatchFolderJobs`; covered by `WatchFolderJobsTest` and `WatchImportPartsTest`); files imported earlier by hand with the same name and size are still not copied twice.
- **Player UI & widgets:** `PlayerSheet` adjustments plus adaptive widgets (`1×2`, `1×4`, `2×2`, `2×4`) and the `SquarePlayerWidget` are bounded by `WidgetRenderBudget`, `WidgetRenderRequests` and `WidgetViewDelivery`, with `WidgetLog` recording widget activity.
- **Lyrics & deferred UI work:** `DeferredUiWork` and `LyricsLayer` keep lyrics UI work off the main path as before.
- **Unit tests added by the packet:** `CoverCommitGuardTest`, `BoundedFileMetadataCacheTest`, `LocalFileIdentityTest`, `LocalTrackCacheTest`, `WatchFolderJobsTest`, `WatchImportPartsTest`, `DeferredUiWorkTest`, `WidgetLogTest`, `WidgetRenderBudgetTest`, `WidgetViewDeliveryTest`. The shared debug-library tests `BoundedLogFilesTest` and `LogFileTest` are also included in verification.

### Deferred — must not be claimed as verified until a device check confirms them

Checks already deferred for the published v3.7.5 release remain open:

1. **Crossfade** (smooth transition between tracks, Settings → RiSound → Playback, off by default): the previous track fades out and the next fades in over 2–12 s (6 s default), only on the player's volume and only when a track plays to the end; the handover uses the player's own position and unit tests pass (`CrossfadeOverlapTest`). A temporary S25 trial enabled it and played from Downloads; the media-session position later reset, but that does not prove a track change or audible overlap. There was no crossfade-specific log or reliable overlap measurement; playback UI updates prevented a safe UIAutomator read during the transition. Crossfade was restored to its original Off state. Device timing/parity remains unverified.
2. **Instant Playback**: the downloaded-file handoff now resolves the R8-renamed `Maybe` factories by shape (`InstantFilePlayback` locates the static one-argument `Maybe.just` factory and the deferred factory by the shape of the class hierarchy, so no obfuscated literal name is relied upon). The final patched APK was installed as an in-place update on the Galaxy S25 (SM-S931B); with a downloaded track the playback stayed in PLAYING and no `InstantFilePlayback` error appeared in the filtered logcat — the device check passed for the handoff. The next-network pre-load ("Load the next track ahead" / `NextTrackPreload`, Wi-Fi after 8 s of the current track, mobile data within the last 90 s, Wi-Fi only / Never selectable) is ported and covered by `NextTrackPreloadTest`, but its timing has not been specifically verified on device — device check pending.
3. **Origin Island**: static review only. `OriginIslandPatch` mirrors SoundCloud's own media notification extras (cover, title, progress, template 8 mirroring the first three media actions with a template 2 fallback, and the paused-state copy) into the player notification, toggled under Settings → RiSound → Playback → "Origin Island (Vivo)" with AUTO = Vivo/iQOO only, On, Off, implemented by `OriginIslandBridge` and `VivoMusicCard`. No compatible Vivo/iQOO OriginOS SuperX device was run for this release, and there is no confirmed defect, so it does not block publication. A Vivo/iQOO device test is outstanding and tests will be updated after it.

The following new checks are pending for the v3.7.6 stability packet release and are not verified on any device:

4. **UI** — adaptive widget resizing and `PlayerSheet` timing have no device timing or rendering check on Galaxy S25 (SM-S931B).
5. **ENOSPC** — system ENOSPC handling in downloads/HLS (`HlsDownloaderSpaceTest` detects the system ENOSPC message; `OwnPictureTest` covers `OwnPicture.isNoSpace` on an ENOSPC write failure) is unit-covered only; no device verification completed.
6. **Process-kill during import** — device behavior when a process is killed mid-copy during an import on Galaxy S25 (SM-S931B) remains unverified; import files are staged safely so partial/stale publication is prevented, with stale leftover parts limited to age-based cleanup (see **Local/manual import and cache**).
7. **WatchFolder A→B** — switching the watched folder while imports run (`WatchFolder`, `WatchFolderJobs`) has not been tested on a device.

**Scope note:** Desktop-only changes are excluded from the Android release notes below. No commits have been created or staged by this document preparation.
