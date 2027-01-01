package com.ymd.linux

import android.content.Context
import com.ymd.linux.core.Binaries
import com.ymd.linux.core.Logs
import com.ymd.linux.core.Settings
import com.ymd.linux.core.Updater

/** 全局 Application 上下文（core 包里有些工具类不方便拿 Context 时用它） */
lateinit var appContext: Context
    private set

/**
 * 应用入口（在 AndroidManifest 里用 android:name=".App" 指定）。
 * 启动时做三件事：加载设置、释放 proot 可执行文件、记一条启动日志。
 */
class App : android.app.Application() {
    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        Settings.init(this)
        Logs.i("应用", "DroidLinux 0.0.9 启动")
        // 0.0.9 自动更新：后台检查 GitHub Releases，有新版本时自动下载
        runCatching { Updater.check(this, auto = true) }
        // 把打包在 assets 里的 proot 及其依赖库释放到 filesDir（只有几百 KB，很快）
        Binaries.ensure(this)
    }
}