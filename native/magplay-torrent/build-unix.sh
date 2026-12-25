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
  ios)
    # 构建 iOS 真机与模拟器静态库（仅在 macOS 上可用）
    rustup target add aarch64-apple-ios aarch64-apple-ios-sim x86_64-apple-ios
    cargo build --release --target aarch64-apple-ios
    cargo build --release --target aarch64-apple-ios-sim
    cargo build --release --target x86_64-apple-ios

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
    echo "用法: $0 [desktop|ios]" >&2
    exit 1
    ;;
esac
