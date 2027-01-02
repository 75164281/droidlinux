package com.ymd.linux.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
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
    val iconScale = remember { Animatable(0.30f) }
    val move = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val density = LocalDensity.current
    val statusBarPx = with(density) {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
    }.coerceAtLeast(0f)

    LaunchedEffect(Unit) {
        // 1) 大 Logo 在屏幕中央弹出（弹性放大带一点回弹）
        iconScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 230f))
        delay(220)
        // 2) 整个 Logo 缩小并平滑移动到左上角（标题旁徽标的位置）
        move.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        delay(30)
        // 3) 开屏遮罩淡出，露出已经在落点的真实徽标，随后主页面组件依次浮上来
        fade.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
        onFinished()
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().alpha(fade.value).background(colors.bg),
        contentAlignment = Alignment.Center
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val m = move.value
        val cx = w / 2f
        val cy = h / 2f
        // 与 ContainersScreen 标题栏里的 TerminalGlyphBadge 落点严格一致：x=22dp+14dp，y=status+56dp+18dp
        val tx = with(density) { 36.dp.toPx() }
        val ty = statusBarPx + with(density) { 74.dp.toPx() }
        val logoSide = 124.dp
        val logoSidePx = with(density) { logoSide.toPx() }
        val targetScale = with(density) { 28.dp.toPx() } / logoSidePx
        // 沿轻微上抛弧线飞行，避免纯直线显得生硬
        val arc = h * 0.055f * sin((m * PI).toFloat())

        Box(
            Modifier
                .size(logoSide)
                .graphicsLayer {
                    val s = iconScale.value * (1f + (targetScale - 1f) * m)
                    scaleX = s
                    scaleY = s
                    translationX = (cx + (tx - cx) * m) - cx
                    translationY = (cy + (ty - cy) * m - arc) - cy
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .clip(RoundedCornerShape(37.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF0B1626), Color(0xFF0B1A16)))
                ),
            contentAlignment = Alignment.Center
        ) {
            // 与 TerminalGlyphBadge 同比例（图形占底 70%），缩到 28dp 时与主页徽标完全重合
            Box(Modifier.size(87.dp), contentAlignment = Alignment.Center) {
                TerminalGlyph(size = 87.dp)
            }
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
