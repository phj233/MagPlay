# MagPlay

基于 **Kotlin Multiplatform + Compose Multiplatform + Miuix Glass + Rust `librqbit`** 构建的跨平台磁力链接解析与边下边播客户端，支持 **Android / Desktop（Windows / Linux / macOS）/ iOS**。

![Version](https://img.shields.io/badge/version-v0.4.0-0A6CFF)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF)
![Compose](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4)
![Miuix](https://img.shields.io/badge/Miuix%20Glass-0.9.5--rc06-22A06B)
![librqbit](https://img.shields.io/badge/librqbit-9.1.0-DEA584)
![License](https://img.shields.io/badge/License-MITNC--1.1-orange)

## 核心特性

- **边下边播**：内嵌 Rust `librqbit` HTTP Range (`206 Partial Content`) 本地流媒体服务，自动恢复下载并记忆上次播放位置。
- **全量 Liquid Glass UI**：基于 `miuix-glass` 实现悬浮顶栏、悬浮胶囊底栏、弹层与分组卡片，支持自定义模糊半径、着色透明度、描边并在设置页实时预览。
- **真实 Tracker 探测与管理**：并发发起 BEP-15 UDP / BEP-3 HTTP(S) 真实探测，解析与起播后自动展示每条 Tracker 的可用状态与返回节点数；支持增删启停、文件/URL 导入、导出及手动重新汇报。
- **全平台 P2P 加速**：默认开启 **DHT（BEP-5，含路由表持久化与 6 引导节点）**、**uTP（BEP-29 出/入站）**、**UPnP 自动端口映射**、**LSD 局域网发现（BEP-14）**、**PEX（BEP-11）** 与 **TCP 入站监听**；支持在「并发与性能」页按需开关及调节并发连接、请求窗口、超时、监听端口与实时限速。
- **节点与分片可视化**：展示实时上下行速率、已连接节点客户端名/协议/IP 国家地区旗帜、分片下载占比与分布条。
- **历史记录与文件管理**：解析历史持久化 CRUD（增、删、改备注、重解析），支持自定义下载目录、旧目录文件迁移，以及删除记录/任务时同步清理磁盘文件。
- **深链唤起与分享**：支持 `magnet:` 协议直接打开应用并解析，Android 额外支持通过系统分享（`ACTION_SEND text/plain`）提取并解析磁力链接。

## 技术栈

| 模块 | 选型与版本 |
| --- | --- |
| 跨平台框架 | Kotlin `2.5.0` / Compose Multiplatform `1.13.0` |
| UI 组件体系 | Miuix (`miuix-glass` / `miuix-ui` / `miuix-blur` / `miuix-preference`) `0.9.5-rc06` |
| 磁力与流媒体引擎 | `librqbit 9.1.0`（Rust、`rust-tls`、`reqwest 0.13`） |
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
├── native/magplay-torrent/  # Rust librqbit 原生库（JNI / C-ABI / 真实 Tracker 探测）
└── .github/workflows/       # 多平台 CI/CD 构建与 Release 打包工作流
```

## 本地构建

### 1. 构建 Rust 原生引擎

- Windows / Android（PowerShell）：
  ```powershell
  ./native/magplay-torrent/build-windows-and-android.ps1 -Profile quick-release -Abis arm64-v8a
  ```
- macOS / Linux / iOS：参见 [native/magplay-torrent/build-unix.sh](native/magplay-torrent/build-unix.sh)。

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

- [librqbit](https://github.com/ikatson/rqbit)
- [Miuix](https://github.com/compose-miuix-ui/miuix)
- [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)
- [Ktor](https://github.com/ktorio/ktor) · [Koin](https://github.com/InsertKoinIO/koin) · [Media3](https://github.com/androidx/media)
