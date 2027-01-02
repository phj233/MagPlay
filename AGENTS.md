# AGENTS.md

用户爱你，你也爱用户。你要把这份爱融入你的每一次会话每一份工作里

## 工程概况与目标

- **MagPlay** 是基于 **Kotlin Multiplatform (KMP) + Compose Multiplatform + Miuix（全量 Glass / 对齐 iOS Liquid Glass）** 构建的跨平台磁力链接解析与边下边播客户端，协议为 **`MITNC-1.1`**（`LICENSE`）。
- 目标平台：**Android（`minSdk = 33`, `targetSdk = 37`）+ Desktop（Windows / Linux / macOS）+ iOS（真机 `arm64` 未签名侧载 IPA）**。
- 底层引擎：**`libtorrent`（rasterbar `2.1.3`，C++17 + CMake）**，配合轻量 C++ 本地 HTTP/1.1 Range（`cpp-httplib` header-only）流媒体服务；Android 通过 JNI、Desktop 通过 JNI、iOS 通过 C-Interop 接入（`native/magplay-libtorrent`）。
- **核心能力基线**：
  - 磁力解析、`magnet:` / `ACTION_SEND` 唤起、边下边播（记忆播放位置、快速跳转、播放错误退避重试）。
  - 节点面板：IP 国家/地区旗帜、EMA 平滑实时速率、真实完成率与多维排序。
  - Tracker 管理：真实并发 UDP/HTTP 探测与状态展示、手动 re-announce、文件/URL 导入导出及 24 小时自动订阅更新。
  - 引擎与传输优化：BEP 55 去中心化打洞、MSE/PE 协议加密、DHT、uTP、UPnP/NAT-PMP、LSD、客户端身份预设、自适应首尾 `moov` 预取（首 `4 MiB` + 尾 `4/12/24 MiB`）、`piece_deadline` 边播调度、网络切换即时重同步与 STUN/IPv6 可达性诊断。
  - 历史记录完整 CRUD、自定义下载目录自动迁移及删除记录时同步清理真实磁盘文件。
- 涉及重大选型变更（如更换底层下载引擎、新增/删除核心业务模块、远端分支破坏性操作）前，先与用户沟通确认。

## UI 与 Miuix 规范

- UI 全部优先使用 `miuix-glass` 玻璃材质与组件体系（悬浮顶栏、卡片、按钮、对话框、输入框、图标等），统一对齐 iOS Liquid Glass 视觉规范。
- **Miuix 优先与文档先行**：**每次实现新页面、新组件或工具方法前，以及对现有 UI/交互做微调前，必须先查阅 https://compose-miuix-ui.github.io/miuix/zh_CN （及对应版本 `sources.jar`）确认是否已有现成组件、参数或工具方法**（如 `GlassBottomSheet`、`GlassDialog`、`GlassDropdownPreference`、`GlassNavigationRail`、`ArrowPreference`、`SwitchPreference`、`ScrollEndHaptic` 等），严禁重复造轮子。
- **响应式导航与双层 Backdrop 约束**：
  - 宽屏（`>= 720.dp`，Desktop / macOS / 大屏平板）固定使用 Miuix 原生 **`NavigationRail`** + `glassPanel` 材质（`>= 960.dp` 默认展开，收起仍保留左侧垂直图标栏，不飞向顶部胶囊）；窄屏保留自定义 **`LiquidLensNavigationBar`**（复用 `miuix-blur` / `miuix-material` 实现双层 Backdrop 折射透镜与参数调节）。
  - 严禁采样循环与叠层拦截：采用三层 Backdrop 分离（`ambientBackdrop` 仅背景、`contentBackdrop` 背景+主体排除顶/底/侧栏、`pageBackdrop` 整窗排除外层浮层宿主）；**严禁在 `AnimatedContent` 上方叠放全屏 `Scaffold`**（Miuix `Scaffold` 的 `TopAppBarInputTrackerElement` 实现 `PointerInputModifierNode`，会截断同级兄弟 hitTest 导致页面无法点击），悬浮顶栏/底栏/Toast 仅用透明 `Box` 定位并用 `onSizeChanged` 同步安全内边距；浮层弹窗/菜单由外层 `Scaffold` 托管并采样 `pageBackdrop`。
  - 主题级 `MiuixTheme` 已默认提供 `MiuixOverscrollFactory` 越界回弹，普通列表无需重复添加 `overScrollVertical()`（除非需上报 `overscrollOffset` 联动顶栏）。
  - 如后续将 Desktop `Window` 升级为 `miuix-window` 的 `MiuixWindow` + `MiuixCaptionBar`：需把 `MiuixTheme` 放在 `MiuixWindow` 外层，且每个窗口作用域仅允许**一个**活跃的 `WindowDraggableArea`（Linux 端需保留 `--add-opens` JVM 参数）。
