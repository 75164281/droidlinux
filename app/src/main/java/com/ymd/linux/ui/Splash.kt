package com.ymd.linux.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * 0.3.0 第 7 条：开屏动画
 *  - 启动时应用图标从 0.5 倍弹性放大到 1 倍（带轻微回弹）；
 *  - 停顿一下后，图标里的蓝绿色终端提示符「>_」脱离图标，沿一条轻微上抛的弧线飞向左上角；
 *  - 同时蓝色「>」与绿色「_」收拢缩小，最终落位成主界面标题旁的 28dp 玻璃小徽标组件，
 *    图标底与开屏底色淡出，露出底下已经在原位的真实徽标，完成无缝衔接。
 */
@Composable
fun SplashOverlay(colors: com.ymd.linux.ui.theme.DroidColors, onFinished: () -> Unit) {
    val iconScale = remember { Animatable(0.5f) }
    val morph = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val density = LocalDensity.current
    // 主界面标题在状态栏下方约 56dp，徽标中心再往下约 20dp；用固定 30dp 估算状态栏高度与 DPageHeader 对齐
    val statusBarPx = with(density) { 30.dp.toPx() }

    LaunchedEffect(Unit) {
        iconScale.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 190f))
        delay(260)
        morph.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
        delay(40)
        fade.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
        onFinished()
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().alpha(fade.value).background(colors.bg),
        contentAlignment = Alignment.Center
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val m = morph.value
        val cx = w / 2f
        val cy = h / 2f
        val targetPx = with(density) { Offset(36.dp.toPx(), 62.dp.toPx()) } // 相对屏幕顶部（下方再叠加状态栏偏移）
        val tx = targetPx.x
        val ty = statusBarPx + with(density) { 74.dp.toPx() }
        val arc = (constraints.maxHeight * 0.08f) * sin((m * PI).toFloat())
        val gx = cx + (tx - cx) * m
        val gy = cy + (ty - cy) * m - arc

        // 图标底：放大 → 淡出并略微缩小
        Box(
            Modifier
                .size(124.dp)
                .graphicsLayer {
                    scaleX = iconScale.value * (1f - 0.14f * m)
                    scaleY = iconScale.value * (1f - 0.14f * m)
                    alpha = (1f - m).coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape(34.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0B1626), Color(0xFF0B1A16))
                    )
                )
        )

        // 图标里的蓝绿「>_」：先随图标放大在中心，再飞向左上角并缩小为徽标大小
        val glyphSize = with(density) { (74f + (18f - 74f) * m).dp }
        Box(
            Modifier
                .offset {
                    androidx.compose.ui.unit.IntOffset(
                        (gx - with(density) { glyphSize / 2 }.toPx()).toInt(),
                        (gy - with(density) { glyphSize / 2 }.toPx()).toInt()
                    )
                }
                .size(glyphSize)
                .graphicsLayer {
                    scaleX = iconScale.value
                    scaleY = iconScale.value
                }
        ) {
            TerminalGlyph(size = glyphSize)
        }
    }
}

/** 蓝绿色终端提示符「>_」（应用图标中的图案 / 标题旁小徽标的图形本体） */
@Composable
fun TerminalGlyph(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val sw = s * 0.105f
        val blue = Color(0xFF4EA1FF)
        val green = Color(0xFF3DDC97)
        val arrow = Path().apply {
            moveTo(s * 0.16f, s * 0.22f)
            lineTo(s * 0.47f, s * 0.50f)
            lineTo(s * 0.16f, s * 0.78f)
        }
        drawPath(
            arrow, color = blue,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val under = Path().apply {
            moveTo(s * 0.55f, s * 0.78f)
            lineTo(s * 0.86f, s * 0.78f)
        }
        drawPath(under, color = green, style = Stroke(width = sw, cap = StrokeCap.Round))
    }
}

/** 主界面标题旁的终端小徽标组件（开屏动画最终落位到这里） */
@Composable
fun TerminalGlyphBadge(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    val colors = com.ymd.linux.ui.theme.LocalDroid.current
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.30f))
            .background(
                Brush.linearGradient(listOf(Color(0xFF0B1626), Color(0xFF0B1A16)))
            ),
        contentAlignment = Alignment.Center
    ) {
        TerminalGlyph(size = size * 0.70f)
    }
}
