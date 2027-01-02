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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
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
    val density = LocalDensity.current
    val animSpeed = Settings.state.animSpeed.coerceIn(0.5f, 2f)
    fun scaledMs(ms: Int): Int = (ms / animSpeed).toInt().coerceAtLeast(40)

    // 0.3.3 第 2 条：背景圆点上弹铺开 → 白色倒三角+横杠浮现 → 染上蓝绿 → 缩小并逆时针旋转 90°（弹性）
    // → 绿色竖条线性倒下（轻微回弹）→ 整体缩小沿弧线飞向左上角徽标
    val dotIn = remember { Animatable(0f) }
    val dotPop = remember { Animatable(0f) }
    val flow = remember { Animatable(0f) }
    val shapeIn = remember { Animatable(0f) }
    val colorP = remember { Animatable(0f) }
    val rotateP = remember { Animatable(0f) }
    val fallP = remember { Animatable(0f) }
    val bounce = remember { Animatable(0f) }
    val fly = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    var rotationDone by remember { mutableStateOf(false) }

    val statusBarPx = with(density) {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
    }.coerceAtLeast(0f)
    val glyphSide = 116.dp
    val compactHeader = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(Unit) {
        dotIn.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = (480f * animSpeed).coerceIn(260f, 900f)))
        dotPop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = (340f * animSpeed).coerceIn(180f, 720f)))
        flow.animateTo(1f, tween(scaledMs(360), easing = FastOutSlowInEasing))
        shapeIn.animateTo(1f, tween(scaledMs(180), easing = FastOutSlowInEasing))
        colorP.animateTo(1f, tween(scaledMs(300), easing = FastOutSlowInEasing))
        rotateP.animateTo(1f, spring(dampingRatio = 0.64f, stiffness = (150f * animSpeed).coerceIn(85f, 320f)))
        rotationDone = true
        fallP.animateTo(1f, tween(scaledMs(230), easing = LinearEasing))
        bounce.animateTo(9f, tween(scaledMs(85), easing = LinearEasing))
        bounce.animateTo(0f, tween(scaledMs(120), easing = FastOutSlowInEasing))
        delay(scaledMs(40).toLong())
        fly.animateTo(1f, tween(scaledMs(430), easing = FastOutSlowInEasing))
        fade.animateTo(0f, tween(scaledMs(120), easing = FastOutSlowInEasing))
        onFinished()
    }

    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val tx = with(density) { 36.dp.toPx() }
        // 与 ContainersScreen 标题行里的徽标中心严格一致：竖屏 status+56+14dp，横屏 compact 标题 status+14+14dp
        val ty = statusBarPx + with(density) { (if (compactHeader) 28.dp else 70.dp).toPx() }
        val glyphPx = with(density) { glyphSide.toPx() }
        val badgePx = with(density) { 28.dp.toPx() }
        val targetGlyphScale = (badgePx * 0.70f) / glyphPx
        val popUp = with(density) { 26.dp.toPx() }
        val dotRadius = with(density) { 9.dp.toPx() }
        val maxRadius = kotlin.math.hypot(w / 2f, h / 2f + popUp) + dotRadius
        val brandBrush = Brush.linearGradient(listOf(Color(0xFF0B1626), Color(0xFF0B1A16)))

        // 1) 背景：暗底上的主题背景色圆点 → 向上弹一下 → 流出来铺满整屏
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(0xFF04060A))
            val p = dotPop.value
            val center = Offset(cx, cy - popUp * p)
            val f = flow.value.coerceIn(0f, 1f)
            val r = dotRadius * (0.35f + 0.65f * dotIn.value.coerceIn(0f, 1f)) * (1f + 0.35f * p * (1f - f)) +
                (maxRadius - dotRadius) * f
            if (f < 0.96f) {
                drawCircle(colors.primary.copy(alpha = 0.22f * (1f - f)), radius = r * 1.55f, center = center)
            }
            drawCircle(colors.bg, radius = r, center = center)
            if (f >= 0.999f) drawRect(colors.bg)
        }

        // 2) 飞行落点处的徽标底（飞行后段淡入，和主页真实徽标重合）
        val badgeReveal = ((fly.value - 0.52f) / 0.38f).coerceIn(0f, 1f)
        if (badgeReveal > 0f) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset { androidx.compose.ui.unit.IntOffset((tx - badgePx / 2f).roundToInt(), (ty - badgePx / 2f).roundToInt()) }
                    .size(28.dp)
                    .graphicsLayer { alpha = badgeReveal }
                    .clip(RoundedCornerShape(28.dp * 0.30f))
                    .background(brandBrush)
            )
        }

        // 3) 主图标：白色图形浮现 → 蓝绿染色 → 带弹性旋转缩回原尺寸 → 绿条倒下 → 沿弧线飞向左上角
        val flyP = fly.value.coerceIn(0f, 1f)
        val arc = h * 0.055f * sin((flyP * PI).toFloat())
        Box(
            Modifier
                .align(Alignment.Center)
                .size(glyphSide)
                .graphicsLayer {
                    val rp = rotateP.value
                    val preScale = 1.38f + (1f - 1.38f) * rp.coerceIn(0f, 1f)
                    val appear = 0.90f + 0.10f * shapeIn.value.coerceIn(0f, 1f)
                    val base = appear * preScale
                    val s = base + (targetGlyphScale - base) * flyP
                    scaleX = s
                    scaleY = s
                    translationX = (tx - cx) * flyP
                    translationY = (ty - cy) * flyP - arc
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val s = size.minDimension
                val sw = s * 0.105f
                val appear = shapeIn.value.coerceIn(0f, 1f)
                val cp = colorP.value.coerceIn(0f, 1f)
                val blue = lerp(Color.White, Color(0xFF4EA1FF), cp).copy(alpha = appear)
                val green = lerp(Color.White, Color(0xFF3DDC97), cp).copy(alpha = appear)
                val arrow = Path().apply {
                    moveTo(s * 0.16f, s * 0.22f)
                    lineTo(s * 0.47f, s * 0.50f)
                    lineTo(s * 0.16f, s * 0.78f)
                }
                val arrowStyle = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                if (!rotationDone) {
                    // 起始姿态：上方倒三角 v（顶点朝下）+ 下方横杠；整体绕中心「向左转」90°（逆时针，带弹性回弹）
                    // 后会精确变成最终姿态：蓝色 > + 右侧绿色竖条。
                    val rp = rotateP.value
                    val startArrow = Path().apply {
                        moveTo(s * 0.78f, s * 0.16f)
                        lineTo(s * 0.50f, s * 0.47f)
                        lineTo(s * 0.22f, s * 0.16f)
                    }
                    rotate(degrees = -90f * rp, pivot = Offset(s / 2f, s / 2f)) {
                        drawPath(startArrow, blue, style = arrowStyle)
                        val gy = s * 0.60f
                        drawLine(
                            green,
                            start = Offset(s * 0.345f, gy),
                            end = Offset(s * 0.655f, gy),
                            strokeWidth = sw,
                            cap = StrokeCap.Round
                        )
                    }
                } else {
                    drawPath(arrow, blue, style = arrowStyle)
                    val p = fallP.value.coerceIn(0f, 1f)
                    val gx = (0.60f + (0.705f - 0.60f) * p) * s
                    val gy = (0.50f + (0.78f - 0.50f) * p) * s
                    val len = s * 0.31f
                    val angle = -90f * (1f - p) + bounce.value
                    rotate(degrees = angle, pivot = Offset(gx, gy)) {
                        drawLine(
                            green,
                            start = Offset(gx - len / 2f, gy),
                            end = Offset(gx + len / 2f, gy),
                            strokeWidth = sw,
                            cap = StrokeCap.Round
                        )
                    }
                }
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