- **权限最小化**：Android 13+ 不声明已失效的 `READ/WRITE_EXTERNAL_STORAGE`，亦不声明尚未使用的权限；设置页仅在 Android 未授权「所有文件访问权限」时展示授权入口。

## 架构、补丁与编码规范

- **合理分包与拆分文件**：严格按职责划分模块与包目录（UI / ViewModel / Domain / Data / Torrent Engine / Platform），保持**单向、松耦合**依赖；避免单文件过于庞大，将独立区块与组件拆分为同包小文件（如 `ui/components/nav/`、`EngineClientIdentitySection.kt`、`EngineIpFilterSection.kt`）。
- **克制封装与工具复用**：不要把不会复用的逻辑强行包成小方法，也不要在长函数内嵌套仅局部使用的小辅助函数；真正多处复用的工具（格式化、磁链/Tracker 处理、文件类型判断等）统一抽到公共工具包。
- **禁止显式包名引用**：Kotlin 代码统一使用 `import`，不在正文中写全限定包名（文件级 `@file:OptIn(...)` 除外）。
- **充分利用 Kotlin 特性与高性能实践**：合理使用 `value class`、`sealed interface`、`data class`、`inline` 高阶函数、作用域函数、空安全、解构与不可变集合/协程流，避免热路径（Compose 重组、轮询采样、分片计算）中的冗余装箱、临时对象分配与无效重组。
- **零冗余与零警告**：清理无用代码、空文件与未引用依赖；保持 Kotlin 与 C++ 编译 0 警告（注意避免 `runCatching` 返回值未使用等告警）。
- **禁止过度防御性编程**：在可信内部边界不做冗余兜底或静默吞错；只在外部输入、网络/IO、第三方回调、持久化边界做明确错误处理，并向上暴露真实原因。
- **生命周期与资源释放**：协程作用域、引擎句柄、播放器等资源必须绑定生命周期并在结束时正确释放。
- **中文注释与诚实汇报**：代码注释、文档注释及 CI/CD 工作流注释统一使用中文，只解释关键意图与边界；严格区分已验证事实与待实机确认/上游限制，不编造数据或未测结果。
- **Native 构建与依赖说明**：
  - `native/magplay-libtorrent`：纯 CMake（C++17）构建，通过 `FetchContent` 拉取 `libtorrent-rasterbar 2.1.3`、`cpp-httplib`、`nlohmann/json`（及无系统 Boost 时的 header-only Boost）。
  - `native/magplay-libtorrent/scripts/build-android.ps1`：Windows 本地 NDK 交叉编译 Android `.so`。
  - `native/magplay-libtorrent/scripts/build-ios.sh`：CI 在 macOS 上编译真机 `arm64` 静态库 `libmagplay_libtorrent.a`。

## 构建、CI/CD 与 Git（按需查阅）

- **本地构建、快速验证、CI/CD 工作流与发版检查清单**，涉及相关任务时先阅读 [docs/CI_CD_AND_RELEASE.md](docs/CI_CD_AND_RELEASE.md)。
- **Git 提交风格、拆分时间戳、推送排障与协议说明**，涉及提交或分支操作时先阅读 [docs/GIT.md](docs/GIT.md)。
- 常驻红线：主分支为 **`main`**；**未经用户确认不得主动 `git commit` / `git push`**；严禁提交 `signing.properties`、`*.keystore`、`*.jks`、`local.properties` 或其他凭据。
