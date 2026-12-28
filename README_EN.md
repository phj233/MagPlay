<div align="center">

# MagPlay

A cross-platform magnet link parser & streaming player built with **Kotlin Multiplatform + Compose Multiplatform + Miuix Glass + C++ `libtorrent`**, targeting **Android / Desktop (Windows / Linux / macOS) / iOS**.

[![Version](https://img.shields.io/badge/version-v0.5.0-0A6CFF)](https://github.com/phj233/MagPlay/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4)](https://www.jetbrains.com/compose-multiplatform/)
[![Miuix](https://img.shields.io/badge/Miuix%20Glass-0.9.5--rc06-22A06B)](https://github.com/compose-miuix-ui/miuix)
[![libtorrent](https://img.shields.io/badge/libtorrent-2.1.3-00599C)](https://github.com/arvidn/libtorrent)
[![License](https://img.shields.io/badge/License-MITNC--1.1-orange)](LICENSE)

[**Download Latest Release**](https://github.com/phj233/MagPlay/releases/latest) · [简体中文](README.md) | **English**

</div>

## Screenshots

| Magnet Parse Home | Live Liquid Glass Preview | Settings & Capsule Nav | Engine & P2P Tuning | Real Tracker Probing |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/assets/home.png" width="170" alt="Magnet Parse Home" /> | <img src="docs/assets/glass_appearance.png" width="170" alt="Live Liquid Glass Preview" /> | <img src="docs/assets/settings.png" width="170" alt="Settings and Floating Capsule Bar" /> | <img src="docs/assets/engine_performance.png" width="170" alt="Engine Performance Tuning" /> | <img src="docs/assets/tracker_manager.png" width="170" alt="Tracker Probing and Manager" /> |

## Why MagPlay

- **Native Multiplatform + `libtorrent` Engine**: Shares **Compose Multiplatform UI** and an embedded **C++17 `libtorrent 2.1.3`** engine across Android, Desktop, and iOS — including native **BEP 55 holepunching, MSE/PE encryption, NAT-PMP/PCP, UPnP, and BEP 6 Fast Extension**.
- **Full Liquid Glass UI**: Built on `miuix-glass` with floating top bars, a dual-layer refractive capsule navigation bar, sheets, and grouped cards — with real-time sliders for blur radius, tint opacity, and edge highlights.
- **Observable Power-User Tooling**: Concurrent BEP-15 UDP / BEP-3 HTTP(S) tracker probing, peer IP country flags with EMA-smoothed rates, real completion-ratio sorting, and piece distribution bars.

## Key Features

- **Stream While Downloading**: Lightweight C++ HTTP/1.1 Range (`206 Partial Content`) local streaming server (`cpp-httplib`) powered by `piece_deadline` and adaptive head/tail `moov` prefetching.
- **Customizable Liquid Glass UI**: Tune blur radius, tint opacity, surface alpha, and rim highlight width with a live preview screen.
- **Real Tracker Probing & Management**: Concurrent UDP/HTTP(S) probing with per-tracker health status and peer counts; supports add/remove/toggle, file/URL import & export, 24-hour auto-subscription updates, and manual re-announce.
- **Cross-Platform P2P Acceleration**: **DHT (BEP-5/32/42 with aggressive lookups, extended routing table, persistence & 6 bootstrap nodes)**, **uTP (BEP-29)**, **UPnP + NAT-PMP/PCP port mapping**, **MSE/PE encryption**, **WebTorrent (`wss://` / WebRTC when built with OpenSSL)**, **LSD (BEP-14)**, **PEX (BEP-11)**, and TCP inbound listening enabled by default — all user-configurable alongside concurrency, request windows, timeouts, listen ports, client identity presets, IP filter lists, and hot-applied rate limits.
- **Peers & Pieces Visualization**: Real-time up/down throughput, peer client name/protocol/country flags, true completion sorting, and piece progress distribution bar.
- **History & Storage Management**: Full CRUD history with notes and re-parse support, custom download directory with automatic migration, and synchronized disk cleanup on delete.
- **Deep Links & Share Intent**: Handles `magnet:` links directly; Android additionally supports extracting magnet links via `ACTION_SEND text/plain`.

## Tech Stack

| Layer | Technology & Version |
| --- | --- |
| Cross-platform | Kotlin `2.5.0` / Compose Multiplatform `1.13.0` |
| UI System | Miuix (`miuix-glass` / `miuix-ui` / `miuix-blur` / `miuix-preference`) `0.9.5-rc06` |
| Torrent & Streaming | `libtorrent 2.1.3` (C++17 + CMake + `cpp-httplib` HTTP Range) |
| Networking & Serialization | Ktor `3.6.3` / `kotlinx.serialization 1.13.0` / `kotlinx.coroutines 1.11.0` |
| DI & Navigation | Koin `4.2.2` / JetBrains Lifecycle `2.11.0` / Navigation `2.10.0` |
| Android Player | Media3 ExoPlayer `1.11.2` |

## Project Structure

```text
MagPlay/
├── androidApp/              # Android host (minSdk 33 / targetSdk 37, ABI splits & signing)
├── composeApp/              # Shared Compose + Miuix Glass UI & ViewModels
├── shared/                  # Domain models, repositories, engine abstractions & platform bridges
├── iosApp/                  # iOS host project
├── native/magplay-libtorrent/ # C++17 libtorrent native library (CMake / JNI / C-ABI / HTTP Range)
└── .github/workflows/       # Multi-platform CI/CD & release workflows
```

## Build Locally

### 1. Build the `libtorrent` native engine

- Windows / Android (PowerShell):
  ```powershell
  ./native/magplay-libtorrent/scripts/build-android.ps1 -Abis arm64-v8a
  ```
- iOS `arm64`: see [native/magplay-libtorrent/scripts/build-ios.sh](native/magplay-libtorrent/scripts/build-ios.sh)。

### 2. Build the app and run tests

```powershell
# Android Release (single ABI for faster local builds)
gradle :androidApp:assembleRelease -Pmagplay.abis=arm64-v8a

# Desktop compile & shared unit tests
gradle :composeApp:compileKotlinDesktop :shared:desktopTest
```

## License

This project is released under the **MIT + No Capture License (`MITNC-1.1`, `LicenseRef-MITNC-1.1`)** source-available license from [the-shop/mitnc](https://github.com/the-shop/mitnc). See [LICENSE](LICENSE) for full terms.

## Acknowledgements

- [libtorrent](https://github.com/arvidn/libtorrent)
- [Miuix](https://github.com/compose-miuix-ui/miuix)
- [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)
- [Ktor](https://github.com/ktorio/ktor) · [Koin](https://github.com/InsertKoinIO/koin) · [Media3](https://github.com/androidx/media)
