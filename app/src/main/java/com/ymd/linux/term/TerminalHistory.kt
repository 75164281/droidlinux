package com.ymd.linux.term

import com.ymd.linux.appContext
import java.io.File
import java.util.IdentityHashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * 终端历史访问点（0.2.0）：
 *  - 当前会话实时记录；
 *  - 离开终端时按容器保存一份快照到私有目录，下次同一容器启动后可通过双指下滑找回；
 *  - 导出时可指定容器，读取该容器最后一次保存的历史。
 */
object TerminalHistory {
    @Volatile
    private var active: TerminalEmulator? = null

    @Volatile
    private var activeContainerId: String = ""

    @Volatile
    private var lastSnapshot: String = ""

    @Volatile
    private var cleared: Boolean = false

    private val snapshots = ConcurrentHashMap<String, String>()
    private val restored = java.util.Collections.newSetFromMap(IdentityHashMap<TerminalEmulator, Boolean>())

    private fun dir(): File? = runCatching {
        File(appContext.filesDir, "terminal_history").apply { mkdirs() }
    }.getOrNull()

    private fun fileFor(containerId: String): File? =
        dir()?.let { File(it, containerId.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".txt") }

    private fun loadSnapshot(containerId: String): String {
        snapshots[containerId]?.let { return it }
        val text = runCatching { fileFor(containerId)?.takeIf { it.exists() }?.readText() }.getOrNull().orEmpty()
        if (text.isNotEmpty()) snapshots[containerId] = text
        return text
    }

    private fun saveSnapshot(containerId: String, text: String) {
        if (containerId.isBlank() || text.isBlank()) return
        snapshots[containerId] = text
        runCatching { fileFor(containerId)?.writeText(text) }
    }

    fun attach(emulator: TerminalEmulator, containerId: String = "") {
        active = emulator
        activeContainerId = containerId
        cleared = false
        if (containerId.isNotBlank()) loadSnapshot(containerId)
    }

    fun setMaxHistory(n: Int) {
        active?.maxHistory = n
    }

    fun detach(emulator: TerminalEmulator, containerId: String = activeContainerId) {
        if (active === emulator) {
            val t = emulator.allText()
            lastSnapshot = t
            if (containerId.isNotBlank() && t.isNotBlank()) saveSnapshot(containerId, t)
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
        return loadSnapshot(containerId)
    }

    /**
     * 0.2.0：新会话找回同一容器上一次的终端历史。
     * 把上一次快照的纯文本行追加到模拟器历史缓冲区最底部（紧挨当前屏幕上方），
     * 返回新增的行数；已找回或没有旧历史时返回 0。
     */
    fun restorePrevious(session: TerminalSession): Int {
        val em = session.emulator
        if (restored.contains(em)) return 0
        val snapshot = loadSnapshot(session.container.id)
        if (snapshot.isBlank()) return 0
        restored.add(em)
        return runCatching { em.prependHistoryText(snapshot) }.getOrDefault(0)
    }

    fun hasPrevious(session: TerminalSession): Boolean = loadSnapshot(session.container.id).isNotBlank()

    fun clear() {
        active?.clearHistory()
        lastSnapshot = ""
        val id = activeContainerId
        if (id.isNotBlank()) {
            snapshots.remove(id)
            runCatching { fileFor(id)?.delete() }
        }
        cleared = true
    }
}
