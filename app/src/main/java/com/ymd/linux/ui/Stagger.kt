package com.ymd.linux.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ymd.linux.core.Settings
import kotlin.math.roundToInt

/**
 * 0.3.1 第 5 条：页面进入时组件依次从下往上浮入。
 * 同一页面共用一条主时钟（StaggerHost），每个组件按自己的 index 读取时钟偏移，
 * 不逐帧重组，Lazy 列表滑出再滑回也不会重播（时钟早已到 1）。
 */
data class StaggerSpec(val totalMs: Float, val stepMs: Int, val itemMs: Int, val maxItems: Int = Int.MAX_VALUE)

val LocalStaggerClock = androidx.compose.runtime.staticCompositionLocalOf<State<Float>> { mutableStateOf(1f) }
val LocalStaggerSpec = androidx.compose.runtime.staticCompositionLocalOf { StaggerSpec(1f, 0, 1, Int.MAX_VALUE) }

@Composable
fun StaggerHost(
    key: Any?,
    enabled: Boolean = true,
    itemCount: Int = 14,
    stepMs: Int = 55,
    itemMs: Int = 420,
    content: @Composable () -> Unit
) {
    val pageStyle = Settings.state.pageAnimStyle
    val speed = Settings.state.animSpeed.coerceIn(0.5f, 2f)
    val effEnabled = enabled && pageStyle == 0
    val scaledStep = (stepMs / speed).roundToInt().coerceAtLeast(12)
    val scaledItem = (itemMs / speed).roundToInt().coerceAtLeast(120)
    val total = ((itemCount.coerceAtLeast(1) - 1) * scaledStep + scaledItem).coerceAtLeast(scaledItem)
    val clock = remember(key) { Animatable(if (effEnabled) 0f else 1f) }
    LaunchedEffect(key, effEnabled) {
        if (!effEnabled) {
            clock.snapTo(1f)
        } else {
            clock.snapTo(0f)
            // 线性推进总时钟，每个组件内部自行做缓动，保证「依次浮现」节奏均匀
            clock.animateTo(1f, tween(total, easing = LinearEasing))
        }
    }
    val spec = remember(total, scaledStep, scaledItem, itemCount) { StaggerSpec(total.toFloat(), scaledStep, scaledItem, itemCount.coerceAtLeast(1)) }
    val clockState = remember(clock) { derivedStateOf { clock.value } }
    CompositionLocalProvider(LocalStaggerClock provides clockState, LocalStaggerSpec provides spec) {
        content()
    }
}

/** 给页面里的单个组件加「从下浮上来 + 淡入」进入效果，index 越小越先出现 */
@Composable
fun Modifier.staggerItem(index: Int, rise: Dp = 26.dp): Modifier {
    val clock = LocalStaggerClock.current
    val spec = LocalStaggerSpec.current
    val density = LocalDensity.current
    val risePx = with(density) { rise.toPx() }
    return this.graphicsLayer {
        // 0.3.3 第 7 条：只有前 maxItems 项播放入场；超出部分始终完全不透明，避免越往下滑越淡
        if (index < 0 || index >= spec.maxItems) {
            alpha = 1f
            translationY = 0f
        } else {
            val t = clock.value
            val total = spec.totalMs.coerceAtLeast(1f)
            val start = (index.coerceAtLeast(0) * spec.stepMs) / total
            val span = spec.itemMs / total
            val local = ((t - start) / span).coerceIn(0f, 1f)
            val eased = FastOutSlowInEasing.transform(local)
            alpha = local
            translationY = (1f - eased) * risePx
        }
        // 防止页面初始帧在部分设备上被裁剪
        clip = false
    }
}

/**
 * 自动给每个直接子组件按顺序加 staggerItem 的纵向布局（用于设置二级页等静态 Column）。
 * 需要外部已套好 StaggerHost。
 */
@Composable
fun StaggeredColumn(
    modifier: Modifier = Modifier,
    spacing: Dp = 0.dp,
    startIndex: Int = 0,
    verticalPadding: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val clock = LocalStaggerClock.current
    val spec = LocalStaggerSpec.current
    val density = LocalDensity.current
    val spacingPx = with(density) { spacing.toPx() }
    val risePx = with(density) { 26.dp.toPx() }
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val width = if (constraints.maxWidth == Constraints.Infinity) 0 else constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(maxWidth = width, minWidth = width)) }
        val totalH = placeables.sumOf { it.height } + spacingPx * (placeables.size - 1).coerceAtLeast(0)
        val height = totalH.roundToInt().coerceAtLeast(0)
        layout(width, height) {
            var y = 0f
            placeables.forEachIndexed { i, p ->
                val idx = startIndex + i
                p.placeWithLayer(x = 0, y = y.roundToInt()) {
                    if (idx < 0 || idx >= spec.maxItems) {
                        alpha = 1f
                        translationY = 0f
                    } else {
                        val t = clock.value
                        val total = spec.totalMs.coerceAtLeast(1f)
                        val start = (idx * spec.stepMs) / total
                        val span = spec.itemMs / total
                        val local = ((t - start) / span).coerceIn(0f, 1f)
                        val eased = FastOutSlowInEasing.transform(local)
                        alpha = local
                        translationY = (1f - eased) * risePx
                    }
                    clip = false
                }
                y += p.height + spacingPx
            }
        }
    }
}
