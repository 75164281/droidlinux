package com.ymd.linux.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import com.ymd.linux.ui.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.ymd.linux.core.Logs
import com.ymd.linux.core.Settings
import com.ymd.linux.ui.theme.DroidPalette
import com.ymd.linux.ui.theme.LocalDroid
import com.ymd.linux.ui.theme.Motion
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 0.0.5 自研界面基础组件。
 *  - 圆角全部是 shapes 库的连续曲率圆角
 *  - 卡片使用液态玻璃的磨砂表面，可在外观设置里调透明度/磨砂度/颜色
 *  - 描边使用降饱和的暗色同色系，主色只留给真正的重点
 *  - 折叠面板采用网页常见的 Accordion 交互（箭头旋转 + 高度展开）
 */

/** 全局玻璃背景层（由根界面提供；单独弹窗里没有时自动退化为普通半透明） */
val LocalBackdrop = androidx.compose.runtime.staticCompositionLocalOf<Backdrop?> { null }

/** 无涟漪点击 */
@Composable
fun Modifier.droidClick(onClick: () -> Unit): Modifier {
    val cur by rememberUpdatedState(onClick)
    return this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null
    ) { cur() }
}

@Composable
fun Modifier.droidClick(enabled: Boolean, onClick: () -> Unit): Modifier {
    if (!enabled) return this
    return this.droidClick(onClick)
}

/** 给任意 Modifier 加上毛玻璃（模糊 + 提亮 + 高光 + 投影 + 底色） */
@Composable
fun Modifier.glass(
    shape: androidx.compose.ui.graphics.Shape,
    tint: Color,
    blurRadius: Dp = 18.dp,
    highlightAlpha: Float = 0.65f,
    shadowRadius: Dp = 14.dp
): Modifier {
    val backdrop = LocalBackdrop.current
    if (backdrop == null) return this.clip(shape).background(tint)
    val colors = LocalDroid.current
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.toPx().coerceAtLeast(0.01f))
        },
        highlight = { Highlight.Default.copy(alpha = if (colors.dark) highlightAlpha else highlightAlpha + 0.15f) },
        shadow = { Shadow(radius = shadowRadius, color = Color.Black.copy(alpha = if (colors.dark) 0.30f else 0.12f)) },
        onDrawSurface = { drawRect(tint) }
    )
}

/** 卡片渲染节流状态：透明度每 0.1s 结算一次；磨砂按帧率性能自适应 0.5/1/2s 刷新 */
object CardPerf {
    var alpha by androidx.compose.runtime.mutableFloatStateOf(1f)
    var blur by androidx.compose.runtime.mutableFloatStateOf(0f)
    var intervalMs by androidx.compose.runtime.mutableIntStateOf(500)
}

/** 当前卡片的磨砂底色（透明度/磨砂度/是否跟随主题/自定义颜色都来自设置） */
@Composable
fun cardGlassTint(): Color {
    val colors = LocalDroid.current
    val s = Settings.state
    val base = when {
        s.cardColor != 0 -> Color(s.cardColor)
        s.cardFollowTheme -> {
            if (colors.dark) DroidPalette.desaturate(DroidPalette.blend(Color(0xFF060606), colors.primary, 0.12f), 0.15f)
            else DroidPalette.desaturate(DroidPalette.blend(Color.White, colors.primary, 0.055f), 0.15f)
        }
        else -> if (colors.dark) Color(0xFF090909) else Color.White
    }
    if (s.pureColorMode) return base
    return base.copy(alpha = CardPerf.alpha.coerceIn(0.15f, 1f))
}

@Composable
fun cardGlassBlur(): Dp {
    val s = Settings.state
    if (s.pureColorMode) return 0.dp
    return CardPerf.blur.coerceIn(0f, 40f).dp
}

// ============================ 文字与图标 ============================

@Composable
fun DText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 15.sp,
    color: Color = LocalDroid.current.text,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    align: TextAlign? = null,
    family: FontFamily? = null,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    androidx.compose.foundation.text.BasicText(
        // 0.3.2 第 7 条：读 Settings.state.language 会触发重组，切换语言后全局文字立即更新
        text = Lang.tr(text),
        modifier = modifier,
        maxLines = maxLines,
        overflow = overflow,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontWeight = weight,
            textAlign = align ?: TextAlign.Start,
            fontFamily = family,
            lineHeight = lineHeight
        )
    )
}

