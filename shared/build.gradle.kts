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

    iosArm64().compilations.getByName("main") {
        // 仅保留真机 arm64（用于未签名 IPA 侧载），静态库由 CMake 生成 libmagplay_libtorrent.a
        cinterops {
            create("magplay_libtorrent") {
                definitionFile.set(project.file("src/nativeInterop/cinterop/magplay_libtorrent.def"))
                includeDirs(rootProject.file("native/magplay-libtorrent/include"))
                extraOpts("-libraryPath", rootProject.file("native/magplay-libtorrent/build/ios-arm64").absolutePath)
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
