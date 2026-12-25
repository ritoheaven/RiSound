# Upstream Sync (Arsound)

Record of the selective upstream review behind the post-sync release, kept so a later
session does not redo the comparison or mistake reviewed decisions for a merge.

## Status

- **SoundCloud target:** `2026.12.04-release`, versionCode `384070` (the local APK).
  Upstream's `384071` was rejected: the local APK is `384070`.
- **Android minimum:** API 30 (Android 11); `minSdk = 30` in the extension modules.
- **RiSound version:** proposed release `3.7.5` (patch); `version.properties`,
  `gradle.properties`, and `patches.json` are synchronized. See [VERSIONING.md](VERSIONING.md).

## Review range

- Baseline: Arsound `1.3.6`, commit `82281b10625107baa01ee5e31bcac70919c25a29`.
- Reviewed through: Arsound `1.4.1`, commit `b12095ee260ec535e2bb70dbdd109ab38febe7a6`.
- 65 non-merge commits reviewed.

## Commit reconciliation

Every commit in the range, reconciled against the current working tree. Statuses:

- **PORT** — the upstream change is applied to the local tree.
- **ADAPT** — applied with local differences; skipped subparts are named.
- **ALREADY FIXED** — the local tree already had an equivalent fix; no upstream code taken.
- **SUPERSEDED** — the upstream change targets code or metadata that RiSound replaced.
- **SKIP** — intentionally not ported (feature absent, or out of scope).
- **REVIEW** — applicable work is not proven complete; it needs a decision.

