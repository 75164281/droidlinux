package com.ymd.linux.core

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * 0.1.0 子进程设置：不再在本机创建大量子进程做存活测试（无法稳定判断，直接显示无法测试）。
 * 仅在 Android 14+ 检查系统开发者选项 Intent 是否可打开，可打开时提供跳转入口。
 */
object SubprocessProbe {
    val isAndroid14Plus: Boolean get() = Build.VERSION.SDK_INT >= 34

    /** 返回可打开的「开发者选项 / 应用开发设置」Intent；不可用或版本低于 14 时返回 null。 */
    fun developerOptionsIntent(ctx: Context): Intent? {
        if (!isAndroid14Plus) return null
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (intent.resolveActivity(ctx.packageManager) != null) intent else null
    }

    fun canOpenDeveloperOptions(ctx: Context): Boolean = developerOptionsIntent(ctx) != null
}
