# RiSound Android — Project Guidance

Detailed feature and architecture docs: `android/README.md`, `android/docs/`, and historical technical notes in `android/GEMINI.md` (check freshness against source).

## Architecture

1. `local/apk/phone-12.04/` — unmodified SoundCloud APKs (`base.apk` + `split_config.arm64_v8a.apk`; merged `sc-2026.12.04-arm64-merged.apk`). Local-only, ignored.
2. `patches/` — ReVanced bytecode hooks and resources (`patches/src/main/resources/soundcloud/`), including fingerprints for the target SoundCloud build.
3. `extensions/risound/src/main/java/com/risound/extension/` — all mod logic and pure Java Views UI (`ThemeFiles.ROOT = "arsound/"`).
4. `extensions/risound-shared/` — shared ReVanced extension base.

## Constraints

- Target: SoundCloud `2026.12.04-release`, versionCode `384070`, arm64; other SoundCloud versions may break patches. Minimum Android: 11 (API 30). Patched package: `com.risound.app`; test device Galaxy S25 (`SM-S931B`).
- UI is pure Java (`View`/`LinearLayout`/`Canvas`), not XML layouts or Compose. Settings and extension behavior live in `extensions/risound` (plus shared base where required).
- Treat bytecode patches, fingerprints and hooks in `patches/` as fragile: avoid changing existing signatures/hooks without explicit instruction, and verify host APK compatibility when an APK is available.
- Ignore `local/`, `**/build/`, `**/.gradle/`, `**/.kotlin/`, `stub/`, and generated outputs. Use targeted grep and line-range reads.
- Versioning is defined by `android/docs/VERSIONING.md`: `MAJOR.MINOR.PATCH`, `VERSION_CODE = MAJOR*10000 + MINOR*100 + PATCH`, manifest versionCode `= 380000 + VERSION_CODE`. Proposed release baseline is `3.7.6` (manifest versionCode `410706`); canonical example `MAJOR=3, MINOR=7, PATCH=6, VERSION_NAME=3.7.6, VERSION_CODE=30706`.
- Release/build entry points: `android/scripts/update-and-release.ps1`/`.cmd` (`patch`/`minor`/`major`/`none`), `bump-version.ps1`, `fast-build.cmd`, `build-and-install.cmd`, `verify-soundcloud-apk.ps1`.
- Unit tests: `cd android && ./gradlew :extensions:risound:testDebugUnitTest` (when Gradle is usable in the environment).
- Before device verification, mute audio: `adb shell cmd media_session volume --stream 3 --set 0`; after installing, check `adb logcat -d *:E` for `risound|revanced|AndroidRuntime` crashes.
