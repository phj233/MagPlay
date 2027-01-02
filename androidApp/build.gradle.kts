import java.util.*

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// 从根项目 signing.properties 读取本地签名配置，CI 环境下使用环境变量。
val signProperties = Properties().apply {
    val signFile = rootProject.file("signing.properties")
    if (signFile.exists()) {
        signFile.inputStream().use(::load)
    }
}

android {
    namespace = "top.phj233.magplay"
    buildToolsVersion = "37.0.0"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "top.phj233.magplay"
        minSdk = 33
        targetSdk = 37
        versionCode = 10
        versionName = "0.7.1"
    }

    // 支持通过 -Pmagplay.abis=arm64-v8a 在本地调试时只打包单个 ABI 以加速构建
    val abiOverride = (findProperty("magplay.abis") as String?)
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.toTypedArray()

    splits {
        abi {
            isEnable = true
            reset()
            if (!abiOverride.isNullOrEmpty()) {
                include(*abiOverride)
                isUniversalApk = false
            } else {
                include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
                isUniversalApk = true
            }
        }
    }

    signingConfigs {
        val isCi = System.getenv("GITHUB_ACTIONS") == "true"
        val hasLocalSign = signProperties.getProperty("storeFile") != null
        if (isCi || hasLocalSign) {
            create("release") {
                if (isCi) {
                    storeFile = file("release.keystore")
                    storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                    keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                    keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
                } else {
                    storeFile = file(signProperties.getProperty("storeFile").replace("\"", ""))
                    storePassword = signProperties.getProperty("storePassword")
                    keyAlias = signProperties.getProperty("keyAlias")
                    keyPassword = signProperties.getProperty("keyPassword")
                }
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/*.version",
                "/META-INF/kotlin-project-structure-metadata.json",
                "DebugProbesKt.bin",
            )
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(project(":composeApp"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
}
