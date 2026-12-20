# RiSound dev workflow

One rule: **a manual step done twice becomes a script here.** If you typed it
again, add a subcommand instead of repeating it.

## Commands (from `android/`)

| Goal | Command |
|---|---|
| Full build (gradle + tests) | `python3 tools/dev/dev.py build` |
| Fast check (compile + unit tests only) | `python3 tools/dev/dev.py fast` |
| Apply patches to saved SoundCloud 2026.12.04 merged APK (SEVERE gate) | `python3 tools/dev/dev.py patch` |
| Sign (zipalign + apksigner) | `python3 tools/dev/dev.py sign` |
| Install on phone (`adb install -r`, no `-d`; mutes media stream first) | `python3 tools/dev/dev.py install` |
| Whole cycle | `python3 tools/dev/dev.py cycle` |
| Queue covers check (PIL fit) | `python3 tools/dev/dev.py check-queue` |
| Pause/play cycle + logcat gate | `python3 tools/dev/dev.py check-pause` |
| Origin Island extras in dumpsys | `python3 tools/dev/dev.py origin-status` |
| Leave the Next-up sheet | `python3 tools/dev/dev.py exit-queue` |
| Logcat fatal-line counter | `python3 tools/dev/dev.py logcat-errors` |
| Preflight (device, tools, inputs) | `python3 tools/dev/dev.py doctor` |
| DragReorder e2e on Library playlists | `python3 tools/dev/dev.py check-drag` |
| Downloads screen open check | `python3 tools/dev/dev.py check-downloads` |
| Dex index of SC APK (build once per base) | `python3 tools/dev/dex_index.py build` |
| Dex lookups | `python3 tools/dev/dex_index.py query\|strings\|res <substr>` |
| Rename assist: classes by method shape / similar classes | `python3 tools/dev/dex_index.py shape\|similar <sig>` |
| Fingerprint risk report | `python3 tools/dev/fingerprints.py` |
| Fingerprint dry-run vs dex index (0 FAIL gate) | `python3 tools/dev/fingerprints.py check` |

## Paths

The SoundCloud tag/folder and the RiSound APK name are derived: the tag comes
from `SoundCloudTarget.kt` (`2026.12.04-release` → `12.04`), the APK name from
`version.properties` (`3.7.4`).

- Keystore: `local/secrets/keystore.properties` (parsed by scripts, **never printed**)
- Base APK (merged): `local/apk/phone-12.04/sc-2026.12.04-arm64-merged.apk`;
  split APKs are adjacent in `local/apk/phone-12.04/`
- Patched (unsigned): `local/out/risound-12.04.apk`, aligned `local/out/risound-12.04-aligned.apk`
  → signed `local/out/RiSound-3.7.4-square2.apk`
- Patches bundle: `patches/build/libs/patches-3.7.4.rvp` (deleted + rebuilt by `build`)
- Dex index: `local/dexindex/` (git-ignored, large `.dis` files stay out of git)
- Logs/screenshots: `local/dev-logs/`, `local/dev-shots/` (git-ignored)
- Build-tools: explicit `~/.local/share/mise/installs/android-sdk/24.0/build-tools/36.0.0`
  (the `mise` shim for dexdump/aapt2 is broken — always call BT by full path)

## Traps (learned the hard way)

- **Two adb devices attached** (USB + TLS alias of the same phone). Always
  `adb -s RZCY90T1GZN …`; dev.py does this for you.
- **`/tmp/opencode` gets wiped** without warning. Nothing critical lives there;
  scripts that matter live in this directory.
- **Shell heredocs with `\n` escapes break.** Write script files with the
  write tool, don't inline them in `python3 -c` heredocs.
- **Next-up queue sheet is modal.** BACK taps / close taps don't always exit
  it; use `dev.py exit-queue` and confirm via uiautomator dump.
- **dumpsys hides nested bundles.** For Origin Island, the top-level keys and
  the `template` value are the proof; nested btn lists are not shown.
- **Never open PNG screenshots with the read tool** (text models in the pool
  can't see them). Verify pixels programmatically (PIL fits, dumpsys, dumps).
- **Passwords never printed.** Scripts read keystore.properties in-process only.
- Mute `stream 3` before installing/launching anything that can play audio.
- **Install with `adb install -r` only, never `-d`.** `-d` permits a version
  downgrade; `dev.py install` omits it.

## Acceptance checks per feature

- **Queue covers**: `dev.py check-queue` → median rounded-15px mismatch < circle.
- **Pause notification**: `dev.py check-pause` → errors 0 (NPB copy-ctor path).
- **Origin Island**: set On in Settings→Playback, play a track,
  `dev.py origin-status` → SUPERX_COUNT > 0 and template line present;
  back to Auto → 0.
- **Reflection fallbacks**: name-first resolution is unchanged on SC 12.04;
  shape fallback only matters after an SC update. Ambiguous sites stay
  name-pref-only by design (see Reflect users' history; e.g. PlayQueueApi
  "F"/"i", ListeningStats "e"/"a" pair).
- **Loading logo**: Search tab / any RiSound loading screen shows concentric
  arcs around a dot, not the katakana "ア".
- **DragReorder**: `dev.py check-drag` — long-press drags a Library playlist row
  down (8s `input draganddrop`), order changes and is restored; logcat clean.
- **Downloads**: `dev.py check-downloads` → screen opens ("Search in downloads").

## After an SC base update

1. `dex_index.py build` against the new merged APK, then
   `fingerprints.py check` — offline dry-run before any device work; new FAIL
   rows are real signature drift (189 OK / 0 FAIL / 5 SKIP on 12.04 baseline).
2. `dev.py build && dev.py patch` — SEVERE must be 0; fingerprint failures
   surface here (check `tools/dev/fingerprint-risk.md`, FRAGILE HOT rows first).
   Renamed classes: `dex_index.py shape <old method sig>` / `similar <descriptor>`.
3. Spot-query 2–3 known classes (e.g. `PlaybackNotificationProvider`) to
   refresh signatures.
4. Full `dev.py cycle` + device checks above.
