import java.util.*

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.ksp)
    alias(libs.plugins.compose.compiler)
}

val signProperties = Properties().apply {
    val signFile = rootProject.file("signing.properties")
    if (signFile.exists()) {
        println("Found signing.properties at ${signFile.absolutePath}")
        signFile.inputStream().use { stream ->
            load(stream)
        }
        println("Loaded properties: ${this.propertyNames().toList()}")
    } else {
        println("signing.properties not found at ${signFile.absolutePath}")
    }
}

android {
    namespace = "top.phj233.magplay"
    compileSdk = 35

    defaultConfig {
        applicationId = "top.phj233.magplay"
        targetSdk = 35
        minSdk = 26
        versionCode = 1
        versionName = "1.0"

        multiDexEnabled = true
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
        }
    }

    android.applicationVariants.all {
        val variant = this
        variant.outputs
            .map { it as com.android.build.gradle.internal.api.BaseVariantOutputImpl }
            .forEach { output ->
                val arch = output.filters.find { it.filterType == "ABI" }?.identifier ?: "universal"
                val outputFileName = "MagPlay_v${variant.versionName}_${variant.buildType.name}_${arch}.apk"
                output.outputFileName = outputFileName
            }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
            isUniversalApk = true
        }
    }
    signingConfigs {
        create("release") {
            val isGithubAction = System.getenv("GITHUB_ACTIONS") == "true"
            println("isGithubAction: $isGithubAction")
            if (isGithubAction) {
                storeFile = file("release.keystore")
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            } else {
                val keystorePath = signProperties.getProperty("storeFile")?.replace("\"", "") 
                    ?: throw GradleException("storeFile not found in signing.properties")
                println("Using keystore at: $keystorePath")
                
                storeFile = file(keystorePath)
                storePassword = signProperties.getProperty("storePassword") 
                    ?: throw GradleException("storePassword not found in signing.properties")
                keyAlias = signProperties.getProperty("keyAlias")
                    ?: throw GradleException("keyAlias not found in signing.properties")
                keyPassword = signProperties.getProperty("keyPassword")
                    ?: throw GradleException("keyPassword not found in signing.properties")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.1"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }

        jniLibs {
            useLegacyPackaging = true
        }
        dex {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    // tencent-mmkv
    implementation(libs.tencent.mmkv)
    // kotlin-serialization-json
    implementation(libs.kotlin.serilization.json)
    // room
    implementation(libs.androidx.room)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.documentfile)
    annotationProcessor(libs.androidx.room.compiler)
    ksp(libs.androidx.room.compiler)
    //media3
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.common)
    implementation(libs.media3.ui)
    implementation(libs.media3.session)
    // koin
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.koin.core)
    // libtorrent4j
    implementation(libs.libtorrent4j.android.arm)
    implementation(libs.libtorrent4j.android.arm64)
    implementation(libs.libtorrent4j.android.x86)
    implementation(libs.libtorrent4j.android.x64)
    // ktor
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    // test
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}