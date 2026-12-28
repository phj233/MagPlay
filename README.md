<div align="center">

# MagPlay

基于 **Kotlin Multiplatform + Compose Multiplatform + Miuix Glass + C++ `libtorrent`** 构建的跨平台磁力链接解析与边下边播客户端，支持 **Android / Desktop（Windows / Linux / macOS）/ iOS**。

[![Version](https://img.shields.io/badge/version-v0.5.0-0A6CFF)](https://github.com/phj233/MagPlay/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4)](https://www.jetbrains.com/compose-multiplatform/)
[![Miuix](https://img.shields.io/badge/Miuix%20Glass-0.9.5--rc06-22A06B)](https://github.com/compose-miuix-ui/miuix)
[![libtorrent](https://img.shields.io/badge/libtorrent-2.1.3-00599C)](https://github.com/arvidn/libtorrent)
[![License](https://img.shields.io/badge/License-MITNC--1.1-orange)](LICENSE)

[**下载最新版本 (Releases)**](https://github.com/phj233/MagPlay/releases/latest) · **简体中文** | [English](README_EN.md)

</div>

## 界面预览

| 磁力解析首页 | Glass 外观实时预览 | 悬浮胶囊底栏与设置 | 并发与 P2P 性能 | 真实 Tracker 探测 |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/assets/home.png" width="170" alt="磁力解析首页" /> | <img src="docs/assets/glass_appearance.png" width="170" alt="Glass 外观实时预览" /> | <img src="docs/assets/settings.png" width="170" alt="设置与悬浮底栏" /> | <img src="docs/assets/engine_performance.png" width="170" alt="并发与性能参数" /> | <img src="docs/assets/tracker_manager.png" width="170" alt="Tracker 真实探测与管理" /> |

## 为什么选择 MagPlay

- **原生跨平台 + `libtorrent` 引擎**：共享 **Compose Multiplatform UI** 与内嵌 **C++17 `libtorrent 2.1.3`** 引擎，统一覆盖 Android、Desktop 与 iOS，原生具备 **BEP 55（NAT 打洞）、MSE/PE 协议加密、NAT-PMP/PCP、UPnP、BEP 6 Fast Extension** 与成熟拥塞控制。
- **全量 Liquid Glass 视觉体验**：基于 `miuix-glass` 深度定制悬浮顶栏、双层折射胶囊底栏、弹层与分组卡片，支持自定义模糊半径、着色透明度、边缘高光描边并实时预览。
- **透明可观测的磁力工具**：内置真实 BEP-15 UDP / BEP-3 HTTP(S) Tracker 并发探测、节点 IP 国家地区旗帜与 EMA 平滑速率、真实完成率排序及分片分布条。

## 核心特性

- **边下边播**：轻量 C++ HTTP/1.1 Range (`206 Partial Content`) 本地流媒体服务（`cpp-httplib`），基于 `piece_deadline` 与自适应首尾 `moov` 预取加速起播和快速跳转。
- **全量 Liquid Glass UI**：基于 `miuix-glass` 实现悬浮顶栏、悬浮胶囊底栏、弹层与分组卡片，支持自定义模糊半径、着色透明度、描边并在设置页实时预览。
- **真实 Tracker 探测与管理**：并发发起 BEP-15 UDP / BEP-3 HTTP(S) 真实探测，解析与起播后自动展示每条 Tracker 的可用状态与返回节点数；支持增删启停、文件/URL 导入、导出、24 小时自动订阅更新及手动重新汇报。
- **全平台 P2P 加速**：默认开启 **DHT（BEP-5/32/42，活跃探测、扩展路由表、持久化与 6 引导节点）**、**uTP（BEP-29 出/入站）**、**UPnP + NAT-PMP/PCP 端口映射**、**MSE/PE 协议加密**、**WebTorrent（`wss://` / WebRTC，OpenSSL 构建下生效）**、**LSD 局域网发现（BEP-14）**、**PEX（BEP-11）** 与 **TCP 入站监听**；以上特性均可在「并发与性能」页按需开关，同时支持调节并发连接、请求窗口、超时、监听端口、客户端身份预设、IP 过滤规则与热生效限速。
- **节点与分片可视化**：展示实时上下行速率、已连接节点客户端名/协议/IP 国家地区旗帜、真实完成率排序、分片下载占比与分布条。
- **历史记录与文件管理**：解析历史持久化 CRUD（增、删、改备注、重解析），支持自定义下载目录、旧目录文件迁移，以及删除记录/任务时同步清理磁盘文件。
- **深链唤起与分享**：支持 `magnet:` 协议直接打开应用并解析，Android 额外支持通过系统分享（`ACTION_SEND text/plain`）提取并解析磁力链接。

## 技术栈

| 模块 | 选型与版本 |
| --- | --- |
| 跨平台框架 | Kotlin `2.5.0` / Compose Multiplatform `1.13.0` |
| UI 组件体系 | Miuix (`miuix-glass` / `miuix-ui` / `miuix-blur` / `miuix-preference`) `0.9.5-rc06` |
| 磁力与流媒体引擎 | `libtorrent 2.1.3`（C++17 + CMake + `cpp-httplib` HTTP Range） |
| 网络与序列化 | Ktor `3.6.3` / `kotlinx.serialization 1.13.0` / `kotlinx.coroutines 1.11.0` |
| 依赖注入与导航 | Koin `4.2.2` / JetBrains Lifecycle `2.11.0` / Navigation `2.10.0` |
| Android 播放器 | Media3 ExoPlayer `1.11.2` |

## 工程结构

```text
MagPlay/
├── androidApp/              # Android 宿主（minSdk 33 / targetSdk 37，ABI 分包与签名）
├── composeApp/              # 跨平台 Compose + Miuix Glass UI 与 ViewModel
├── shared/                  # 领域模型、数据仓库、引擎抽象与平台存储/桥接实现
├── iosApp/                  # iOS 宿主工程
├── native/magplay-libtorrent/ # C++17 libtorrent 原生库（CMake / JNI / C-ABI / HTTP Range）
└── .github/workflows/       # 多平台 CI/CD 构建与 Release 打包工作流
```

## 本地构建

### 1. 构建 `libtorrent` 原生引擎

- Windows / Android（PowerShell）：
  ```powershell
  ./native/magplay-libtorrent/scripts/build-android.ps1 -Abis arm64-v8a
  ```
- iOS 真机 `arm64`：参见 [native/magplay-libtorrent/scripts/build-ios.sh](native/magplay-libtorrent/scripts/build-ios.sh)。

### 2. 构建应用与运行测试

```powershell
# Android Release（单 ABI 加快本地构建）
gradle :androidApp:assembleRelease -Pmagplay.abis=arm64-v8a

# Desktop 编译与共享层单元测试
gradle :composeApp:compileKotlinDesktop :shared:desktopTest
```

## 开源许可

本项目采用 **MIT + No Capture License (`MITNC-1.1`, `LicenseRef-MITNC-1.1`)** 源代码可用（Source-Available）协议发布，原文来自 [the-shop/mitnc](https://github.com/the-shop/mitnc)，完整条款见 [LICENSE](LICENSE)。

- 除协议定义的「被排除方（Excluded Party）」外，所有人享有类似 MIT 的使用、修改、分发与商用权限（需保留版权与完整许可声明）。
- 对实施不对称科研限制或不对称 VIP 门控的 AI 模型实体及其爬虫/训练流水线保留全部权利（不允许抓取、训练、蒸馏或商业分发等行为）。

## 致谢

- [libtorrent](https://github.com/arvidn/libtorrent)
- [Miuix](https://github.com/compose-miuix-ui/miuix)
- [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)
- [Ktor](https://github.com/ktorio/ktor) · [Koin](https://github.com/InsertKoinIO/koin) · [Media3](https://github.com/androidx/media)
