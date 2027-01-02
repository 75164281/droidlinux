package com.ymd.linux.term

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * 终端模拟器（自己用 Kotlin 写的"迷你 xterm"）。
 *
 * 它做三件事：
 *  1. 接收 PTY 读出来的原始字节（里面混合了普通文字和 ESC 控制序列）
 *  2. 按控制序列的含义修改"屏幕网格"：每个格子记录 字符 / 前景色 / 背景色 / 粗体斜体下划线等属性
 *  3. 给界面层提供一份快照（Snapshot），界面只负责把快照画出来
 *
 * 支持的能力（覆盖日常使用）：
 *  - 光标移动、清屏、清行、插入/删除字符和行、滚动区域
 *  - 16/256/真彩色（SGR 30-37、38;5;n、38;2;r;g;b 等）
 *  - 备用屏幕（vim / htop / top 这类全屏程序会用到）
 *  - 历史回滚（最多 termScrollback 行）
 *  - 中文等双宽字符（一个汉字占两格）
 *  - 设置窗口标题（OSC 0/2）、回答光标位置查询（DSR）
 */
class TerminalEmulator(rows: Int, cols: Int) {

    companion object {
        /** 默认颜色（用 -1 表示，渲染时再取主题里的默认前景/背景色） */
        const val COLOR_DEFAULT = -1
        /** 256 色模式：用 alpha=0x01 当标记，低 8 位存调色板下标 */
        const val COLOR_INDEXED = 0x01000000

        // 属性位（attr 数组里每个字节的不同二进制位）
        const val A_BOLD = 1
        const val A_DIM = 2
        const val A_ITALIC = 4
        const val A_UNDERLINE = 8
        const val A_INVERSE = 16
        const val A_STRIKE = 32

        // 解析器状态：平时在 GROUND，遇到 ESC 进入 ESC，再根据后续字符进 CSI / OSC 等
        const val S_GROUND = 0
        const val S_ESC = 1
        const val S_CSI = 2
        const val S_OSC = 3
        const val S_OSC_ESC = 4
        const val S_CHARSET = 5
    }

    var rows: Int = rows
        private set
    var cols: Int = cols
        private set

    /** 每次内容变化就 +1；界面把它当 Compose 状态读，就能自动重绘 */
    var revision by mutableIntStateOf(0)
        private set

    /** 终端标题（程序可以通过转义序列设置，比如显示正在跑的命令） */
    var title: String = "终端"
        private set

    /** 向上回看的历史行数（0 = 看实时画面） */
    var scrollOffset by mutableIntStateOf(0)

    /** 当前最多保留多少行历史 */
    var maxHistory: Int = 2000

    /** 终端需要"回话"时调用（比如程序问光标在哪，模拟器要回答） */
    var respond: ((String) -> Unit)? = null

    // ---------------- 屏幕网格 ----------------
    private var chars: CharArray = CharArray(rows * cols) { ' ' }
    private var fg: IntArray = IntArray(rows * cols) { COLOR_DEFAULT }
    private var bg: IntArray = IntArray(rows * cols) { COLOR_DEFAULT }
    private var attr: ByteArray = ByteArray(rows * cols)

    // ---------------- 光标与模式 ----------------
    private var cx = 0
    private var cy = 0
    private var wrapPending = false
    var cursorVisible = true
        private set
    private var autowrap = true
    private var originMode = false
    private var scrollTop = 0
    private var scrollBottom = rows - 1

    // 保存/恢复光标
    private var savedCx = 0
    private var savedCy = 0
    private var savedFg = COLOR_DEFAULT
    private var savedBg = COLOR_DEFAULT
    private var savedAttr: Byte = 0

    // 当前画笔（SGR 状态）
    private var curFg = COLOR_DEFAULT
    private var curBg = COLOR_DEFAULT
    private var curAttr: Byte = 0

    // 备用屏幕相关
    private var altActive = false
    private var mainChars: CharArray? = null
    private var mainFg: IntArray? = null
    private var mainBg: IntArray? = null
    private var mainAttr: ByteArray? = null
    private var mainCx = 0
    private var mainCy = 0
    private var mainScrollTop = 0
    private var mainScrollBottom = 0

    // ---------------- 历史回滚 ----------------
    class Hist(val chars: CharArray, val fg: IntArray, val bg: IntArray, val attr: ByteArray)

    private val history = ArrayDeque<Hist>()

    // ---------------- 解析器状态 ----------------
    private var state = S_GROUND
    private val csiParams = IntArray(32)
    private var csiCount = 0
    private var csiCur = 0
    private var csiHasParam = false
    private var csiPrivate = ' '
    private val oscBuf = StringBuilder()
    private var curCharWide = false

    // UTF-8 解码
    private var u8Remain = 0
    private var u8Code = 0
    private var u8Min = 0

