#!/usr/bin/env bash
# 在 Linux/macOS 上交叉编译 magplay-torrent 静态库/动态库（支持 Desktop 与 iOS）
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

MODE="${1:-desktop}"

case "$MODE" in
  desktop)
    # 构建当前宿主平台 Desktop 动态库
    cargo build --release
    ;;
  ios-device)
    # 仅构建真机 arm64 静态库（用于 CI 打包未签名侧载 IPA，省去模拟器双架构与 XCFramework 耗时）
    export IPHONEOS_DEPLOYMENT_TARGET="15.0"
    export CMAKE_OSX_DEPLOYMENT_TARGET="15.0"
    rustup target add aarch64-apple-ios
    cargo rustc --lib --release --crate-type=staticlib --target aarch64-apple-ios
    ;;
  ios)
    # 统一 iOS 部署版本为 15.0，避免 aws-lc-sys 与 Rust 链接器版本不一致（___chkstk_darwin 缺失）
    export IPHONEOS_DEPLOYMENT_TARGET="15.0"
    export CMAKE_OSX_DEPLOYMENT_TARGET="15.0"

    # iOS 仅需静态库（staticlib），跳过 cdylib 链接以免触发多余符号检查
    rustup target add aarch64-apple-ios aarch64-apple-ios-sim x86_64-apple-ios
    cargo rustc --lib --release --crate-type=staticlib --target aarch64-apple-ios
    cargo rustc --lib --release --crate-type=staticlib --target aarch64-apple-ios-sim
    cargo rustc --lib --release --crate-type=staticlib --target x86_64-apple-ios

    mkdir -p build/ios-sim
    lipo -create \
      target/aarch64-apple-ios-sim/release/libmagplay_torrent.a \
      target/x86_64-apple-ios/release/libmagplay_torrent.a \
      -output build/ios-sim/libmagplay_torrent.a

    rm -rf build/MagPlayTorrent.xcframework
    xcodebuild -create-xcframework \
      -library target/aarch64-apple-ios/release/libmagplay_torrent.a -headers include \
      -library build/ios-sim/libmagplay_torrent.a -headers include \
      -output build/MagPlayTorrent.xcframework
    ;;
  *)
    echo "用法: $0 [desktop|ios-device|ios]" >&2
    exit 1
    ;;
esac
