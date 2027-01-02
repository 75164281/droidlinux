import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// app 模块构建脚本。
// 这里决定了：应用叫什么、包名是什么、用哪些库、怎么编译 C 代码。
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Kotlin 2.0 之后，Compose 编译器是单独的 Gradle 插件，必须显式加上
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    // 代码里的包名（R 类、BuildConfig 等都在这个包下）
    namespace = "com.ymd.linux"
    // 用户确认升级到 Android 17（API 37）编译与目标
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    // NDK 28：支持 API 37 与 16KB 页对齐
    ndkVersion = "26.1.10909125"

    defaultConfig {
        // 应用的唯一包名（安装到手机后系统认的就是它）
        applicationId = "com.ymd.linux"
        // 最低支持 Android 8.0，覆盖绝大多数还能用的旧手机
        minSdk = 26
        // 0.0.4 起 proot 迁到 nativeLibraryDir（只读系统目录），可以按新规升 targetSdk
        targetSdk = 37
        versionCode = 201
        versionName = "0.2.1"

        // 只打包 64 位 ARM（现在能跑 proot 的基本都是 arm64 设备），APK 体积更小
        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=none"
            }
        }
        // 把编译日期写进 BuildConfig，设置里的「关于」页面直接显示
        val now = Date()
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        val time = SimpleDateFormat("HH:mm", Locale.US).format(now)
        buildConfigField("String", "BUILD_DATE", "\"$date\"")
        buildConfigField("String", "BUILD_TIME", "\"$time\"")
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // 需要 BuildConfig.VERSION_NAME 等版本常量
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            // 旧式打包：让 so 文件在安装时直接解压到磁盘，避免低版本系统加载问题
            useLegacyPackaging = true
        }
    }

}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Compose BOM：统一管理所有 Compose 库的版本（2026.02 版对应 Compose 1.10.3 + Material3 1.4.0）
    implementation(platform("androidx.compose:compose-bom:2026.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    // 扩展图标库（终端、下载、调色板等图标都从这里来）
    implementation("androidx.compose.material:material-icons-extended:1.7.8")

    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")

    // 液态玻璃底部 Dock 栏（Kyant0/AndroidLiquidGlass 的 Maven 发布版，Apache-2.0）
    implementation("io.github.kyant0:backdrop:1.0.6")
    // backdrop 用到的形状库（Capsule 胶囊形、RoundedRectangle 圆角矩形，官方透镜效果只支持这两种形状）
    implementation("io.github.kyant0:shapes:1.2.0")

    // tar / xz / gzip 解压（纯 Java，不需要系统 tar 命令）
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("org.tukaani:xz:1.10")
}