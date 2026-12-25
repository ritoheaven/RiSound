# RiSound Versioning Policy (SemVer)

RiSound follows strict [Semantic Versioning (SemVer 2.0.0)](https://semver.org/) in the format `MAJOR.MINOR.PATCH`.

## Version Format: `MAJOR.MINOR.PATCH`

```
  v2.0.0
   │ │ │
   │ │ └─── PATCH : Bug fixes, smali patches adjustments, minor UI polish, security patches
   │ └───── MINOR : New features, QoL streaming features, target SoundCloud version upgrades
   └─────── MAJOR : Architecture revamps, complete design overhauls (e.g., v2.0 Material 3 Expressive)
```

### 1. MAJOR Version (`X.0.0`)
Incremented when:
- Fundamental architecture or runtime engine is restructured.
- Complete visual overhaul or design paradigm introduction (e.g., transition from legacy Arsound UI to RiSound Material 3 Expressive Edition).
- Breaking changes in configuration storage format, database schema, or patch subsystem.

### 2. MINOR Version (`2.X.0`)
Incremented when:
- New features, capabilities, or major QoL additions are introduced (e.g., new equalizer engine, lossless downloader, lyrics visualizer, new icon packs).
- The base SoundCloud target APK version is bumped (e.g., updating patches for new official SoundCloud releases).
- Backward-compatible extensions to settings export/import.

### 3. PATCH Version (`2.0.X`)
Incremented when:
- Bug fixes, crash resolutions, NPE or memory leak fixes.
- Device-specific workarounds (e.g., Android 16/17 One UI 9 background audio playback adjustments).
- Smali fingerprint adjustments when minor upstream SoundCloud changes break specific bytecode hooks.

---

## Single Source of Truth: `version.properties`

The project root contains `version.properties`, which serves as the canonical source of version information across the entire build pipeline:

```properties
MAJOR=3
MINOR=7
PATCH=5
VERSION_NAME=3.7.5
VERSION_CODE=30705
```

The prepared Android release is `3.7.5` (patch), with `VERSION_CODE=30705` and
manifest versionCode `410705`.

### `VERSION_CODE` Calculation Formula
The Android version code is computed deterministically:
$$\text{VERSION\_CODE} = \text{MAJOR} \times 10000 + \text{MINOR} \times 100 + \text{PATCH}$$

Examples:
- `2.0.0` $\rightarrow$ `20000`
- `2.1.0` $\rightarrow$ `20100`
- `2.1.3` $\rightarrow$ `20103`

The `versionCode` written into the Android manifest by
`patches/src/main/kotlin/app/risound/patches/soundcloud/misc/settings/SettingsPatch.kt` adds a fixed offset:
$\text{manifest VERSION\_CODE} = 380000 + \text{VERSION\_CODE}$ (`410705` for `3.7.5`).

The targeted SoundCloud APK is versioned separately: `2026.12.04-release`, `versionCode 384070`.
It does not change RiSound's `VERSION_NAME`/`VERSION_CODE` or the formula above. The
upstream Arsound target `384071` is not used, because the local APK is `384070` (see
[UPSTREAM_SYNC.md](UPSTREAM_SYNC.md)).

---

## Build Automation & Release Pipeline

The version in `version.properties` is automatically synchronized across:
1. **Gradle Build Scripts**:
   - `gradle.properties` (`version = X.Y.Z`)
   - `patches/build.gradle.kts` (output `.rvp` bundle naming)
   - `extensions/risound/build.gradle.kts` (generates `RiSoundVersion.java`)
2. **Android Extension Runtime**:
   - `com.risound.extension.system.update.RiSoundVersion`
   - `UpdateChecker.VERSION`
   - `AboutScreen.java` ("About" settings screen)
   - `UpdatesScreen.java` ("Updates & Data" settings screen)
3. **Artifact Output**:
   - `local/out/RiSound-v<VERSION>-release.apk`
4. **Git & GitHub Releases**:
   - Git commit: `chore: bump version to v<VERSION>`
   - Git tag: `v<VERSION>`
   - GitHub Release: `v<VERSION>` attached with release APK and release notes.

To bump versions and generate release APKs, use `scripts\update-and-release.cmd` / `scripts\update-and-release.ps1`:
```shell
# For bugfix release:
scripts\update-and-release.cmd patch

# For new feature release:
scripts\update-and-release.cmd minor

# For major architectural release:
scripts\update-and-release.cmd major

# To rebuild current version without bump:
scripts\update-and-release.cmd none

# To build and publish directly to GitHub:
scripts\update-and-release.cmd minor --publish
```
