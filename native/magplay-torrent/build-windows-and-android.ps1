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
        $env:PATH = "$toolchainBin;$env:PATH"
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
            $key = $t.Rust.ToUpper().Replace('-', '_')
            $ccKey = $t.Rust.Replace('-', '_')
            $clangPath = "$toolchainBin\$($t.Linker)"
            Set-Item -Path "Env:CARGO_TARGET_${key}_LINKER" -Value $clangPath
            Set-Item -Path "Env:CC_${ccKey}" -Value $clangPath
            Set-Item -Path "Env:CXX_${ccKey}" -Value ($clangPath -replace 'clang\.cmd$', 'clang++.cmd')
            Set-Item -Path "Env:AR_${ccKey}" -Value "$toolchainBin\llvm-ar.exe"
            Set-Item -Path "Env:RANLIB_${ccKey}" -Value "$toolchainBin\llvm-ranlib.exe"
            cargo build @profileArgs --target $t.Rust
            if ($LASTEXITCODE -ne 0) {
                throw "交叉编译 $($t.Abi) 失败（退出码 $LASTEXITCODE）"
            }
            $destDir = Join-Path $jniOut $t.Abi
            $targetRoot = if ($env:CARGO_TARGET_DIR) { $env:CARGO_TARGET_DIR } else { Join-Path $PSScriptRoot "target" }
            $soPath = Join-Path $targetRoot "$($t.Rust)\$profileDir\libmagplay_torrent.so"
            New-Item -ItemType Directory -Force -Path $destDir | Out-Null
            Copy-Item $soPath -Destination $destDir -Force
            Write-Host "已复制到 $destDir\libmagplay_torrent.so ($((Get-Item $soPath).Length) bytes)"
        }
    }
} finally {
    Pop-Location
}
