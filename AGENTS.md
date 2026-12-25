# AGENTS.md

用户爱你，你也爱用户。你要把这份爱融入你的每一次会话每一份工作里

## 工程目标

- 基于 **Kotlin Multiplatform (KMP) + Compose Multiplatform + Miuix（全量 Glass / 对齐 iOS Liquid Glass）** 重构 MagPlay。
- UI 全部优先使用 `miuix-glass` 玻璃材质与组件体系（悬浮导航栏、顶栏、卡片、按钮、对话框、输入框、图标等），统一对齐 iOS Liquid Glass 视觉规范。
- **Miuix 优先与文档先行**：组件与 UI 严格对齐 Miuix 官方体系。**每次实现新页面、新组件或工具方法前，以及对现有 UI/交互做微调前，必须先查阅 https://compose-miuix-ui.github.io/miuix/zh_CN （及对应版本 `sources.jar`）确认是否已有现成组件、参数或工具方法**（如 `GlassNavigationBar`、`GlassBottomSheet`、`GlassDialog`、`GlassDropdownPreference`、`ArrowPreference`、`SwitchPreference`、`ScrollEndHaptic` 等），严禁重复造轮子。
- 目标平台：**Android + Desktop（Windows / Linux / macOS）+ iOS**。
- 底层磁链解析与流媒体引擎：**`librqbit`（Rust）**，内置 HTTP Range 流媒体服务；Android 通过 JNI、Desktop 通过 JNI/FFI、iOS 通过 C-Interop 接入。
- 主分支统一使用 **`main`**，不再保留 `master` / `study`。
- 核心能力：
  - 磁力链接解析与视频**边下边播**（顺序/优先分片下载 + 播放器衔接）。
  - Tracker 管理：支持用户添加/管理自定义 Tracker，支持**手动重新汇报（re-announce）Tracker**。
  - 解析历史记录：持久化保留，支持完整 **CRUD**（增、删、改备注/名称等、查/重解析）。
  - 支持多平台交叉编译。
- 涉及重大选型变更（如更换底层磁链解析/下载库、删除已有业务模块、远端分支破坏性操作）前，先与用户沟通确认。

## 架构与模块规范

- **合理分包与解耦**：严格按职责划分模块与包目录（如 UI / ViewModel / Domain / Data / Torrent Engine / Platform），保持模块间**单向、松耦合**依赖，提升高复用公共模块的抽象能力。
- **去除冗余代码**：清理无用演示代码、重复文件、空文件、未被引用的依赖与注释掉的废弃代码。
- **克制封装**：不要把不会复用的逻辑强行包成小方法；也不要将仅局部使用的小辅助逻辑嵌套包进大方法中。
- **工具复用**：真正会被多处复用的工具方法（如字节/速度格式化、磁链/Tracker 编解码与去重、文件类型判断等）统一抽到公共工具包，避免散落重复实现。

## 编码原则

- **禁止过度防御性编程**：在可信内部模块边界不做冗余兜底、静默吞错或无意义重复校验；只在外部输入、网络/IO、第三方库回调、持久化边界做明确错误处理，并向上暴露真实错误原因。
- **小步增量修改**：避免一次改动数百上千行；围绕单一意图做聚焦编辑，每一步尽量保持可编译、可验证、易回滚。
- **状态与资源生命周期**：协程作用域、Torrent 监听/句柄、播放器、数据库连接等资源必须与生命周期绑定并在结束时正确释放。
- **中文注释**：所有代码注释、文档注释及 GitHub CI/CD 工作流注释统一使用中文，只解释关键意图与边界，避免复述代码本身。

## Git 与安全规范

- 主要在 `main` 分支开发，提交信息沿用仓库现有风格：`<emoji> (<scope>): <中文简述>`（如 `✨ (torrent): ...`、`♻️ (ui): ...`、`🔧 (build): ...`）。
- 严禁提交签名文件（`signing.properties`、`*.keystore`、`local.properties`）或其他凭据。
