<div align="center">

# MagPlay

基于 **Kotlin Multiplatform + Compose Multiplatform + Miuix Glass + C++ `libtorrent`** 的跨平台磁力解析与边下边播客户端，覆盖 **Android / Desktop / iOS**。

[![Version](https://img.shields.io/badge/version-v0.7.1-0A6CFF)](https://github.com/phj233/MagPlay/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4)](https://www.jetbrains.com/compose-multiplatform/)
[![Miuix](https://img.shields.io/badge/Miuix%20Glass-0.9.5--rc06-22A06B)](https://github.com/compose-miuix-ui/miuix)
[![libtorrent](https://img.shields.io/badge/libtorrent-2.1.3-00599C)](https://github.com/arvidn/libtorrent)
[![License](https://img.shields.io/badge/License-MITNC--1.1-orange)](LICENSE)

[**下载最新版本**](https://github.com/phj233/MagPlay/releases/latest) · **简体中文** | [English](README_EN.md)

</div>

## 界面预览

<div align="center">
  <img src="docs/assets/demo.gif" width="260" alt="MagPlay 界面演示" />
</div>

| 解析首页 | 玻璃外观预览 | 设置与引擎 | 引擎与性能 | Tracker 管理 |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/assets/zh/home.png" width="170" alt="磁力解析首页" /> | <img src="docs/assets/zh/glass_appearance.png" width="170" alt="Glass 外观实时预览" /> | <img src="docs/assets/zh/settings.png" width="170" alt="设置与引擎入口" /> | <img src="docs/assets/zh/engine_performance.png" width="170" alt="并发与性能参数" /> | <img src="docs/assets/zh/tracker_manager.png" width="170" alt="Tracker 真实探测与管理" /> |

## 核心特性

- **边下边播**：内嵌 `libtorrent 2.1.3` 与轻量 `cpp-httplib` HTTP/1.1 Range 本地流媒体服务，结合 `piece_deadline` 与自适应首尾 `moov` 预取，支持记忆播放位置与快速跳转。
- **Miuix Glass 界面与多语言**：采用接近 HyperOS 的半透明玻璃材质与双层折射胶囊底栏，支持模糊半径、着色透明度、边缘描边实时预览，以及中英文切换。
- **Tracker 探测与管理**：并发探测 UDP/HTTP Tracker 可用性与返回节点数，支持增删启停、文件/URL 导入导出、24 小时自动订阅更新与手动重新汇报。
- **P2P 协议与性能调优**：支持 DHT、uTP、UPnP、NAT-PMP/PCP、MSE/PE 加密、BEP 55 打洞、LSD 与 PEX，可配置并发上限、请求窗口、客户端预设、IP 过滤与热生效限速。
- **节点与分片可视化**：展示实时速率、客户端名、协议、IP 国家地区旗帜、真实完成率排序与分片分布条。
- **历史记录与文件管理**：完整历史 CRUD、自定义下载目录与自动迁移、删除记录时同步清理磁盘文件，支持 `magnet:` 深链与 Android 系统分享唤起。

## 技术栈

| 模块 | 选型 |
| --- | --- |
| 跨平台框架 | Kotlin `2.5.0` · Compose Multiplatform `1.13.0` |
| UI 组件 | Miuix Glass `0.9.5-rc06` |
| 核心引擎 | `libtorrent 2.1.3`（C++17 / CMake / `cpp-httplib`） |
| 网络与注入 | Ktor `3.6.3` · Koin `4.2.2` · Coroutines `1.11.0` |
| 播放器 | Android Media3 ExoPlayer `1.11.2` |

## 工程结构

```text
MagPlay/
├── androidApp/                # Android 宿主（minSdk 33 / targetSdk 37）
├── composeApp/                # 跨平台 Compose + Miuix UI 与 ViewModel
├── shared/                    # 领域模型、仓库与平台桥接
├── iosApp/                    # iOS 宿主工程
├── native/magplay-libtorrent/ # C++17 libtorrent 原生库与 HTTP Range 服务
└── .github/workflows/         # 多平台构建与发版工作流
```

## 本地构建

```powershell
# 1. 构建 Android 原生引擎（iOS 参见 native/magplay-libtorrent/scripts/build-ios.sh）
./native/magplay-libtorrent/scripts/build-android.ps1 -Abis arm64-v8a

# 2. 构建 Android Release
gradle :androidApp:assembleRelease -Pmagplay.abis=arm64-v8a

# 3. 编译 Desktop 与共享层测试
gradle :composeApp:compileKotlinDesktop :shared:desktopTest
```

## 开源许可

本项目采用 **MIT + No Capture License (`MITNC-1.1`)** 源代码可用协议，完整条款见 [LICENSE](LICENSE)。

## 致谢

[libtorrent](https://github.com/arvidn/libtorrent) · [Miuix](https://github.com/compose-miuix-ui/miuix) · [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) · [Ktor](https://github.com/ktorio/ktor) · [Koin](https://github.com/InsertKoinIO/koin) · [Media3](https://github.com/androidx/media)
