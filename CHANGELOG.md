# Changelog

本项目的所有重要变更均记录在此文件中，版本号遵循 [Semantic Versioning](https://semver.org/lang/zh-CN/)。

## [v0.8.0] - 2027-01-02

### ✨ 新特性
- **桌面端双模播放（内嵌 `libmpv` + 外置播放器）**：接入 `MediaMP 0.7.2`（`mediamp-mpv-desktop` 与按系统/架构匹配的 `mediamp-mpv-runtime-*`），支持零拷贝 GPU-to-Skia 内嵌渲染与完整播放控制（倍速、音轨/字幕切换、实时字幕样式同步、画面比例与缩略图预览），同时提供设置项 `desktopPreferExternalPlayer` 偏好外置播放器与内嵌异常平滑回退。
- **动态检测外置播放器（零硬编码路径）**：按系统原生机制自动检测——Windows 优先 **PotPlayer**（注册表 `App Paths` / `PATH` / `Uninstall` 子键），macOS 优先 **IINA**（`mdfind` / `open -Ra` / `PATH`），Linux 检测 `PATH` 与 `flatpak`；跨平台支持 `mpv`、`VLC` 与 `ffplay`。在播放器顶栏图标点击唤起外置播放器成功交接后，自动卸载并释放内嵌播放器原生资源。
- **桌面端宽屏原生 `NavigationRail` 导航**：宽屏（`>= 720.dp`）使用 Miuix 原生 `NavigationRail` 与 `glassPanel` 悬浮圆角玻璃卡片（支持展开/收起，保留左侧垂直图标栏），窄屏继续保留双层 Backdrop 折射透镜底部导航栏；同步补齐 Windows `.ico`（BMP+PNG 混合多尺寸）、macOS `.icns`、Linux `.png` 应用图标与菜单项/快捷方式。

### 🐛 问题修复
- **修复桌面端点击拦截、窗口调整闪退与无法关闭**：移除 `AnimatedContent` 上方全屏悬浮 `Scaffold`（避免 `TopAppBarInputTrackerElement` 拦截同级页面 hitTest），改用透明 `Box` 与 `onSizeChanged` 同步安全边距；采用三层 Backdrop 分离（`ambientBackdrop` / `contentBackdrop` / `pageBackdrop`）消除自采样递归与负 padding 崩溃；安全退出流程使用 `withTimeoutOrNull(3.seconds)` 并在 `finally` 强制结束进程。
- **修复 Windows OpenSSL / MSVC 崩溃与中文路径乱码**：`NativeLibtorrent` 启动前预加载 OpenSSL `4.x/3.x` DLL；MSVC 构建添加 `_DISABLE_CONSTEXPR_MUTEX_CONSTRUCTOR` 兼容 JBR 内置 `msvcp140.dll`；`magplay-libtorrent` 全链路切换为 `fs::u8path` 与 `.u8string()` 兼容中文等非 ASCII 路径；`ExternalPlayerLauncher` 改用 `Redirect.DISCARD` 避免管道阻塞死锁。
- **修复桌面端外置播放器卡片点击被手势层拦截**：`PlayerVideoStage` 仅在 `controller != null` 时挂载播放手势与控制条浮层。
- **修复 iOS `PlatformStorage` 目录判定**：修正 `documentDir()` 路径末尾斜杠与 `directoryExists()` 的目录标记判断（待 macOS CI 校验）。
- **修复语言切换冗余刷新**：`LocalAppLocale.desktop` 仅在目标语言与当前默认值不同时调用 `Locale.setDefault()`。

### ♻️ 重构与性能优化
- **拆分 `magplay-libtorrent` 核心模块并优化热路径**：将单文件 `engine.cpp`（`2198` 行）拆分为 `engine.cpp`、`engine_helpers.{hpp,cpp}`、`engine_torrents.cpp`、`engine_stats.cpp`、`engine_streaming.cpp`；预创建 `resume_dir_`、复用 `alerts`/`finished_handles` 向量、查表实现 `sha1_hex`、零分配 `is_leech_client`、`collect_missing_meta_pieces` 预留容量、`http_server.cpp` 每流复用 `64 KiB` 读取缓冲并缓存 `torrent_info`，保持 MSVC C++ 零警告。
- **KMP DTO 复用与大文件拆分**：移除重复的 `NativeTrackerAnnounceDetail`（复用 `TrackerAnnounceStatus`），抽离公开 `PlayerStatePayload` 复用；拆分 `MagPlayRouteHost.kt`、`PlayerStageGestures.kt`、`EngineMappers.kt`、`McpSettingsCodec.kt`（基于 `JsonNamingStrategy.SnakeCase` 直接序列化配置）与 `AndroidPlayerTrackFormatting.kt`，精简 `MagPlayApp.kt`、`LibtorrentHttpEngine.kt`、`SettingsViewModel.kt`、`PlayerVideoStage.kt`、`VideoPlayerSurface.android.kt` 与 `EnginePerformanceConfig.kt`。

### 📦 体积瘦身与依赖清理
- **桌面端应用 JAR 体积缩减 `42.92 MB`**：对 `mediamp-mpv` 与 `mediamp-mpv-runtime-*` 统一排除未使用的 Material Icons / Material3 依赖，移除未使用的 `jb-navigation-compose` 与冗余直接依赖 `miuix-squircle`，桌面端 `app/` 目录 JAR 从 `105.73 MB` 降至 `62.81 MB`。
- **Android Release 瘦身**：启用 `isShrinkResources = true` 并扩展 `packaging.resources.excludes`；清理 6 个未使用的通用文案键。

### 🔧 构建与版本
- 统一版本为 `0.8.0`（Android `versionCode = 11`，iOS `CURRENT_PROJECT_VERSION = 11`；macOS `packageVersion` 按 jpackage 要求保持 `1.0.0`）；同步更新客户端默认标识 `MagPlay/0.8.0`（`-MP0800-`）与 MCP 服务版本号；Linux Desktop 启动参数补充 `--add-opens` 以适配 `miuix-window`。

[v0.8.0]: https://github.com/phj233/MagPlay/compare/v0.7.1...v0.8.0

## [v0.7.1] - 2026-12-30

### ⚡ 性能与播放优化
- **大文件 MP4 `moov` 精准门控**：新增 `probe_mp4_moov_bytes()` 顶层 box 探测（支持 64-bit `largesize`），在 `head` 与精确 `moov` 未完成前将中部非元信息分片置为 `dont_download`，避免带宽分散到冷门分片；元信息落盘后立即恢复 `default_priority`。
- **节点去重与传输调优**：启用 `allow_multiple_connections_per_pid = false` 消除双栈重复连接囤积队列；切换 `mixed_mode_algorithm = peer_proportional` 保护高速 uTP 做种节点；调整 `peer_turnover = 20 / 15 / 30`、`connection_speed = 120`、`max_failcount = 2`、`handshake_timeout = 5`、`inactivity_timeout = 60`、`piece_timeout = 4`、`request_timeout = 5` 与 `max_out_request_queue >= 128`。
- **主动恢复与反吸血提速**：起播门控期间反吸血扫描间隔缩短至 `3s`（解除后 `8s`）；`alert_loop` 每 `30s` 对低连接/低速率活跃任务自动重新汇报，并在连接骤降至 `≤10` 且速率 `< 200 KB/s` 时按 `60s` 冷却重开网络套接字。
- **回退播放缓冲与流句柄复用**：Android ExoPlayer `setBackBuffer` 从 `10s` 提升至 `60s`，`http_server.cpp` 复用 `std::ifstream` 句柄避免重复打开大文件。

### 🐛 问题修复
- **修复 `mu_` 递归自锁**：`add_torrent()` 与 `update_only_files()` 在调用 `prewarm_torrent_file()` 前释放互斥锁，并在 `delete_torrent()` 中同步清理元信息门控缓存。
- **修复锁屏/后台恢复后 NAT 失效掉速**：Android `MainActivity` 在 `onStop` → `onStart` 时延迟 `500ms` 自动触发 `TorrentBridge.notifyNetworkChanged()` 重开套接字并重新汇报。
- **修复删除并清理文件竞态误报与残留**：`alert_loop` 校验 `hash_to_id_` 防止已删除任务的 `.fastresume` 被异步写回；`delete_torrent(..., true)` 与 `DownloadsViewModel` 同步清理 `.<info_hash>.parts`，并在首次磁盘校验仍剩文件时最多退避重试 `4 × 300ms`。
- **修复预览 `503`、速率与 `choked` 状态**：`?purpose=preview` 分片未就绪时在发出响应头前返回 HTTP `503` + `Retry-After: 1`；`get_engine_status` 返回真实聚合上下行速率；`choked` 状态按 `libtorrent` 语义修正为 `remote_choked`。

### 🔧 构建与版本
- 统一版本为 `0.7.1`（Android `versionCode = 10`，iOS `CURRENT_PROJECT_VERSION = 10`；macOS `packageVersion` 按 jpackage 要求保持 `1.0.0`）；同步更新默认标识 `MagPlay/0.7.1`（`-MP0701-`）与 MCP 服务版本号。

[v0.7.1]: https://github.com/phj233/MagPlay/compare/v0.7.0...v0.7.1

## [v0.7.0] - 2026-12-29

### ✨ 新特性
- **全量国际化（i18n）**：接入 JetBrains Compose Multiplatform 官方 `composeResources`（`values/strings.xml` 英文默认 + `values-zh/strings.xml` 简体中文）与跨平台 `expect/actual LocalAppLocale`，支持跟随系统语言或应用内即时切换（无需重启），同时补齐 Android `locale|layoutDirection` 热切换、iOS `en.lproj` / `zh-Hans.lproj` 本地化与 `shared` 核心错误文案注入，方便社区直接通过 PR 贡献翻译。
- **全新三端应用图标**：基于关于页 `MagPlayLogoMark` 矢量造型（蓝青紫对角渐变 + 透明白圆角环 + 圆角播放三角）更新 Android 自适应图标与 Android 13+ 主题单色图标、iOS `Assets.xcassets/AppIcon`（1024×1024）及 Desktop 窗口图标（512×512）。
- **MCP 设置调试工具扩展（21 → 25）**：新增 `get_app_settings`、`update_app_settings`、`update_engine_config`、`get_supported_languages`，支持通过 `/debug/app_settings` 与应用设置双向实时同步；全部工具描述统一为英文。

### ♻️ 重构与界面优化
- **设置页重组与模块化拆分**：将设置页重新规划为「外观 / 通用（语言与剪贴板）/ 播放与存储 / 网络与引擎 / 关于」五大分组，下载目录迁移改用底部弹层 `DownloadStorageSheet`；将设置页、关于页、引擎性能页与 Glass 外观页拆分为独立同包分区文件，消除冗余胶水层与非必要的兜底代码。
- **关于页视觉升级**：重绘渐变 Hero 卡片与 `MagPlayLogoMark` 矢量徽标，提供可点击复制的版本/平台/协议徽章、实时引擎状态指示与开源致谢版本标签。
- **UI 文案细节打磨**：统一清理全部界面文案与资源中的 `·` 中点分隔符，改为更自然的逗号、括号、斜杠或空格；修正 `composeResources` 占位符中 `%%` 不会被转义的问题。

### 🔧 构建与版本
- 统一版本为 `0.7.0`（Android `versionCode = 9`，iOS `CURRENT_PROJECT_VERSION = 9`；macOS `packageVersion` 按 jpackage 要求保持 `1.0.0`）；同步更新客户端默认标识 `MagPlay/0.7.0`（`-MP0700-`）与 MCP 服务版本号。
- `composeApp/build.gradle.kts` 启用 `-Xexpect-actual-classes` 消除 Beta 编译警告，保持零编译警告。

[v0.7.0]: https://github.com/phj233/MagPlay/compare/v0.6.0...v0.7.0

## [v0.6.0] - 2026-12-28

### ⚡ 性能与播放优化
- **元信息预热提前至元数据就绪阶段**：在 `add_torrent()`（非 `list_only`）与 `update_only_files()` 后立即调用 `prewarm_file_metadata()` 开启 `sequential_download` 并置顶预热首尾分片，消除播放器首帧 GET 之前的随机 rarest-first 抢占窗口。
- **重排 `deadline` 抢占顺序**：严格按播放紧急度编排 time-critical 分片——当前播放 `cur_p / cur_p+1`（`0 / 80ms`）→ 未完头部元信息（`120ms+`）→ 未完尾部元信息从最末尾倒序最多 3 片（`200ms+`）→ 后续滑窗 `cur_p+2..`（`320 / 450ms` + 优先级 6），解决尾部 `24 MiB` 反抢头部与 `cur_p+1` 的问题。
- **修复超长 `Range` 跨分片直读与并发 Seek 竞争**：`http_server.cpp` 的 `content_provider` 改为按单分片边界切分回传，跨片重新 `wait_for_piece()` 并推进滑窗，严格检查 `sink.write` 返回值与 `sink.is_writable()`；新增 `stream_generations_` 流代际校验并在 `clear_piece_deadlines()` 后立即恢复首尾元信息 `top_priority`（防止 `libtorrent` `clear_time_critical()` 降级为 `low_priority`）。
- **隔离拖动缩略图预览请求**：`SeekThumbnailProvider` 为预览抓帧请求附加 `?purpose=preview`，服务端仅短超时（`300ms`）读取且不修改 `last_stream_piece_`、不清空主播放 `deadline`、不触发 `cancel_non_critical()`。

### 🐛 问题修复与 UI/UX 优化
- **播放页节点行卡片紧凑化为 3 行**：第 1 行展示客户端名称与实时上下行速率，第 2 行以 `FlowRow` 展示协议/完成率/贡献/状态徽标，第 3 行展示地区/IP 与累计流量，提升小屏单屏信息密度。
- **统一设置页与公共组件字号规范**：对齐 Miuix `0.9.5-rc06` `BasicComponent` 与 `SmallTitle` 标准——`GlassSectionHeader` 统一为 `subtitle`（14sp），自定义行/滑块/输入框标题统一为 `headline1`（17sp `Medium`），说明/提示/数值/键值对统一为 `body2`（14sp）。
- **UTF-8 文件路径与版本号清理**：流媒体读取改用 `std::filesystem::u8path` 兼容非 ASCII 路径；修正 `AboutEngineScreen` 残留的 `v0.4.0` 版本号。

### 🔧 构建与版本
- 统一版本为 `0.6.0`（Android `versionCode = 8`，iOS `CURRENT_PROJECT_VERSION = 8`；macOS `packageVersion` 按 jpackage 要求保持 `1.0.0`）；同步更新客户端默认标识 `MagPlay/0.6.0`（`-MP0600-`）与 MCP 服务版本号。

[v0.6.0]: https://github.com/phj233/MagPlay/compare/v0.5.0...v0.6.0

## [v0.5.0] - 2026-12-28

### ✨ 新特性
- **全面重构为 C++17 `libtorrent-rasterbar 2.1.3` + `cpp-httplib` 引擎**：完整移除旧 Rust `librqbit` 与 `rustls`，统一由单一 CMake 构建体系驱动 Android（4 ABI，16 KB ELF 页对齐）、Desktop（Windows/Linux/macOS）与 iOS（`arm64`）。
- **启用 OpenSSL `3.5.10`、MSE/PE 加密与 WebTorrent**：四端默认开启协议加密、HTTPS Tracker、`wss://` Tracker / WebRTC peers、BEP 55（`ut_holepunch`）、NAT-PMP/PCP 与增强 DHT（BEP 5/32/42），并提供用户自定义开关。
- **内置 C++ 分包 MCP 调试服务（`/mcp`）**：提供 21 个引擎、任务、分片、节点、Tracker 与播放器实时状态工具（JSON-RPC 2.0 Streamable HTTP，仅监听 `127.0.0.1` 并拦截跨域 `Origin`）；设置页新增开关与 `adb forward` 一键复制。
- **双层反吸血保护**：开启 `libtorrent` 原生 `anti_leech` + `rate_based_choker` + `ban_web_seeds` + 禁止单 IP 多连接，并新增按客户端名称/Peer ID（Gopeed、迅雷等）与零回传行为的会话级自动封禁（可开关，与用户订阅黑白名单合并生效）。
- **全平台能力对齐**：补齐 iOS `NWPathMonitor` 网络切换 1.5s 防抖重同步、`AVPlayer` 完整 `PlayerController`/250ms 快照/轨道切换/退避重试；Desktop 支持自动探测 `mpv`/`VLC`/`IINA`/`ffplay` 并透传断点续播参数。

### ⚡ 性能与播放优化
- **修复 `cpp-httplib` 双重 `Range` 校验引发的 HTTP `416` 与 `2 * start` 偏移错乱**，将完整 `file_size` 交由框架原生处理 `206 Partial Content`。
- **修复 `6.8 GB` 前瞻窗口退化 Bug**：钳制 `prioritize_stream_range` 窗口在 `32~64 MiB`，启用 `sequential_download`；`cur_p` / `cur_p+1` 设为 `top_priority (7)` 并在 Seek 时降级旧窗口优先级、尾部 `moov` 探测不误清主窗口 deadline。
- **消除 `alert_loop()` 全局锁 `mu_` 阻塞与 HTTP 线程池饥饿**：改为无锁 `wait_for_alert`、`player_state_mu_` 独立锁、`24` 线程池与 `sink.is_writable()` 立即中断旧 Seek 等待；真机实测 `Range` 响应由 `2.6~3.2s` 降至 `19~27ms`，`/mcp` 由 `5.3s` 降至 `58~133ms`。
- **完整闭环**：补齐 `lt_dht.state` 读写、周期与停止时 `.fastresume` 落盘、真实并发 UDP/HTTP Tracker 探测与 `h.trackers()` 重汇报、IP 黑白名单热重载、`list_only` 临时任务清理与 `initial_peers`/`seen_peers` 复用。

### 🐛 问题修复与 UI/UX 优化
- **播放页分段 Tab 红色角标**：`MagPlayGlassSegmentedTabRow` 支持右上角红色数字角标，播放页 `节点` / `Tracker` 标题不再被截断为 `节点 (...` / `Track...`。
- **节点列表、Tracker 与键值行排版优化**：`PlayerPeersTab` 改用 `FlowRow` 展示协议/完成率/状态标签并将 IP 与累计流量分行展示，避免长 IPv6 地址挤掉累计流量与客户端名；`TrackerRow` 错误提示与 `GlassKeyValueRow` 数值支持两行显示。
- 清理软件内全部旧 Rust / `rust-tls` / `Tokio` / `dht.json` / `2.0.16` 残留文案。

### 🔧 CI/CD 与构建修复
- 修复 `release.yml` 误引用 `magplay-android-apk`（应为 `magplay-android-apks`）导致发版漏打包 APK 的问题。
- 修复 `build-desktop.yml` Windows 缺少 `ilammy/msvc-dev-cmd`、`CMakeLists.txt` MSVC 编译参数兼容，以及 `build-ios.sh` 未合并静态依赖库（改用 `libtool -static`）。
- 对第三方 `torrent-rasterbar` 静默上游编译警告，保持自研源码严格 `-Wall -Wextra` 0 警告。

## [v0.4.0] - 2026-12-26

### ✨ 新特性
- **播放器 UI/UX 全面重构（无常驻 UI）**：移除左上角常驻网速胶囊，播放中按用户自定义延迟（默认 `4s`，可调 `2..10s`）自动淡出全部覆盖控件；小窗采用紧凑单行顶/底栏并避免遮挡画面；全屏参考 Bilibili / Animeko 主流排列，集成锁屏/解锁、画面比例、下一集、字幕、音轨、倍速、选集与更多设置。
- **全屏暗色通透玻璃控件与右侧滑入面板**：新增 `PlayerOverlayWidgets` 与 `PlayerSidePanel`，全屏与小窗均不再退化为灰白 fallback 按钮；全屏点击字幕/音轨/倍速/选集/设置时改为从右侧滑入暗色半透明面板（左侧视频保持清晰可见），小窗同步使用暗色 `GlassBottomSheet`。
- **完整手势交互与进度条缩略图预览**：支持单击显隐、双击快退/快进、长按临时倍速、横滑屏幕任意区域改时间、左侧垂直调亮度、右侧垂直调音量（Android 端真实调节并离开恢复）；拖动进度条/横滑时采用 API 27+ `getScaledFrameAtTime` + `OPTION_CLOSEST` 精确帧解码（`1s` 分桶、48 帧 LRU 缓存、3s 失败冷却重试），并绑定时间戳容差（`≤2.5s`）防止旧帧错位。
- **内嵌字幕/音轨切换与中文显示优化**：Android `Media3` 监听 `onTracksChanged` 并枚举切换音轨/字幕轨（`ASS/SSA`、`SRT`、`WebVTT`、`PGS`、`VobSub`、`AAC`、`Opus`、`FLAC` 等）；配置 `SubtitleView` 系统 CJK 字体回退、黑色描边、可选暗色底衬、字号缩放与「忽略内嵌 ASS 异常样式」开关，控制栏显示时自动上移字幕避让进度条。
- **自定义「播放与手势」设置页**：新增 `PlayerConfig` 持久化模型与二级设置页 `PlayerSettingsScreen`，全部控制栏延迟、手势灵敏度、缩略图预览与字幕样式参数即时生效。

### ⚡ 性能与播放优化
- **高完成率/做种节点优先快速重连（`librqbit` 补丁）**：记录节点历史最高完成率与 `ever_seeder` 标记，将原版 `10s / 6x / 3600s` 退避调整为普通节点 `6s / 2.5x / 300s`、做种或完成率 `≥90%` 节点 `4s / 2.0x / 45s`；新增 `priority_peer_queue`（`biased;` 优先调度）并允许有历史主动地址的高价值入站节点重试。
- **TCP/uTP 并发加速与超时调优**：TCP 未连通等待启动 uTP 并发竞争的延迟由 `1000ms` 缩短为 `350ms`；`read_write_timeout` 放宽至 `35s`、`keep_alive_interval` 调整为 `45s`。
- **起播与续播首尾 `2 MiB` 元数据优先预取（`librqbit` 补丁）**：`StreamState::queue` 始终优先当前阻塞分片与紧邻分片，并置顶预取文件**首 `2 MiB` 与尾 `2 MiB`**（无论从头起播还是续播跳转均覆盖 MP4 `moov` / MKV `SeekHead & Cues` 索引）；`piece_tracker.rs` 允许对前 8 个高优先级流媒体/元数据分片在被慢节点阻塞超过 `6s` 时直接抢片并发送 `CANCEL`。

### 🐛 问题修复
- 修复小窗模式下居中播放/暂停键与缓冲提示重叠的问题（播放/暂停小键固定在底栏左侧并与居中缓冲提示互斥）。
- 修复横滑屏幕松手后因 `pointerInput` 捕获初始 `0f` 闭包导致未跳转目标位置的问题，同步补齐 `PlayerSeekBar` 的 `rememberUpdatedState` 保护。
- 修复拖动进度条时预览气泡撑高 `BoxWithConstraints` 导致进度条/底栏跳动的问题（固定高度并以 `layout(0, 0)` 零占位悬浮在轨道正上方）。

### ♻️ 重构与文档
- 统一封装并拆分 `MagPlayGlassIconButton`、`MagPlayGlassSegmentedTabRow`、`GlassBadge`、`GlassSliders`，全 App 统一跟随全局 `GlassConfig` 材质并接入 `Modifier.scrollEndHaptic()`。
- 精简 `AGENTS.md` 并按需拆分 `docs/CI_CD_AND_RELEASE.md` 与 `docs/GIT.md`。

### 🔧 构建与版本
- 统一版本为 `0.4.0`（Android `versionCode = 6`，iOS `CURRENT_PROJECT_VERSION = 6`；macOS `packageVersion` 按 jpackage 要求保持 `1.0.0`）。

[v0.4.0]: https://github.com/phj233/MagPlay/compare/v0.3.0...v0.4.0

## [v0.3.0] - 2026-12-26

### ✨ 新特性
- **节点实时速率、完成率与多维排序**：通过 `librqbit` 最小化补丁在 `/torrents/{id}/peer_stats` 暴露节点真实完成率（`is_seeder` / `have_pieces` / `total_pieces`），使用 EMA 指数移动平均平滑速率并过滤 `< 500ms` 过短采样抖动；节点页分离展示实时速率与累计流量，新增 `下载↓ / 上传↓ / 完成率↓ / 总下↓ / 总上↓ / 贡献↓` 排序。
- **有界 LRU 读缓存层**：新增 `storage_cache.rs`（`256 KiB` 分块、全局上限 `32 MiB`、写直通并按块失效），加速边下边播回拖与并发上传。
- **Tracker 自动订阅更新**：支持持久化配置订阅 URL 与启动 24 小时后台静默刷新；播放页 Tracker Tab 每 `15s` 自动探测（冷却缩短至 `10s`），新增 Tracker 立即强制探测并显示「探测中…」。
- **IP 黑/白名单过滤**：接入 `librqbit` 原生 `blocklist_url` / `allowlist_url`（支持 P2P / CIDR / `.gz`），不可达时启动自动降级跳过，避免离线或死链阻塞引擎。
- **客户端身份预设**：在「并发与性能」页支持切换汇报给 Tracker/Peer 的客户端名与 Peer ID 前缀（`rqbit 9.1.0`、`qBittorrent/5.0.4`、`Transmission/4.0.6`、`BitComet/2.09`、`Deluge/2.1.1` 及自定义）。

### ⚡ 性能与播放优化
- **跳转（Seek）快速响应**：
  - `librqbit` 补丁在 `FileStream::start_seek` 大幅跳转时主动取消远离新位置的在飞分片并发送 `Message::Cancel`，腾出请求槽位加速新分片拉取。
  - 默认 `maxRequestWindow` 从 `128` 收紧至 `64`（「边播低延迟」preset 收紧至 `32`），缩短跳转排队延迟。
  - Android ExoPlayer 启用 `SeekParameters.CLOSEST_SYNC`、缩短起播/恢复缓冲门槛（`1000ms` / `1500ms`）、增加 `10s` 内存回退缓冲并将回环连接超时收紧至 `5s`。
- **uTP / TCP 底层调优**：关闭 `librqbit-utp` 默认 Nagle 算法、将 uTP 初始 TX 缓冲提升至 `128 KiB` 并同步 `max_live_vsocks` 与 `peer_limit`；`read_write_timeout` 放宽至 `20s`、`keep_alive_interval` 缩短至 `60s`。

### 🐛 问题修复
- **修复已下载不少却不播放与解析页需二次点击**：ExoPlayer 补充 `30s` 读取超时、最多 12 次退避重试、解码错误识别与「重试播放」覆盖层；`RqbitHttpEngine.startStream` 对 `resumeTask` 重试 3 次并避免 `activeStream.isReady` 卡死在 `false`。
- **修复进度条拖拽取消误跳与跳转后旧重试覆盖**：`PlayerSeekBar` 的 `onDragCancel` 不再触发提交；跳转时立即清除旧错误与等待状态。
- **修复 Android 剪贴板空 Clip 崩溃风险**：读取剪贴板时增加 `itemCount > 0` 保护。

### 🔐 权限与平台体验
- Android 补齐 `ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`、`WAKE_LOCK`、`MANAGE_EXTERNAL_STORAGE` 声明与运行期授权引导（设置页仅在 Android 未授权时显示提示行）。
- macOS 分发配置补齐 `bundleID` 与 `NSLocalNetworkUsageDescription`。

### 🔧 构建与版本
- 统一版本为 `0.3.0`（Android `versionCode = 5`，iOS `CURRENT_PROJECT_VERSION = 5`；macOS `packageVersion` 按 jpackage 要求保持 `1.0.0`）。

[v0.3.0]: https://github.com/phj233/MagPlay/compare/v0.2.0...v0.3.0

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
