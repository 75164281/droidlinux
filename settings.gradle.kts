// 设置文件：告诉 Gradle 去哪里下载依赖、项目叫什么、包含哪些模块。
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // 只允许在下面声明的仓库里找依赖，避免模块各自乱配仓库
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "PocketLinux"
include(":app")