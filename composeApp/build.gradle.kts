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
            implementation(libs.miuix.squircle)
            implementation(libs.miuix.icons.symbol)

            // 跨平台 DI 与生命周期/导航
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.jb.lifecycle.viewmodel)
            implementation(libs.jb.lifecycle.viewmodel.compose)
            implementation(libs.jb.lifecycle.runtime.compose)
            implementation(libs.jb.navigation.compose)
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
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "MagPlay"
            // macOS jpackage 要求 CFBundleVersion 主版本号大于 0，因此保持 1.0.0；Windows/Linux 在下方单独对齐 0.2.0
            packageVersion = "1.0.0"
            description = "Cross-platform magnet streaming player"
            windows {
                msiPackageVersion = "0.7.1"
            }
            linux {
                debPackageVersion = "0.7.1"
            }
            macOS {
                bundleID = "top.phj233.magplay"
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
