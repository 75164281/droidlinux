package com.ymd.linux.ui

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
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.ymd.linux.ui.theme.TerminalPalettes
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 后台终端悬浮窗（0.2.0 重做）：
 *  - 只能由正在运行/启动中的容器打开；
 *  - 左上角关闭按钮、右上角全屏按钮 + 缩小的固定按钮；
 *  - 四角 / 四条边缘可拖动调整大小，有更严格的最大尺寸上限；
 *  - 字号更小（5.5sp），底部快速输入与发送区域整体缩小；
 *  - 只有「拖动状态下」接触屏幕最左/最右边缘并停留满 3 秒才收进侧边悬浮区；
 *  - 收起后单击即可展开当前悬浮窗；多个运行中容器时可通过标题区点击循环切换。
 */
@Composable
fun FloatingTerminalWindow(
    session: TerminalSession,
    allSessions: List<TerminalSession>,
    onCycle: () -> Unit,
    onFullScreen: () -> Unit,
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
    val defaultW = if (cfg.screenWidthDp > cfg.screenHeightDp) 340.dp else 286.dp
    val defaultH = if (cfg.screenWidthDp > cfg.screenHeightDp) 250.dp else 290.dp

    var pinned by remember(session.container.id) { mutableStateOf(false) }
    var collapsed by remember(session.container.id) { mutableStateOf(false) }
    var onRight by remember(session.container.id) { mutableStateOf(true) }
    var winW by remember(session.container.id) { mutableStateOf(defaultW) }
    var winH by remember(session.container.id) { mutableStateOf(defaultH) }
    var input by remember { mutableStateOf("") }
    var dragging by remember { mutableStateOf(false) }
    var edgeSide by remember { mutableStateOf(0) } // -1 左边，0 无，1 右边

    val screenWPx = with(density) { screenW.toPx() }
    val screenHPx = with(density) { screenH.toPx() }
    val edgePx = with(density) { 24.dp.toPx() }
    val barWPx = with(density) { 18.dp.toPx() }
    val minWPx = with(density) { 180.dp.toPx() }
    val minHPx = with(density) { 150.dp.toPx() }
    val marginPx = with(density) { 6.dp.toPx() }
    // 0.2.0：收紧最大尺寸，避免悬浮窗几乎铺满全屏
    val maxWPx = min(
        min(screenWPx - marginPx * 2, with(density) { 420.dp.toPx() }),
        screenWPx * 0.82f
    ).coerceAtLeast(minWPx)
    val maxHPx = min(
        min(screenHPx - marginPx * 2, with(density) { 420.dp.toPx() }),
        screenHPx * 0.60f
    ).coerceAtLeast(minHPx)

    fun curWPx(): Float = with(density) { winW.toPx() }
    fun curHPx(): Float = with(density) { winH.toPx() }

    val initOffset = remember(session.container.id) {
        val w = with(density) { defaultW.toPx() }
        val h = with(density) { defaultH.toPx() }
        IntOffset(
            (screenWPx - w - with(density) { 10.dp.toPx() }).coerceAtLeast(0f).roundToInt(),
            with(density) { 96.dp.toPx() }.roundToInt().coerceIn(0, (screenHPx - h).roundToInt().coerceAtLeast(0))
        )
    }
    var offset by remember(session.container.id) { mutableStateOf(initOffset) }

    // 尺寸收紧后把当前窗口收敛到合法范围内
    LaunchedEffect(session.container.id) {
        val w = curWPx().coerceIn(minWPx, maxWPx)
        val h = curHPx().coerceIn(minHPx, maxHPx)
        winW = with(density) { w.toDp() }
        winH = with(density) { h.toDp() }
    }

    fun settlePosition() {
        if (pinned) return
        val w = curWPx()
        val h = curHPx()
        val nx = offset.x.toFloat().coerceIn(0f, (screenWPx - w).coerceAtLeast(0f))
        val ny = offset.y.toFloat().coerceIn(0f, (screenHPx - h).coerceAtLeast(0f))
        offset = IntOffset(nx.roundToInt(), ny.roundToInt())
        edgeSide = 0
    }

    // 拖动状态下贴住屏幕最左/最右边缘持续 3 秒才收进侧边悬浮区；松手或离开边缘立即取消计时
    LaunchedEffect(dragging, edgeSide, session.container.id) {
        if (dragging && edgeSide != 0) {
            delay(3000)
            if (dragging && edgeSide != 0) {
                onRight = edgeSide > 0
                collapsed = true
                dragging = false
                edgeSide = 0
            }
        }
    }

    fun resizeBy(dx: Float, dy: Float, isLeft: Boolean, isTop: Boolean) {
        if (pinned) return
        val oldW = curWPx()
        val oldH = curHPx()
        val newW = (oldW + if (isLeft) -dx else dx).coerceIn(minWPx, maxWPx)
        val newH = (oldH + if (isTop) -dy else dy).coerceIn(minHPx, maxHPx)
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
        // 侧边悬浮区：一条窄竖条，不显示文字；单击即可展开当前悬浮窗
        val x = if (onRight) (screenWPx - barWPx).roundToInt() else 0
        val stripH = with(density) { 112.dp.toPx() }
        val y = offset.y.coerceIn(with(density) { 60.dp.toPx() }.roundToInt(), (screenHPx - stripH).roundToInt().coerceAtLeast(0))
        Box(
            Modifier
                .offset { IntOffset(x, y) }
                .width(18.dp)
                .height(112.dp)
                .clip(squircle(9.dp))
                .background(colors.surface.copy(alpha = 0.90f))
                .then(if (settings.strokeEnabled) Modifier.border(1.dp, colors.outline, squircle(9.dp)) else Modifier)
                .pointerInput(session.container.id, pinned, allSessions.size) {
                    detectTapGestures(
                        onTap = {
                            collapsed = false
                            val w = curWPx()
                            val h = curHPx()
                            offset = IntOffset(
                                (if (onRight) (screenWPx - w - 8.dp.toPx()) else 8.dp.toPx()).roundToInt()
                                    .coerceIn(0, (screenWPx - w).roundToInt().coerceAtLeast(0)),
                                offset.y.coerceIn(0, (screenHPx - h).roundToInt().coerceAtLeast(0))
                            )
                        }
                    )
                }
                .pointerInput(session.container.id, pinned) {
                    if (!pinned) detectDragGestures(
                        onDragEnd = { settlePosition() },
                        onDragCancel = { settlePosition() }
                    ) { change, drag ->
                        change.consume()
                        offset = IntOffset(offset.x, (offset.y + drag.y).roundToInt().coerceIn(0, (screenHPx - stripH).roundToInt().coerceAtLeast(0)))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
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
                .clip(squircle(22.dp))
                .background(colors.surface.copy(alpha = 0.98f))
                .then(if (settings.strokeEnabled) Modifier.border(1.dp, colors.outlineStrong, squircle(22.dp)) else Modifier)
        ) {
            Column(Modifier.fillMaxSize()) {
                // 顶部栏：关闭按钮在最左，拖动/切换区居中，右侧全屏 + 缩小固定按钮
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.primary.copy(alpha = 0.12f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DIconButton(
                        icon = Icons.Rounded.Close,
                        onClick = onClose,
                        description = "关闭悬浮窗（后台继续运行）",
                        tint = colors.textDim,
                        size = 26.dp,
                        iconSize = 16.dp
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(26.dp)
                            .pointerInput(pinned, session.container.id, allSessions.size) {
                                if (pinned) {
                                    detectTapGestures(onTap = { if (allSessions.size > 1) onCycle() })
                                } else {
                                    detectTapGestures(onTap = { if (allSessions.size > 1) onCycle() })
                                }
                            }
                            .pointerInput(pinned, session.container.id) {
                                if (!pinned) detectDragGestures(
                                    onDragStart = { dragging = true; edgeSide = 0 },
                                    onDragEnd = { dragging = false; edgeSide = 0; settlePosition() },
                                    onDragCancel = { dragging = false; edgeSide = 0; settlePosition() }
                                ) { change, drag ->
                                    change.consume()
                                    val nx = (offset.x + drag.x).coerceIn(0f, maxX)
                                    val ny = (offset.y + drag.y).coerceIn(0f, maxY)
                                    offset = IntOffset(nx.roundToInt(), ny.roundToInt())
                                    val touch = with(density) { 6.dp.toPx() }
                                    edgeSide = when {
                                        nx <= touch -> -1
                                        nx >= maxX - touch -> 1
                                        else -> 0
                                    }
                                }
                            },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(
                                when (session.state) {
                                    TerminalSession.State.RUNNING -> colors.primary
                                    TerminalSession.State.STARTING -> androidx.compose.ui.graphics.Color(0xFFFFB547)
                                    else -> colors.error
                                }
                            ))
                            Spacer(Modifier.width(5.dp))
                            DText(session.container.name, size = 11.sp, weight = FontWeight.Bold, maxLines = 1)
                            Spacer(Modifier.width(4.dp))
                            DText(
                                when (session.state) {
                                    TerminalSession.State.RUNNING -> "运行中"
                                    TerminalSession.State.STARTING -> "启动中"
                                    else -> "已退出"
                                },
                                size = 8.5.sp, color = colors.textDim
                            )
                            if (allSessions.size > 1) {
                                Spacer(Modifier.width(4.dp))
                                DText("⇄", size = 10.sp, color = colors.primary)
                            }
                        }
                    }
                    DIconButton(
                        icon = Icons.Rounded.Fullscreen,
                        onClick = onFullScreen,
                        description = "回到全屏终端",
                        tint = colors.text,
                        size = 26.dp,
                        iconSize = 16.dp
                    )
                    DChip(if (pinned) "已固定" else "固定", selected = pinned, onClick = { pinned = !pinned }, compact = true)
                }
                TerminalView(
                    session = session,
                    style = style,
                    fontSizeSp = 5.5f,
                    cursorStyle = settings.termCursor,
                    longPressCopy = settings.longPressCopy,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onSizeChanged = { rows, cols -> session.resize(rows, cols) },
                    onCopyRequest = {},
                    onTap = {}
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DTextField(
                        value = input,
                        onChange = { input = it },
                        placeholder = "快速输入命令…",
                        modifier = Modifier.weight(1f),
                        compact = true
                    )
                    DChip("发送", selected = true, compact = true, onClick = {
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
                edgeHandle(54, 8, Alignment.TopCenter, left = false, top = true)
                edgeHandle(54, 8, Alignment.BottomCenter, left = false, top = false)
                edgeHandle(8, 54, Alignment.CenterStart, left = true, top = false)
                edgeHandle(8, 54, Alignment.CenterEnd, left = false, top = false)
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