    // ====================== 对外接口 ======================

    /** 喂入一段终端输出（可以在任意线程调用） */
    fun feed(data: ByteArray, len: Int) {
        synchronized(this) {
            for (i in 0 until len) feedByte(data[i].toInt() and 0xFF)
            revision++
        }
    }

    /** 用户打字时调用：清掉回看状态，回到实时画面 */
    fun onUserInput() {
        synchronized(this) {
            if (scrollOffset != 0) {
                scrollOffset = 0
                revision++
            }
        }
    }

    /** 向上/向下滚动历史（delta > 0 表示往更早的历史看） */
    fun scrollBy(delta: Int) {
        synchronized(this) {
            val max = history.size
            val n = (scrollOffset + delta).coerceIn(0, max)
            if (n != scrollOffset) {
                scrollOffset = n
                revision++
            }
        }
    }

    /** 窗口大小变化（旋转屏幕、弹出键盘时调用） */
    fun resize(newRows: Int, newCols: Int) {
        synchronized(this) {
            if (newRows == rows && newCols == cols) return
            val colsBefore = cols
            val r = newRows.coerceIn(2, 400)
            val c = newCols.coerceIn(10, 500)
            val nChars = CharArray(r * c) { ' ' }
            val nFg = IntArray(r * c) { COLOR_DEFAULT }
            val nBg = IntArray(r * c) { COLOR_DEFAULT }
            val nAttr = ByteArray(r * c)
            val copyR = minOf(rows, r)
            val copyC = minOf(cols, c)
            for (y in 0 until copyR) {
                System.arraycopy(chars, y * cols, nChars, y * c, copyC)
                System.arraycopy(fg, y * cols, nFg, y * c, copyC)
                System.arraycopy(bg, y * cols, nBg, y * c, copyC)
                System.arraycopy(attr, y * cols, nAttr, y * c, copyC)
            }
            rows = r
            cols = c
            chars = nChars
            fg = nFg
            bg = nBg
            attr = nAttr
            scrollTop = 0
            scrollBottom = rows - 1
            cx = cx.coerceIn(0, cols - 1)
            cy = cy.coerceIn(0, rows - 1)
            wrapPending = false
            scrollOffset = 0
            // 只有宽度变化时历史行的列数才对不上；只变高度（例如输入法弹出）时保留历史
            if (newCols != colsBefore) history.clear()
            else if (scrollOffset > history.size) scrollOffset = history.size
            // 备用屏幕也一起重置，避免尺寸不一致
            if (altActive) {
                altActive = false
                mainChars = null
            }
            revision++
        }
    }

    /** 取一份当前屏幕快照给界面绘制 */
    fun snapshot(): Snapshot = synchronized(this) {
        val histAvail = if (altActive) 0 else minOf(scrollOffset, history.size)
        val outChars = CharArray(rows * cols)
        val outFg = IntArray(rows * cols) { COLOR_DEFAULT }
        val outBg = IntArray(rows * cols) { COLOR_DEFAULT }
        val outAttr = ByteArray(rows * cols)
        var dstRow = 0
        // 1) 先填历史行（从 history 的末尾往前数 histAvail 行）
        if (histAvail > 0) {
            val skip = history.size - histAvail
            var i = 0
            for (h in history) {
                if (i >= skip) {
                    val n = minOf(cols, h.chars.size)
                    System.arraycopy(h.chars, 0, outChars, dstRow * cols, n)
                    System.arraycopy(h.fg, 0, outFg, dstRow * cols, n)
                    System.arraycopy(h.bg, 0, outBg, dstRow * cols, n)
                    System.arraycopy(h.attr, 0, outAttr, dstRow * cols, n)
                    dstRow++
                    if (dstRow >= rows) break
                }
                i++
            }
        }
        // 2) 剩下的行用当前屏幕内容填充
        val screenRows = rows - dstRow
        val srcStart = 0
        val len = screenRows * cols
        System.arraycopy(chars, srcStart * cols, outChars, dstRow * cols, len)
        System.arraycopy(fg, srcStart * cols, outFg, dstRow * cols, len)
        System.arraycopy(bg, srcStart * cols, outBg, dstRow * cols, len)
        System.arraycopy(attr, srcStart * cols, outAttr, dstRow * cols, len)
        Snapshot(
            rows = rows, cols = cols,
            chars = outChars, fg = outFg, bg = outBg, attr = outAttr,
            cursorRow = cy + (rows - screenRows), cursorCol = cx,
            // 只有在看实时画面时才显示光标
            cursorVisible = cursorVisible && scrollOffset == 0
        )
    }