@Composable
fun DIcon(
    icon: ImageVector,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    tint: Color = LocalDroid.current.text,
    size: Dp = 22.dp
) {
    Image(
        painter = rememberVectorPainter(icon),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint)
    )
}

// ============================ 卡片 / 按钮 ============================

/** 统一样式的卡片：连续曲率圆角 + 液态玻璃磨砂 + 低调描边 */
@Composable
fun DCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    radius: Dp = 24.dp,
    bg: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    monetProgress: Float = 0f,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalDroid.current
    val backdrop = LocalBackdrop.current
    val shape = squircle(radius)
    val tint = (bg ?: cardGlassTint()).let { if (bg != null) it.copy(alpha = Settings.state.cardAlpha) else it }
    val blurDp = cardGlassBlur()
    val density = LocalDensity.current
    val blurPx = with(density) { blurDp.toPx() }.coerceAtLeast(0.01f)
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && onClick != null) 0.982f else 1f, Motion.spatial(), label = "cardScale")
    var m = modifier.graphicsLayer { scaleX = scale; scaleY = scale }
    val pure = Settings.state.pureColorMode || blurDp <= 0.dp
    m = if (backdrop != null && !pure) {
        m.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(blurPx)
            },
            highlight = { Highlight.Default.copy(alpha = if (colors.dark) 0.38f else 0.68f) },
            shadow = { Shadow(radius = 10.dp, color = Color.Black.copy(alpha = if (colors.dark) 0.26f else 0.10f)) },
            onDrawSurface = { drawRect(tint) }
        )
    } else {
        m.clip(shape).background(tint)
    }
    // 一点点顶部反光，让磨砂卡片有层次而不抢戏（纯色模式也保留极轻的层次）
    m = m.clip(shape).background(
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (colors.dark) 0.045f else 0.16f),
                Color.Transparent
            )
        )
    )
    if (monetProgress > 0f) {
        m = m.clip(shape).background(
            Brush.verticalGradient(
                listOf(
                    colors.primary.copy(alpha = 0.18f * monetProgress),
                    colors.secondary.copy(alpha = 0.11f * monetProgress),
                    Color.Transparent
                )
            )
        )
    }
    if (safeStrokeEnabled()) {
        val borderColor = if (monetProgress > 0f) lerp(colors.outline, colors.primary.copy(alpha = 0.90f), monetProgress) else colors.outline
        m = m.border(1.dp, borderColor, shape)
    }
    if (onClick != null) {
        m = m.clickable(interactionSource = src, indication = null, onClick = onClick)
    }
    Column(m.padding(contentPadding), content = content)
}

@Composable
fun safeStrokeEnabled(): Boolean = Settings.state.strokeEnabled

@Composable
fun DButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 44.dp
) {
    val colors = LocalDroid.current
    val backdrop = LocalBackdrop.current
    val shape = squircle(18.dp)
    val scope = rememberCoroutineScope()
    // 按 AndroidLiquidGlass 官方 LiquidButton 的交互高光与按压变形移植
    val highlight = remember(scope) { InteractiveHighlight(animationScope = scope) }
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val fallbackScale by animateFloatAsState(if (pressed) 0.96f else 1f, Motion.spatial(), label = "btnScale")
    val fg = when {
        !enabled -> colors.textDim.copy(alpha = 0.5f)
        primary -> colors.onPrimary
        else -> colors.text
    }
    val glassSurface = when {
        !enabled -> colors.surfaceHigh.copy(alpha = 0.42f)
        primary -> colors.primary.copy(alpha = if (colors.dark) 0.90f else 0.88f)
        else -> colors.surfaceHigh.copy(alpha = if (colors.dark) 0.56f else 0.62f)
    }
    val flatBg = when {
        !enabled -> colors.surfaceHigh.copy(alpha = 0.5f)
        primary -> colors.primary
        else -> colors.surfaceHigh.copy(alpha = 0.72f)
    }
    val contentModifier = if (backdrop != null && enabled) {
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(2.dp.toPx())
                    lens(12.dp.toPx(), 24.dp.toPx())
                },
                layerBlock = {
                    val progress = highlight.pressProgress
                    val s = 1f + (4.dp.toPx() / size.height.coerceAtLeast(1f)) * progress
                    scaleX = s
                    scaleY = s
                    val maxOffset = size.minDimension.coerceAtLeast(1f)
                    val off = highlight.offset
                    translationX = maxOffset * kotlin.math.tanh(0.05f * off.x / maxOffset)
                    translationY = maxOffset * kotlin.math.tanh(0.05f * off.y / maxOffset)
                },
                highlight = { Highlight.Default.copy(alpha = if (colors.dark) 0.42f else 0.66f) },
                shadow = { Shadow(radius = if (primary) 10.dp else 4.dp, color = Color.Black.copy(alpha = if (colors.dark) 0.24f else 0.10f)) },
                onDrawSurface = { drawRect(glassSurface) }
            )
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .then(highlight.modifier)
            .then(highlight.gestureModifier)
            .height(height)
            .padding(horizontal = 16.dp)
    } else {
        modifier
            .height(height)
            .graphicsLayer { scaleX = fallbackScale; scaleY = fallbackScale }
            .clip(shape)
            .background(flatBg)
            .then(if (!primary && enabled && safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, shape) else Modifier)
            .then(if (enabled) Modifier.clickable(interactionSource = src, indication = null, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp)
    }
    Row(
        modifier = contentModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            DIcon(icon, modifier = Modifier.size(18.dp), tint = fg, size = 18.dp)
            Spacer(Modifier.width(6.dp))
        }
        DText(text, color = fg, weight = FontWeight.SemiBold, size = 14.sp, maxLines = 1)
    }
}

