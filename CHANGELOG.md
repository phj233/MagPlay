# Changelog

本项目的所有重要变更均记录在此文件中，版本号遵循 [Semantic Versioning](https://semver.org/lang/zh-CN/)。

## [v0.2.0] - 2026-12-25

### ✨ 新特性
- **iOS 26 风格液态玻璃透镜导航栏**：新增 `LiquidLensNavigationBar`（拆分于 `ui/components/nav/`），基于 `miuix-blur` + `miuix-material` 实现双层 Backdrop 真实折射透镜、快慢双弹簧液滴拉伸与跨 Tab 触觉反馈。
- **导航栏参数自定义**：在「Glass 外观与实时预览」中开放导航栏高度、左右/底部外边距、透镜浮起倍率与折射率（IOR）滑块，并支持预览舞台实时生效。
- **真实 Tracker 探测与自动触发**：Rust 引擎实现并发 BEP-15 UDP / BEP-3 HTTP(S) announce 探测，解析/起播/打开任务/添加下载后自动后台检测（30s 冷却去重），逐条展示可用状态、返回节点数与失败原因。
- **全平台 P2P 加速与协议配置**：默认开启 **DHT 持久化（`.magplay_session/dht.json` + 6 引导节点）**、**uTP（BEP-29 出/入站）**、**UPnP 自动端口映射**、**LSD 局域网发现（BEP-14）** 与 **TCP 入站监听**；在「并发与性能」页开放对应开关、仅 IPv4、连接超时与固定监听端口设置。
- **节点 IP 国家/地区旗帜**：节点面板根据 IP 异步解析并展示国家/地区旗帜与局域网标识。
- **播放进度记忆与会话持久化**：启用 `librqbit` JSON 会话持久化与 `fastresume`，视频自动续播上次观看位置。

### 🐛 问题修复
- **修复切换下载目录后删除记录/文件未真正删除**：迁移前停止引擎刷盘释放句柄、重写 `.magplay_session/session.json` 中的 `output_folder` 前缀、启动前自愈过期路径，并在删除前抓取文件清单做磁盘校验清理与真实报错。
- **修复点进视频未自动开始下载**：增加 `ActiveStreamState.isReady` 就绪门控与 ExoPlayer 报错重试，确保 `resumeTask` 完成后再挂载播放器。
- **修复手动重新汇报丢失多文件子目录**：`reannounce_torrent` 改为保留 `handle.output_folder()` 并注入实时探测到的 `initial_peers`。
- **修复 Tracker 页汇总卡片随列表滚动及小窗底部留白**：固定顶部「已启用 X / Y」汇总卡片，并将底部安全留白移入内部 `LazyColumn` 的 `contentPadding`。

### 🎨 界面与体验
- **精简 Glass 材质预设**：移除重复项「对话框磨砂」与内部遮罩「顶栏遮罩」，保留 `纯透水晶` / `超薄玻璃` / `柔雾磨砂` 三组差异明确的预设，切换时同步应用推荐参数。
- **升级关于页**：补充版本号、作者与 GitHub 仓库入口、问题反馈、协议链接、核心开源依赖列表，并修正 DHT 持久化状态展示。

### 📝 文档与协议
- 新增项目 `README.md` 与 `CHANGELOG.md`。
- 采用官方 **MIT + No Capture License (`MITNC-1.1`)** 协议（`LICENSE`），并完善 GitHub 仓库 Description 与 Topics。

### 🔧 构建与 CI
- Android SDK 37.2 / Build-Tools / NDK 30 与 iOS `~/.konan` 工具链缓存优化。
- 统一版本为 `0.2.0`（Android `versionCode = 4`）。

[v0.2.0]: https://github.com/phj233/MagPlay/compare/v0.1.0...v0.2.0

## [v0.1.0] - 2026-12-25

### ✨ 新特性
- 基于 Kotlin Multiplatform + Compose Multiplatform + Miuix Glass + Rust `librqbit 9.1.0` 完成首个跨平台版本。
- 支持磁力链接解析、边下边播、节点与分片分布展示、Tracker 管理、历史记录 CRUD、自定义下载目录与并发限速调节。
- 支持 Android `magnet:` 协议唤起与系统 `ACTION_SEND` 分享解析。
- 完成 Android（多 ABI + Universal 签名 APK）、Windows MSI、Linux DEB 与 macOS DMG 自动构建与统一命名发版。

[v0.1.0]: https://github.com/phj233/MagPlay/releases/tag/v0.1.0
