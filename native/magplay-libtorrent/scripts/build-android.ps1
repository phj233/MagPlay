param(
    [string[]]$Abis = @("arm64-v8a"),
    [string]$BuildType = "Release",
    [switch]$SkipOpenSsl = $false
)

$ErrorActionPreference = "Stop"

$Root = Resolve-Path "$PSScriptRoot\.."
$RepoRoot = Resolve-Path "$Root\..\.."
$Ndk = if ($env:ANDROID_NDK_HOME) { $env:ANDROID_NDK_HOME } else { "F:\codingEnv\Android\SDK\ndk\30.0.14904198" }
if (-not (Test-Path $Ndk)) {
    throw "未找到 Android NDK：$Ndk"
}

$Toolchain = "$Ndk\build\cmake\android.toolchain.cmake"
$NdkBin = "$Ndk\toolchains\llvm\prebuilt\windows-x86_64\bin"
$Strip = "$NdkBin\llvm-strip.exe"
$MsysBash = @(
    "F:\codingEnv\msys64\usr\bin\bash.exe",
    "C:\msys64\usr\bin\bash.exe"
) | Where-Object { Test-Path $_ } | Select-Object -First 1

function ConvertTo-MsysPath([string]$Path) {
    $posix = $Path -replace '\\', '/'
    if ($posix -match '^([A-Za-z]):/(.*)$') {
        return "/$($matches[1].ToLower())/$($matches[2])"
    }
    return $posix
}

$OpenSslVersion = "3.5.10"
$OpenSslUrl = "https://github.com/openssl/openssl/releases/download/openssl-$OpenSslVersion/openssl-$OpenSslVersion.tar.gz"

$AbiToOpenSsl = @{
    "arm64-v8a"   = "android-arm64"
    "armeabi-v7a" = "android-arm"
    "x86_64"      = "android-x86_64"
    "x86"         = "android-x86"
}

foreach ($abi in $Abis) {
    $ExtraArgs = @()
    if (-not $SkipOpenSsl) {
        $OpenSslPrefix = "$Root\build\openssl-android-$abi"
        if (-not (Test-Path "$OpenSslPrefix\lib\libcrypto.a")) {
            Write-Host "正在为 $abi 静态编译 OpenSSL $OpenSslVersion..."
            if (-not $MsysBash) {
                throw "未找到 MSYS2 bash（请安装到 F:\codingEnv\msys64 并安装 perl、make）"
            }
            $SrcRoot = "$Root\build\openssl-src"
            $Tarball = "$Root\build\openssl-$OpenSslVersion.tar.gz"
            $SrcDir = "$SrcRoot\openssl-$OpenSslVersion"
            New-Item -ItemType Directory -Force -Path $SrcRoot | Out-Null
            if (-not (Test-Path $Tarball)) {
                curl.exe -fsSL "$OpenSslUrl" -o "$Tarball"
                if ($LASTEXITCODE -ne 0) { throw "下载 OpenSSL 失败" }
            }
            if (-not (Test-Path $SrcDir)) {
                tar -xzf "$Tarball" -C "$SrcRoot"
                if ($LASTEXITCODE -ne 0) { throw "解压 OpenSSL 失败" }
            }

            $OsslBuild = "$Root\build\openssl-build-$abi"
            New-Item -ItemType Directory -Force -Path $OsslBuild | Out-Null
            $Target = $AbiToOpenSsl[$abi]
            $NdkMsys = ConvertTo-MsysPath $Ndk
            $NdkBinMsys = ConvertTo-MsysPath $NdkBin
            $SrcDirMsys = ConvertTo-MsysPath $SrcDir
            $OsslBuildMsys = ConvertTo-MsysPath $OsslBuild
            $PrefixMsys = ConvertTo-MsysPath $OpenSslPrefix
            $Jobs = [Environment]::ProcessorCount

            # OpenSSL unix-Makefile.tmpl 要求 Unix 语义 Perl 与 make，统一在 MSYS2 中构建
            $BuildCmd = @"
set -euo pipefail
export ANDROID_NDK_ROOT='$NdkMsys'
export PATH='${NdkBinMsys}:/usr/bin:/bin'
unset PERL5LIB
cd '$OsslBuildMsys'
perl '$SrcDirMsys/Configure' '$Target' -D__ANDROID_API__=26 no-shared no-tests no-apps no-docs --prefix='$PrefixMsys' --openssldir='$PrefixMsys'
make -j$Jobs
make install_sw
"@
            $env:MSYSTEM = "MSYS"
            $env:CHERE_INVOKING = "1"
            & $MsysBash -lc ($BuildCmd -replace "`r`n", "`n")
            if ($LASTEXITCODE -ne 0) { throw "OpenSSL 构建失败 ($abi)" }
        }
        $ExtraArgs += "-DOPENSSL_ROOT_DIR=$OpenSslPrefix"
        $ExtraArgs += "-DOPENSSL_INCLUDE_DIR=$OpenSslPrefix\include"
        $ExtraArgs += "-DOPENSSL_SSL_LIBRARY=$OpenSslPrefix\lib\libssl.a"
        $ExtraArgs += "-DOPENSSL_CRYPTO_LIBRARY=$OpenSslPrefix\lib\libcrypto.a"
        $ExtraArgs += "-DMAGPLAY_USE_OPENSSL=ON"
    } else {
        $ExtraArgs += "-DMAGPLAY_USE_OPENSSL=OFF"
    }

    Write-Host "正在交叉编译 Android $abi ($BuildType, OpenSSL=$(-not $SkipOpenSsl))..."
    $BuildDir = "$Root\build\android-$abi"
    cmake -S "$Root" -B "$BuildDir" -G Ninja `
        "-DCMAKE_TOOLCHAIN_FILE=$Toolchain" `
        "-DANDROID_ABI=$abi" `
        "-DANDROID_PLATFORM=android-26" `
        "-DCMAKE_BUILD_TYPE=$BuildType" `
        "-DMAGPLAY_BUILD_SHARED=ON" `
        "-DMAGPLAY_BUILD_STATIC=OFF" `
        "-DMAGPLAY_USE_SYSTEM_DEPS=OFF" `
        @ExtraArgs
    if ($LASTEXITCODE -ne 0) { throw "CMake configure 失败 ($abi)" }

    cmake --build "$BuildDir" --config $BuildType -j
    if ($LASTEXITCODE -ne 0) { throw "CMake build 失败 ($abi)" }

    $OutDir = "$RepoRoot\androidApp\src\main\jniLibs\$abi"
    New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
    $So = "$BuildDir\libmagplay_libtorrent.so"
    if (Test-Path $Strip) {
        & $Strip --strip-unneeded $So
    }
    Copy-Item -Force $So "$OutDir\libmagplay_libtorrent.so"
    Write-Host "已复制到 $OutDir\libmagplay_libtorrent.so ($((Get-Item $So).Length) 字节)"
}