@Composable
fun DIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalDroid.current.text,
    size: Dp = 40.dp,
    iconSize: Dp = 22.dp,
    description: String? = null,
    bg: Color = Color.Transparent,
    stroke: Boolean = false
) {
    val colors = LocalDroid.current
    val shape = squircle(14.dp)
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, Motion.spatial(), label = "iconBtn")
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(if (pressed) colors.surfacePress else bg)
            .then(if (stroke && safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, shape) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        DIcon(icon, contentDescription = description, tint = tint, size = iconSize)
    }
}

/** 小标签 / 选择芯片 */
@Composable
fun DChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    compact: Boolean = false
) {
    val colors = LocalDroid.current
    val shape = squircle(13.dp)
    val chipAccent = if (accent) colors.primary else colors.secondary
    val bg by animateColorAsState(
        when {
            selected -> chipAccent.copy(alpha = 0.20f)
            else -> colors.surfaceHigh.copy(alpha = 0.62f)
        },
        Motion.fastSpatial(), label = "chipBg"
    )
    val fg by animateColorAsState(if (selected) chipAccent else colors.text.copy(alpha = 0.88f), Motion.fastSpatial(), label = "chipFg")
    var m = modifier
        .clip(shape)
        .background(bg)
    if (safeStrokeEnabled()) {
        m = m.border(1.dp, if (selected) chipAccent.copy(alpha = 0.55f) else colors.outline.copy(alpha = 0.55f), shape)
    }
    Box(
        m.droidClick(onClick).padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 3.dp else 7.dp),
        contentAlignment = Alignment.Center
    ) {
        DText(text, color = fg, size = if (compact) 10.5.sp else 12.5.sp, weight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}

/** 同一个圆角矩形内的分段控件：点哪一段哪一段高亮 */
@Composable
fun DSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalDroid.current
    val shape = squircle(16.dp)
    var m = modifier.fillMaxWidth().clip(shape).background(colors.surfaceHigh.copy(alpha = 0.55f))
    if (safeStrokeEnabled()) m = m.border(1.dp, colors.outline, shape)
    val labelSize = if ((options.maxOfOrNull { it.length } ?: 0) >= 5) 11.5.sp else 13.sp
    Row(m.padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            val bg by animateColorAsState(
                if (sel) colors.primary.copy(alpha = if (colors.dark) 0.26f else 0.20f) else Color.Transparent,
                Motion.fastSpatial(), label = "segBg"
            )
            val fg by animateColorAsState(if (sel) colors.primary else colors.textDim, Motion.fastSpatial(), label = "segFg")
            val itemShape = squircle(13.dp)
            var im = Modifier.weight(1f).clip(itemShape).background(bg)
            if (sel && safeStrokeEnabled()) im = im.border(1.dp, colors.primary.copy(alpha = 0.45f), itemShape)
            Box(
                im.droidClick(enabled) { onSelect(i) }.padding(horizontal = 2.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                DText(
                    label, color = fg, size = labelSize,
                    weight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1, align = TextAlign.Center
                )
            }
        }
    }
}

