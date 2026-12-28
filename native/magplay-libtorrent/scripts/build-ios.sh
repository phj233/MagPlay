#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEPLOY_TARGET="${IPHONEOS_DEPLOYMENT_TARGET:-15.0}"
BUILD_DIR="$ROOT/build/ios-arm64"
OPENSSL_VERSION="3.5.10"
OPENSSL_PREFIX="$ROOT/build/openssl-ios-arm64"

if [ ! -f "$OPENSSL_PREFIX/lib/libcrypto.a" ]; then
  echo "正在为 iOS arm64 静态编译 OpenSSL $OPENSSL_VERSION..."
  SRC_ROOT="$ROOT/build/openssl-src"
  TARBALL="$ROOT/build/openssl-$OPENSSL_VERSION.tar.gz"
  SRC_DIR="$SRC_ROOT/openssl-$OPENSSL_VERSION"
  mkdir -p "$SRC_ROOT"
  [ -f "$TARBALL" ] || curl -fsSL "https://github.com/openssl/openssl/releases/download/openssl-$OPENSSL_VERSION/openssl-$OPENSSL_VERSION.tar.gz" -o "$TARBALL"
  [ -d "$SRC_DIR" ] || tar -xzf "$TARBALL" -C "$SRC_ROOT"

  OSSL_BUILD="$ROOT/build/openssl-build-ios-arm64"
  mkdir -p "$OSSL_BUILD"
  (
    cd "$OSSL_BUILD"
    "$SRC_DIR/Configure" ios64-xcrun \
      -mios-version-min="$DEPLOY_TARGET" \
      no-shared no-tests no-apps no-docs no-jitter no-zstd \
      --prefix="$OPENSSL_PREFIX" \
      --openssldir="$OPENSSL_PREFIX"
    make -j"$(sysctl -n hw.ncpu)"
    make install_sw
  )
  rm -rf "$OSSL_BUILD"
fi

if [ "${OPENSSL_ONLY:-0}" = "1" ]; then
  echo "OPENSSL_ONLY=1，跳过 libmagplay_libtorrent.a 编译。"
  exit 0
fi

echo "正在编译 iOS 真机 arm64 libmagplay_libtorrent.a (Deployment Target=$DEPLOY_TARGET, OpenSSL=ON)..."

unset PKG_CONFIG_PATH
export PKG_CONFIG_LIBDIR="$OPENSSL_PREFIX/lib/pkgconfig"

FETCH_ARGS=()
for dep in httplib nlohmann_json boost_headers libtorrent; do
  SRC="$BUILD_DIR/_deps/${dep}-src"
  if [ -d "$SRC" ] && [ -n "$(ls -A "$SRC" 2>/dev/null)" ]; then
    UPPER="$(echo "$dep" | tr '[:lower:]' '[:upper:]')"
    FETCH_ARGS+=("-DFETCHCONTENT_SOURCE_DIR_${UPPER}=$SRC")
  fi
done

CCACHE_ARGS=()
if command -v ccache >/dev/null 2>&1; then
  CCACHE_ARGS+=("-DCMAKE_C_COMPILER_LAUNCHER=ccache" "-DCMAKE_CXX_COMPILER_LAUNCHER=ccache")
fi

cmake -S "$ROOT" -B "$BUILD_DIR" -G Ninja \
  -DCMAKE_SYSTEM_NAME=iOS \
  -DCMAKE_OSX_ARCHITECTURES=arm64 \
  -DCMAKE_OSX_DEPLOYMENT_TARGET="$DEPLOY_TARGET" \
  -DCMAKE_BUILD_TYPE=Release \
  -DMAGPLAY_BUILD_SHARED=OFF \
  -DMAGPLAY_BUILD_STATIC=ON \
  -DMAGPLAY_USE_OPENSSL=ON \
  -DOPENSSL_ROOT_DIR="$OPENSSL_PREFIX" \
  -DMAGPLAY_USE_SYSTEM_DEPS=OFF \
  ${FETCH_ARGS[@]+"${FETCH_ARGS[@]}"} \
  ${CCACHE_ARGS[@]+"${CCACHE_ARGS[@]}"}

if [ "${CONFIGURE_ONLY:-0}" = "1" ]; then
  echo "CONFIGURE_ONLY=1，仅完成 CMake configure。"
  exit 0
fi

if [ -n "${CMAKE_TARGET:-}" ]; then
  cmake --build "$BUILD_DIR" --config Release --target "$CMAKE_TARGET" -j
  exit 0
fi

cmake --build "$BUILD_DIR" --config Release -j

# 将 libmagplay_libtorrent.a 与 libtorrent / libdatachannel / OpenSSL 等依赖合并为单一静态库，
# 避免 Kotlin/Native cinterop 与 Xcode 链接时缺少符号
SELF_LIB="$BUILD_DIR/libmagplay_libtorrent_self.a"
mv "$BUILD_DIR/libmagplay_libtorrent.a" "$SELF_LIB"
ARCHIVES=("$SELF_LIB")
while IFS= read -r a; do
  ARCHIVES+=("$a")
done < <(find "$BUILD_DIR/_deps" -name '*.a' -type f | sort)
[ -f "$OPENSSL_PREFIX/lib/libssl.a" ] && ARCHIVES+=("$OPENSSL_PREFIX/lib/libssl.a")
[ -f "$OPENSSL_PREFIX/lib/libcrypto.a" ] && ARCHIVES+=("$OPENSSL_PREFIX/lib/libcrypto.a")
libtool -static -o "$BUILD_DIR/libmagplay_libtorrent.a" "${ARCHIVES[@]}"
rm -f "$SELF_LIB"
ls -lh "$BUILD_DIR/libmagplay_libtorrent.a"
