package com.ymd.linux.term

/**
 * 全局终端历史访问点：
 *  - 终端打开时记录当前 emulator，导出/清除直接作用在当前会话历史；
 *  - 离开终端时保留最近一次文本快照，设置页的“导出历史”也能导出上一次会话。
 */
object TerminalHistory {
    @Volatile
    private var active: TerminalEmulator? = null

    @Volatile
    private var lastSnapshot: String = ""

    @Volatile
    private var cleared: Boolean = false

    fun attach(emulator: TerminalEmulator) {
        active = emulator
        cleared = false
    }

    fun setMaxHistory(n: Int) {
        active?.maxHistory = n
    }

    fun detach(emulator: TerminalEmulator) {
        if (active === emulator) {
            lastSnapshot = emulator.allText()
            active = null
        }
    }

    fun text(): String {
        if (cleared && (active?.historySize() ?: 0) == 0) return ""
        val cur = active
        if (cur != null) {
            val t = cur.allText()
            if (t.isNotBlank()) return t
        }
        return lastSnapshot
    }

    fun clear() {
        active?.clearHistory()
        lastSnapshot = ""
        cleared = true
    }
}