/** 同一圆角矩形内的分段操作按钮（如导出主题 / 导入主题） */
@Composable
fun DSegmentedActions(
    actions: List<Pair<String, () -> Unit>>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalDroid.current
    val shape = squircle(16.dp)
    var m = modifier.fillMaxWidth().clip(shape).background(colors.surfaceHigh.copy(alpha = 0.55f))
    if (safeStrokeEnabled()) m = m.border(1.dp, colors.outline, shape)
    Row(m.padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        actions.forEachIndexed { i, (label, onClick) ->
            if (i > 0) {
                Box(Modifier.width(1.dp).height(18.dp).background(colors.outline.copy(alpha = 0.7f)))
            }
            val itemShape = squircle(13.dp)
            Box(
                Modifier.weight(1f).clip(itemShape).droidClick(enabled, onClick).padding(vertical = 10.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                DText(label, color = colors.text, size = 13.sp, weight = FontWeight.SemiBold, maxLines = 1, align = TextAlign.Center)
            }
        }
    }
}

// ============================ 折叠面板（Accordion） ============================

@Composable
fun DCollapsible(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    monet: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalDroid.current
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, Motion.spatial(), label = "accordionArrow")
    val monetProgress by animateFloatAsState(if (expanded && monet) 1f else 0f, Motion.spatial(), label = "monetCard")
    DCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp), monetProgress = if (monet) monetProgress else 0f) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .droidClick(onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                DText(title, size = 14.5.sp, weight = FontWeight.SemiBold)
                if (!subtitle.isNullOrEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    DText(subtitle, size = 11.5.sp, color = colors.textDim)
                }
            }
            if (trailing != null) {
                trailing()
                Spacer(Modifier.width(8.dp))
            }
            DIcon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                modifier = Modifier.graphicsLayer { rotationZ = arrow },
                tint = colors.textDim,
                size = 22.dp
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(Motion.spatial()) + fadeIn(tween(180)),
            exit = shrinkVertically(Motion.spatial()) + fadeOut(tween(140))
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline.copy(alpha = 0.55f)))
                Spacer(Modifier.height(12.dp))
                content()
            }
        }
    }
}

// ============================ 0.0.9 抽屉 / 过渡动画公共组件 ============================

private object ScrollIsolationConnection : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = Offset.Zero
    // 内层滚动到边界后把剩余滚动量吃掉，绝不把外层页面带着一起滚
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
}

/** 给抽屉内的滚动容器加“嵌套滚动隔离”：滑到底不带动外层页面 */
fun Modifier.scrollIsolation(): Modifier = this.nestedScroll(ScrollIsolationConnection)

/**
 * 统一的“莫奈配色展开动画”：更多系统、版本列表、终端取色三处共用。
 * 展开时高度平滑伸展 + 淡入，同时用主题强调色/辅助色织出柔和的莫奈渐变底色。
 */
@Composable
fun MonetExpandContent(
    visible: Boolean,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalDroid.current
    val progress by animateFloatAsState(if (visible) 1f else 0f, Motion.spatial(), label = "monetExpand")
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(Motion.spatial()) + fadeIn(tween(180)),
        exit = shrinkVertically(Motion.spatial()) + fadeOut(tween(140)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = 0.25f + 0.75f * progress }
                .clip(squircle(16.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.10f),
                            colors.secondary.copy(alpha = 0.07f),
                            colors.surfaceHigh.copy(alpha = 0.20f)
                        )
                    )
                )
                .padding(contentPadding)
        ) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

// ============================ 液态玻璃开关（AndroidLiquidGlass 官方 LiquidToggle 移植） ============================

