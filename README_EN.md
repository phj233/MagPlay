<div align="center">

# MagPlay

A cross-platform magnet link parser & streaming player built with **Kotlin Multiplatform + Compose Multiplatform + Miuix Glass + C++ `libtorrent`**, targeting **Android / Desktop / iOS**.

[![Version](https://img.shields.io/badge/version-v0.8.0-0A6CFF)](https://github.com/phj233/MagPlay/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4)](https://www.jetbrains.com/compose-multiplatform/)
[![Miuix](https://img.shields.io/badge/Miuix%20Glass-0.9.5--rc06-22A06B)](https://github.com/compose-miuix-ui/miuix)
[![libtorrent](https://img.shields.io/badge/libtorrent-2.1.3-00599C)](https://github.com/arvidn/libtorrent)
[![License](https://img.shields.io/badge/License-MITNC--1.1-orange)](LICENSE)

[**Download Latest Release**](https://github.com/phj233/MagPlay/releases/latest) · [简体中文](README.md) | **English**

</div>

## Screenshots

<div align="center">
  <img src="docs/assets/demo.gif" width="260" alt="MagPlay UI demo" />
</div>

| Parse Home | Glass Preview | Settings & Engine | Engine Tuning | Tracker Manager |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/assets/en/home.png" width="170" alt="Magnet Parse Home" /> | <img src="docs/assets/en/glass_appearance.png" width="170" alt="Live Glass Preview" /> | <img src="docs/assets/en/settings.png" width="170" alt="Settings and Engine Entry" /> | <img src="docs/assets/en/engine_performance.png" width="170" alt="Engine Performance Tuning" /> | <img src="docs/assets/en/tracker_manager.png" width="170" alt="Tracker Probing and Manager" /> |

## Features

- **Stream While Downloading**: Embedded `libtorrent 2.1.3` with a lightweight `cpp-httplib` HTTP/1.1 Range server, `piece_deadline` scheduling, adaptive head/tail `moov` prefetching, resume playback, and fast seeking.
- **Miuix Glass UI & i18n**: HyperOS-style translucent glass surfaces and a dual-layer refractive capsule navigation bar with live blur, tint, and rim-highlight sliders, plus English/Chinese switching.
- **Tracker Probing & Management**: Concurrent UDP/HTTP probing with peer counts, toggle/add/delete, file/URL import & export, 24-hour auto-subscription updates, and manual re-announce.
- **P2P Protocols & Tuning**: Supports DHT, uTP, UPnP, NAT-PMP/PCP, MSE/PE encryption, BEP 55 holepunching, LSD, and PEX, with configurable peer limits, request windows, client identity presets, IP filters, and hot-applied rate limits.
- **Peers & Pieces Visualization**: Real-time throughput, client names, protocols, IP country flags, true completion sorting, and piece distribution bars.
- **History & Storage**: Full history CRUD, custom download directory with automatic migration, synchronized disk cleanup on delete, `magnet:` deep links, and Android share intent support.

## Tech Stack

| Layer | Stack |
| --- | --- |
| Cross-platform | Kotlin `2.5.0` · Compose Multiplatform `1.13.0` |
| UI System | Miuix Glass `0.9.5-rc06` |
| Torrent Engine | `libtorrent 2.1.3` (C++17 / CMake / `cpp-httplib`) |
| Networking & DI | Ktor `3.6.3` · Koin `4.2.2` · Coroutines `1.11.0` |
| Player | Android Media3 ExoPlayer `1.11.2` |

## Project Structure

```text
MagPlay/
├── androidApp/                # Android host (minSdk 33 / targetSdk 37)
├── composeApp/                # Shared Compose + Miuix UI & ViewModels
├── shared/                    # Domain models, repositories & platform bridges
├── iosApp/                    # iOS host project
├── native/magplay-libtorrent/ # C++17 libtorrent native library & HTTP Range server
└── .github/workflows/         # Multi-platform CI/CD workflows
```

## Build Locally

```powershell
# 1. Build Android native engine (for iOS, see native/magplay-libtorrent/scripts/build-ios.sh)
./native/magplay-libtorrent/scripts/build-android.ps1 -Abis arm64-v8a

# 2. Build Android Release
gradle :androidApp:assembleRelease -Pmagplay.abis=arm64-v8a

# 3. Compile Desktop & run shared tests
gradle :composeApp:compileKotlinDesktop :shared:desktopTest
```

## License

Released under the **MIT + No Capture License (`MITNC-1.1`)** source-available license. See [LICENSE](LICENSE) for full terms.

## Acknowledgements

[libtorrent](https://github.com/arvidn/libtorrent) · [Miuix](https://github.com/compose-miuix-ui/miuix) · [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) · [Ktor](https://github.com/ktorio/ktor) · [Koin](https://github.com/InsertKoinIO/koin) · [Media3](https://github.com/androidx/media)
