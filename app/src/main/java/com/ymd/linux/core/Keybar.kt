package com.ymd.linux.core

import org.json.JSONArray

/**
 * 终端底部按键栏的数据：若干行，每行 7 个格子。
 * 每个格子存一个"键名"字符串：
 *   - ""           表示空格子（占位，保持 7 列对齐）
 *   - "ESC" "HOME" "↑" "CTRL" "输入法" "设置" "键盘" "回车" "隐藏" "悬浮" 等  表示内置功能键
 *   - "=任意文字"   表示自定义按键：按下就发送等号后面的文字
 */
object KeybarConfig {

    /** 0.0.4 的旧默认布局，仅用于升级迁移时替换成新默认 */
    val OLD_DEFAULT_ROWS: List<List<String>> = listOf(
        listOf("ESC", "/", "—", "HOME", "↑", "END", "PGUP"),
        listOf("TAB", "CTRL", "ALT", "←", "↓", "→", "PGDN"),
        listOf("^C", "^D", "|", "~", "\\", "-", "粘贴"),
        listOf("输入法", "", "", "设置", "", "", "键盘")
    )

    /** 默认 4 行 */
    val DEFAULT_ROWS: List<List<String>> = listOf(
        listOf("ESC", "/", "—", "HOME", "↑", "END", "PGUP"),
        listOf("TAB", "CTRL", "ALT", "←", "↓", "→", "PGDN"),
        listOf("^C", "^D", "|", "~", "\\", "-", "回车"),
        // 第 4 行：可自定义，默认 7 个功能键
        listOf("输入法", "复制", "粘贴", "设置", "隐藏", "悬浮", "键盘")
    )

    /** 强调的是第 4 行（下标 3） */
    const val ACCENT_ROW = 3

    /** 最少行数：前两行功能键 + 一行功能栏 */
    const val MIN_ROWS = 3
    const val COLS = 7

    fun defaultEncoded(): String = encode(DEFAULT_ROWS)

    fun encode(rows: List<List<String>>): String {
        val arr = JSONArray()
        for (row in rows) {
            val ra = JSONArray()
            for (c in row) ra.put(c)
            arr.put(ra)
        }
        return arr.toString()
    }

    fun decode(text: String): List<List<String>> {
        return try {
            val arr = JSONArray(text)
            val rows = ArrayList<List<String>>()
            for (i in 0 until arr.length()) {
                val ra = arr.getJSONArray(i)
                val row = ArrayList<String>()
                for (j in 0 until COLS) row.add(if (j < ra.length()) ra.optString(j, "") else "")
                rows.add(row)
            }
            if (rows.size < MIN_ROWS) DEFAULT_ROWS else rows
        } catch (_: Throwable) {
            DEFAULT_ROWS
        }
    }

    /** 把一行补齐/截断到正好 7 个格子 */
    fun normalizeRow(row: List<String>): List<String> {
        val out = ArrayList<String>(COLS)
        for (i in 0 until COLS) out.add(row.getOrElse(i) { "" })
        return out
    }
}