@Composable
fun DSwitch(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalDroid.current
    val backdrop = LocalBackdrop.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragWidth = with(density) { 20.dp.toPx() }
    val paddingPx = with(density) { 2.dp.toPx() }
    val trackColor = if (colors.dark) Color(0xFF787880).copy(alpha = 0.36f) else Color(0xFF787878).copy(alpha = 0.20f)
    val accentColor = colors.primary
    val curChecked by rememberUpdatedState(checked)
    val curOnChange by rememberUpdatedState(onChange)

    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    val anim = remember(scope) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.5f,
            onDragStarted = {},
            onDragStopped = {
                val next = if (didDrag) targetValue >= 0.5f else !curChecked
                val target = if (next) 1f else 0f
                fraction = target
                animateToValue(target)
                curOnChange(next)
                didDrag = false
            },
            onDrag = { _, dragAmount ->
                if (!didDrag) didDrag = dragAmount.x != 0f
                val delta = dragAmount.x / dragWidth
                val next = (value + delta).coerceIn(0f, 1f)
                fraction = next
                updateValue(next)
            }
        )
    }
    LaunchedEffect(anim, checked) {
        val target = if (checked) 1f else 0f
        if (target != fraction) fraction = target
        if (abs(anim.targetValue - target) > 0.001f) {
            anim.animateToValue(target)
        }
    }
    val trackBackdrop = rememberLayerBackdrop()
    val gesture = if (enabled) anim.modifier else Modifier
    // 点轨道任意位置也能切换（点/拖滑块走官方 DampedDragAnimation）
    val trackClick = if (enabled) Modifier.droidClick { curOnChange(!curChecked) } else Modifier

    Box(modifier.size(64.dp, 28.dp), contentAlignment = Alignment.CenterStart) {
        Box(
            Modifier
                .layerBackdrop(trackBackdrop)
                .clip(PillShape)
                .background(androidx.compose.ui.graphics.lerp(trackColor, accentColor, anim.value))
                .size(64.dp, 28.dp)
                .then(if (safeStrokeEnabled() && !checked) Modifier.border(1.dp, colors.outline, PillShape) else Modifier)
                .then(trackClick)
        )
        val thumbModifier = if (backdrop != null) {
            Modifier
                .graphicsLayer {
                    translationX = paddingPx + dragWidth * anim.value
                }
                .then(gesture)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(
                        backdrop,
                        rememberBackdrop(trackBackdrop) { drawBackdrop ->
                            val progress = anim.pressProgress
                            val sx = 0.667f + (0.75f - 0.667f) * progress
                            val sy = 0.75f * progress
                            scale(sx, sy) { drawBackdrop() }
                        }
                    ),
                    shape = { PillShape },
                    effects = {
                        val progress = anim.pressProgress
                        blur(8.dp.toPx() * (1f - progress))
                        lens(5.dp.toPx() * progress, 10.dp.toPx() * progress, chromaticAberration = true)
                    },
                    highlight = {
                        val progress = anim.pressProgress
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = progress
                        )
                    },
                    shadow = { Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.05f)) },
                    innerShadow = {
                        val progress = anim.pressProgress
                        InnerShadow(radius = 4.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = anim.scaleX
                        scaleY = anim.scaleY
                        val velocity = anim.velocity / 50f
                        scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        drawRect(Color.White.copy(alpha = 1f - anim.pressProgress))
                    }
                )
                .size(40.dp, 24.dp)
        } else {
            Modifier
                .graphicsLayer {
                    translationX = paddingPx + dragWidth * anim.value
                    scaleX = anim.scaleX
                    scaleY = anim.scaleY
                }
                .then(gesture)
                .size(40.dp, 24.dp)
                .shadow(4.dp, PillShape)
                .clip(PillShape)
                .background(Color.White)
                .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, PillShape) else Modifier)
        }
        Box(thumbModifier)
    }
}

// ============================ 通用滑块选项卡 ============================

