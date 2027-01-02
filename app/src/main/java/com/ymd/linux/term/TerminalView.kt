package com.ymd.linux.term

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ymd.linux.ui.droidClick
import com.ymd.linux.ui.DText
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
    onSwipeSwitch: (Int) -> Unit = {},
    fontPath: String = "",
    onPasteRequest: () -> Unit = {},
    onHistoryRequest: () -> Unit = {}
) {
    val emulator = session.emulator
    val density = LocalDensity.current
    val fontPx = with(density) { fontSizeSp.sp.toPx() }

    // 文字画笔：0.3.0 支持导入字体（加载失败自动回退等宽字体，不崩）
    val baseTypeface = remember(fontPath) {
        if (fontPath.isBlank()) Typeface.MONOSPACE else runCatching {
            val tf = Typeface.createFromFile(fontPath)
            // 基本校验：至少要能测出 "M" 的宽度
            val test = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = 24f }
            if (test.measureText("M") > 0.5f) tf else Typeface.MONOSPACE
        }.getOrElse { Typeface.MONOSPACE }
    }
    val paint = remember(fontPx, baseTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = fontPx
        }
    }
    val fm = remember(paint) { paint.fontMetrics }
    // 宽字符按 2 格对齐：格宽同时参考 "M" 与 "中" 的一半，避免自定义字体下中文挤压
    val cellW = remember(paint) { maxOf(paint.measureText("M"), paint.measureText("中") / 2f).coerceAtLeast(1f) }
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

    // 0.3.0 文本选取：长按进入选区，按住拖动扩展；顶部浮出 复制/粘贴/全选/取消
    // 坐标为（列, 行），相对于当前可见 snapshot 网格
    var selAnchor by remember { mutableStateOf<Offset?>(null) }
    var selEnd by remember { mutableStateOf<Offset?>(null) }
    fun cellAt(pos: Offset): Offset = Offset(
        (pos.x / cellW).toInt().coerceIn(0, (cols - 1).coerceAtLeast(0)).toFloat(),
        (pos.y / cellH).toInt().coerceIn(0, (rows - 1).coerceAtLeast(0)).toFloat()
    )
    fun selectionText(): String {
        val a = selAnchor ?: return ""
        val b = selEnd ?: a
        return extractSelection(snapshot, a, b)
    }
    fun clearSelection() { selAnchor = null; selEnd = null }

    Box(
        modifier = modifier
            .background(style.bg)
            .onSizeChanged { viewSize = it }
            .pointerInput(selAnchor != null) {
                detectTapGestures(
                    onTap = {
                        if (selAnchor != null) clearSelection() else onTap()
                    }
                )
            }
            .pointerInput(cellW, cellH, cols, rows) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { pos ->
                        val c = cellAt(pos)
                        selAnchor = c
                        selEnd = c
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        selEnd = cellAt(change.position)
                    },
                    onDragEnd = { },
                    onDragCancel = { }
                )
            }
            .pointerInput(Unit) {
                // 0.0.9 双指手势：
                //  1) 只有明显捏合（两指间距相对起始变化 ≥12%）才进入缩放，避免轻触误缩放；
                //  2) 双指上滑查看更早的历史输出（手指向上移动 = 历史向上滚出）；
                //  3) 双指左右滑切换终端：必须从屏幕左/右固定宽度触发区起手，且只在上半屏生效；
                //     没有其他终端时由上层 onSwipeSwitch 自行忽略。
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    val zoneW = 72.dp.toPx()
                    val halfW = size.width.toFloat()
                    val halfH = size.height.toFloat()
                    val startX = first.position.x
                    val startY = first.position.y
                    val inLeftZone = startX <= zoneW
                    val inRightZone = startX >= halfW - zoneW
                    val allowSwitch = (inLeftZone || inRightZone) && startY <= halfH * 0.5f

                    var startDist = 0f
                    var lastDist = 0f
                    var zoomAnchorDist = 0f
                    var totalDx = 0f
                    var totalDy = 0f
                    var accumHistory = 0f
                    var mode = 0 // 0=待判定 1=缩放 2=横向切换 3=上滑历史 4=已触发切换 5=下滑弹出历史记录
                    val zoomStartThreshold = 0.12f
                    val historyStartPx = 28.dp.toPx()
                    val switchDistancePx = 90.dp.toPx()

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size < 2) {
                            // 双指手势中途抬起一根：结束本次多指判定，不误触发缩放/切换
                            if (mode != 0 || startDist > 0f) break
                            continue
                        }
                        val a = pressed[0].position
                        val b = pressed[1].position
                        val dist = kotlin.math.hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
                        val dxAvg = pressed.map { it.positionChange().x }.average().toFloat()
                        val dyAvg = pressed.map { it.positionChange().y }.average().toFloat()
                        if (startDist <= 0f) {
                            startDist = dist.coerceAtLeast(1f)
                            lastDist = dist.coerceAtLeast(1f)
                            zoomAnchorDist = lastDist
                        } else {
                            totalDx += dxAvg
                            totalDy += dyAvg
                            val ratioFromStart = dist / startDist
                            if (mode == 0) {
                                if (kotlin.math.abs(ratioFromStart - 1f) >= zoomStartThreshold) {
                                    mode = 1
                                    zoomAnchorDist = lastDist
                                } else if (allowSwitch && kotlin.math.abs(totalDx) >= 36.dp.toPx() && kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy) * 1.35f) {
                                    mode = 2
                                } else if (totalDy <= -historyStartPx && kotlin.math.abs(totalDy) > kotlin.math.abs(totalDx) * 1.15f) {
                                    mode = 3
                                    accumHistory = totalDy
                                } else if (totalDy >= historyStartPx && kotlin.math.abs(totalDy) > kotlin.math.abs(totalDx) * 1.15f) {
                                    // 0.3.0：双指从上往下滑 = 弹出该容器所有终端历史记录（由 TerminalScreen 显示弹窗）
                                    mode = 5
                                    onHistoryRequest()
                                }
                            }
                            when (mode) {
                                1 -> {
                                    // 明显缩放后，按相对上一次的增量实时同步字号；小幅抖动(<2dp)忽略
                                    if (kotlin.math.abs(dist - zoomAnchorDist) >= 2.dp.toPx() && kotlin.math.abs(lastDist) > 0.01f) {
                                        val step = dist / lastDist
                                        if (kotlin.math.abs(step - 1f) > 0.003f) {
                                            onZoom(step)
                                            zoomAnchorDist = dist
                                        }
                                    }
                                }
                                2 -> {
                                    if (kotlin.math.abs(totalDx) >= switchDistancePx) {
                                        // 左滑（dx<0）切到下一个，右滑切到上一个
                                        onSwipeSwitch(if (totalDx < 0f) 1 else -1)
                                        mode = 4
                                    }
                                }
                                3 -> {
                                    accumHistory += dyAvg
                                    // 手指向上（dy<0）=> 查看更早历史 => scrollBy 正数
                                    while (accumHistory <= -cellH) {
                                        emulator.scrollBy(1)
                                        accumHistory += cellH
                                    }
                                }
                                else -> {}
                            }
                            lastDist = dist
                        }
                        pressed.forEach { it.consume() }
                    }
                }
            }
            .pointerInput(cellH, selAnchor != null) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = { dragAccum = 0f },
                    onDragCancel = { dragAccum = 0f }
                ) { _, dragAmount ->
                    if (selAnchor != null) return@detectVerticalDragGestures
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

            // ---------- 第 1.5 遍：选区高亮 ----------
            val sa = selAnchor
            val sb = selEnd ?: selAnchor
            if (sa != null && sb != null) {
                val sIdx = (sa.y.toInt() * nCols + sa.x.toInt()).coerceIn(0, nRows * nCols - 1)
                val eIdx = (sb.y.toInt() * nCols + sb.x.toInt()).coerceIn(0, nRows * nCols - 1)
                val lo = minOf(sIdx, eIdx); val hi = maxOf(sIdx, eIdx)
                val selColor = Color(0xFF3FD9A4).copy(alpha = 0.30f)
                for (y in 0 until nRows) {
                    val rowStart = y * nCols
                    val a = maxOf(lo, rowStart); val b = minOf(hi, rowStart + nCols - 1)
                    if (a <= b) {
                        drawRect(selColor, Offset((a - rowStart) * cw, y * ch), Size((b - a + 1) * cw, ch))
                    }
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
                            Typeface.create(baseTypeface, Typeface.BOLD_ITALIC)
                        else baseTypeface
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
                    paint.typeface = baseTypeface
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
        // 选取浮条：复制 / 粘贴 / 全选 / 取消
        if (selAnchor != null) {
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF181C1B).copy(alpha = 0.96f))
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SelToolBtn("复制") {
                    val t = selectionText()
                    clearSelection()
                    if (t.isNotBlank()) onCopyRequest(t)
                }
                SelToolBtn("粘贴") { clearSelection(); onPasteRequest() }
                SelToolBtn("全选") {
                    selAnchor = Offset(0f, 0f)
                    selEnd = Offset((cols - 1).coerceAtLeast(0).toFloat(), (rows - 1).coerceAtLeast(0).toFloat())
                }
                SelToolBtn("取消") { clearSelection() }
            }
        }
        // 隐藏的系统输入法输入框等（由外层 TerminalScreen 传入）
        overlay()
    }
}

