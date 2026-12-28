# CI/CD 与发版说明

涉及修改 `.github/workflows/`、`.github/actions/`、排查构建失败或发布新版本时参考本文档。

## 工作流目录结构

- `.github/workflows/ci.yml`：主编排入口（触发：`push` 到 `main` 或 `v*` 标签、`pull_request` 到 `main`、`workflow_dispatch`）。
  - 第一阶段：`shared-tests`（`ubuntu-latest` 执行 `./gradlew :shared:desktopTest`）。
  - 第二阶段：并行调用 `build-android.yml`、`build-desktop.yml`、`build-ios.yml`。
  - 第三阶段：仅在 `refs/tags/v*` 时调用 `release.yml` 汇总并发布 GitHub Release。
- `.github/actions/setup-jvm`：统一配置 JDK 21 与 Gradle 缓存。

## 各平台构建要点

### Android（`build-android.yml`）
- runner：`ubuntu-latest`；使用 CMake + NDK `30.0.14904198` 交叉编译 `arm64-v8a`、`armeabi-v7a`、`x86_64`、`x86` 四个 ABI 的 OpenSSL `3.5.10` 静态库与 `libmagplay_libtorrent.so`（含 `libtorrent 2.1.3`、`16 KB` 页对齐）。
- 缓存 Android SDK `platforms;android-37.2`、`build-tools;37.0.0` 与 `ndk;30.0.14904198`。
- 非 PR 且配置了以下 Secrets 时打签名 Release APK，否则回退 Debug APK：
  - `KEYSTORE`（Base64 编码的 keystore）
  - `SIGNING_KEY_ALIAS`
  - `SIGNING_KEY_PASSWORD`
  - `SIGNING_STORE_PASSWORD`

### Desktop（`build-desktop.yml`）
- 打包 Windows MSI、Linux DEB 与 macOS DMG。
- 因 macOS jpackage 限制 `CFBundleVersion` 主版本号必须 > 0，`composeApp/build.gradle.kts` 中通用 `packageVersion` 保持 `"1.0.0"`，`msiPackageVersion` / `debPackageVersion` 与项目版本同步。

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
   - `ci.yml` 已按 `github.sha` 配置并发组（`cancel-in-progress: true`），同时推送 `main` 与 `vX.Y.Z` 标签时会自动取消重复的 `main` 构建，仅保留标签发版流水线。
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