/** 圆角矩形分段滑动选择器：滑块与文字分段严格等宽对齐，两端不越界、不穿模 */
@Composable
fun DSlideSelector(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalDroid.current
    val n = options.size.coerceAtLeast(1)
    var dragging by remember { mutableStateOf(false) }
    var rawPos by remember { mutableFloatStateOf(selected.coerceIn(0, n - 1).toFloat()) }
    val animPos by animateFloatAsState(
        targetValue = if (dragging) rawPos else selected.coerceIn(0, n - 1).toFloat(),
        animationSpec = Motion.spatial(),
        label = "slideSelectorPos"
    )
    val shape = squircle(16.dp)
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(shape)
            .background(colors.surfaceHigh.copy(alpha = 0.55f))
            .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, shape) else Modifier)
    ) {
        val cellW = (maxWidth - 6.dp) / n
        val cellPx = with(density) { cellW.toPx() }
        val trackWpx = with(density) { (maxWidth - 6.dp).toPx() }.coerceAtLeast(1f)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(n, trackWpx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        dragging = true
                        rawPos = ((down.position.x - 3.dp.toPx()) / cellPx - 0.5f).coerceIn(0f, (n - 1).toFloat())
                        down.consume()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            rawPos = ((ch.position.x - 3.dp.toPx()) / cellPx - 0.5f).coerceIn(0f, (n - 1).toFloat())
                            ch.consume()
                        }
                        val idx = rawPos.roundToInt().coerceIn(0, n - 1)
                        dragging = false
                        onSelect(idx)
                    }
                }
        ) {
            // 滑块：在 3dp 内边距的内容区内移动，最右端刚好贴齐内边界
            Box(
                Modifier
                    .padding(3.dp)
                    .align(Alignment.CenterStart)
                    .graphicsLayer { translationX = animPos * cellPx }
                    .width(cellW)
                    .height(36.dp)
                    .clip(squircle(13.dp))
                    .background(colors.primary)
            )
            Row(
                Modifier.fillMaxSize().padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { i, label ->
                    val influence = (1f - abs(animPos - i).coerceIn(0f, 1f))
                    Box(
                        Modifier.weight(1f).fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        DText(
                            label,
                            size = 12.sp,
                            weight = if (influence > 0.5f) FontWeight.Bold else FontWeight.Medium,
                            color = lerp(colors.text.copy(alpha = 0.86f), colors.onPrimary, influence),
                            maxLines = 1,
                            align = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

// ============================ 液态玻璃滑块（AndroidLiquidGlass 官方 LiquidSlider 移植） ============================

@Composable
fun DSlider(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    onChangeFinished: (() -> Unit)? = null
) {
    val colors = LocalDroid.current
    val backdrop = LocalBackdrop.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val span = (range.endInclusive - range.start).takeIf { it != 0f } ?: 1f
    val fractionTarget = ((value - range.start) / span).coerceIn(0f, 1f)
    val curValue by rememberUpdatedState(value)
    val curOnChange by rememberUpdatedState(onChange)
    val curOnFinish by rememberUpdatedState(onChangeFinished)
    val curRangeStart by rememberUpdatedState(range.start)
    val curSpan by rememberUpdatedState(span)
    val trackColor = if (colors.dark) Color(0xFF787880).copy(alpha = 0.36f) else Color(0xFF787878).copy(alpha = 0.20f)
    val accentColor = colors.primary
    val thumbWidth = 40.dp

    BoxWithConstraints(modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.CenterStart) {
        val trackWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val thumbWidthPx = with(density) { thumbWidth.toPx() }
        // 滑块的可移动距离 = 轨道宽 - 滑块宽；进度 0 时滑块贴左端，进度 1 时贴右端，位置完全确定
        val travelPx = (trackWidthPx - thumbWidthPx).coerceAtLeast(1f)
        val latestTravel by rememberUpdatedState(travelPx)
        val latestThumbHalf by rememberUpdatedState(thumbWidthPx / 2f)
        var didDrag by remember { mutableStateOf(false) }
        val anim = remember(scope) {
            DampedDragAnimation(
                animationScope = scope,
                initialValue = fractionTarget,
                valueRange = 0f..1f,
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = {},
                onDragStopped = {
                    if (didDrag) {
                        curOnChange(curRangeStart + targetValue * curSpan)
                        curOnFinish?.invoke()
                        didDrag = false
                    }
                },
                onDrag = { _, dragAmount ->
                    if (!didDrag) didDrag = dragAmount.x != 0f
                    val next = (targetValue + dragAmount.x / latestTravel).coerceIn(0f, 1f)
                    updateValue(next)
                    curOnChange(curRangeStart + next * curSpan)
                }
            )
        }
        LaunchedEffect(anim) {
            snapshotFlow { curValue }.collectLatest { v ->
                val f = ((v - curRangeStart) / curSpan).coerceIn(0f, 1f)
                if (abs(anim.targetValue - f) > 0.0005f) anim.updateValue(f)
            }
        }
        val trackBackdrop = rememberLayerBackdrop()
        // 官方 LiquidSlider 逻辑：滑块自身走 DampedDragAnimation，轨道只负责点按定位（不再有第二套拖动）
        Box(
            Modifier
                .layerBackdrop(trackBackdrop)
                .fillMaxWidth()
                .height(40.dp)
                .pointerInput(scope) {
                    fun fractionAt(x: Float): Float =
                        ((x - latestThumbHalf) / latestTravel).coerceIn(0f, 1f)
                    detectTapGestures { pos ->
                        val f = fractionAt(pos.x)
                        anim.animateToValue(f)
                        curOnChange(curRangeStart + f * curSpan)
                        curOnFinish?.invoke()
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                Modifier
                    .clip(PillShape)
                    .background(trackColor)
                    .height(6.dp)
                    .fillMaxWidth()
            )
            Box(
                Modifier
                    .clip(PillShape)
                    .background(accentColor)
                    .height(6.dp)
                    .fillMaxWidth(anim.progress.coerceIn(0f, 1f))
            )
        }
        val thumb = if (backdrop != null) {
            Modifier
                .graphicsLayer {
                    translationX = latestTravel * anim.progress.coerceIn(0f, 1f)
                }
                .then(anim.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(
                        backdrop,
                        rememberBackdrop(trackBackdrop) { drawBackdrop ->
                            val progress = anim.pressProgress
                            val sx = (2f / 3f) + (1f - 2f / 3f) * progress
                            val sy = progress
                            scale(sx, sy) { drawBackdrop() }
                        }
                    ),
                    shape = { PillShape },
                    effects = {
                        val progress = anim.pressProgress
                        blur(8.dp.toPx() * (1f - progress))
                        lens(10.dp.toPx() * progress, 14.dp.toPx() * progress, chromaticAberration = true)
                    },
                    highlight = {
                        val progress = anim.pressProgress
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = progress
                        )
                    },
                    shadow = { Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.05f)) },
                    innerShadow = {
                        val progress = anim.pressProgress
                        InnerShadow(radius = 4.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = anim.scaleX
                        scaleY = anim.scaleY
                        val velocity = anim.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        drawRect(Color.White.copy(alpha = 1f - anim.pressProgress))
                    }
                )
                .size(thumbWidth, 24.dp)
        } else {
            Modifier
                .graphicsLayer {
                    translationX = latestTravel * anim.progress.coerceIn(0f, 1f)
                    scaleX = anim.scaleX
                    scaleY = anim.scaleY
                }
                .then(anim.modifier)
                .size(thumbWidth, 24.dp)
                .shadow(6.dp, PillShape)
                .clip(PillShape)
                .background(Color.White)
                .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outlineStrong, PillShape) else Modifier)
        }
        Box(thumb)
    }
}

/** 通用精确数值输入弹窗：用于透明度 / 磨砂度 / 全局缩放 / 终端字号等「自定义」输入 */
@Composable
fun DNumberInputDialog(
    title: String,
    initial: String,
    suffix: String,
    hint: String,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit
) {
    val colors = LocalDroid.current
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf("") }
    DDialog(onDismiss = onDismiss, title = title) {
        DText(hint, size = 12.sp, color = colors.textDim)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DTextField(text, { text = it; error = "" }, placeholder = initial, modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
            Spacer(Modifier.width(8.dp))
            DText(suffix, size = 13.sp, color = colors.primary, weight = FontWeight.SemiBold)
        }
        if (error.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            DText(error, size = 11.sp, color = colors.error)
        }
        Spacer(Modifier.height(12.dp))
        DConfirmButtons("确定", onConfirm = {
            val v = text.trim().toFloatOrNull()
            if (v == null || v.isNaN() || v.isInfinite()) {
                error = "请输入有效数字"
            } else {
                onConfirm(v)
            }
        }, onDismiss = onDismiss)
    }
}

// ============================ 输入框 ============================

@Composable
fun DTextField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    compact: Boolean = false
) {
    val colors = LocalDroid.current
    val shape = squircle(16.dp)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = singleLine,
        textStyle = TextStyle(color = colors.text, fontSize = if (compact) 12.sp else 15.sp),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.surfaceHigh.copy(alpha = 0.68f))
                    .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, shape) else Modifier)
                    .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 5.dp else 12.dp)
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    DText(placeholder, color = colors.textDim, size = if (compact) 12.sp else 15.sp)
                }
                inner()
            }
        }
    )
}