| Commit | Change | Status | Evidence |
|---|---|---|---|
| `498fd255` | Downloads: monotonic API pacing, Retry-After and answer caps | PORT | `DownloadPlaylistPatch`, `DownloadTrackPatch` carry the change. |
| `50a01cfe` | Downloads: keep file records and part files honest | ADAPT | `EarlierDownloadNames`, `TreeFolder` ported; `OwnDownloadService` absent locally. |
| `1c0ed96b` | Covers and tags: cap decoding, fix code-point truncation | ADAPT | `CoverImages`, `CoverFiles`, `WidgetImages` ported; `FileTags`, `PlaylistMultiSelect` absent. |
| `82d3e015` | Local lists: serialise order flushes, no main-thread file reads | PORT | `ManualOrder`, `PlaylistTracks` ported; `DailyLikeQueue` already equivalent. |
| `cde01cc7` | Sleep timer: read stored values of a foreign type safely | PORT | `SleepTimerDialog` matches. |
| `93d98331` | Search: harden JSON, YouTube and cipher parsing | ADAPT | `PlayerCipher.unquoteJsString` now decodes escapes in one pass; `PlayerCipherTest` covers escaped backslashes and JSON escapes. Other subparts were already fixed or remain outside scope. |
| `be940234` | Batched preferences: hand out copies, add a change version | PORT | `BatchedPreferences` matches. |
| `8e50a8d4` | Offline: an absent network is not Wi-Fi time | PORT | `NativeOffline` matches. |
| `8c11c75a` | Accounts: flush off the main thread before the restart | ADAPT | `AccountSwitch.restart` flushes settings and batched preferences on a worker before posting the activity restart. Device switching was not tested. |
| `799a6417` | Lyrics: close the input tensor, count a `.part` in free space | SKIP | Transcription files absent locally. |
| `85c5cc8b` | Update: cap the GitHub answer | PORT | `UpdateChecker` matches. |
| `c19fb2a3` | Accounts: batched preferences reach disk before restart | ADAPT | `BatchedPreferences.flushAllNow` is called by `AccountSwitch` before restart. |
| `ca7c3ac0` | Theme: batched preferences reach disk before restart | PORT | `RiSoundTheme` restart calls `BatchedPreferences.flushAllNow`. |
| `c9344660` | Network: a broken system proxy no longer breaks every request | PORT | `NetworkPatch`, `SanitizingProxySelector` and its test ported; `UpdateChecker` hook. |
| `757b1134` | Player: keep music across automatic track changes (Android 15-17) | PORT | `AudioFocusGuard` and test added; `MixWithOtherApps` and the patch ported. |
| `f85a4f38` | Player: screen recorders can capture the music | SKIP | Audio-capture patch absent; not ported. |
| `5e24cf11` | Crossfade: hand over by the player's own position | REVIEW | Local handoff tests pass, but upstream parity and real-player timing remain unverified; parity is explicitly deferred rather than guessed. |
| `d1df995c` | Autoplay: try up to four other seeds before giving up | SKIP | `AutoplayQueue` unchanged; retry chain and test absent. |
| `a38d1d7e` | Downloads: build the playback item only when it plays | REVIEW | `InstantFilePlayback` now wraps the item factory in RxJava `MaybeDefer`; source compiles, but patch application and device playback remain unverified. |
| `e7885aff` | Launcher: icon switch re-enables the diagnostics screen | SKIP | Branding/launcher path not ported; `LauncherSwitchPlan` absent. |
| `ae07baca` | Sign-in: help, stages and logs | ADAPT | `SignInEnvironmentSection` ported; `SignInHelp`, `SignInStages` and the patch absent. |
| `14b54663` | README: where the logs are, diagnostics after a crash | SUPERSEDED | RiSound maintains its own README; the upstream text does not apply. |
| `ec0d1a41` | Error reports: consent, queue, sender, crash reports | SKIP | Upload/error-report feature not ported; report classes absent. |
| `e365a011` | Player, network and reports bundle | ADAPT | Ported: `SecretRedactor`, `DownloadTrackPatch`, `ManualOrder`, `NetworkPatch`, `CrossfadeOverlap`, `NextTrackPreload`, `MixWithOtherAppsPatch`. Skipped: reports, `HlsStartPreload`, `LikeDateOrder`, `TrackSwipe`. |
| `52c47d56` | Release Arsound 1.4.0 | SUPERSEDED | RiSound has its own versioning; no upstream release metadata taken. |
| `b0375f25` | Activity logs: account mask refresh, capped parts | SKIP | Report/uptime log pipeline absent. |
| `dbd32aae` | Reports, patches and network fixes | SKIP | Report/uptime files absent; `RegionHint`/`CloudFront` subparts are not claimed. |
| `3f4c7cd1` | Review fixes: bounded lyrics body, download refresh, recount, hex check, connections | ADAPT | `GmsCoreSupport`, `Requester`, `DownloadProgress`, `DownloadsScreen` ported; `TextColour` absent. |
| `af5064ec` | Review fixes 2: bounded maps, main-thread rules, guarded reads | ADAPT | `SharedArtwork`, `NextTrackPreload`, `TrackTitleResolver`, `CoverDownloader` ported; `Masks`, `LyricsAi`, `LyricsFileImport`, `ResumableDownload` absent. |
| `038d0a78` | Review fixes 3: page wait, JS quoting, followings walk, detached greeting | ADAPT | `FollowingsCache`, `HomeGreeting` ported; `PoTokenWebView` subpart not. |
| `475d0470` | Review fixes 4: lyrics-search reload, colour-picker frame budget | PORT | `LyricsSearch`, `ColorPickerSheet` match. |
| `2bddcf63` | Review fixes 5: one JSON parser in the search package | SKIP | Local `BotGuardData` keeps its own parser; the cleanup is not ported. |
| `cba348e1` | Review fixes 6: connections closed on every path | PORT | `CoverImages`, `DeezerApi`, `LastFm` ported. |
| `879676e6` | Review fixes 7: input streams closed, not only disconnected | ALREADY FIXED | Local call sites already use try-with-resources; the added `disconnect()` is not applied. |
| `9053f700` | Patches: 4-bit register limits in `invoke-static` | ADAPT | `ThemePatch`, `WallpaperSurfacesPatch` ported; `CurrentPlayState`, `PlayMode`, `TrackTransitions` subparts not. |
| `2881aa55` | Review fixes 8: per-file caches drop stale entries | PORT | `OpenChecks` matches; `DownloadIndex` is already bounded by a 512-entry clear. |
| `3f6f5c6a` | Review fixes 9: failed-recognition answer read once per track | SKIP | Transcription classes absent. |
| `b3606828` | Review fixes 10: avatar off main thread, off-screen tiles still | ADAPT | `ThemeEffectStrip` ported; the `AccountSheet` subpart is not. |
| `31a8d4e4` | Review fixes 11: one bounded reader for bodies | ADAPT | `CoverImages`, `StreamText`, `WaveCovers` ported; `LyricsHttp`, `SearchCovers` not. |
| `1c2a8783` | Review fixes 12: bounded cover queue, safe trim, audible resume | ADAPT | `CoverFiles` ported; the `Crossfade` and `SearchCovers` subparts are not. |
| `d5412cd0` | Review fixes 12: unused second settings search engine removed | SUPERSEDED | Local `SettingsSearchIndex` is already absent. |
| `09bc8657` | Review fixes 13: pasted JSON is not wrapped twice | PORT | `Setting` matches. |
| `668b8e27` | Review fixes 14: `StringRef` publishes text, log buffer O(1) | ALREADY FIXED | Local `StringRef` resolves before publishing and the log buffer has a counter; `resources`/`packageName` are not volatile. |
| `7b264d86` | Review fixes 15: about dialog connection closed | PORT | `ReVancedAboutPreference` matches. |
| `c26b1a8f` | Patches: register-count guard, try-block limit | ADAPT | `DownloadedPlaybackPatch` ported; the `FreeRegisterProvider` subpart is not. |
| `eb07e69d` | SecretRedactor: a long token without a digit is masked | PORT | `SecretRedactor` and test ported. |
| `0e0150c7` | Patches: remaining 35c register checks | PORT | `ThemePatch`, `WallpaperSurfacesPatch`, `EqualizerPatch` ported. |
| `bbebdc20` | ThemeDropdown: only on-screen tiles animate | PORT | `ThemeDropdown` matches. |
| `9bbc89e2` | Review fixes 16: one HTTP request helper | SUPERSEDED | The local HTTP layer differs; `HttpCall` is absent. |
| `3bff70b8` | CacheSize: a count running during a clear is not published | PORT | `CacheSize` matches. |
| `c67487c9` | Review fixes 17: download diagnosis set bounded | ALREADY FIXED | Local `DownloadIndex` clears the set at 512 entries. |
| `250a14ba` | DownloadedPlayback: low-register liveness checked in smali | ALREADY FIXED | The upstream change is comment-only; the check is already in the local patch. |
| `76313d1d` | Tests: flaky or empty checks tightened | SKIP | Test-only; local tests diverge and some upstream tests are absent. |
| `e0e2ea1c` | Patches: guards around indexes and registers | PORT | `BottomTabsPatch`, `BytecodeUtils` ported. |
| `21f331f0` | PlaylistsOffline: scratch register found, not assumed | PORT | `PlaylistsOfflinePatch` matches. |
| `a189217d` | PlaylistTracks: scratch register checked before rewrite | SUPERSEDED | Local `PlaylistTracksPatch` is rewritten and has no matching minus/scratch sequence. |
| `832d14dd` | Patches: Play services result kept, header opacity, feed mute | PORT | `PlayServicesDialogPatch`, `ThemePatch`, `FeedMuteIconPatch` ported. |
| `9517b7e2` | CacheSize unknown as a dash; StringRef resolves once | ADAPT | `CacheRows`, `CacheSize`, `StorageScreen`, `StorageUsage` ported; `StringRef` only partly equivalent. |
| `aa4e32ba` | HttpCall test against a local receiver | SKIP | `HttpCall` and its test are absent locally. |
| `c0b7493c` | LyricsSearch: stale reload and clear drops saves | PORT | `LyricsSearch` matches. |
| `4180d27b` | ReportsScreen: queue dialog not shown on finishing activity | SKIP | Reports screen absent. |
| `1cd3667f` | Release 1.4.0: update `patches.json` | SUPERSEDED | Release metadata is owned by RiSound. |
| `5601aeb2` | Offline DRM: gently renew licenses | SKIP | DRM renewal feature absent; the `RegionGuard` subpart is not claimed. |
| `fea938ef` | Port to SoundCloud 2026.12.04-release (384071) | ADAPT | Compatibility fixes adapted in `SharedArtwork`, `ReleaseVersion`, `UpdateChecker`, `ThemePatch`, `WallpaperSurfacesPatch`, `BottomTabsPatch`, `DownloadedPlaybackPatch`. The `384071` subpart is rejected in favor of the local `384070`; `HlsStartPreload`, `UniversalMultiSelect` and the version-code patch are absent. |
| `b12095ee` | Release Arsound 1.4.1 bugfix update | ADAPT | Ported: `DownloadTrackPatch`, `AdditionsMenus`, `ManualOrder`, `FeedMuteIconPatch`. Not ported: `ImportedTrackPicker`, `LocalCovers`, `TrackOrder`, `NotificationArtwork`, tests. |

