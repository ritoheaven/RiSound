# RiSound Monorepo — Project Guidance

Project-specific guidance for agents working in this repository. Global RiCouncil execution, engineering and governance rules are maintained in the user-level configuration; this file intentionally contains only repository context.

## Layout

- `android/` — ReVanced patch set plus Java extension for a modified SoundCloud APK. See `android/AGENTS.md` and `android/README.md`.
  - `android/patches/src/main/kotlin/app/risound/patches/` — Kotlin bytecode patches/fingerprints; resources in `android/patches/src/main/resources/soundcloud/`.
  - `android/extensions/risound/src/main/java/com/risound/extension/` — all mod logic and UI: `audio/` (player/DSP/scrobble/stats), `download/` (download/local/transfer), `network/` (lyrics/network/region/search), `offline/offline/`, `system/` (debug/login/permissions/shared/update), `ui/` (branding/navbar/recommendations/settings/theme/wallpaper), `widgets/widget/`, `wave/`, `media/`.
  - `android/extensions/risound-shared/` — shared ReVanced extension base.
  - Unit tests: `android/extensions/risound/src/test/java/com/risound/extension/`.
  - Build/release scripts: `android/scripts/` (`fast-build.cmd`, `build-and-install.cmd`, `bump-version.ps1`, `update-and-release.ps1`/`.cmd`, `verify-soundcloud-apk.ps1`, `start-emulator.cmd`).
- `desktop/` — separate Tauri v2 + Rust companion with vanilla JS/CSS WebView injections.
  - `desktop/src-tauri/src/`: `audio/`, `download/downloader.rs`, `network/{adblock,injector}.rs`, `system/{autostart,config,discord_rpc,media_keys,mpris}.rs`, `ui/titlebar.rs`.
  - `desktop/inject/`: `core.js`, `adblock.js`, `downloader.js`, `integrations.js`, `titlebar.js`, `custom.css`.
- Reference docs (read on demand): `README.md`, `android/README.md`, `android/docs/BUILDING.md`, `android/docs/VERSIONING.md`. `android/GEMINI.md` is historical Android technical context, not current source of truth.

## Project constraints

- Android target is SoundCloud `2026.12.04-release` (versionCode 384070), arm64, minimum Android 11 (API 30); patched package is `com.risound.app`. Bytecode fingerprints and hooks are version-sensitive; verify host APK compatibility before changing patches, and do not modify existing fingerprints/signatures/hooks without an explicit request.
- Android UI is pure Java Views (`View`/`LinearLayout`/`Canvas`) with Material 3 Expressive styling; no XML layouts or Compose. Theme root is `arsound/`.
- Current Android release baseline is `3.7.6` (manifest versionCode `410706`); versioning rules and formulas are in `android/docs/VERSIONING.md`.
- Never scan or read local/generated/private paths: `local/`, `**/build/`, `**/.gradle/`, `**/.kotlin/`, `**/stub/`, `**/target/`, `**/node_modules/`, or binaries (`*.apk`, `*.exe`, `*.jar`, `Cargo.lock`). Use targeted grep/ripgrep and line-range reads; do not dump large docs or raw logcat.
- Android device checks: mute media first (`adb shell cmd media_session volume --stream 3 --set 0`), then inspect `adb logcat -d *:E` for `risound|revanced|AndroidRuntime` after installation; primary device is Samsung Galaxy S25.
