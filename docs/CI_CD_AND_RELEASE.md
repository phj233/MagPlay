# CI/CD 与发版说明

涉及修改 `.github/workflows/`、`.github/actions/`、排查构建失败或发布新版本时参考本文档。

## 工作流目录结构

- `.github/workflows/ci.yml`：主编排入口（触发：推送 **`v*` 标签**、`pull_request` 到 `main`、`workflow_dispatch`；直接推送 `main` 不触发）。
  - `shared-tests` 与 `android-build`、`desktop-build`、`ios-build` **完全并行**执行（不再串行阻塞关键路径）。
  - `release` 仅在 `refs/tags/v*` 且单测与三端构建全部通过时汇总并发布 GitHub Release。
- `.github/workflows/warm-cache.yml`：手动触发的缓存预热工作流（`workflow_dispatch`），在 `main` 分支上运行一次即可将 Android SDK、四架构 OpenSSL、FetchContent 源码与 `ccache`（`libtorrent-rasterbar`）缓存写入 `refs/heads/main`，供后续所有 `v*` 标签跨版本只读命中（依赖版本升级时再手动重跑）。
- `.github/actions/setup-jvm`：统一配置 JDK 21 与 Gradle 缓存。

## 各平台构建要点

### Android（`build-android.yml`）
- runner：`ubuntu-latest`；`android-native` matrix **并行**交叉编译 `arm64-v8a`、`armeabi-v7a`、`x86_64`、`x86` 四个 ABI（复用 `scripts/build-openssl-android.sh`，接入 `ccache` 与 `-DFETCHCONTENT_SOURCE_DIR_*`），再由 `android-apk` 汇总打入 `jniLibs` 打包 APK。
- `android-apk` 缓存恢复前先移交预置 `build-tools/37.0.0` 目录权限（消除 `tar exit code 2`），仅按需安装缺失的 SDK/NDK 组件。
- 非 PR 且配置了以下 Secrets 时打签名 Release APK，否则回退 Debug APK：
  - `KEYSTORE`（Base64 编码的 keystore）
  - `SIGNING_KEY_ALIAS`
  - `SIGNING_KEY_PASSWORD`
  - `SIGNING_STORE_PASSWORD`

### Desktop（`build-desktop.yml`）
- 打包 Windows MSI、Linux DEB 与 macOS DMG。
- 因 macOS jpackage 限制 `CFBundleVersion` 主版本号必须 > 0，`composeApp/build.gradle.kts` 中通用 `packageVersion` 保持 `"1.0.0"`，`msiPackageVersion` / `debPackageVersion` 与项目版本同步。
- 三端打包图标统一放在 `composeApp/src/desktopMain/packaging/`（`magplay_icon.ico` / `magplay_icon.icns` / `magplay_icon.png`），运行时窗口与 Dock/任务栏图标使用 `composeApp/src/desktopMain/resources/magplay_icon.png`。
- Windows MSVC 构建启用 `_DISABLE_CONSTEXPR_MUTEX_CONSTRUCTOR`，避免 JBR 21 内置旧版 `msvcp140.dll` 下 `_Mtx_lock` 空指针崩溃；`NativeLibtorrent.kt` 兼容预加载 OpenSSL `4.x / 3.x` DLL（先 `libcrypto-*` 后 `libssl-*`）。
- Linux 下已按 `miuix-window` 文档配置 `--add-opens` JVM 参数；`composeApp/src/desktopMain/resources/*.{dll,so,dylib}` 已加入 `.gitignore`，避免本地编译产物污染仓库。

### iOS（`build-ios.yml`）
- runner：`macos-latest`；`IPHONEOS_DEPLOYMENT_TARGET="15.0"`。
- 仅编译真机目标 `arm64`，调用 `native/magplay-libtorrent/scripts/build-ios.sh` 生成 `libmagplay_libtorrent.a`。
- 缓存 `~/.konan`（Kotlin/Native LLVM 工具链）。
- 使用 `xcodegen generate` 生成工程并打包未签名 `MagPlay-ios-arm64-unsigned.ipa`（供用户自签侧载）。
- 主要耗时在 `:composeApp:linkReleaseFrameworkIosArm64`（LLVM `-O2` 全量静态链接）。