    /** 复制屏幕上的文字（给"长按复制"用） */
    fun visibleText(): String = synchronized(this) {
        val sb = StringBuilder()
        for (y in 0 until rows) {
            val line = StringBuilder()
            for (x in 0 until cols) {
                val ch = chars[y * cols + x]
                line.append(if (ch == '\u0000') ' ' else ch)
            }
            sb.append(line.toString().trimEnd())
            if (y != rows - 1) sb.append('\n')
        }
        sb.toString()
    }

    /** 清空所有历史（"清屏"或"终止会话"时用） */
    fun clearHistory() {
        synchronized(this) {
            history.clear()
            scrollOffset = 0
            revision++
        }
    }

    /**
     * 0.2.0：把上一次会话保存的纯文本历史追加到当前历史缓冲区末尾（当前屏幕上方）。
     * 每行按当前列数裁切/补空格，颜色用默认色；返回成功追加的行数。
     */
    fun prependHistoryText(text: String): Int = synchronized(this) {
        val lines = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var added = 0
        val limit = if (maxHistory > 0) maxHistory else Int.MAX_VALUE
        for (line in lines) {
            if (line.isEmpty() && added == 0) continue
            val charsArr = CharArray(cols) { ' ' }
            val fgArr = IntArray(cols) { COLOR_DEFAULT }
            val bgArr = IntArray(cols) { COLOR_DEFAULT }
            val attrArr = ByteArray(cols)
            for (x in 0 until minOf(cols, line.length)) charsArr[x] = line[x]
            history.addLast(Hist(charsArr, fgArr, bgArr, attrArr))
            added++
            while (history.size > limit) history.removeFirst()
        }
        if (added > 0) {
            scrollOffset = minOf(history.size, rows)
            revision++
        }
        added
    }

    /** 返回历史行数 */
    fun historySize(): Int = synchronized(this) {
        if (altActive) 0 else history.size
    }

    /** 把全部历史行 + 当前屏幕导出为纯文本（导出终端历史用） */
    fun allText(): String = synchronized(this) {
        val sb = StringBuilder()
        fun appendRow(charsArr: CharArray, count: Int) {
            val line = StringBuilder(count)
            for (x in 0 until count) {
                val ch = charsArr[x]
                line.append(if (ch == '\u0000') ' ' else ch)
            }
            sb.append(line.toString().trimEnd()).append('\n')
        }
        if (!altActive) {
            for (h in history) appendRow(h.chars, minOf(h.chars.size, cols))
        }
        for (y in 0 until rows) {
            val line = StringBuilder(cols)
            for (x in 0 until cols) {
                val ch = chars[y * cols + x]
                line.append(if (ch == '\u0000') ' ' else ch)
            }
            sb.append(line.toString().trimEnd()).append('\n')
        }
        sb.toString().trimEnd('\n')
    }

    // ====================== 快照数据类 ======================
    class Snapshot(
        val rows: Int,
        val cols: Int,
        val chars: CharArray,
        val fg: IntArray,
        val bg: IntArray,
        val attr: ByteArray,
        val cursorRow: Int,
        val cursorCol: Int,
        val cursorVisible: Boolean
    )

    // ====================== UTF-8 解码 ======================
    private fun feedByte(b: Int) {
        if (u8Remain > 0) {
            if (b and 0xC0 == 0x80) {
                u8Code = (u8Code shl 6) or (b and 0x3F)
                u8Remain--
                if (u8Remain == 0) {
                    val cp = if (u8Code < u8Min) 0xFFFD else u8Code
                    handleCodepoint(cp)
                }
                return
            } else {
                // 非法的续字节：放弃这半个字符，把当前字节当新字符重新处理
                u8Remain = 0
                handleCodepoint(0xFFFD)
            }
        }
        when {
            b < 0x80 -> handleCodepoint(b)
            b and 0xE0 == 0xC0 -> { u8Code = b and 0x1F; u8Remain = 1; u8Min = 0x80 }
            b and 0xF0 == 0xE0 -> { u8Code = b and 0x0F; u8Remain = 2; u8Min = 0x800 }
            b and 0xF8 == 0xF0 -> { u8Code = b and 0x07; u8Remain = 3; u8Min = 0x10000 }
            else -> handleCodepoint(0xFFFD)
        }
    }

