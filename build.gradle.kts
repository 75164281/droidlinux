// 根构建脚本：只声明插件版本，不在这里写具体配置。
// v0.0.1 工具链升级：Gradle 8.14.3 + AGP 8.13.2 + Kotlin 2.4.21（Compose 编译器随 Kotlin 一起发布）。
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}