## 发版检查清单（`vX.Y.Z`）

1. **同步递增版本号**：
   - `androidApp/build.gradle.kts`：`versionName = "X.Y.Z"`、`versionCode` +1。
   - `composeApp/build.gradle.kts`：`msiPackageVersion`、`debPackageVersion` 改为 `"X.Y.Z"`；**macOS 通用 `packageVersion` 保持 `"1.0.0"`**。
   - `iosApp/project.yml`：`MARKETING_VERSION: "X.Y.Z"`、`CURRENT_PROJECT_VERSION` +1。
   - `native/magplay-libtorrent/CMakeLists.txt`：`project(magplay_libtorrent VERSION X.Y.Z ...)`。
   - `README.md`：顶部 `version-vX.Y.Z` 徽章。
2. **更新 `CHANGELOG.md`**：在顶部新增 `## [vX.Y.Z] - YYYY-MM-DD`，按 `✨ 新特性` / `⚡ 性能与播放优化` / `🐛 问题修复` / `🔐 权限与平台体验` / `🔧 构建与版本` 分类记录实际变更并补上 compare 链接。
3. **打标签并推送触发发版**：
   - 直接推送 `main` 不会触发 `ci.yml`；仅推送 `vX.Y.Z` 标签时触发全平台构建与 Release 发布。
   - 如升级了 OpenSSL / `libtorrent` / SDK 版本，在 `main` 上手动执行一次 `gh workflow run warm-cache.yml --ref main` 更新共享缓存即可。
4. **Release 命名与产物核对（`release.yml`）**：
   - 标题表达式须使用 `MagPlay ${{ github.ref_name }}`（勿写成 shell 变量 `${GITHUB_REF_NAME}`）。
   - 统一命名为 `MagPlay-v{version}-*`，核对全部 9 个资产齐全：
     - `MagPlay-v{version}-android-{arm64-v8a,armeabi-v7a,universal,x86,x86_64}.apk`
     - `MagPlay-v{version}-ios-arm64-unsigned.ipa`
     - `MagPlay-v{version}-linux-x64.deb`
     - `MagPlay-v{version}-macos-arm64.dmg`
     - `MagPlay-v{version}-windows-x64.msi`

## 本地常用验证命令（Windows）

- 项目不使用 Gradle Wrapper，统一使用 `F:\codingEnv\gradle-9.9.3` 与 `F:\codingEnv\Java\jbrsdk-21.0.9-windows-x64-b895.149`（`graalvm-jdk-21.0.2` 的 `jlink` 与 `android-37.2` 不兼容）。
- CMake 与交叉编译组件：`F:\codingEnv\C\winlibs\mingw64\bin`（`cmake` / `ninja` / `nasm` / `readelf`）、`F:\codingEnv\Android\SDK\ndk\30.0.14904198`；本地静态编译 OpenSSL `3.5.10` 需 `F:\codingEnv\msys64`（`perl` + `make`）。
- CMake 快速编译 Android `arm64-v8a`：
  ```powershell
  powershell -ExecutionPolicy Bypass -File "native/magplay-libtorrent/scripts/build-android.ps1" -Abis arm64-v8a
  ```
- Android 快速打包 + Desktop 编译 + 共享单测：
  ```powershell
  & "F:\codingEnv\gradle-9.9.3\bin\gradle.bat" :androidApp:assembleRelease :composeApp:compileKotlinDesktop :shared:desktopTest "-Pmagplay.abis=arm64-v8a" --offline
  ```
- 修改 C++ 代码后务必核对 `androidApp/build/outputs/apk/release/androidApp-arm64-v8a-release.apk` 内 `lib/arm64-v8a/libmagplay_libtorrent.so` 与 `androidApp/src/main/jniLibs/arm64-v8a/libmagplay_libtorrent.so` 字节数完全一致。
