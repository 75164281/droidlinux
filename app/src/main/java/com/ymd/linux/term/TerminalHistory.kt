package com.ymd.linux.term

import com.ymd.linux.appContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.IdentityHashMap
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * 终端历史（0.3.0 增强）：
 *  - 每次打开终端产生的完整内容都单独记录一段，按容器分目录保存：
 *      filesDir/terminal_history/<containerId>/<timestamp>.txt
 *  - 双指从上往下滑弹出该容器所有历史记录，可选择查看并粘贴/复制；
 *  - 兼容 0.2.x 的单文件快照（<containerId>.txt）。
 */
object TerminalHistory {
    data class Record(val id: Long, val time: Long, val text: String)

    @Volatile private var active: TerminalEmulator? = null
    @Volatile private var activeContainerId: String = ""
    @Volatile private var activeStamp: Long = 0L
    @Volatile private var lastSnapshot: String = ""
    @Volatile private var cleared: Boolean = false

    private val snapshots = ConcurrentHashMap<String, String>()
    private val restored = java.util.Collections.newSetFromMap(IdentityHashMap<TerminalEmulator, Boolean>())

    private fun baseDir(): File? = runCatching {
        File(appContext.filesDir, "terminal_history").apply { mkdirs() }
    }.getOrNull()

    private fun safeId(containerId: String) = containerId.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun dirFor(containerId: String): File? {
        if (containerId.isBlank()) return null
        return runCatching { File(baseDir(), safeId(containerId)).apply { mkdirs() } }.getOrNull()
    }

    private fun legacyFile(containerId: String): File? = baseDir()?.let { File(it, safeId(containerId) + ".txt") }

    private fun records(containerId: String): List<Record> {
        val d = dirFor(containerId) ?: return emptyList()
        val list = d.listFiles { f -> f.isFile && f.name.endsWith(".txt") }?.mapNotNull { f ->
            val id = f.name.removeSuffix(".txt").toLongOrNull() ?: return@mapNotNull null
            val text = runCatching { f.readText() }.getOrNull().orEmpty()
            Record(id, id, text)
        }?.sortedByDescending { it.id }?.toMutableList() ?: mutableListOf()
        // 兼容旧单文件：当成一条历史
        val legacy = legacyFile(containerId)
        if (legacy != null && legacy.exists()) {
            val text = runCatching { legacy.readText() }.getOrNull().orEmpty()
            if (text.isNotBlank() && list.none { it.text == text }) {
                list.add(Record(legacy.lastModified(), legacy.lastModified(), text))
            }
        }
        return list
    }

    /** 该容器所有历史记录（最新在前） */
    fun sessionsFor(containerId: String): List<Record> = records(containerId)

    fun latestText(containerId: String): String = sessionsFor(containerId).firstOrNull()?.text.orEmpty()

    fun attach(emulator: TerminalEmulator, containerId: String = "") {
        if (active === emulator && activeContainerId == containerId) return
        active = emulator
        activeContainerId = containerId
        activeStamp = 0L // 进入终端后第一次保存时才分配新记录文件
        cleared = false
    }

    fun setMaxHistory(n: Int) {
        active?.maxHistory = n
    }

    /**
     * 保存一段终端完整内容。同一容器同一会话重复调用（退出时 + 离开页面时）会合并到同一文件，
     * 内容相同不重复写；每次新打开终端会分配新的时间戳文件。
     */
    fun saveSession(containerId: String, text: String) {
        if (containerId.isBlank() || text.isBlank()) return
        val stamp = if (activeContainerId == containerId && activeStamp != 0L) activeStamp
        else System.currentTimeMillis().also { if (activeContainerId == containerId) activeStamp = it }
        val d = dirFor(containerId) ?: return
        val f = File(d, "$stamp.txt")
        // 如果最新一段内容完全一样，不重复记录
        val newest = records(containerId).firstOrNull()
        if (f.exists() && runCatching { f.readText() }.getOrNull() == text) return
        if (!f.exists() && newest != null && newest.text == text) return
        runCatching { f.writeText(text) }
        snapshots[containerId] = text
    }

    fun detach(emulator: TerminalEmulator, containerId: String = activeContainerId) {
        if (active === emulator) {
            val t = emulator.allText()
            lastSnapshot = t
            if (containerId.isNotBlank() && t.isNotBlank()) saveSession(containerId, t)
            active = null
        }
    }

    /** 当前显示中的终端全量文本（兼容旧调用） */
    fun text(): String {
        if (cleared && (active?.historySize() ?: 0) == 0) return ""
        val cur = active
        if (cur != null) {
            val t = cur.allText()
            if (t.isNotBlank()) return t
        }
        return lastSnapshot
    }

    /** 导出指定容器的历史；containerId 为空时导出当前/最近一次会话 */
    fun textFor(containerId: String?): String {
        if (containerId.isNullOrBlank()) return text()
        val cur = active
        if (cur != null && containerId == activeContainerId) {
            val t = cur.allText()
            if (t.isNotBlank()) return t
        }
        return latestText(containerId)
    }

    /** 0.3.0：把某一段历史/上一次快照找回到当前终端缓冲区（弹窗里点「找回」时调用） */
    fun restoreRecord(session: TerminalSession, text: String): Int {
        if (text.isBlank()) return 0
        return runCatching { session.emulator.prependHistoryText(text) }.getOrDefault(0)
    }

    fun restorePrevious(session: TerminalSession): Int {
        val em = session.emulator
        if (restored.contains(em)) return 0
        val snapshot = latestText(session.container.id)
        if (snapshot.isBlank()) return 0
        restored.add(em)
        return runCatching { em.prependHistoryText(snapshot) }.getOrDefault(0)
    }

    fun hasPrevious(session: TerminalSession): Boolean = latestText(session.container.id).isNotBlank()

    fun clear() {
        active?.clearHistory()
        lastSnapshot = ""
        val id = activeContainerId
        if (id.isNotBlank()) {
            snapshots.remove(id)
            runCatching { dirFor(id)?.deleteRecursively() }
            runCatching { legacyFile(id)?.delete() }
        }
        cleared = true
    }

    fun title(time: Long): String = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(time))
}
