package com.ymd.linux.core

import android.util.Log
import androidx.compose.runtime.mutableStateListOf

/**
 * 应用内的"诊断日志"：所有关键操作（安装、启动容器、切到后台……）都会记一笔。
 * 终端页面和设置里的"诊断日志"都读这里。
 * 最多保留 300 条，防止内存一直涨。
 */
object Logs {
    data class Entry(val time: Long, val level: String, val tag: String, val msg: String)

    private const val MAX = 300

    /** 用 Compose 的可观察列表，界面读取它时会自动刷新 */
    val entries = mutableStateListOf<Entry>()

    fun i(tag: String, msg: String) = add("I", tag, msg)

    fun w(tag: String, msg: String) = add("W", tag, msg)

    fun e(tag: String, msg: String) = add("E", tag, msg)

    /** 详细日志：仅在设置里开启「详细日志」后记录 */
    fun d(tag: String, msg: String) {
        if (Settings.state.detailLog) add("D", tag, msg)
    }

    @Synchronized
    private fun add(level: String, tag: String, msg: String) {
        when (level) {
            "E" -> Log.e("DroidLinux/$tag", msg)
            "W" -> Log.w("DroidLinux/$tag", msg)
            else -> Log.i("DroidLinux/$tag", msg)
        }
        entries.add(Entry(System.currentTimeMillis(), level, tag, msg))
        while (entries.size > MAX) entries.removeAt(0)
    }

    fun clear() {
        entries.clear()
    }

    /** 导出成纯文本，用于"导出诊断日志" */
    fun dump(): String {
        val sb = StringBuilder()
        sb.append("DroidLinux 诊断日志\n")
        sb.append("设备: ").append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL)
            .append("  Android ").append(android.os.Build.VERSION.RELEASE)
            .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n")
        sb.append("------------------------\n")
        val tf = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US)
        synchronized(this) {
            for (e in entries) {
                sb.append(tf.format(java.util.Date(e.time))).append(' ')
                    .append(e.level).append('/').append(e.tag).append(": ").append(e.msg).append('\n')
            }
        }
        return sb.toString()
    }
}