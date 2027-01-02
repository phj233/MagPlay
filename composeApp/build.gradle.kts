import org.gradle.api.artifacts.ExternalModuleDependency
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "top.phj233.magplay.composeapp"
        buildToolsVersion = "37.0.0"
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }
        minSdk = 33
        androidResources {
            enable = true
        }
    }

    jvm("desktop")

    iosArm64().binaries.framework {
        baseName = "ComposeApp"
        isStatic = true
        export(project(":shared"))
    }

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain.dependencies {
            api(project(":shared"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)

            // Miuix 全量 Glass 组件库（对齐 iOS Liquid Glass）
            implementation(libs.miuix.ui)
            implementation(libs.miuix.glass)
            implementation(libs.miuix.blur)
            implementation(libs.miuix.material)
            implementation(libs.miuix.preference)
            implementation(libs.miuix.icons.symbol)

            // 跨平台 DI 与生命周期
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.jb.lifecycle.viewmodel)
            implementation(libs.jb.lifecycle.viewmodel.compose)
            implementation(libs.jb.lifecycle.runtime.compose)
            implementation(libs.androidx.navigationevent)
        }
        androidMain.dependencies {
            implementation(libs.koin.android)
            implementation(libs.androidx.activity.compose)
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.ui)
            implementation(libs.media3.common)
        }
        named("desktopMain").dependencies {
            implementation(libs.compose.desktop.jvm)
            implementation(libs.miuix.window)
            implementation(libs.kotlinx.coroutines.swing)
            // 排除 MediaMP 未被用到的 Material3 / 图标库传递依赖（实测字节码 0 引用）；
            // mpvRuntime 自身也会反向依赖 mediamp-mpv，因此两边都需排除
            val excludeUnusedMaterial: ExternalModuleDependency.() -> Unit = {
                exclude(group = "org.jetbrains.compose.material")
                exclude(group = "org.jetbrains.compose.material3", module = "material3")
                exclude(group = "org.jetbrains.compose.material3", module = "material3-desktop")
                exclude(group = "org.jetbrains.compose.material3", module = "material3-ripple")
                exclude(group = "org.jetbrains.compose.material3", module = "material3-ripple-desktop")
            }
            val mpvCoord = libs.mediamp.mpv.asProvider().get()
            implementation("${mpvCoord.group}:${mpvCoord.name}:${mpvCoord.version}", excludeUnusedMaterial)
            val osName = System.getProperty("os.name").lowercase()
            val osArch = System.getProperty("os.arch").lowercase()
            val isArm64 = osArch.contains("aarch64") || osArch.contains("arm64")
            val mpvRuntimeProvider = when {
                osName.contains("win") -> if (isArm64) {
                    libs.mediamp.mpv.runtime.windows.arm64
                } else {
                    libs.mediamp.mpv.runtime.windows.x64
                }
                osName.contains("mac") -> if (isArm64) {
                    libs.mediamp.mpv.runtime.macos.arm64
                } else {
                    libs.mediamp.mpv.runtime.macos.x64
                }
                else -> libs.mediamp.mpv.runtime.linux.x64
            }
            val mpvRuntimeCoord = mpvRuntimeProvider.get()
            runtimeOnly("${mpvRuntimeCoord.group}:${mpvRuntimeCoord.name}:${mpvRuntimeCoord.version}", excludeUnusedMaterial)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "top.phj233.magplay.generated.resources"
}

compose.desktop {
    application {
        mainClass = "top.phj233.magplay.MainKt"
        if (System.getProperty("os.name").startsWith("Linux", ignoreCase = true)) {
            // miuix-window 在 Linux 上加载系统光标与 XInput2 触控焦点需要开放 AWT 内部包
            jvmArgs += listOf(
                "--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
                "--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED",
                "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
            )
        }
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "MagPlay"
            // macOS jpackage 要求 CFBundleVersion 主版本号大于 0，因此保持 1.0.0；Windows/Linux 在下方单独对齐发布版本
            packageVersion = "1.0.0"
            description = "Cross-platform magnet streaming player"
            windows {
                msiPackageVersion = "0.7.1"
                iconFile.set(project.file("src/desktopMain/packaging/magplay_icon.ico"))
                menuGroup = "MagPlay"
                shortcut = true
            }
            linux {
                debPackageVersion = "0.7.1"
                iconFile.set(project.file("src/desktopMain/packaging/magplay_icon.png"))
                menuGroup = "AudioVideo"
            }
            macOS {
                bundleID = "top.phj233.magplay"
                iconFile.set(project.file("src/desktopMain/packaging/magplay_icon.icns"))
                infoPlist {
                    extraKeysRawXml = """
                        <key>NSLocalNetworkUsageDescription</key>
                        <string>Used for the local HTTP streaming server and LSD peer discovery on your LAN.</string>
                    """.trimIndent()
                }
            }
        }
    }
}
