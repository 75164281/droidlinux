package com.ymd.linux.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ymd.linux.core.Settings
import kotlin.math.roundToInt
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

    val animSpeed = Settings.state.animSpeed.coerceIn(0.5f, 2f)
    LaunchedEffect(Unit) {
        // 1) 大 Logo 在屏幕中央弹出（弹性放大带一点回弹）
        iconScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = (230f * animSpeed).coerceIn(110f, 460f)))
        delay((220 / animSpeed).toLong())
        // 2) 整个 Logo 缩小并平滑移动到左上角（标题旁徽标的位置）
        move.animateTo(1f, tween((560 / animSpeed).toInt().coerceAtLeast(150), easing = FastOutSlowInEasing))
        delay((30 / animSpeed).toLong())
        // 3) 开屏遮罩淡出，露出已经在落点的真实徽标，随后主页面组件依次浮上来
        fade.animateTo(0f, tween((170 / animSpeed).toInt().coerceAtLeast(60), easing = FastOutSlowInEasing))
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


/**
 * 0.3.2 第 3 条：绿色竖条倒下动画。
 *  - 初始帧：绿色竖条贴近蓝色 > 右侧，中心与 > 的中心水平齐平；
 *  - 竖条以线性动画向右侧倒下（带一点点落地反弹），最终落成原来的绿色横线；
 *  - playKey 每变化一次重播；autoStart=true 时首次组合也会自动播放。
 */
@Composable
fun AnimatedTerminalGlyph(
    size: Dp,
    modifier: Modifier = Modifier,
    playKey: Any? = 0,
    autoStart: Boolean = false
) {
    val progress = remember { Animatable(if (autoStart) 0f else 1f) }
    val bounce = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(playKey, autoStart) {
        if (first && !autoStart && playKey == 0) {
            first = false
            return@LaunchedEffect
        }
        first = false
        val animSpeed = Settings.state.animSpeed.coerceIn(0.5f, 2f)
        val fallMs = (320 / animSpeed).toInt().coerceAtLeast(90)
        val bounceUpMs = (90 / animSpeed).toInt().coerceAtLeast(35)
        val settleMs = (130 / animSpeed).toInt().coerceAtLeast(45)
        bounce.snapTo(0f)
        progress.snapTo(0f)
        // 线性倒下
        progress.animateTo(1f, tween(fallMs, easing = LinearEasing))
        // 落地一点点反弹再稳定
        bounce.animateTo(9f, tween(bounceUpMs, easing = LinearEasing))
        bounce.animateTo(0f, tween(settleMs, easing = FastOutSlowInEasing))
    }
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
        val p = progress.value.coerceIn(0f, 1f)
        // 从「> 右侧、中心对齐的竖条」倒向原来的绿色横线（.55~.86, y=.78）
        val cx = (0.60f + (0.705f - 0.60f) * p) * s
        val cy = (0.50f + (0.78f - 0.50f) * p) * s
        val len = 0.31f * s
        val angle = -90f * (1f - p) + bounce.value
        rotate(degrees = angle, pivot = Offset(cx, cy)) {
            drawLine(
                color = green,
                start = Offset(cx - len / 2f, cy),
                end = Offset(cx + len / 2f, cy),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
        }
    }
}

/** 可点击重播「竖条倒下」的标题旁/关于页小徽标 */
@Composable
fun AnimatedTerminalGlyphBadge(
    size: Dp = 28.dp,
    playKey: Any? = 0,
    autoStart: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var m = modifier.size(size).clip(RoundedCornerShape(size * 0.30f))
        .background(Brush.linearGradient(listOf(Color(0xFF0B1626), Color(0xFF0B1A16))))
    if (onClick != null) m = m.droidClick(onClick)
    Box(m, contentAlignment = Alignment.Center) {
        AnimatedTerminalGlyph(size = size * 0.70f, playKey = playKey, autoStart = autoStart)
    }
}
