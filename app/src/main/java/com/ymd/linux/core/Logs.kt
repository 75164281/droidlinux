package com.ymd.linux.core

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 应用内的"诊断日志"（0.3.0）。
 *  - 每次进入 App 开启一段新会话，单独保存到 filesDir/log_sessions/<sessionId>.log
 *  - 当前会话保存在内存 entries（Compose 可观察，详细日志开关打开时实时刷新）
 *  - 历史会话可读取 / 选择性导出 / 选择性清空；保留次数可在设置里自定义（0 = 无限）
 */
object Logs {
    data class Entry(val time: Long, val level: String, val tag: String, val msg: String)
    data class SessionInfo(val id: Long, val startedAt: Long, val count: Int, val bytes: Long)

    private const val MAX = 500
    private const val DIR = "log_sessions"

    val entries = mutableStateListOf<Entry>()

    @Volatile private var appCtx: Context? = null
    @Volatile var sessionId: Long = System.currentTimeMillis()
        private set
    private val fileLock = Any()
    private val tf = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)
    private val tfFull = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val tfDay = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    /** 在 Application.onCreate 调用：开启新一段日志会话并按保留次数清理旧会话 */
    @Synchronized
    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        sessionId = System.currentTimeMillis()
        entries.clear()
        val dir = dir(ctx)
        if (!dir.exists()) dir.mkdirs()
        val f = sessionFile(ctx, sessionId)
        runCatching {
            // 同一毫秒重复启动时避免追加到旧文件
            if (f.exists()) f.delete()
            f.writeText("# DroidLinux 日志会话 ${tfFull.format(Date(sessionId))}\n# 设备: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}  Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})\n")
        }
        enforceRetention(ctx)
    }

    fun i(tag: String, msg: String) = add("I", tag, msg)

    fun w(tag: String, msg: String) = add("W", tag, msg)

    fun e(tag: String, msg: String) = add("E", tag, msg)

    /** 详细日志：仅在设置里开启「详细运行日志」后记录 */
    fun d(tag: String, msg: String) {
        if (Settings.state.detailLog) add("D", tag, msg)
    }

    @Synchronized
    private fun add(level: String, tag: String, msg: String) {
        when (level) {
            "E" -> Log.e("DroidLinux/$tag", msg)
            "W" -> Log.w("DroidLinux/$tag", msg)
            "D" -> Log.d("DroidLinux/$tag", msg)
            else -> Log.i("DroidLinux/$tag", msg)
        }
        val e = Entry(System.currentTimeMillis(), level, tag, msg)
        entries.add(e)
        while (entries.size > MAX) entries.removeAt(0)
        val ctx = appCtx ?: return
        synchronized(fileLock) {
            runCatching {
                sessionFile(ctx, sessionId).appendText("${e.time}\t${level}\t${clean(tag)}\t${clean(msg)}\n")
            }
        }
    }

    private fun clean(s: String) = s.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "").replace("\t", "\\t")

    private fun unescape(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    'n' -> { sb.append('\n'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    else -> { sb.append(c); i++ }
                }
            } else { sb.append(c); i++ }
        }
        return sb.toString()
    }

    fun dir(ctx: Context): File = File(ctx.filesDir, DIR)

    private fun sessionFile(ctx: Context, id: Long): File = File(dir(ctx), "$id.log")

    private fun parse(ctx: Context, id: Long): List<Entry> {
        val f = sessionFile(ctx, id)
        if (!f.exists()) return emptyList()
        return runCatching {
            f.readLines().mapNotNull { line ->
                if (line.isBlank() || line.startsWith("#")) return@mapNotNull null
                val p = line.split('\t', limit = 4)
                if (p.size < 4) return@mapNotNull null
                val t = p[0].toLongOrNull() ?: return@mapNotNull null
                Entry(t, p[1], unescape(p[2]), unescape(p[3]))
            }
        }.getOrDefault(emptyList())
    }

    private fun sessionStart(ctx: Context, id: Long): Long {
        val f = sessionFile(ctx, id)
        val first = runCatching { f.readLines().firstOrNull { it.startsWith("# DroidLinux 日志会话 ") } }.getOrNull()
        val txt = first?.removePrefix("# DroidLinux 日志会话 ")
        if (txt != null) {
            val t = runCatching { tfFull.parse(txt)?.time }.getOrNull()
            if (t != null) return t
        }
        return id
    }

    /** 所有历史会话（包含当前会话），按开始时间倒序 */
    fun sessions(ctx: Context): List<SessionInfo> {
        val list = dir(ctx).listFiles { f -> f.isFile && f.name.endsWith(".log") }?.mapNotNull { f ->
            val id = f.name.removeSuffix(".log").toLongOrNull() ?: return@mapNotNull null
            val count = if (id == sessionId) entries.size else parse(ctx, id).size
            SessionInfo(id, sessionStart(ctx, id), count, f.length())
        } ?: emptyList()
        return list.sortedByDescending { it.id }
    }

    fun readSession(ctx: Context, id: Long): List<Entry> {
        if (id == sessionId) {
            val mem = synchronized(this) { entries.toList() }
            if (mem.isNotEmpty()) return mem
        }
        return parse(ctx, id)
    }

    fun sessionTitle(id: Long): String = tfDay.format(Date(id))

    fun formatTime(t: Long): String = tf.format(Date(t))

    /** 导出选中的会话（id 列表） */
    fun dumpSelected(ctx: Context, ids: List<Long>): String {
        val sb = StringBuilder()
        sb.append("DroidLinux 诊断日志\n")
        sb.append("设备: ").append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL)
            .append("  Android ").append(android.os.Build.VERSION.RELEASE)
            .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n")
        sb.append("导出会话数: ").append(ids.size).append('\n')
        for (id in ids.sortedDescending()) {
            sb.append("\n================ 会话 ").append(tfFull.format(Date(id)))
                .append(" ================\n")
            for (e in parse(ctx, id)) {
                sb.append(tf.format(Date(e.time))).append(' ')
                    .append(e.level).append('/').append(e.tag).append(": ").append(e.msg).append('\n')
            }
            if (id == sessionId && entries.isNotEmpty()) {
                // 当前会话最后几条可能还在内存里，补上文件里还没有的部分
                val tail = synchronized(this) { entries.toList() }.takeLast(entries.size)
                // 文件即时追加，通常无需再写；这里避免重复，仅当文件为空时补全
                val f = sessionFile(ctx, id)
                if (!f.exists() || f.length() < 64) {
                    for (e in tail) sb.append(tf.format(Date(e.time))).append(' ')
                        .append(e.level).append('/').append(e.tag).append(": ").append(e.msg).append('\n')
                }
            }
        }
        return sb.toString()
    }

    /** 清空所有历史（当前会话也清空内容，但会话保留） */
    @Synchronized
    fun clear() {
        entries.clear()
        val ctx = appCtx ?: return
        val dir = dir(ctx)
        dir.listFiles()?.forEach { f ->
            if (f.name == "$sessionId.log") {
                runCatching { f.writeText("# DroidLinux 日志会话 ${tfFull.format(Date(sessionId))}\n") }
            } else runCatching { f.delete() }
        }
    }

    /** 清空指定会话；若包含当前会话则清空其内容并保留文件 */
    @Synchronized
    fun clearSelected(ctx: Context, ids: List<Long>) {
        for (id in ids) {
            if (id == sessionId) {
                entries.clear()
                runCatching { sessionFile(ctx, id).writeText("# DroidLinux 日志会话 ${tfFull.format(Date(sessionId))}\n") }
            } else {
                runCatching { sessionFile(ctx, id).delete() }
            }
        }
    }

    /** 按设置里的「日志保留次数」清理旧会话（0 = 无限） */
    @Synchronized
    fun enforceRetention(ctx: Context) {
        val keep = Settings.state.logRetention.coerceAtLeast(0)
        if (keep == 0) return
        val files = dir(ctx).listFiles { f -> f.isFile && f.name.endsWith(".log") }
            ?.sortedByDescending { it.name.removeSuffix(".log").toLongOrNull() ?: 0L } ?: return
        // 当前会话始终保留；超出次数时从最旧的开始删（只删非当前）
        var total = files.size
        for (f in files.asReversed()) {
            if (total <= keep) break
            val id = f.name.removeSuffix(".log").toLongOrNull() ?: continue
            if (id == sessionId) continue
            if (f.delete()) total--
        }
    }
}
