package com.ymd.linux.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.ymd.linux.ui.theme.LocalDroid
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * 主界面 Dock，0.0.5 按 AndroidLiquidGlass 官方 LiquidBottomTabs 原版参数重构：
 *  - 高度 64dp、内边距 4dp、滑块 56dp、宽度 1/tabsCount
 *  - pressedScale = 78f / 56f，visibilityThreshold = 0.001f
 *  - 整条 blur(8dp) + lens(24dp, 24dp) + vibrancy
 *  - 滑块 lens(10dp * progress, 14dp * progress, chromaticAberration = true)
 *  - 拖动时面板 4dp EaseOut 位移，松手 spring(1f, 300f, 0.5f) 回弹
 *  - 选中图标 1f → 1.2f
 * 横屏/竖屏都允许拖动滑块；横屏和平板左侧竖排使用同一套逻辑（方向改为纵向）。
 */
enum class DockTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    CONTAINERS("容器", Icons.Rounded.FolderOpen),
    DESKTOP("桌面", Icons.Rounded.Computer),
    DISTROS("下载", Icons.Rounded.Download),
    SOFTWARE("软件", Icons.Rounded.Apps),
    SETTINGS("设置", Icons.Rounded.Settings)
}

private val LocalDockTabScale = staticCompositionLocalOf<() -> Float> { { 1f } }

@Composable
private fun DockTabContent(tab: DockTab) {
    val colors = LocalDroid.current
    val scale = LocalDockTabScale.current()
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            DIcon(
                icon = tab.icon,
                contentDescription = tab.label,
                tint = colors.text.copy(alpha = 0.84f),
                size = 21.dp
            )
        }
        Spacer(Modifier.height(2.dp))
        DText(
            text = tab.label,
            size = 10.sp,
            weight = FontWeight.Medium,
            color = colors.text.copy(alpha = 0.80f),
            maxLines = 1,
            align = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
fun DroidDock(
    backdrop: Backdrop,
    vertical: Boolean,
    selected: DockTab,
    onSelect: (DockTab) -> Unit,
    compact: Boolean = false
) {
    if (vertical) VerticalLiquidDock(backdrop, selected, onSelect)
    else HorizontalLiquidDock(backdrop, selected, onSelect, compact)
}

@Composable
private fun HorizontalLiquidDock(
    backdrop: Backdrop,
    selected: DockTab,
    onSelect: (DockTab) -> Unit,
    compact: Boolean = false
) {
    val tabs = DockTab.entries
    val tabsCount = tabs.size
    val colors = LocalDroid.current
    val isLightTheme = !colors.dark
    val accentColor = colors.primary
    val containerColor = if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.4f) else Color(0xFF121212).copy(alpha = 0.4f)

    val tabsBackdrop = rememberLayerBackdrop()
    val selectedOrdinal by rememberUpdatedState(selected.ordinal)
    val selectAction by rememberUpdatedState(onSelect)

    BoxWithConstraints(
        Modifier
            .systemGestureExclusion()
            .then(if (compact) Modifier.width(232.dp) else Modifier.fillMaxWidth())
            .height(64.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) { (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount }
        val latestTabWidth by rememberUpdatedState(tabWidth)
        val maxWidthPx = constraints.maxWidth.toFloat()

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, maxWidthPx) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / maxWidthPx).coerceIn(-1f, 1f)
                with(density) { 4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember { mutableIntStateOf(selected.ordinal) }

        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selected.ordinal.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {},
                onDragStopped = {
                    val targetIndex = targetValue.roundToInt().coerceIn(0, tabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / latestTabWidth * if (isLtr) 1f else -1f)
                            .coerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }

        LaunchedEffect(selected.ordinal) {
            if (currentIndex != selected.ordinal) currentIndex = selected.ordinal
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    if (index != selectedOrdinal) selectAction(tabs[index])
                }
        }
        // 外部选中项变化（例如从终端返回设置页）时滑块回到对应标签
        LaunchedEffect(selected.ordinal) {
            if (dampedDragAnimation.targetValue != selected.ordinal.toFloat() ||
                abs(dampedDragAnimation.value - selected.ordinal) > 0.01f
            ) {
                if (currentIndex == selected.ordinal) {
                    dampedDragAnimation.animateToValue(selected.ordinal.toFloat())
                }
            }
        }

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, offset ->
                    Offset(
                        if (isLtr) (dampedDragAnimation.value + 0.5f) * latestTabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * latestTabWidth + panelOffset,
                        size.height / 2f
                    )
                }
            )
        }

        // 1) 底座玻璃面板 + 普通颜色的标签
        Row(
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(8f.dp.toPx())
                        lens(24f.dp.toPx(), 24f.dp.toPx())
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerpFloat(1f, 1f + 16f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(interactiveHighlight.modifier)
                .height(64f.dp)
                .fillMaxWidth()
                .padding(4f.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .droidClick { currentIndex = index },
                    contentAlignment = Alignment.Center
                ) {
                    DockTabContent(tab)
                }
            }
        }

        // 2) 隐藏的强调色图层：供滑块透镜采样，滑到哪就显出那一个图标的主题色版本
        CompositionLocalProvider(
            LocalDockTabScale provides { lerpFloat(1f, 1.2f, dampedDragAnimation.pressProgress) }
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(8f.dp.toPx())
                            lens(
                                24f.dp.toPx() * progress,
                                24f.dp.toPx() * progress
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(56f.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) { DockTabContent(tab) }
                }
            }
        }

        // 3) 可拖动的液态玻璃滑块
        Box(
            Modifier
                .padding(horizontal = 4f.dp)
                .graphicsLayer {
                    translationX =
                        if (isLtr) dampedDragAnimation.value * latestTabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 1f) * latestTabWidth + panelOffset
                }
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            10f.dp.toPx() * progress,
                            14f.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Default.copy(alpha = progress)
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(alpha = progress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 8f.dp * progress,
                            alpha = progress
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(
                            if (isLightTheme) Color.Black.copy(0.1f)
                            else Color.White.copy(0.1f),
                            alpha = 1f - progress
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    }
                )
                .height(56f.dp)
                .fillMaxWidth(1f / tabsCount)
        )
    }
}