    /** 处理一个 Unicode 码点：控制字符交给解析器，普通字符画到网格上 */
    private fun handleCodepoint(cp: Int) {
        when (state) {
            S_GROUND -> when (cp) {
                0x1B -> state = S_ESC
                0x0D -> { cx = 0; wrapPending = false }
                0x0A, 0x0B, 0x0C -> lineFeed()
                0x08 -> { if (cx > 0) cx--; wrapPending = false }
                0x09 -> { val nx = ((cx / 8) + 1) * 8; cx = minOf(nx, cols - 1); wrapPending = false }
                0x07 -> { /* 响铃：静默处理 */ }
                0x0E, 0x0F -> { /* 字符集切换：忽略 */ }
                else -> if (cp >= 0x20) putChar(cp)
            }
            S_ESC -> handleEsc(cp)
            S_CSI -> handleCsiByte(cp)
            S_OSC -> handleOsc(cp)
            S_OSC_ESC -> {
                // OSC 以 ESC \ 结束；如果 ESC 后面不是 \，就回到 ESC 状态重新处理
                if (cp == '\\'.code) {
                    finishOsc()
                    state = S_GROUND
                } else {
                    state = S_ESC
                    handleEsc(cp)
                }
            }
            S_CHARSET -> state = S_GROUND
        }
    }

    // ====================== ESC 序列 ======================
    private fun handleEsc(cp: Int) {
        when (cp) {
            '['.code -> {
                state = S_CSI
                csiCount = 0
                csiCur = 0
                csiHasParam = false
                csiPrivate = ' '
                java.util.Arrays.fill(csiParams, 0)
            }
            ']'.code -> {
                state = S_OSC
                oscBuf.setLength(0)
            }
            '('.code, ')'.code, '*'.code, '+'.code -> state = S_CHARSET
            'D'.code -> { index(); state = S_GROUND }
            'M'.code -> { reverseIndex(); state = S_GROUND }
            'E'.code -> { cx = 0; lineFeed(); state = S_GROUND }
            '7'.code -> { saveCursor(); state = S_GROUND }
            '8'.code -> { restoreCursor(); state = S_GROUND }
            'c'.code -> { resetAll(); state = S_GROUND }
            else -> state = S_GROUND
        }
    }

    // ====================== OSC 序列 ======================
    private fun handleOsc(cp: Int) {
        when (cp) {
            0x07 -> { finishOsc(); state = S_GROUND }
            0x1B -> state = S_OSC_ESC
            else -> if (oscBuf.length < 512) oscBuf.append(cp.toChar())
        }
    }

    private fun finishOsc() {
        val s = oscBuf.toString()
        val semi = s.indexOf(';')
        if (semi <= 0) return
        val code = s.substring(0, semi)
        val data = s.substring(semi + 1)
        if (code == "0" || code == "2") {
            val t = data.trim().ifEmpty { "终端" }
            title = if (t.length > 60) t.substring(0, 60) else t
        }
        // 其他 OSC（改颜色、剪贴板等）暂时忽略
    }

    // ====================== CSI 序列 ======================
    private fun handleCsiByte(cp: Int) {
        when {
            cp in '0'.code..'9'.code -> {
                csiCur = (csiCur * 10 + (cp - '0'.code)).coerceAtMost(99999)
                csiHasParam = true
            }
            cp == ';'.code -> {
                if (csiCount < csiParams.size) csiParams[csiCount++] = csiCur
                csiCur = 0
                csiHasParam = false
            }
            cp == '?'.code || cp == '>'.code || cp == '='.code || cp == '<'.code -> {
                if (csiCount == 0 && !csiHasParam) csiPrivate = cp.toChar()
            }
            cp in 0x20..0x2F -> { /* 中间字节，忽略 */ }
            cp in 0x40..0x7E -> {
                if (csiHasParam && csiCount < csiParams.size) csiParams[csiCount++] = csiCur
                finishCsi(cp.toChar())
                state = S_GROUND
            }
            else -> state = S_GROUND
        }
    }

    /** 取第 i 个参数，没写或为 0 时用默认值 def */
    private fun p(i: Int, def: Int): Int {
        if (i >= csiCount) return def
        val v = csiParams[i]
        return if (v == 0) def else v
    }

    private fun rawP(i: Int): Int = if (i >= csiCount) 0 else csiParams[i]

