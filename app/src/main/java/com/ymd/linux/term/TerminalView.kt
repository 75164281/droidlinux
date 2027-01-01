package com.ymd.linux.term

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.ui.theme.TerminalStyle
import com.ymd.linux.ui.theme.toArgbInt
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 终端的"显示屏"：用 Compose 的 Canvas 把 TerminalEmulator 的快照一格一格画出来。
 * 为什么不用 WebView + xterm.js：用户明确说网页观感土，而且我们要原生、可控、流畅。
 *
 * 性能思路：
 *  - 背景色相同的连续格子合并成一个矩形一次画完
 *  - 文字用 Android 原生 Canvas.drawText 逐字画（等宽字体，每个字宽固定，定位精确）
 *  - 只在 emulator.revision 变化时才重新取快照
 */
@Composable
fun TerminalView(
    session: TerminalSession,
    style: TerminalStyle,
    fontSizeSp: Float,
    cursorStyle: Int,
    longPressCopy: Boolean,
    modifier: Modifier = Modifier,
    onSizeChanged: (rows: Int, cols: Int) -> Unit,
    onCopyRequest: (String) -> Unit,
    onTap: () -> Unit,
    overlay: @Composable () -> Unit = {},
    onZoom: (Float) -> Unit = {},
    onSwipeSwitch: (Int) -> Unit = {}
) {
    val emulator = session.emulator
    val density = LocalDensity.current
    val fontPx = with(density) { fontSizeSp.sp.toPx() }

    // 文字画笔：等宽字体，只创建一次（字号变了才重建）
    val paint = remember(fontPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = fontPx
        }
    }
    val fm = remember(paint) { paint.fontMetrics }
    val cellW = remember(paint) { paint.measureText("M").coerceAtLeast(1f) }
    val cellH = remember(paint, fm) { ((fm.descent - fm.ascent) * 1.22f).coerceAtLeast(1f) }
    val baseline = remember(fm, cellH) { cellH / 2f - (fm.ascent + fm.descent) / 2f }

    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val cols = if (viewSize.width > 0) (viewSize.width / cellW).toInt().coerceAtLeast(10) else 0
    val rows = if (viewSize.height > 0) (viewSize.height / cellH).toInt().coerceAtLeast(4) else 0

    // 尺寸或字号变化时通知会话：既改模拟器的网格大小，也通过 ioctl 告诉 Linux 程序
    LaunchedEffect(cols, rows, fontSizeSp) {
        if (cols > 0 && rows > 0) onSizeChanged(rows, cols)
    }

    // 读取可观察状态：revision 变了 → 重新取快照 → Canvas 重绘
    val rev = emulator.revision
    val scrollOff = emulator.scrollOffset
    val snapshot = remember(rev, scrollOff, cols, rows) { emulator.snapshot() }

    // 光标闪烁（每 520ms 切换一次）
    var blink by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(520)
            blink = !blink
        }
    }

    // 颜色解析：把模拟器里存的颜色编码变成实际 ARGB
    val styleFg = style.fg.toArgb()
    val styleBg = style.bg.toArgb()
    val cursorArgb = style.cursor.toArgb()
    fun resolve(color: Int, isFg: Boolean): Int {
        if (color == TerminalEmulator.COLOR_DEFAULT) return if (isFg) styleFg else styleBg
        if (color ushr 24 == 0x01) {
            val idx = color and 0xFF
            return if (idx < 16) style.palette[idx] else xterm256(idx)
        }
        return color
    }

    var dragAccum by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier
            .background(style.bg)
            .onSizeChanged { viewSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onLongPress = {
                        if (longPressCopy) onCopyRequest(emulator.visibleText())
                    }
                )
            }
            .pointerInput(Unit) {
                // 双指：捏合缩放字号；双指横向滑动一段距离切换终端（互不抢占）
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    var lastDist = 0f
                    var accumDx = 0f
                    var zoomed = false
                    var switched = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            val a = pressed[0].position
                            val b = pressed[1].position
                            val dist = kotlin.math.hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
                            val avgDx = pressed.map { it.positionChange().x }.average().toFloat()
                            if (lastDist > 0f && !zoomed && !switched) {
                                val ratio = dist / lastDist
                                if (kotlin.math.abs(ratio - 1f) > 0.02f) {
                                    accumDx = 0f
                                    onZoom(ratio)
                                    if (kotlin.math.abs(ratio - 1f) > 0.05f) zoomed = true
                                }
                            }
                            if (!zoomed && !switched) {
                                accumDx += avgDx
                                if (kotlin.math.abs(accumDx) > 90.dp.toPx()) {
                                    onSwipeSwitch(if (accumDx < 0) 1 else -1)
                                    switched = true
                                }
                            }
                            lastDist = dist
                            pressed.forEach { it.consume() }
                        }
                        // 只要还有手指按着就继续等待；全部抬起后结束
                        if (event.changes.none { it.pressed }) break
                    }
                }
            }
            .pointerInput(cellH) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = { dragAccum = 0f },
                    onDragCancel = { dragAccum = 0f }
                ) { _, dragAmount ->
                    // 手指往下拖 = 看更早的历史（历史行往上滚出来）
                    dragAccum += dragAmount
                    val lines = (dragAccum / cellH).toInt()
                    if (lines != 0) {
                        emulator.scrollBy(lines) // scrollBy 正数 = 更早的历史
                        dragAccum -= lines * cellH
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cw = cellW
            val ch = cellH
            val nRows = snapshot.rows
            val nCols = snapshot.cols
            val dark = 0xFF000000.toInt()

            // ---------- 第 1 遍：画背景色（连续相同颜色合并） ----------
            for (y in 0 until nRows) {
                var x = 0
                val rowStart = y * nCols
                while (x < nCols) {
                    val cellIdx = rowStart + x
                    val inv = snapshot.attr[cellIdx].toInt() and TerminalEmulator.A_INVERSE != 0
                    val rawBg = snapshot.bg[cellIdx]
                    var color = if (inv) resolve(snapshot.fg[cellIdx], true) else resolve(rawBg, false)
                    // 默认背景且非反显：不用画（底色已经填好）
                    if (!inv && rawBg == TerminalEmulator.COLOR_DEFAULT && color == styleBg) {
                        x++
                        continue
                    }
                    var run = 1
                    while (x + run < nCols) {
                        val j = rowStart + x + run
                        val inv2 = snapshot.attr[j].toInt() and TerminalEmulator.A_INVERSE != 0
                        val bg2 = snapshot.bg[j]
                        val c2 = if (inv2) resolve(snapshot.fg[j], true) else resolve(bg2, false)
                        if (inv2 != inv || c2 != color) break
                        run++
                    }
                    // 用 compose 的 drawRect（颜色带 alpha 也正确）
                    drawRect(
                        color = Color(color),
                        topLeft = Offset(x * cw, y * ch),
                        size = Size(run * cw, ch)
                    )
                    x += run
                }
            }

            // ---------- 第 2 遍：画文字 ----------
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                for (y in 0 until nRows) {
                    val rowStart = y * nCols
                    var x = 0
                    while (x < nCols) {
                        val idx = rowStart + x
                        val chr = snapshot.chars[idx]
                        if (chr == ' ' || chr == '\u0000') {
                            x++
                            continue
                        }
                        val a = snapshot.attr[idx].toInt()
                        val inv = a and TerminalEmulator.A_INVERSE != 0
                        val fgRaw = snapshot.fg[idx]
                        var fg = if (inv) resolve(snapshot.bg[idx], false) else resolve(fgRaw, true)
                        // 在浅色或反显背景上依然保证对比度：这里不做额外处理，直接使用解析出的颜色
                        paint.color = fg
                        paint.isFakeBoldText = a and TerminalEmulator.A_BOLD != 0
                        paint.typeface = if (a and TerminalEmulator.A_ITALIC != 0)
                            Typeface.create(Typeface.MONOSPACE, Typeface.BOLD_ITALIC)
                        else Typeface.MONOSPACE
                        paint.alpha = if (a and TerminalEmulator.A_DIM != 0) 150 else 255
                        nc.drawText(chr.toString(), x * cw, y * ch + baseline, paint)
                        if (a and TerminalEmulator.A_UNDERLINE != 0) {
                            nc.drawRect(x * cw, y * ch + baseline + 2f, (x + 1) * cw, y * ch + baseline + 2f + 1.5f, paint)
                        }
                        if (a and TerminalEmulator.A_STRIKE != 0) {
                            nc.drawRect(x * cw, y * ch + baseline - fontPx * 0.3f, (x + 1) * cw, y * ch + baseline - fontPx * 0.3f + 1.5f, paint)
                        }
                        x++
                    }
                }

                // ---------- 第 3 遍：光标 ----------
                if (snapshot.cursorVisible && blink) {
                    val px = snapshot.cursorCol * cw
                    val py = snapshot.cursorRow * ch
                    paint.alpha = 255
                    paint.isFakeBoldText = false
                    paint.typeface = Typeface.MONOSPACE
                    when (cursorStyle) {
                        1 -> { // 竖线
                            nc.drawRect(px, py, px + 2.dp.toPx(), py + ch, paint.apply { color = cursorArgb })
                        }
                        2 -> { // 下划线
                            val h = 2.dp.toPx()
                            nc.drawRect(px, py + ch - h, px + cw, py + ch, paint.apply { color = cursorArgb })
                        }
                        else -> { // 方块：先铺光标色，再用背景色把字"镂空"画一遍
                            nc.drawRect(px, py, px + cw, py + ch, paint.apply { color = cursorArgb })
                            val idx = snapshot.cursorRow * nCols + snapshot.cursorCol
                            val chr = snapshot.chars[idx]
                            if (idx in snapshot.chars.indices && chr != ' ' && chr != '\u0000') {
                                paint.color = resolve(snapshot.bg[idx], false)
                                nc.drawText(chr.toString(), px, py + baseline, paint)
                            }
                        }
                    }
                }
            }
        }
        // 隐藏的系统输入法输入框等（由外层 TerminalScreen 传入）
        overlay()
    }
}

/** 256 色扩展调色板：16-231 是 6x6x6 的彩色立方，232-255 是 24 级灰阶 */
private fun xterm256(i: Int): Int {
    if (i < 16) return 0xFFCCCCCC.toInt()
    if (i < 232) {
        val n = i - 16
        val r = n / 36
        val g = (n / 6) % 6
        val b = n % 6
        fun comp(v: Int): Int = if (v == 0) 0 else 55 + v * 40
        return (0xFF shl 24) or (comp(r) shl 16) or (comp(g) shl 8) or comp(b)
    }
    val gray = 8 + (i - 232) * 10
    return (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
}