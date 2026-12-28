#!/usr/bin/env bash
# 共用脚本：为 Android 指定的单个或多个 ABI 交叉编译 OpenSSL 静态库（no-jitter no-zstd）
# 用法：./scripts/build-openssl-android.sh [arm64-v8a ...]（不传参数时默认构建全部 4 个 ABI）
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OSSL_VER="${OPENSSL_VERSION:-3.5.10}"
API_LEVEL="${ANDROID_API_LEVEL:-26}"
export ANDROID_NDK_ROOT="${ANDROID_NDK_ROOT:-${ANDROID_HOME:-}/ndk/30.0.14904198}"
export PATH="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"

if [ ! -d "$ANDROID_NDK_ROOT" ]; then
  echo "未找到 ANDROID_NDK_ROOT: $ANDROID_NDK_ROOT" >&2
  exit 1
fi

if [ "$#" -gt 0 ]; then
  ABIS=("$@")
else
  ABIS=(arm64-v8a armeabi-v7a x86_64 x86)
fi

declare -A TARGETS=(
  [arm64-v8a]=android-arm64
  [armeabi-v7a]=android-arm
  [x86_64]=android-x86_64
  [x86]=android-x86
)

NEED_BUILD=0
for abi in "${ABIS[@]}"; do
  if [ ! -f "$ROOT/build/openssl-android-$abi/lib/libcrypto.a" ]; then
    NEED_BUILD=1
    break
  fi
done
if [ "$NEED_BUILD" -eq 0 ]; then
  echo "目标 ABI 的 OpenSSL $OSSL_VER 静态库均已就绪，跳过编译。"
  exit 0
fi

SRC_ROOT="$ROOT/build/openssl-src"
SRC_DIR="$SRC_ROOT/openssl-$OSSL_VER"
if [ ! -d "$SRC_DIR" ]; then
  mkdir -p "$SRC_ROOT"
  TARBALL="$ROOT/build/openssl-${OSSL_VER}.tar.gz"
  curl -fsSL "https://github.com/openssl/openssl/releases/download/openssl-${OSSL_VER}/openssl-${OSSL_VER}.tar.gz" -o "$TARBALL"
  tar -xzf "$TARBALL" -C "$SRC_ROOT"
  rm -f "$TARBALL"
fi

JOBS="$(nproc 2>/dev/null || echo 4)"
for abi in "${ABIS[@]}"; do
  TARGET="${TARGETS[$abi]:-}"
  if [ -z "$TARGET" ]; then
    echo "不支持的 ABI: $abi" >&2
    exit 1
  fi
  PREFIX="$ROOT/build/openssl-android-$abi"
  if [ -f "$PREFIX/lib/libcrypto.a" ]; then
    echo "跳过已存在的 OpenSSL ($abi)"
    continue
  fi
  echo "正在编译 Android $abi OpenSSL $OSSL_VER (API=$API_LEVEL)..."
  BUILD_DIR="$ROOT/build/openssl-build-$abi"
  mkdir -p "$BUILD_DIR"
  (
    cd "$BUILD_DIR"
    "$SRC_DIR/Configure" "$TARGET" \
      -D__ANDROID_API__="$API_LEVEL" \
      no-shared no-tests no-apps no-docs no-jitter no-zstd \
      --prefix="$PREFIX" --openssldir="$PREFIX"
    make -j"$JOBS"
    make install_sw
  )
done