    private fun finishCsi(final: Char) {
        val isPrivate = csiPrivate == '?'
        when (final) {
            'A' -> { cy = maxOf(scrollTop, cy - p(0, 1)); wrapPending = false }
            'B' -> { cy = minOf(scrollBottom, cy + p(0, 1)); wrapPending = false }
            'C' -> { cx = minOf(cols - 1, cx + p(0, 1)); wrapPending = false }
            'D' -> { cx = maxOf(0, cx - p(0, 1)); wrapPending = false }
            'E' -> { cx = 0; cy = minOf(scrollBottom, cy + p(0, 1)); wrapPending = false }
            'F' -> { cx = 0; cy = maxOf(scrollTop, cy - p(0, 1)); wrapPending = false }
            'G', '`' -> { cx = (p(0, 1) - 1).coerceIn(0, cols - 1); wrapPending = false }
            'd' -> { cy = if (originMode) (scrollTop + p(0, 1) - 1).coerceIn(scrollTop, scrollBottom) else (p(0, 1) - 1).coerceIn(0, rows - 1); wrapPending = false }
            'H', 'f' -> {
                val row = p(0, 1) - 1
                val col = p(1, 1) - 1
                cy = if (originMode) (scrollTop + row).coerceIn(scrollTop, scrollBottom) else row.coerceIn(0, rows - 1)
                cx = col.coerceIn(0, cols - 1)
                wrapPending = false
            }
            'J' -> eraseDisplay(rawP(0))
            'K' -> eraseLine(rawP(0))
            'L' -> insertLines(p(0, 1))
            'M' -> deleteLines(p(0, 1))
            'P' -> deleteChars(p(0, 1))
            '@' -> insertChars(p(0, 1))
            'X' -> eraseChars(p(0, 1))
            'S' -> scrollUp(p(0, 1), false)
            'T' -> scrollDown(p(0, 1))
            'm' -> sgr()
            'r' -> {
                val t = (p(0, 1) - 1).coerceIn(0, rows - 1)
                val b = (p(1, rows) - 1).coerceIn(0, rows - 1)
                if (t < b) {
                    scrollTop = t
                    scrollBottom = b
                } else {
                    scrollTop = 0
                    scrollBottom = rows - 1
                }
                cx = 0
                cy = if (originMode) scrollTop else 0
                wrapPending = false
            }
            'h' -> if (isPrivate) setModes(true) else setAnsiModes(true)
            'l' -> if (isPrivate) setModes(false) else setAnsiModes(false)
            'n' -> {
                when (rawP(0)) {
                    5 -> respond?.invoke("\u001b[0n")
                    6 -> respond?.invoke("\u001b[${cy + 1};${cx + 1}R")
                }
            }
            'c' -> if (rawP(0) == 0) respond?.invoke("\u001b[?1;2c")
            's' -> saveCursor()
            'u' -> restoreCursor()
            else -> {}
        }
    }

    private fun setModes(on: Boolean) {
        for (i in 0 until csiCount) {
            when (csiParams[i]) {
                25 -> cursorVisible = on
                7 -> autowrap = on
                1049, 1047, 47 -> {
                    if (on && !altActive) enterAlt()
                    else if (!on && altActive) exitAlt()
                }
                // 1(应用光标键)、2004(括号粘贴)、1000 等鼠标模式：暂不处理
            }
        }
    }

    private fun setAnsiModes(on: Boolean) {
        for (i in 0 until csiCount) {
            if (csiParams[i] == 4) originMode = on
        }
    }

    // ====================== SGR（字符样式） ======================
    private fun sgr() {
        if (csiCount == 0) {
            resetSgr()
            return
        }
        var i = 0
        while (i < csiCount) {
            val v = csiParams[i]
            when {
                v == 0 -> resetSgr()
                v == 1 -> curAttr = (curAttr.toInt() or A_BOLD).toByte()
                v == 2 -> curAttr = (curAttr.toInt() or A_DIM).toByte()
                v == 3 -> curAttr = (curAttr.toInt() or A_ITALIC).toByte()
                v == 4 -> curAttr = (curAttr.toInt() or A_UNDERLINE).toByte()
                v == 7 -> curAttr = (curAttr.toInt() or A_INVERSE).toByte()
                v == 9 -> curAttr = (curAttr.toInt() or A_STRIKE).toByte()
                v == 21 || v == 22 -> curAttr = (curAttr.toInt() and (A_BOLD or A_DIM).inv()).toByte()
                v == 23 -> curAttr = (curAttr.toInt() and A_ITALIC.inv()).toByte()
                v == 24 -> curAttr = (curAttr.toInt() and A_UNDERLINE.inv()).toByte()
                v == 27 -> curAttr = (curAttr.toInt() and A_INVERSE.inv()).toByte()
                v == 29 -> curAttr = (curAttr.toInt() and A_STRIKE.inv()).toByte()
                v in 30..37 -> curFg = COLOR_INDEXED or (v - 30)
                v == 39 -> curFg = COLOR_DEFAULT
                v in 40..47 -> curBg = COLOR_INDEXED or (v - 40)
                v == 49 -> curBg = COLOR_DEFAULT
                v in 90..97 -> curFg = COLOR_INDEXED or (8 + v - 90)
                v in 100..107 -> curBg = COLOR_INDEXED or (8 + v - 100)
                v == 38 || v == 48 -> {
                    val isFg = v == 38
                    val mode = if (i + 1 < csiCount) csiParams[i + 1] else 0
                    if (mode == 5 && i + 2 < csiCount) {
                        val color = COLOR_INDEXED or (csiParams[i + 2] and 0xFF)
                        if (isFg) curFg = color else curBg = color
                        i += 2
                    } else if (mode == 2 && i + 4 < csiCount) {
                        val r = csiParams[i + 2].coerceIn(0, 255)
                        val g = csiParams[i + 3].coerceIn(0, 255)
                        val b = csiParams[i + 4].coerceIn(0, 255)
                        val color = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        if (isFg) curFg = color else curBg = color
                        i += 4
                    }
                }
                // 58（下划线颜色）等忽略
            }
            i++
        }
    }