## Summary

| Status | Count |
|---|---:|
| PORT | 22 |
| ADAPT | 18 |
| ALREADY FIXED | 4 |
| SUPERSEDED | 6 |
| SKIP | 13 |
| REVIEW | 2 |
| **Total** | **65** |

## Selective port notes

- **Upload/error reports (skipped):** `ec0d1a41`, `b0375f25`, `dbd32aae` (report subparts), `4180d27b`.
- **Transcription (skipped):** `799a6417`, `3f6f5c6a`.
- **Audio capture (skipped):** `f85a4f38`.
- **DRM (skipped):** `5601aeb2`.
- **New features / branding (skipped):** `d1df995c`, `e7885aff`.
- **Crossfade `5e24cf11`:** REVIEW. `CrossfadeOverlap` was adapted locally and its unit tests pass; exact upstream parity and real-player timing are not claimed.
- **Instant playback `a38d1d7e`:** REVIEW. Lazy construction is implemented and compiles; patch application and device playback still need verification.
- **SoundCloud target:** the upstream `384071` port (`fea938ef`) is rejected; RiSound keeps the local `384070` APK.

## Verification evidence

- **Gradle:** the full suite passed, 152 tasks.
- **Lint:** passes in its normal configuration; the exact warning count is unavailable.
- **Patch CLI:** success; the exact eight RiSound patch groups applied to the local `384070` APK.
- **Device:** no install on a device during this sync.

## Not verified

- Crossfade parity with upstream and real-player timing.
- Lazy instant-playback behaviour on SoundCloud's RxJava path and on device.
- On-device runtime behaviour after the sync: no device install was done.
