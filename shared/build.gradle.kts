plugins {
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    jvmToolchain(21)

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "top.phj233.magplay.shared"
        buildToolsVersion = "37.0.0"
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }
        minSdk = 26
        withHostTest {}
    }

    jvm("desktop")

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { target ->
        // 原生静态库按架构存放：真机直接用 Cargo 产物，模拟器使用 lipo 合并后的通用静态库
        val nativeLibraryDir = when (target.name) {
            "iosArm64" -> rootProject.file("native/magplay-torrent/target/aarch64-apple-ios/release")
            "iosSimulatorArm64" -> rootProject.file("native/magplay-torrent/build/ios-sim")
            else -> error("未配置 ${target.name} 的 magplay_torrent 静态库目录")
        }
        target.compilations.getByName("main") {
            cinterops {
                create("magplay_torrent") {
                    definitionFile.set(project.file("src/nativeInterop/cinterop/magplay_torrent.def"))
                    includeDirs(rootProject.file("native/magplay-torrent/include"))
                    // cinterop 需按其目标架构找到静态库，才能把库内嵌进生成的 klib
                    extraOpts("-libraryPath", nativeLibraryDir.absolutePath)
                }
            }
        }
    }

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.json)
            api(libs.ktor.client.core)
            api(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.cio)
        }
        named("desktopMain").dependencies {
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.ktor.client.cio)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}
