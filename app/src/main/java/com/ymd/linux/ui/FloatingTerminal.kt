package com.ymd.linux.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
 * 后台终端悬浮窗（第 9 项）：
 *  - 顶部固定 / 关闭按钮，内部可快速输入、看进度；
 *  - 未固定时可自由拖动，拖到屏幕侧边自动缩进贴边收起；
 *  - 固定后位置锁定不缩进，关闭后回到普通后台；
 *  - 缩进后的侧边条双击展开并切换到下一个终端。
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
    val winW = if (cfg.screenWidthDp > cfg.screenHeightDp) 360.dp else 300.dp
    val winH = if (cfg.screenWidthDp > cfg.screenHeightDp) 270.dp else 310.dp

    var pinned by remember(session.container.id) { mutableStateOf(false) }
    var collapsed by remember(session.container.id) { mutableStateOf(false) }
    var onRight by remember(session.container.id) { mutableStateOf(true) }
    var offset by remember(session.container.id) { mutableStateOf(IntOffset.Zero) }
    var input by remember { mutableStateOf("") }

    val winWPx = with(density) { winW.toPx() }
    val winHPx = with(density) { winH.toPx() }
    val edgePx = with(density) { 24.dp.toPx() }
    val screenWPx = with(density) { screenW.toPx() }
    val screenHPx = with(density) { screenH.toPx() }
    val barWPx = with(density) { 42.dp.toPx() }

    fun settle() {
        if (pinned) return
        val absX = offset.x.toFloat()
        val absY = offset.y.toFloat()
        if (absX < edgePx || absX + winWPx > screenWPx - edgePx) {
            onRight = absX + winWPx / 2f > screenWPx / 2f
            collapsed = true
        } else {
            collapsed = false
        }
    }

    if (collapsed) {
        val x = if (onRight) (screenWPx - barWPx).roundToInt() else 0
        val y = offset.y.coerceIn(with(density) { 60.dp.toPx() }.roundToInt(), (screenHPx - with(density) { 190.dp.toPx() }).roundToInt())
        Box(
            Modifier
                .offset { IntOffset(x, y) }
                .size(42.dp, 170.dp)
                .clip(squircle(if (onRight) 18.dp else 18.dp))
                .background(colors.primary.copy(alpha = 0.92f))
                .then(if (settings.strokeEnabled) Modifier.border(1.dp, colors.outline, squircle(18.dp)) else Modifier)
                .pointerInput(session.container.id, pinned) {
                    detectTapGestures(
                        onDoubleTap = {
                            collapsed = false
                            offset = IntOffset(
                                if (onRight) (screenWPx - winWPx - 8.dp.toPx()).roundToInt() else 8.dp.toPx().roundToInt(),
                                offset.y.coerceIn(0, (screenHPx - winHPx).roundToInt().coerceAtLeast(0))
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
                        offset = IntOffset(offset.x, (offset.y + drag.y).roundToInt().coerceIn(0, (screenHPx - 170.dp.toPx()).roundToInt().coerceAtLeast(0)))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(colors.onPrimary))
                Spacer(Modifier.height(8.dp))
                DText("终\n端", size = 11.sp, color = colors.onPrimary, weight = FontWeight.Bold, align = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                DText("${allSessions.size}个", size = 9.sp, color = colors.onPrimary.copy(alpha = 0.8f))
            }
        }
        return
    }

    val wPx = with(density) { winW.toPx() }
    val hPx = with(density) { winH.toPx() }
    val maxX = (screenWPx - wPx).coerceAtLeast(0f)
    val maxY = (screenHPx - hPx).coerceAtLeast(0f)
    val initOffset = remember(session.container.id) {
        IntOffset(
            (screenWPx - wPx - with(density) { 10.dp.toPx() }).coerceAtLeast(0f).roundToInt().coerceAtLeast(0),
            with(density) { 110.dp.toPx() }.roundToInt().coerceIn(0, maxY.roundToInt().coerceAtLeast(0))
        )
    }
    if (offset == IntOffset.Zero) offset = initOffset

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .offset { IntOffset(offset.x.coerceIn(-maxX.toInt(), maxX.toInt().coerceAtLeast(0)), offset.y.coerceIn(0, maxY.toInt().coerceAtLeast(0))) }
                .width(winW)
                .height(winH)
                .animateContentSize(Motion.spatial())
                .clip(squircle(22.dp))
                .background(colors.surface.copy(alpha = 0.98f))
                .then(if (settings.strokeEnabled) Modifier.border(1.dp, colors.outlineStrong, squircle(22.dp)) else Modifier)
        ) {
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
                    description = "关闭悬浮窗",
                    tint = colors.textDim,
                    size = 30.dp
                )
                DChip(if (pinned) "已固定" else "固定", selected = pinned, onClick = { pinned = !pinned })
            }
            TerminalView(
                session = session,
                style = style,
                fontSizeSp = 8.5f,
                cursorStyle = settings.termCursor,
                longPressCopy = settings.longPressCopy,
                modifier = Modifier.fillMaxWidth().weight(1f),
                onSizeChanged = { rows, cols -> session.resize(rows, cols) },
                onCopyRequest = {},
                onTap = {}
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp),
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
    }
}