    private fun resetSgr() {
        curFg = COLOR_DEFAULT
        curBg = COLOR_DEFAULT
        curAttr = 0
    }

    // ====================== 写字符 ======================
    /** 判断一个码点占几列：中文/日文/韩文/全角/emoji 占 2 列，组合字符占 0 列 */
    private fun charWidth(cp: Int): Int {
        if (cp == 0) return 0
        if (cp < 0x20 || cp in 0x7F..0x9F) return 0
        // 组合用变音符、零宽字符
        if (cp in 0x0300..0x036F || cp in 0x200B..0x200F || cp in 0xFE00..0xFE0F || cp == 0xFEFF) return 0
        if (cp in 0x1100..0x115F || cp in 0x2E80..0x303E || cp in 0x3041..0x33FF ||
            cp in 0x3400..0x4DBF || cp in 0x4E00..0x9FFF || cp in 0xA000..0xA4CF ||
            cp in 0xAC00..0xD7A3 || cp in 0xF900..0xFAFF || cp in 0xFE30..0xFE4F ||
            cp in 0xFF00..0xFF60 || cp in 0xFFE0..0xFFE6 ||
            cp in 0x1F300..0x1FAFF || cp in 0x20000..0x3FFFD
        ) return 2
        return 1
    }

    private fun putChar(cp: Int) {
        val w = charWidth(cp)
        if (w == 0) return // 组合字符直接忽略（避免把网格弄乱）
        if (wrapPending) {
            if (autowrap) {
                cx = 0
                lineFeed()
            }
            wrapPending = false
        }
        // 双宽字符如果正好在最后一列，先换行再画
        if (w == 2 && cx == cols - 1) {
            if (autowrap) {
                // 最后一列补一个空格再换行
                blankCell(cy, cx)
                cx = 0
                lineFeed()
            } else {
                cx = cols - 2
            }
        }
        val ch: Char = when {
            cp <= 0xFFFF -> cp.toChar()
            else -> '\u25A1' // 超出 BMP 的 emoji 用一个方块代替（网格只存 16 位字符）
        }
        writeCell(cy, cx, ch, w)
        val ncx = cx + w
        if (ncx >= cols) {
            cx = cols - 1
            wrapPending = true
        } else {
            cx = ncx
        }
    }

    private fun blankCell(y: Int, x: Int) {
        val i = y * cols + x
        chars[i] = ' '
        fg[i] = COLOR_DEFAULT
        bg[i] = curBg
        attr[i] = 0
    }

    /** 清理被覆盖位置上的"半宽占位符"或前一个双宽字符的左半边 */
    private fun fixWideBeforeWrite(y: Int, x: Int) {
        val idx = y * cols + x
        // 要写的正是某个双宽字符的右半格：把左半格也清成空格
        if (chars[idx] == '\u0000' && x > 0) {
            blankCell(y, x - 1)
        }
        // 要写的正是某个双宽字符的左半格：把右半格清成空格
        if (chars[idx] != '\u0000' && x + 1 < cols && chars[idx + 1] == '\u0000') {
            blankCell(y, x + 1)
        }
    }

    private fun writeCell(y: Int, x: Int, ch: Char, w: Int) {
        fixWideBeforeWrite(y, x)
        val i = y * cols + x
        chars[i] = ch
        fg[i] = curFg
        bg[i] = curBg
        attr[i] = curAttr
        if (w == 2 && x + 1 < cols) {
            val j = i + 1
            chars[j] = '\u0000'
            fg[j] = curFg
            bg[j] = curBg
            attr[j] = curAttr
        }
    }

    // ====================== 滚动与换行 ======================
    private fun lineFeed() {
        wrapPending = false
        if (cy == scrollBottom) scrollUp(1, true) else if (cy < rows - 1) cy++
    }

    private fun index() {
        wrapPending = false
        if (cy == scrollBottom) scrollUp(1, true) else if (cy < rows - 1) cy++
    }

    private fun reverseIndex() {
        wrapPending = false
        if (cy == scrollTop) scrollDown(1) else if (cy > 0) cy--
    }

