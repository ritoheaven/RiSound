# RiSound

[![GitHub Release](https://img.shields.io/github/v/release/ritoheaven/RiSound?style=for-the-badge&color=4C7BFE)](https://github.com/ritoheaven/RiSound/releases/latest)
[![Android](https://img.shields.io/badge/Android-SDK%2036%20%7C%20ReVanced-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ritoheaven/RiSound/tree/main/android)
[![Windows](https://img.shields.io/badge/Windows-Tauri%20v2%20%7C%20Rust-0078D4?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/ritoheaven/RiSound/tree/main/desktop)

Custom SoundCloud client ecosystem for **Android** & **Windows** — track downloader, 10-band EQ & Slowed+Reverb DSP, synced lyrics, Material 3 Expressive themes, adaptive widgets, and ad-free playback.

**[Download Latest Release (APK & EXE)](https://github.com/ritoheaven/RiSound/releases/latest)** · **[Telegram (@ritoheaven)](https://t.me/ritoheaven)** · **[Android Docs](android/README.md)** · **[Документация (RU)](android/docs/README.ru.md)**

---

## Features

### RiSound Android (`android/`)
- **Ad-Free & Clean:** Blocks audio ads, feed/library banners, Go/Go+ upsells, and telemetry.
- **Offline & Downloader:** Save tracks to `Music/RiSound`, import local audio (`FLAC`, `MP3`, `AAC`), instant offline library/playlists, and SoundCloud/YouTube Music/VK/Yandex transfer.
- **Audio DSP Engine:** Software 10-band Equalizer (21 presets + custom curves), Preamp, Bass Boost, Reverb, **Slowed / Speed Up** with optional **Pitch Lock**, and smooth crossfade.
- **My Wave (Моя волна):** Personalized endless radio stream with a 48-ray 120 Hz radial visualizer, blurred playing-track hero card, and multi-source seeds (SoundCloud, Last.fm, Deezer).
- **Material 3 Expressive UI:** Custom theme engine, Wallhaven & Wikimedia Commons wallpapers, 8 curated app icons, Now Playing cover gestures, and **adaptive home screen widgets** (`1×2`, `1×4`, `2×2`, `2×4`) with live queue & working like button.
- **Synced Lyrics:** Automatic lookup via LRCLIB, NetEase, Kugou, and lyrics.ovh.

### RiSound Desktop (`desktop/`)
- **Native Performance:** Built with **Tauri v2 + Rust 2021** (no Electron, lightweight memory footprint).
- **Windows 11 Integration:** Liquid Glass (Mica / Acrylic) styling, System Media Transport Controls (SMTC), global media keys, system tray, and Discord Rich Presence.
- **Web Audio DSP:** 10-band graphic EQ and Slowed+Reverb convolution.
- **RiSound Connect:** Local Wi-Fi queue and playback sync with RiSound Android.

---

## Building from Source

### Android (`android/`)
```powershell
cd android
.\scripts\update-and-release.ps1 patch   # or minor / major
```
Output signed APK: `android/local/out/RiSound-vX.Y.Z-release.apk`.

### Desktop (`desktop/`)
```powershell
cd desktop
npm install
npm run tauri build
```

---

## Credits

- **Developer & Maintainer:** [Heaven Rito](https://t.me/ritoheaven)
- **Original Mod Creator:** [Allvoid / Arsound](https://github.com/Allvoid/arsound)
- **Patching Infrastructure:** [ReVanced](https://revanced.app)
- **License:** [GNU General Public License v3.0](android/LICENSE)
