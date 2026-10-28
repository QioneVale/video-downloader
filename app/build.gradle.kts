import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.chaquopy)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val hasReleaseKeystore = keystorePropsFile.exists()

android {
    namespace = "com.videodownloader.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.videodownloader.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"

        // FFmpeg-Kit 提供 arm64-v8a / armeabi-v7a / x86 / x86_64；这里只保留主流 ABI 以减小包体
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseKeystore) {
                val props = Properties()
                keystorePropsFile.inputStream().use { props.load(it) }
                storeFile = rootProject.file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // 学习用途默认不混淆，便于排查问题；上线前可按需开启
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // 有正式签名用正式签名，否则退化为 debug 签名，保证 CI 能产出可安装 APK
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        // 学习型项目放宽一些约束（如缺少图标、缺翻译等）
        abortOnError = false
        // 本次构建的主要目的是产出 APK，跳过 lintVital 以降低内存/耗时
        checkReleaseBuilds = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Chaquopy：在 App 内嵌 Python 解释器，用于承载 yt-dlp 通用下载引擎
chaquopy {
    defaultConfig {
        // yt-dlp 要求 Python 3.11+；Chaquopy 17.x 免费支持 3.10~3.15
        version = "3.11"

        // 构建期需要本机装有 Python 3.11（Chaquopy 会自动在 PATH 中查找
        // python3.11 / python3 / python；找不到时可用下面这行显式指定）：
        // buildPython("C:/Python311/python.exe")

        pip {
            // 把最新版 yt-dlp 及其依赖打进 APK（纯 Python 包，随构建从 PyPI 拉取）
            install("yt-dlp")
            // 补全网络栈：yt-dlp 检测到 requests 后会用它替代默认 urllib，解析成功率显著提高
            install("requests")
            install("certifi")
            install("brotli")
        }
    }

    sourceSets {
        getByName("main") {
            // Python 桥接脚本所在目录（ytdlp_bridge.py）
            srcDir("src/main/python")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    // 网络
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    // 播放器 Media3 ExoPlayer
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.datasource.okhttp)

    // 协程
    implementation(libs.kotlinx.coroutines.android)

    // FFmpeg-Kit：本地无损合并音视频（full 为 LGPL 全量包）
    implementation(libs.ffmpeg.kit.full)
}