    /**
     * 滚动区域向上滚 n 行。
     * @param saveHistory 滚出屏幕的第一行是否存进历史（只有整屏滚动且不是备用屏时才存）
     */
    private fun scrollUp(n: Int, saveHistory: Boolean) {
        val top = scrollTop
        val bottom = scrollBottom
        val count = n.coerceIn(1, bottom - top + 1)
        if (saveHistory && top == 0 && bottom == rows - 1 && !altActive) {
            repeat(count) { pushHistory() }
        }
        // 把 [top+count, bottom] 的行整体搬到 [top, bottom-count]
        val moveRows = bottom - top + 1 - count
        if (moveRows > 0) {
            System.arraycopy(chars, (top + count) * cols, chars, top * cols, moveRows * cols)
            System.arraycopy(fg, (top + count) * cols, fg, top * cols, moveRows * cols)
            System.arraycopy(bg, (top + count) * cols, bg, top * cols, moveRows * cols)
            System.arraycopy(attr, (top + count) * cols, attr, top * cols, moveRows * cols)
        }
        // 末尾空出来的行清空
        for (y in bottom - count + 1..bottom) {
            clearRow(y, curBg)
        }
        wrapPending = false
    }

    private fun scrollDown(n: Int) {
        val top = scrollTop
        val bottom = scrollBottom
        val count = n.coerceIn(1, bottom - top + 1)
        val moveRows = bottom - top + 1 - count
        if (moveRows > 0) {
            // 从后往前搬，避免覆盖还没搬的数据
            System.arraycopy(chars, top * cols, chars, (top + count) * cols, moveRows * cols)
            System.arraycopy(fg, top * cols, fg, (top + count) * cols, moveRows * cols)
            System.arraycopy(bg, top * cols, bg, (top + count) * cols, moveRows * cols)
            System.arraycopy(attr, top * cols, attr, (top + count) * cols, moveRows * cols)
        }
        for (y in top until top + count) {
            clearRow(y, curBg)
        }
        wrapPending = false
    }

    private fun pushHistory() {
        // maxHistory < 0（或 <= 0 的无限语义）：不限制历史行数；>0 时按行数上限淘汰最旧行
        if (maxHistory == 0) return
        if (maxHistory > 0 && history.size >= maxHistory) history.removeFirst()
        val s = 0
        history.addLast(
            Hist(
                chars.copyOfRange(s, s + cols),
                fg.copyOfRange(s, s + cols),
                bg.copyOfRange(s, s + cols),
                attr.copyOfRange(s, s + cols)
            )
        )
        // 看历史的时候如果又来了新输出，就让回看偏移跟着 +1，画面保持不动
        if (scrollOffset > 0) scrollOffset = (scrollOffset + 1).coerceAtMost(history.size)
    }

    private fun clearRow(y: Int, bgColor: Int) {
        val start = y * cols
        for (x in 0 until cols) {
            chars[start + x] = ' '
            fg[start + x] = COLOR_DEFAULT
            bg[start + x] = bgColor
            attr[start + x] = 0
        }
    }

    // ====================== 擦除 ======================
    private fun eraseDisplay(mode: Int) {
        when (mode) {
            0 -> {
                eraseLine(0)
                for (y in cy + 1 until rows) clearRow(y, curBg)
            }
            1 -> {
                eraseLine(1)
                for (y in 0 until cy) clearRow(y, curBg)
            }
            2, 3 -> {
                for (y in 0 until rows) clearRow(y, curBg)
                if (mode == 3) history.clear()
            }
        }
    }

    private fun eraseLine(mode: Int) {
        val start = cy * cols
        val from: Int
        val to: Int
        when (mode) {
            0 -> { from = cx; to = cols - 1 }
            1 -> { from = 0; to = cx }
            else -> { from = 0; to = cols - 1 }
        }
        for (x in from..to) {
            chars[start + x] = ' '
            fg[start + x] = COLOR_DEFAULT
            bg[start + x] = curBg
            attr[start + x] = 0
        }
        // 擦到双宽字符的半边时，把另一半也补成空格
        if (from > 0 && chars[start + from - 1] != ' ' && chars[start + from] != '\u0000') {
            // 不处理也无伤大雅
        }
    }

    private fun eraseChars(n: Int) {
        val count = n.coerceAtMost(cols - cx)
        val start = cy * cols
        for (x in cx until cx + count) {
            chars[start + x] = ' '
            fg[start + x] = COLOR_DEFAULT
            bg[start + x] = curBg
            attr[start + x] = 0
        }
    }

    // ====================== 行/字符的插入删除 ======================
    private fun insertLines(n: Int) {
        if (cy < scrollTop || cy > scrollBottom) return
        val count = n.coerceAtMost(scrollBottom - cy + 1)
        val moveRows = scrollBottom - cy + 1 - count
        if (moveRows > 0) {
            System.arraycopy(chars, cy * cols, chars, (cy + count) * cols, moveRows * cols)
            System.arraycopy(fg, cy * cols, fg, (cy + count) * cols, moveRows * cols)
            System.arraycopy(bg, cy * cols, bg, (cy + count) * cols, moveRows * cols)
            System.arraycopy(attr, cy * cols, attr, (cy + count) * cols, moveRows * cols)
        }
        for (y in cy until cy + count) clearRow(y, curBg)
        cx = 0
        wrapPending = false
    }