@Composable
private fun VerticalLiquidDock(
    backdrop: Backdrop,
    selected: DockTab,
    onSelect: (DockTab) -> Unit
) {
    val tabs = DockTab.entries
    val tabsCount = tabs.size
    val colors = LocalDroid.current
    val isLightTheme = !colors.dark
    val accentColor = colors.primary
    val containerColor = if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.4f) else Color(0xFF121212).copy(alpha = 0.4f)
    val tabsBackdrop = rememberLayerBackdrop()
    val selectedOrdinal by rememberUpdatedState(selected.ordinal)
    val selectAction by rememberUpdatedState(onSelect)

    BoxWithConstraints(
        Modifier
            .systemGestureExclusion()
            .width(54.dp)
            .height(192.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        // 竖直方向：总高 192（低于系统手势排除区 200dp 上限），去掉上下各 4dp 后 4 个滑块各 46dp，宽高保持正方形比例
        val tabHeight = with(density) { (constraints.maxHeight.toFloat() - 8f.dp.toPx()) / tabsCount }
        val latestTabHeight by rememberUpdatedState(tabHeight)
        val offsetAnimation = remember { Animatable(0f) }
        val maxHeightPx = constraints.maxHeight.toFloat()
        val panelOffset by remember(density, maxHeightPx) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / maxHeightPx).coerceIn(-1f, 1f)
                with(density) { 4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
            }
        }
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember { mutableIntStateOf(selected.ordinal) }

        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selected.ordinal.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {},
                onDragStopped = {
                    val targetIndex = targetValue.roundToInt().coerceIn(0, tabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.y / latestTabHeight).coerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.y)
                    }
                }
            )
        }

        LaunchedEffect(selected.ordinal) {
            if (currentIndex != selected.ordinal) currentIndex = selected.ordinal
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    if (index != selectedOrdinal) selectAction(tabs[index])
                }
        }
        LaunchedEffect(selected.ordinal) {
            if (dampedDragAnimation.targetValue != selected.ordinal.toFloat() ||
                abs(dampedDragAnimation.value - selected.ordinal) > 0.01f
            ) {
                if (currentIndex == selected.ordinal) {
                    dampedDragAnimation.animateToValue(selected.ordinal.toFloat())
                }
            }
        }

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(size.width / 2f, (dampedDragAnimation.value + 0.5f) * latestTabHeight + panelOffset)
                }
            )
        }

        Column(
            Modifier
                .graphicsLayer { translationY = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(8f.dp.toPx())
                        lens(24f.dp.toPx(), 24f.dp.toPx())
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerpFloat(1f, 1f + 16f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(interactiveHighlight.modifier)
                .width(54f.dp)
                .height(192f.dp)
                .padding(4f.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            tabs.forEachIndexed { index, tab ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .droidClick { currentIndex = index },
                    contentAlignment = Alignment.Center
                ) { DockTabContent(tab) }
            }
        }

        CompositionLocalProvider(
            LocalDockTabScale provides { lerpFloat(1f, 1.2f, dampedDragAnimation.pressProgress) }
        ) {
            Column(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationY = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(8f.dp.toPx())
                            lens(24f.dp.toPx() * progress, 24f.dp.toPx() * progress)
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight.modifier)
                    .width(46f.dp)
                    .height(192f.dp)
                    .padding(vertical = 4f.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                tabs.forEach { tab ->
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) { DockTabContent(tab) }
                }
            }
        }

        Box(
            Modifier
                .padding(horizontal = 4f.dp, vertical = 4f.dp)
                .graphicsLayer { translationY = dampedDragAnimation.value * latestTabHeight + panelOffset }
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            10f.dp.toPx() * progress,
                            14f.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Default.copy(alpha = progress)
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(alpha = progress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 8f.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(
                            if (isLightTheme) Color.Black.copy(0.1f) else Color.White.copy(0.1f),
                            alpha = 1f - progress
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    }
                )
                .width(46f.dp)
                .fillMaxHeight(1f / tabsCount)
        )
    }
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)
