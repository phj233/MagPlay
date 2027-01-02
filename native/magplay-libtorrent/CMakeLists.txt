cmake_minimum_required(VERSION 3.22)
project(magplay_libtorrent VERSION 0.8.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

if(MSVC)
    # JDK/JBR 内置旧版 msvcp140.dll（如 14.29），MSVC 14.40+ 的 constexpr std::mutex 会在 _Mtx_lock 解引用空指针崩溃
    add_compile_definitions(_DISABLE_CONSTEXPR_MUTEX_CONSTRUCTOR)
endif()

option(MAGPLAY_BUILD_SHARED "构建共享库（Android / Desktop JNI）" ON)
option(MAGPLAY_BUILD_STATIC "构建静态库（iOS C-Interop）" OFF)
option(MAGPLAY_USE_OPENSSL "启用 OpenSSL（HTTPS Tracker、MSE/PE 加密与 HTTPS 列表拉取）" ON)
option(MAGPLAY_USE_SYSTEM_DEPS "优先查找系统安装的 libtorrent / Boost / OpenSSL" ON)

include(FetchContent)

# ---------- 1. OpenSSL ----------
set(MAGPLAY_HAS_OPENSSL OFF)
if(MAGPLAY_USE_OPENSSL)
    if(ANDROID OR (APPLE AND CMAKE_SYSTEM_NAME STREQUAL "iOS"))
        set(OPENSSL_USE_STATIC_LIBS ON CACHE BOOL "" FORCE)
    endif()
    # Android/iOS 交叉编译工具链限制了 CMAKE_FIND_ROOT_PATH_MODE_*，
    # 必须将显式传入的 OPENSSL_ROOT_DIR 加入查找根路径，并隔离宿主 pkg-config
    # 以防 FindOpenSSL 把 Ubuntu/macOS 宿主的 libjitterentropy.a / zstd 等写入链接参数
    if(OPENSSL_ROOT_DIR)
        list(APPEND CMAKE_FIND_ROOT_PATH "${OPENSSL_ROOT_DIR}")
        if(ANDROID OR (APPLE AND CMAKE_SYSTEM_NAME STREQUAL "iOS"))
            set(ENV{PKG_CONFIG_LIBDIR} "${OPENSSL_ROOT_DIR}/lib/pkgconfig")
            unset(ENV{PKG_CONFIG_PATH})
        endif()
    endif()
    find_package(OpenSSL QUIET)
    if(OpenSSL_FOUND)
        set(MAGPLAY_HAS_OPENSSL ON)
        message(STATUS "MagPlay: 已检测到 OpenSSL ${OPENSSL_VERSION}")
    else()
        message(WARNING "MagPlay: 未找到 OpenSSL，将关闭 HTTPS Tracker / MSE/PE 加密（可通过 OPENSSL_ROOT_DIR 指定）")
    endif()
endif()

# ---------- 2. header-only 依赖（cpp-httplib / nlohmann_json） ----------
FetchContent_Declare(
    httplib
    URL https://github.com/yhirose/cpp-httplib/archive/refs/tags/v0.18.3.tar.gz
    DOWNLOAD_EXTRACT_TIMESTAMP TRUE
)
set(HTTPLIB_INSTALL OFF CACHE BOOL "" FORCE)
set(HTTPLIB_COMPILE OFF CACHE BOOL "" FORCE)
set(HTTPLIB_REQUIRE_OPENSSL OFF CACHE BOOL "" FORCE)
FetchContent_MakeAvailable(httplib)

FetchContent_Declare(
    nlohmann_json
    URL https://github.com/nlohmann/json/releases/download/v3.11.3/json.tar.xz
    DOWNLOAD_EXTRACT_TIMESTAMP TRUE
)
set(JSON_BuildTests OFF CACHE BOOL "" FORCE)
set(JSON_Install OFF CACHE BOOL "" FORCE)
FetchContent_MakeAvailable(nlohmann_json)

# ---------- 3. Boost headers（libtorrent 2.0 仅需 header-only） ----------
set(BOOST_FOUND_SYS OFF)
if(MAGPLAY_USE_SYSTEM_DEPS)
    find_package(Boost 1.74 QUIET)
    if(Boost_FOUND)
        set(BOOST_FOUND_SYS ON)
        message(STATUS "MagPlay: 使用系统 Boost ${Boost_VERSION}")
    endif()
endif()

if(NOT BOOST_FOUND_SYS)
    FetchContent_Declare(
        boost_headers
        URL https://github.com/boostorg/boost/releases/download/boost-1.86.0/boost-1.86.0-b2-nodocs.tar.xz
        DOWNLOAD_EXTRACT_TIMESTAMP TRUE
    )
    FetchContent_GetProperties(boost_headers)
    if(NOT boost_headers_POPULATED)
        # boost_headers 仅使用头文件，不走 add_subdirectory，局部抑制 CMP0169 弃用提示
        if(POLICY CMP0169)
            cmake_policy(PUSH)
            cmake_policy(SET CMP0169 OLD)
            FetchContent_Populate(boost_headers)
            cmake_policy(POP)
        else()
            FetchContent_Populate(boost_headers)
        endif()
    endif()
    set(Boost_INCLUDE_DIR "${boost_headers_SOURCE_DIR}" CACHE PATH "" FORCE)
    set(Boost_INCLUDE_DIRS "${boost_headers_SOURCE_DIR}" CACHE PATH "" FORCE)
    set(Boost_FOUND TRUE CACHE BOOL "" FORCE)
    set(Boost_VERSION "1.86.0" CACHE STRING "" FORCE)
endif()

# ---------- 4. libtorrent-rasterbar 2.1.3（默认 pread_disk_io；有 OpenSSL 时自动开启 WebTorrent） ----------
set(LT_TARGET "")
if(MAGPLAY_USE_SYSTEM_DEPS)
    find_package(LibtorrentRasterbar 2.1 QUIET)
    if(LibtorrentRasterbar_FOUND)
        set(LT_TARGET LibtorrentRasterbar::torrent-rasterbar)
        message(STATUS "MagPlay: 使用系统 libtorrent ${LibtorrentRasterbar_VERSION}")
    endif()
endif()

if(NOT LT_TARGET)
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    set(static_runtime OFF CACHE BOOL "" FORCE)
    set(deprecated-functions OFF CACHE BOOL "" FORCE)
    set(dht ON CACHE BOOL "" FORCE)
    set(streaming ON CACHE BOOL "" FORCE)
    set(i2p OFF CACHE BOOL "" FORCE)
    set(build_tests OFF CACHE BOOL "" FORCE)
    set(build_examples OFF CACHE BOOL "" FORCE)
    set(build_tools OFF CACHE BOOL "" FORCE)
    set(python-bindings OFF CACHE BOOL "" FORCE)
    if(MAGPLAY_HAS_OPENSSL)
        set(encryption ON CACHE BOOL "" FORCE)
        set(webtorrent ON CACHE BOOL "" FORCE)
        set(gnutls OFF CACHE BOOL "" FORCE)
    else()
        set(encryption OFF CACHE BOOL "" FORCE)
        set(webtorrent OFF CACHE BOOL "" FORCE)
    endif()
    # Android/iOS 与 MinGW 下避免误触发 system Boost 查找
    set(boost-use-header-only ON CACHE BOOL "" FORCE)

    FetchContent_Declare(
        libtorrent
        URL https://github.com/arvidn/libtorrent/releases/download/v2.1.3/libtorrent-rasterbar-2.1.3.tar.gz
        DOWNLOAD_EXTRACT_TIMESTAMP TRUE
    )
    FetchContent_MakeAvailable(libtorrent)
    set(LT_TARGET torrent-rasterbar)
    # 屏蔽第三方 libtorrent 上游警告，自研目标仍保持严格 -Wall -Wextra
    if(TARGET torrent-rasterbar)
        if(MSVC)
            target_compile_options(torrent-rasterbar PRIVATE /w)
        else()
            target_compile_options(torrent-rasterbar PRIVATE -w)
        endif()
    endif()
endif()

# ---------- 5. MagPlay 原生引擎源码 ----------
set(MAGPLAY_LT_SOURCES
    src/engine.cpp
    src/engine_helpers.cpp
    src/engine_torrents.cpp
    src/engine_stats.cpp
    src/engine_streaming.cpp
    src/http_server.cpp
    src/tracker_ops.cpp
    src/network_diag.cpp
    src/c_api.cpp
    src/mcp/mcp_server.cpp
    src/mcp/tools_engine.cpp
    src/mcp/tools_torrent.cpp
    src/mcp/tools_streaming.cpp
    src/mcp/tools_peers_trackers.cpp
    src/mcp/tools_settings.cpp
)

if(NOT APPLE OR NOT CMAKE_SYSTEM_NAME STREQUAL "iOS")
    list(APPEND MAGPLAY_LT_SOURCES src/jni_bridge.cpp)
endif()

if(MAGPLAY_BUILD_STATIC)
    add_library(magplay_libtorrent_static STATIC ${MAGPLAY_LT_SOURCES})
    set_target_properties(magplay_libtorrent_static PROPERTIES OUTPUT_NAME magplay_libtorrent)
    set(ACTIVE_TARGETS magplay_libtorrent_static)
endif()

if(MAGPLAY_BUILD_SHARED)
    add_library(magplay_libtorrent SHARED ${MAGPLAY_LT_SOURCES})
    list(APPEND ACTIVE_TARGETS magplay_libtorrent)
endif()

# Android / Desktop JNI 头文件查找
if(NOT (APPLE AND CMAKE_SYSTEM_NAME STREQUAL "iOS"))
    if(NOT ANDROID)
        find_package(JNI REQUIRED)
    endif()
endif()

find_package(Threads REQUIRED)

foreach(tgt IN LISTS ACTIVE_TARGETS)
    target_include_directories(${tgt}
        PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/include
        PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/src
    )
    if(NOT ANDROID AND NOT (APPLE AND CMAKE_SYSTEM_NAME STREQUAL "iOS"))
        target_include_directories(${tgt} PRIVATE ${JNI_INCLUDE_DIRS})
    endif()
    target_link_libraries(${tgt}
        PRIVATE
            ${LT_TARGET}
            httplib::httplib
            nlohmann_json::nlohmann_json
            Threads::Threads
    )
    if(MAGPLAY_HAS_OPENSSL)
        target_link_libraries(${tgt} PRIVATE OpenSSL::SSL OpenSSL::Crypto)
        target_compile_definitions(${tgt} PRIVATE MAGPLAY_HAS_OPENSSL=1 CPPHTTPLIB_OPENSSL_SUPPORT=1)
    endif()
    if(ANDROID)
        target_link_libraries(${tgt} PRIVATE log android)
        # 显式对齐 16 KB ELF 页大小，兼容 Android 15+ 16 KB 页面设备
        target_link_options(${tgt} PRIVATE "-Wl,-z,max-page-size=16384")
    elseif(WIN32)
        target_compile_definitions(${tgt} PRIVATE NOMINMAX WIN32_LEAN_AND_MEAN)
        target_link_libraries(${tgt} PRIVATE ws2_32 iphlpapi bcrypt crypt32)
    endif()
    if(MSVC)
        target_compile_options(${tgt} PRIVATE /W3 /utf-8)
    else()
        target_compile_options(${tgt} PRIVATE -Wall -Wextra -Wno-unused-parameter)
    endif()
endforeach()
