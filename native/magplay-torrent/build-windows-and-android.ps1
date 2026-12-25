# 在 Windows 上交叉编译 magplay-torrent 的桌面端与 Android 动态库
param(
    [string]$NdkPath = "$env:ANDROID_HOME\ndk\30.0.14904198",
    [string]$Profile = "release",
    [string[]]$Abis = @("arm64-v8a", "armeabi-v7a", "x86_64", "x86"),
    [switch]$SkipAndroid,
    [switch]$SkipWindows
)

$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    $profileDir = if ($Profile -eq "dev") { "debug" } else { $Profile }
    $profileArgs = if ($Profile -eq "release") {
        @("--release")
    } elseif ($Profile -eq "dev") {
        @()
    } else {
        @("--profile", $Profile)
    }

    if (-not $SkipWindows) {
        Write-Host "正在构建 Windows x86_64 动态库 ($Profile)..."
        cargo build @profileArgs --target x86_64-pc-windows-msvc
    }

    if (-not $SkipAndroid) {
        if (-not (Test-Path $NdkPath)) {
            throw "未找到 Android NDK: $NdkPath"
        }
        $toolchainBin = "$NdkPath\toolchains\llvm\prebuilt\windows-x86_64\bin"
        $jniOut = Join-Path $PSScriptRoot "..\..\androidApp\src\main\jniLibs"

        $allTargets = @(
            @{ Rust = "aarch64-linux-android"; Abi = "arm64-v8a"; Linker = "aarch64-linux-android26-clang.cmd" },
            @{ Rust = "armv7-linux-androideabi"; Abi = "armeabi-v7a"; Linker = "armv7a-linux-androideabi26-clang.cmd" },
            @{ Rust = "x86_64-linux-android"; Abi = "x86_64"; Linker = "x86_64-linux-android26-clang.cmd" },
            @{ Rust = "i686-linux-android"; Abi = "x86"; Linker = "i686-linux-android26-clang.cmd" }
        )
        $targets = $allTargets | Where-Object { $Abis -contains $_.Abi }

        foreach ($t in $targets) {
            Write-Host "正在交叉编译 Android $($t.Abi) ($($t.Rust), $Profile)..."
            $envName = "CARGO_TARGET_$($t.Rust.ToUpper().Replace('-', '_'))_LINKER"
            Set-Item -Path "Env:$envName" -Value "$toolchainBin\$($t.Linker)"
            cargo build @profileArgs --target $t.Rust
            $destDir = Join-Path $jniOut $t.Abi
            New-Item -ItemType Directory -Force -Path $destDir | Out-Null
            Copy-Item "target\$($t.Rust)\$profileDir\libmagplay_torrent.so" -Destination $destDir -Force
        }
    }
} finally {
    Pop-Location
}