    private fun deleteLines(n: Int) {
        if (cy < scrollTop || cy > scrollBottom) return
        val count = n.coerceAtMost(scrollBottom - cy + 1)
        val moveRows = scrollBottom - cy + 1 - count
        if (moveRows > 0) {
            System.arraycopy(chars, (cy + count) * cols, chars, cy * cols, moveRows * cols)
            System.arraycopy(fg, (cy + count) * cols, fg, cy * cols, moveRows * cols)
            System.arraycopy(bg, (cy + count) * cols, bg, cy * cols, moveRows * cols)
            System.arraycopy(attr, (cy + count) * cols, attr, cy * cols, moveRows * cols)
        }
        for (y in scrollBottom - count + 1..scrollBottom) clearRow(y, curBg)
        cx = 0
        wrapPending = false
    }

    private fun insertChars(n: Int) {
        val count = n.coerceAtMost(cols - cx)
        val start = cy * cols
        val move = cols - cx - count
        if (move > 0) {
            System.arraycopy(chars, start + cx, chars, start + cx + count, move)
            System.arraycopy(fg, start + cx, fg, start + cx + count, move)
            System.arraycopy(bg, start + cx, bg, start + cx + count, move)
            System.arraycopy(attr, start + cx, attr, start + cx + count, move)
        }
        for (x in cx until cx + count) {
            chars[start + x] = ' '
            fg[start + x] = COLOR_DEFAULT
            bg[start + x] = curBg
            attr[start + x] = 0
        }
    }

    private fun deleteChars(n: Int) {
        val count = n.coerceAtMost(cols - cx)
        val start = cy * cols
        val move = cols - cx - count
        if (move > 0) {
            System.arraycopy(chars, start + cx + count, chars, start + cx, move)
            System.arraycopy(fg, start + cx + count, fg, start + cx, move)
            System.arraycopy(bg, start + cx + count, bg, start + cx, move)
            System.arraycopy(attr, start + cx + count, attr, start + cx, move)
        }
        for (x in cols - count until cols) {
            chars[start + x] = ' '
            fg[start + x] = COLOR_DEFAULT
            bg[start + x] = curBg
            attr[start + x] = 0
        }
    }

    // ====================== 光标保存/恢复、备用屏幕 ======================
    private fun saveCursor() {
        savedCx = cx
        savedCy = cy
        savedFg = curFg
        savedBg = curBg
        savedAttr = curAttr
    }

    private fun restoreCursor() {
        cx = savedCx.coerceIn(0, cols - 1)
        cy = savedCy.coerceIn(0, rows - 1)
        curFg = savedFg
        curBg = savedBg
        curAttr = savedAttr
        wrapPending = false
    }

    private fun enterAlt() {
        altActive = true
        mainChars = chars
        mainFg = fg
        mainBg = bg
        mainAttr = attr
        mainCx = cx
        mainCy = cy
        mainScrollTop = scrollTop
        mainScrollBottom = scrollBottom
        chars = CharArray(rows * cols) { ' ' }
        fg = IntArray(rows * cols) { COLOR_DEFAULT }
        bg = IntArray(rows * cols) { COLOR_DEFAULT }
        attr = ByteArray(rows * cols)
        cx = 0
        cy = 0
        scrollTop = 0
        scrollBottom = rows - 1
        wrapPending = false
        scrollOffset = 0
    }

    private fun exitAlt() {
        altActive = false
        mainChars?.let { chars = it }
        mainFg?.let { fg = it }
        mainBg?.let { bg = it }
        mainAttr?.let { attr = it }
        mainChars = null
        mainFg = null
        mainBg = null
        mainAttr = null
        cx = mainCx.coerceIn(0, cols - 1)
        cy = mainCy.coerceIn(0, rows - 1)
        scrollTop = mainScrollTop.coerceIn(0, rows - 1)
        scrollBottom = mainScrollBottom.coerceIn(scrollTop, rows - 1)
        wrapPending = false
    }

    // ====================== 整体重置 ======================
    private fun resetAll() {
        chars = CharArray(rows * cols) { ' ' }
        fg = IntArray(rows * cols) { COLOR_DEFAULT }
        bg = IntArray(rows * cols) { COLOR_DEFAULT }
        attr = ByteArray(rows * cols)
        cx = 0
        cy = 0
        wrapPending = false
        autowrap = true
        originMode = false
        scrollTop = 0
        scrollBottom = rows - 1
        cursorVisible = true
        altActive = false
        mainChars = null
        resetSgr()
        history.clear()
        scrollOffset = 0
    }
}