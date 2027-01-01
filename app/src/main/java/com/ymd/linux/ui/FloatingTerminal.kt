package com.ymd.linux.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.core.Settings
import com.ymd.linux.term.TerminalSession
import com.ymd.linux.term.TerminalView
import com.ymd.linux.ui.theme.LocalDroid
import com.ymd.linux.ui.theme.Motion
import com.ymd.linux.ui.theme.TerminalPalettes
import kotlin.math.roundToInt

/**
 * 后台终端悬浮窗（0.0.8 引入，0.0.9 增强）：
 *  - 右上角 × 只关闭悬浮窗，不结束后台终端会话；
 *  - 四角 / 四条边缘都能拖动调整大小（带最小/最大尺寸限制）；
 *  - 未固定时拖到屏幕左右边缘自动收成很窄的一条竖线（不显示文字）；
 *  - 悬浮窗内字号缩到几乎最小（7sp）；
 *  - 固定后位置与大小锁定；缩进条双击展开并切换到下一个终端。
 */
@Composable
fun FloatingTerminalWindow(
    session: TerminalSession,
    allSessions: List<TerminalSession>,
    onCycle: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalDroid.current
    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val settings = Settings.state
    val style = remember(settings.termPalette, settings.termCustomBg, settings.termCustomFg, settings.termCustomCursor, colors) {
        TerminalPalettes.resolve(settings, colors)
    }
    val screenW = cfg.screenWidthDp.dp
    val screenH = cfg.screenHeightDp.dp
    val defaultW = if (cfg.screenWidthDp > cfg.screenHeightDp) 360.dp else 300.dp
    val defaultH = if (cfg.screenWidthDp > cfg.screenHeightDp) 270.dp else 310.dp

    var pinned by remember(session.container.id) { mutableStateOf(false) }
    var collapsed by remember(session.container.id) { mutableStateOf(false) }
    var onRight by remember(session.container.id) { mutableStateOf(true) }
    var winW by remember(session.container.id) { mutableStateOf(defaultW) }
    var winH by remember(session.container.id) { mutableStateOf(defaultH) }
    var input by remember { mutableStateOf("") }

    val screenWPx = with(density) { screenW.toPx() }
    val screenHPx = with(density) { screenH.toPx() }
    val edgePx = with(density) { 24.dp.toPx() }
    val barWPx = with(density) { 18.dp.toPx() }
    val minWPx = with(density) { 180.dp.toPx() }
    val minHPx = with(density) { 170.dp.toPx() }
    val marginPx = with(density) { 6.dp.toPx() }
    val maxWPx = (screenWPx - marginPx * 2).coerceAtLeast(minWPx)
    val maxHPx = (screenHPx - marginPx * 2).coerceAtLeast(minHPx)

    fun curWPx(): Float = with(density) { winW.toPx() }
    fun curHPx(): Float = with(density) { winH.toPx() }

    val initOffset = remember(session.container.id) {
        val w = with(density) { defaultW.toPx() }
        val h = with(density) { defaultH.toPx() }
        IntOffset(
            (screenWPx - w - with(density) { 10.dp.toPx() }).coerceAtLeast(0f).roundToInt(),
            with(density) { 110.dp.toPx() }.roundToInt().coerceIn(0, (screenHPx - h).roundToInt().coerceAtLeast(0))
        )
    }
    var offset by remember(session.container.id) { mutableStateOf(initOffset) }

    fun settle() {
        if (pinned) return
        val w = curWPx()
        val absX = offset.x.toFloat()
        if (absX < edgePx) {
            onRight = false
            collapsed = true
        } else if (absX + w >= screenWPx - edgePx) {
            onRight = true
            collapsed = true
        } else if (offset.y <= 0) {
            offset = offset.copy(y = 0)
            collapsed = false
        } else {
            collapsed = false
        }
    }

    fun resizeBy(dx: Float, dy: Float, isLeft: Boolean, isTop: Boolean) {
        if (pinned) return
        val oldW = curWPx()
        val oldH = curHPx()
        val newW = (oldW + if (isLeft) -dx else dx).coerceIn(minWPx, maxWPx.coerceAtLeast(minWPx))
        val newH = (oldH + if (isTop) -dy else dy).coerceIn(minHPx, maxHPx.coerceAtLeast(minHPx))
        val wDelta = newW - oldW
        val hDelta = newH - oldH
        var nx = offset.x.toFloat()
        var ny = offset.y.toFloat()
        if (isLeft) nx -= wDelta else nx = nx.coerceAtMost(screenWPx - newW)
        if (isTop) ny -= hDelta else ny = ny.coerceAtMost(screenHPx - newH)
        nx = nx.coerceIn(0f, (screenWPx - newW).coerceAtLeast(0f))
        ny = ny.coerceIn(0f, (screenHPx - newH).coerceAtLeast(0f))
        winW = with(density) { newW.toDp() }
        winH = with(density) { newH.toDp() }
        offset = IntOffset(nx.roundToInt(), ny.roundToInt())
    }

    if (collapsed) {
        // 0.0.9：折叠条改窄、不显示任何文字，只用一条竖线表示终端仍在后台运行
        val x = if (onRight) (screenWPx - barWPx).roundToInt() else 0
        val stripH = with(density) { 112.dp.toPx() }
        val y = offset.y.coerceIn(with(density) { 60.dp.toPx() }.roundToInt(), (screenHPx - stripH).roundToInt().coerceAtLeast(0))
        Box(
            Modifier
                .offset { IntOffset(x, y) }
                .width(18.dp)
                .height(112.dp)
                .clip(squircle(9.dp))
                .background(colors.surface.copy(alpha = 0.88f))
                .then(if (settings.strokeEnabled) Modifier.border(1.dp, colors.outline, squircle(9.dp)) else Modifier)
                .pointerInput(session.container.id, pinned) {
                    detectTapGestures(
                        onDoubleTap = {
                            collapsed = false
                            val w = curWPx()
                            val h = curHPx()
                            offset = IntOffset(
                                (if (onRight) (screenWPx - w - 8.dp.toPx()) else 8.dp.toPx()).roundToInt().coerceIn(0, (screenWPx - w).roundToInt().coerceAtLeast(0)),
                                offset.y.coerceIn(0, (screenHPx - h).roundToInt().coerceAtLeast(0))
                            )
                            onCycle()
                        }
                    )
                }
                .pointerInput(session.container.id, pinned) {
                    if (!pinned) detectDragGestures(
                        onDragEnd = { settle() },
                        onDragCancel = { settle() }
                    ) { change, drag ->
                        change.consume()
                        offset = IntOffset(offset.x, (offset.y + drag.y).roundToInt().coerceIn(0, (screenHPx - stripH).roundToInt().coerceAtLeast(0)))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // 一条线 = 正在运行
            Box(
                Modifier
                    .width(3.dp)
                    .height(54.dp)
                    .clip(squircle(2.dp))
                    .background(
                        when (session.state) {
                            TerminalSession.State.RUNNING -> colors.primary
                            TerminalSession.State.STARTING -> androidx.compose.ui.graphics.Color(0xFFFFB547)
                            else -> colors.error
                        }
                    )
            )
        }
        return
    }

    val wPx = curWPx()
    val hPx = curHPx()
    val maxX = (screenWPx - wPx).coerceAtLeast(0f)
    val maxY = (screenHPx - hPx).coerceAtLeast(0f)

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset { IntOffset(offset.x.coerceIn(0, maxX.toInt().coerceAtLeast(0)), offset.y.coerceIn(0, maxY.toInt().coerceAtLeast(0))) }
                .width(winW)
                .height(winH)
                .animateContentSize(Motion.spatial())
                .clip(squircle(22.dp))
                .background(colors.surface.copy(alpha = 0.98f))
                .then(if (settings.strokeEnabled) Modifier.border(1.dp, colors.outlineStrong, squircle(22.dp)) else Modifier)
        ) {
            Column(Modifier.fillMaxSize()) {
                // 顶部栏：拖动区 + 固定 / 关闭
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(34.dp)
                            .pointerInput(pinned, session.container.id) {
                                if (pinned) {
                                    detectTapGestures(onDoubleTap = { onCycle() })
                                } else detectDragGestures(
                                    onDragEnd = { settle() },
                                    onDragCancel = { settle() }
                                ) { change, drag ->
                                    change.consume()
                                    offset = IntOffset(
                                        (offset.x + drag.x).roundToInt().coerceIn(0, maxX.roundToInt().coerceAtLeast(0)),
                                        (offset.y + drag.y).roundToInt().coerceIn(0, maxY.roundToInt().coerceAtLeast(0))
                                    )
                                }
                            },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(
                                when (session.state) {
                                    TerminalSession.State.RUNNING -> colors.primary
                                    TerminalSession.State.STARTING -> androidx.compose.ui.graphics.Color(0xFFFFB547)
                                    else -> colors.error
                                }
                            ))
                            Spacer(Modifier.width(6.dp))
                            DText(session.container.name, size = 12.sp, weight = FontWeight.Bold, maxLines = 1)
                            Spacer(Modifier.width(4.dp))
                            DText(
                                when (session.state) {
                                    TerminalSession.State.RUNNING -> "运行中"
                                    TerminalSession.State.STARTING -> "启动中"
                                    else -> "已退出"
                                },
                                size = 9.5.sp, color = colors.textDim
                            )
                        }
                    }
                    DIconButton(
                        icon = Icons.Rounded.Close,
                        onClick = onClose,
                        description = "关闭悬浮窗（后台继续运行）",
                        tint = colors.textDim,
                        size = 30.dp
                    )
                    DChip(if (pinned) "已固定" else "固定", selected = pinned, onClick = { pinned = !pinned })
                }
                TerminalView(
                    session = session,
                    style = style,
                    fontSizeSp = 7f,
                    cursorStyle = settings.termCursor,
                    longPressCopy = settings.longPressCopy,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onSizeChanged = { rows, cols -> session.resize(rows, cols) },
                    onCopyRequest = {},
                    onTap = {}
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DTextField(
                        value = input,
                        onChange = { input = it },
                        placeholder = "快速输入命令…",
                        modifier = Modifier.weight(1f)
                    )
                    DChip("发送", selected = true, onClick = {
                        if (input.isNotEmpty()) {
                            session.write(input + "\r")
                            input = ""
                        }
                    })
                }
            }

            // ---------------- 四角 + 四边拖拽调整大小 ----------------
            if (!pinned) {
                val handleColor = colors.primary.copy(alpha = 0.55f)
                @Composable
                fun edgeHandle(w: Int, h: Int, align: Alignment, left: Boolean, top: Boolean) {
                    Box(
                        Modifier
                            .align(align)
                            .size(w.dp, h.dp)
                            .pointerInput(session.container.id, pinned) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    resizeBy(drag.x, drag.y, left, top)
                                }
                            }
                    )
                }
                edgeHandle(22, 22, Alignment.TopStart, left = true, top = true)
                edgeHandle(22, 22, Alignment.TopEnd, left = false, top = true)
                edgeHandle(26, 26, Alignment.BottomStart, left = true, top = false)
                edgeHandle(26, 26, Alignment.BottomEnd, left = false, top = false)
                edgeHandle(58, 10, Alignment.TopCenter, left = false, top = true)
                edgeHandle(58, 10, Alignment.BottomCenter, left = false, top = false)
                edgeHandle(10, 58, Alignment.CenterStart, left = true, top = false)
                edgeHandle(10, 58, Alignment.CenterEnd, left = false, top = false)
                Column(
                    Modifier.align(Alignment.BottomEnd).padding(5.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(Modifier.width(10.dp).height(1.5.dp).background(handleColor))
                    Box(Modifier.width(6.dp).height(1.5.dp).background(handleColor))
                }
            }
        }
    }
}