// ============================ 弹窗 ============================

@Composable
fun DDialog(
    onDismiss: () -> Unit,
    title: String,
    widthMax: Dp = 420.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalDroid.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            val shape = squircle(28.dp)
            // 弹窗在独立窗口里，不用主窗口的 Glass Backdrop，避免采样跨窗口层
            CompositionLocalProvider(LocalBackdrop provides null) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .widthIn(max = widthMax)
                        .fillMaxWidth()
                        .clip(shape)
                        .background(colors.surfaceHigh.copy(alpha = 0.98f))
                        .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, shape) else Modifier)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(20.dp)
                ) {
                    DText(title, size = 18.sp, weight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    content()
                }
            }
        }
    }
}

@Composable
fun DConfirmButtons(
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
    confirmEnabled: Boolean = true
) {
    val colors = LocalDroid.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        DChip("取消", selected = false, onClick = onDismiss)
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .clip(squircle(13.dp))
                .background(if (danger) colors.error.copy(alpha = 0.9f) else colors.primary)
                .then(if (confirmEnabled) Modifier.droidClick(onConfirm) else Modifier)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            DText(confirmText, color = if (danger) Color.White else colors.onPrimary, size = 13.sp, weight = FontWeight.SemiBold)
        }
    }
}

// ============================ 页面头部 / 空状态 ============================