@Composable
private fun SelToolBtn(label: String, action: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).droidClick(action)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        DText(label, color = Color(0xFFE8F5EF), size = 12.sp)
    }
}

/** 按行提取选区文本：区间两端裁剪，行内去掉右侧填充空格 */
private fun extractSelection(snapshot: TerminalEmulator.Snapshot, a: Offset, b: Offset): String {
    val nCols = snapshot.cols
    val nRows = snapshot.rows
    val sIdx = (a.y.toInt().coerceIn(0, nRows - 1) * nCols + a.x.toInt().coerceIn(0, nCols - 1))
    val eIdx = (b.y.toInt().coerceIn(0, nRows - 1) * nCols + b.x.toInt().coerceIn(0, nCols - 1))
    val lo = minOf(sIdx, eIdx); val hi = maxOf(sIdx, eIdx)
    val sb = StringBuilder()
    var y = lo / nCols
    val endRow = hi / nCols
    while (y <= endRow) {
        val rowStart = y * nCols
        val from = if (y == lo / nCols) lo - rowStart else 0
        val to = if (y == endRow) hi - rowStart else nCols - 1
        val line = StringBuilder()
        for (x in from..to) {
            val ch = snapshot.chars[rowStart + x]
            if (ch == '\u0000') continue // 宽字符占位的第二格
            line.append(ch)
        }
        sb.append(line.toString().trimEnd())
        if (y != endRow) sb.append('\n')
        y++
    }
    return sb.toString()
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