/**
 * 0.0.9 页面头部：顶部额外留出约 3 行小字高度的空白，让标题整体下沉；
 * 标题下描述区只预留两行小字空间；大标题不加粗、字号比 0.0.8 再大一点。
 */
@Composable
fun DPageHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier, logo: Boolean = false) {
    val colors = LocalDroid.current
    val compact = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    Column(
        modifier.fillMaxWidth().heightIn(min = if (compact) 78.dp else 136.dp)
            .padding(start = 4.dp, end = 76.dp, top = if (compact) 14.dp else 56.dp, bottom = 4.dp)
    ) {
        if (logo) {
            // 0.3.0 开屏动画落点：标题前的终端小徽标（与 SplashOverlay 最终位置对齐）
            Row(verticalAlignment = Alignment.CenterVertically) {
                TerminalGlyphBadge(size = 28.dp)
                Spacer(Modifier.width(8.dp))
                DText(title, size = 30.sp, weight = FontWeight.SemiBold, color = colors.text)
            }
        } else {
            DText(title, size = 30.sp, weight = FontWeight.SemiBold, color = colors.text)
        }
        Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
        Box(Modifier.fillMaxWidth().height(if (compact) 20.dp else 36.dp)) {
            if (!subtitle.isNullOrEmpty()) {
                DText(subtitle, size = 12.5.sp, color = colors.textDim, maxLines = if (compact) 1 else 2, lineHeight = 17.sp)
            }
        }
    }
}

@Composable
fun DSectionTitle(text: String, modifier: Modifier = Modifier) {
    // 章节标题不再用高亮主色，改成低调的次要文字，让重点按钮/选中项更突出
    DText(
        text,
        modifier = modifier.padding(start = 6.dp, top = 12.dp, bottom = 6.dp),
        size = 12.sp,
        color = LocalDroid.current.textDim.copy(alpha = 0.9f),
        weight = FontWeight.SemiBold
    )
}

@Composable
fun DEmptyState(icon: ImageVector, title: String, desc: String, action: (@Composable () -> Unit)? = null) {
    val colors = LocalDroid.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(84.dp).clip(squircle(28.dp)).background(colors.primary.copy(alpha = 0.10f))
                .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, squircle(28.dp)) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            DIcon(icon, tint = colors.primary, size = 38.dp)
        }
        Spacer(Modifier.height(18.dp))
        DText(title, size = 19.sp, weight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        DText(desc, size = 13.sp, color = colors.textDim, align = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

// ============================ 日志面板 ============================

@Composable
fun DLogsPanel(
    modifier: Modifier = Modifier,
    entries: List<Logs.Entry> = Logs.entries,
    live: Boolean = true
) {
    val colors = LocalDroid.current
    if (entries.isEmpty()) {
        DText("暂无日志", modifier = modifier.padding(16.dp), color = colors.textDim)
        return
    }
    LazyColumn(modifier = modifier) {
        items(entries.reversed()) { e ->
            val levelColor = when (e.level) {
                "E" -> colors.error
                "W" -> Color(0xFFFFB547)
                "D" -> colors.secondary.copy(alpha = 0.9f)
                else -> colors.primary.copy(alpha = 0.85f)
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(e.level, size = 10.sp, color = levelColor, weight = FontWeight.Bold, family = FontFamily.Monospace)
                    Spacer(Modifier.width(6.dp))
                    DText(e.tag, size = 10.sp, color = colors.textDim, family = FontFamily.Monospace)
                }
                DText(e.msg, size = 12.sp, color = colors.text, family = FontFamily.Monospace)
            }
        }
    }
}
