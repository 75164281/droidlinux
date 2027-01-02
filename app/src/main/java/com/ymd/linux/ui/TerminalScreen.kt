package com.ymd.linux.ui

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import com.ymd.linux.ui.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ymd.linux.core.KeybarConfig
import com.ymd.linux.core.Logs
import com.ymd.linux.core.Settings
import com.ymd.linux.term.ImeHelper
import com.ymd.linux.term.TerminalEditText
import com.ymd.linux.term.TerminalHistory
import com.ymd.linux.term.TerminalKeyBar
import com.ymd.linux.term.TerminalSession
import com.ymd.linux.term.TerminalView
import com.ymd.linux.term.VirtualKeyboard
import com.ymd.linux.ui.theme.LocalDroid
import com.ymd.linux.ui.theme.Motion
import com.ymd.linux.ui.theme.TerminalPalettes
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 终端页面（0.0.9 改版）。
 *
 * 竖屏：
 *  - 底部状态栏只保留「运行状态 + 容器名 + 内存」，右侧只剩向上展开三角；
 *  - 点开后面板向上展开到原工具栏顶部附近，自动隐藏底部工具栏/固定的屏幕键盘
 *    （悬浮键盘仍可与面板共存），显示内存、CPU、实时终端行列数与可滚动迷你日志；
 *  - 横屏固定左右两半：左上半是信息栏，左下半是工具栏/键盘；终端始终在右半；
 *  - 横屏时打开悬浮键盘/悬浮工具栏/系统输入法，信息栏自动收成左侧一长条，
 *    只显示运行系统、简要信息和终端大小，底部保留展开入口。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TerminalScreen(
    session: TerminalSession,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit = onClose,
    onStop: () -> Unit = {},
    onSwitchPrev: () -> Unit = {},
    onSwitchNext: () -> Unit = {},
    // 0.3.1：Root 进入转场进度 0..1（阶段 0.80~0.90 信息栏浮现，0.90~1.0 工具栏浮现）
    enterProgress: () -> Float = { 1f }
) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    val settings = Settings.state
    val style = remember(settings.termPalette, settings.termCustomBg, settings.termCustomFg, settings.termCustomCursor, colors) {
        TerminalPalettes.resolve(settings, colors)
    }
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current

    val cfg = LocalConfiguration.current
    val isTablet = cfg.smallestScreenWidthDp >= 600
    val landscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE
    val screenW = cfg.screenWidthDp.dp
    val screenH = cfg.screenHeightDp.dp
    val density = LocalDensity.current

    var vkMode by remember { mutableStateOf(0) }          // 0 常用工具栏 / 1 电脑虚拟键盘
    var showBar by remember { mutableStateOf(!settings.keybarHidden) }
    var infoExpanded by remember { mutableStateOf(false) }
    // 0.2.0：竖屏下记录「工具栏 + 收起态信息栏」的总高度，展开信息栏时用同一高度，顶部与原工具栏顶线对齐
    var toolbarAreaH by remember { mutableStateOf(190.dp) }
    var stripOpen by remember { mutableStateOf(false) }
    var showQuick by remember { mutableStateOf(false) }
    var imeView by remember { mutableStateOf<TerminalEditText?>(null) }
    var memMb by remember { mutableIntStateOf(0) }
    var cpuPct by remember { mutableFloatStateOf(0f) }
    var termRows by remember { mutableIntStateOf(0) }
    var termCols by remember { mutableIntStateOf(0) }
    var fontSize by remember(session) { mutableFloatStateOf(settings.termFontSize) }
    var lastZoomAt by remember { mutableLongStateOf(0L) }
    var showTermHistory by remember { mutableStateOf(false) }
    var vkOffset by remember { mutableStateOf(IntOffset.Zero) }
    // 0.3.1：悬浮缩放全局统一为横屏比例
    var vkZoom by remember { mutableFloatStateOf(0.76f) }
    var vkLocked by remember { mutableStateOf(false) }
    // 电脑键盘：横屏默认悬浮；工具栏有自己的悬浮状态
    var vkFloating by remember { mutableStateOf(false) }
    var barFloating by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible

    // 0.2.3：竖屏信息栏两段式动画 —— 先淡出工具栏/键盘（panelAlpha），再从底部向上展开信息栏（infoProgress）
    val panelAlpha = remember { Animatable(1f) }
    val infoProgress = remember { Animatable(0f) }
    val infoAnimating by remember { derivedStateOf { infoProgress.value > 0.001f } }
    val panelStillFading by remember { derivedStateOf { panelAlpha.value > 0.01f } }
    var rowPanelPx by remember { mutableFloatStateOf(0f) }

    DisposableEffect(session) {
        TerminalHistory.attach(session.emulator, session.container.id)
        onDispose { TerminalHistory.detach(session.emulator, session.container.id) }
    }
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    // 每 1 秒按容器子进程汇总采样内存 / CPU；不再显示 FPS
    LaunchedEffect(session) {
        while (true) {
            try {
                val (m, c) = session.sampleStats()
                memMb = m
                cpuPct = if (session.state == TerminalSession.State.RUNNING) c else 0f
            } catch (_: Throwable) {}
            delay(1000)
        }
    }
    // 字体大小变化（设置或双指缩放）立即同步，TerminalView 会按新字宽高立刻重排列数并刷新
    LaunchedEffect(settings.termFontSize) {
        if (abs(settings.termFontSize - fontSize) > 0.01f) fontSize = settings.termFontSize
    }
    // 横屏默认展开信息栏；竖屏默认收起
    LaunchedEffect(landscape) {
        if (!landscape) {
            // 回到竖屏时直接以收起态为起点，不把横屏的展开状态带过来
            infoProgress.snapTo(0f)
            panelAlpha.snapTo(1f)
        }
        infoExpanded = landscape
        stripOpen = false
    }
    // 0.2.3：竖屏展开 = 先淡出工具栏/键盘，再展开信息栏；收纳 = 先收回信息栏，再淡入工具栏/键盘
    LaunchedEffect(infoExpanded) {
        if (infoExpanded) {
            panelAlpha.animateTo(0f, tween(130, easing = Motion.Emphasized))
            infoProgress.animateTo(1f, tween(300, easing = Motion.EmphasizedDecelerate))
        } else {
            infoProgress.animateTo(0f, tween(230, easing = Motion.Emphasized))
            panelAlpha.animateTo(1f, tween(140))
        }
    }
    // 0.2.0：悬浮工具栏 / 悬浮键盘不再强制收起信息栏，信息栏可独立展开/收起且不影响悬浮面板
    val infoStrip = landscape && imeVisible
    LaunchedEffect(infoStrip) { if (infoStrip) stripOpen = false }

    fun showIme() = ImeHelper.show(imeView)
    fun hideIme() = ImeHelper.hide(imeView)

    fun collapseFloatingPanels() {
        // 0.2.0：展开信息栏时只收起「固定」工具栏/键盘；悬浮工具栏、悬浮键盘完全不受影响
        if (!barFloating) showBar = false
        if (vkMode == 1 && !vkFloating) vkMode = 0
    }

    fun setInfoExpanded(v: Boolean) {
        infoExpanded = v
        if (v) {
            hideIme()
            // 0.2.2：只有竖屏信息栏会占据底部工具栏区域时才收起固定工具栏；
            // 横屏下展开信息栏不再顶掉工具栏，两者可以重合；悬浮面板的位置也永不复位。
            if (!landscape) collapseFloatingPanels()
        } else {
            stripOpen = false
            // 0.2.0：收起信息栏时自动重新打开工具栏，而不是把工具栏留在隐藏状态
            showBar = true
        }
    }

    /**
     * 点开信息面板时：若悬浮键盘开着，横屏自动收成左侧长条（infoStrip 联动），
     * 竖屏让悬浮键盘上移与面板共存；这里只负责面板本身展开和固定栏隐藏。
     */
    fun toggleInfo() {
        if (infoStrip) {
            stripOpen = !stripOpen
        } else {
            setInfoExpanded(!infoExpanded)
        }
    }

    BackHandler {
        when {
            imeVisible -> hideIme()
            stripOpen -> stripOpen = false
            infoExpanded -> setInfoExpanded(false)
            vkMode == 1 -> {
                val wasFloat = vkFloating
                vkMode = 0
                vkFloating = false
                barFloating = wasFloat
                vkOffset = IntOffset.Zero
            }
            barFloating -> { barFloating = false; vkOffset = IntOffset.Zero }
            else -> onClose()
        }
    }

    fun copyScreen(text: String) {
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(ctx, Lang.tr("已复制到剪贴板（${text.length} 字）"), Toast.LENGTH_SHORT).show()
    }
    fun pasteClipboard() {
        val t = clipboard.getText()?.text
        if (!t.isNullOrEmpty()) session.write(t.replace("\r\n", "\r").replace("\n", "\r"))
    }
    // 双指缩放：可缩到更小（4sp），上限保持 24sp；实时同步到终端设置字号
    fun onZoomRatio(ratio: Float) {
        fontSize = (fontSize * ratio).coerceIn(4f, 24f)
        lastZoomAt = System.currentTimeMillis()
        Settings.update { it.copy(termFontSize = fontSize) }
    }

    val shapePanel = RoundedCornerShape(20.dp)
    val strokeOn = settings.strokeEnabled
    val leftHalf = screenW / 2
    val stripW = 176.dp

    val fixedLeftKeyboard = landscape && !infoStrip && vkMode == 1 && !vkFloating && !imeVisible
    val showSideBar = landscape && !infoStrip && vkMode == 0 && showBar && !barFloating && !imeVisible

    @Composable
    fun keybar(onHide: () -> Unit, modifier: Modifier = Modifier, fillHeight: Boolean = false) {
        TerminalKeyBar(
            rows = remember(settings.keybarRows) { KeybarConfig.decode(settings.keybarRows) },
            session = session,
            stroke = settings.keyStroke,
            accentRow = settings.keybarAccent,
            onCopy = { copyScreen(session.emulator.visibleText()) },
            onPaste = { pasteClipboard() },
            onIme = { showIme() },
            onSettings = { showQuick = true },
            onKeyboard = {
                if (barFloating) {
                    // 悬浮工具栏 → 悬浮键盘：位置保持不变
                    barFloating = false; vkFloating = true
                } else {
                    // 固定工具栏 → 固定键盘：位于同一固定盒子内，无需位移
                    vkFloating = false
                    vkOffset = IntOffset.Zero
                }
                vkMode = 1
            },
            onHide = onHide,
            onFloat = {
                barFloating = !barFloating
                if (!barFloating) showBar = true
                vkOffset = IntOffset.Zero
            },
            modifier = modifier,
            fillHeight = fillHeight
        )
    }

    // 0.2.2：终端作为独立界面拦截全部触摸，空白处的点击/滑动不会再穿透到底层主界面按钮；
    // 这里只登记命中（不消费），终端内部的按钮、终端视图照常收到事件。
    Box(
        Modifier
            .fillMaxSize()
            .background(style.bg)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                    }
                }
            }
    ) {
      // 0.1.0 系统栏/刘海/输入法统一安全区：背景仍铺满到系统栏后面，所有终端内容与键盘不穿模
      BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        // 0.3.1 第 4 条：全局统一面板比例 —— 以横屏悬浮的 264 × 166 为基准，
        // 悬浮态 = 顶栏 34 + 键盘区；非悬浮态去掉顶栏，只保留同一比例的键盘区。
        // 0.3.2 第 4 条：悬浮态保持 0.3.1 的统一全局比例；竖屏固定态面板左右边距与下方信息栏（8dp）对齐。
        // 0.3.3 第 5 条：固定态统一为去掉顶栏后的 264:132（2:1）比例。
        val floatPanelW = if (landscape) {
            minOf(leftHalf - 12.dp, 264.dp).coerceAtLeast(188.dp)
        } else {
            minOf(maxWidth - 32.dp, 264.dp).coerceAtLeast(200.dp)
        }
        val termFloatH = floatPanelW * (166f / 264f)
        val termTopH = 34.dp
        val vkFloatWidth = floatPanelW
        val floatBodyH = (termFloatH - termTopH - 4.dp).coerceAtLeast(96.dp)
        val fixedPanelW = if (landscape) floatPanelW else (maxWidth - 16.dp).coerceAtLeast(200.dp)
        // 0.3.3 第 5 条：横竖屏固定工具栏/键盘统一为与悬浮面板一致的 264:132（2:1）长宽比例
        val termFixedH = fixedPanelW / 2f
        val landPanelW = fixedPanelW
        val landPanelH = termFixedH
        val landLeftPad = if (infoStrip) stripW + 8.dp else 6.dp + floatPanelW + 8.dp
        val barRisePx = with(density) { 22.dp.toPx() }
        val infoRisePx = with(density) { 14.dp.toPx() }
        // 0.2.3：横屏信息栏高度 —— 工具栏未悬浮时底边停在它上边缘上方一点点（有明确下边界）；
        // 工具栏/键盘悬浮时延伸到底部边距，铺满左半屏高度。
        val landInfoFullH = (maxHeight - 10.dp).coerceAtLeast(120.dp)
        val landInfoBoundedH = (maxHeight - landPanelH - 16.dp).coerceAtLeast(120.dp)
        val landFloating = landscape && (barFloating || vkFloating)
        val landInfoState = when {
            landFloating -> 2
            infoExpanded -> 1
            else -> 0
        }

        if (!landscape) {
            // ================= 竖屏：终端内容 + 底部工具栏/键盘/信息栏 =================
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                TerminalView(
                    session = session,
                    style = style,
                    fontSizeSp = fontSize,
                    cursorStyle = settings.termCursor,
                    longPressCopy = settings.longPressCopy,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onSizeChanged = { rows, cols -> termRows = rows; termCols = cols; session.resize(rows, cols) },
                    onCopyRequest = { copyScreen(it) },
                    onTap = {},
                    onZoom = { ratio -> onZoomRatio(ratio) },
                    onSwipeSwitch = { dir -> if (dir > 0) onSwitchNext() else onSwitchPrev() },
                    fontPath = settings.termFontPath,
                    onPasteRequest = { pasteClipboard() },
                    onHistoryRequest = { showTermHistory = true }
                )

                if (!imeVisible) {
                    // 0.2.3：竖屏底部两段式动画。
                    // 展开：工具栏/键盘先淡出 → 信息栏从底部向上揭开；收纳：信息栏先收回 → 工具栏/键盘再淡入。
                    // 底部信息行在两种状态下都固定在同一位置（展开层的行与收起层行重合），只在上方增减内容。
                    val fixedBarVisible = vkMode == 0 && showBar && !barFloating
                    val fixedKbVisible = vkMode == 1 && !vkFloating
                    val keepPanelForFade = infoExpanded && vkMode == 0 && !barFloating && panelStillFading
                    Box(
                        Modifier.fillMaxWidth().then(
                            if (infoExpanded || infoAnimating || showQuick) Modifier.height(toolbarAreaH)
                            else Modifier.onSizeChanged { sz ->
                                // 只在非悬浮、工具栏模式收起态记录，作为信息栏展开高度基准
                                if (vkMode == 0 && showBar && !barFloating && !showQuick) {
                                    val h = with(density) { sz.height.toDp() }
                                    if (h > 90.dp) toolbarAreaH = h
                                }
                            }
                        )
                    ) {
                        // 0.3.2 第 5 条：竖屏终端设置面板直接贴合工具栏/信息栏所占区域，保持滚动容器方便预览
                        if (showQuick) {
                            TerminalQuickSettingsPanel(
                                modifier = Modifier.matchParentSize().padding(horizontal = 8.dp),
                                onDismiss = { showQuick = false },
                                onCopy = { copyScreen(session.emulator.visibleText()) },
                                onPaste = { pasteClipboard() }
                            )
                        } else {
                        // 基础层：工具栏/键盘 + 底部信息行（自然布局，贴底对齐）
                        Column(Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                            if (fixedBarVisible || fixedKbVisible || keepPanelForFade) {
                                Box(
                                    Modifier.align(Alignment.CenterHorizontally).width(fixedPanelW)
                                        .height(termFixedH)
                                        .graphicsLayer {
                                            val ep = enterProgress().coerceIn(0f, 1f)
                                            val br = FastOutSlowInEasing.transform(((ep - 0.90f) / 0.10f).coerceIn(0f, 1f))
                                            alpha = panelAlpha.value * br
                                            translationY = (1f - br) * barRisePx
                                        }
                                        .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.34f), 18, 12, strokeOn, colors.outline)
                                        .padding(horizontal = 2.dp, vertical = 2.dp)
                                ) {
                                    // 0.2.2：工具栏与电脑键盘在同一固定尺寸盒子里原地淡入淡出（无级切换，不复位）
                                    AnimatedContent(
                                        targetState = vkMode,
                                        transitionSpec = {
                                            (fadeIn(tween(200)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                                                (fadeOut(tween(130)) + scaleOut(targetScale = 0.985f, animationSpec = tween(150)))
                                        },
                                        label = "portraitPanelMode",
                                        modifier = Modifier.fillMaxSize()
                                    ) { mode ->
                                        if (mode == 0) {
                                            keybar(onHide = { showBar = false }, modifier = Modifier.fillMaxSize(), fillHeight = true)
                                        } else {
                                            VirtualKeyboard(
                                                session = session, stroke = settings.keyStroke,
                                                onBack = { vkMode = 0 },
                                                floating = false,
                                                onFloatToggle = { vkFloating = true; vkOffset = IntOffset.Zero },
                                                modifier = Modifier.fillMaxSize(),
                                                fillHeight = true
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                            if (vkMode == 0 && !showBar && !barFloating && !infoExpanded) {
                                Box(
                                    Modifier.padding(top = 2.dp)
                                        .clip(squircle(14.dp))
                                        .background(colors.surface.copy(alpha = 0.86f))
                                        .droidClick { showBar = true }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) { DText("显示工具栏", size = 11.5.sp, color = colors.primary, weight = FontWeight.SemiBold) }
                                Spacer(Modifier.height(4.dp))
                            }
                            // 底部信息栏（收纳态底行）：始终留在原位，不参与位移
                            Box(
                                Modifier.fillMaxWidth()
                                    .graphicsLayer {
                                        val ep = enterProgress().coerceIn(0f, 1f)
                                        val ir = FastOutSlowInEasing.transform(((ep - 0.80f) / 0.10f).coerceIn(0f, 1f))
                                        alpha = (1f - infoProgress.value) * ir
                                        translationY = (1f - ir) * infoRisePx
                                    }
                                    .navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)
                                    .onSizeChanged { rowPanelPx = it.height.toFloat() }
                            ) {
                                TerminalInfoPanel(
                                    session = session, memMb = memMb, cpuPct = cpuPct,
                                    rows = termRows, cols = termCols, fontSize = fontSize,
                                    landscape = false, expanded = false,
                                    modifier = Modifier.fillMaxWidth(),
                                    onBack = onClose, onToggle = { setInfoExpanded(true) }
                                )
                            }
                        }

                        // 展开层：与基础层同尺寸、贴底；按 infoProgress 从底部向上揭开（底行位置与基础层一致）
                        if (infoExpanded || infoAnimating) {
                            TerminalInfoPanel(
                                session = session, memMb = memMb, cpuPct = cpuPct,
                                rows = termRows, cols = termCols, fontSize = fontSize,
                                landscape = false, expanded = true,
                                modifier = Modifier.matchParentSize()
                                    // 0.3.2 第 4 条：展开时最顶部与工具栏最顶部严格重合（不再留 4dp 上边距）
                                    .navigationBarsPadding().padding(horizontal = 8.dp).padding(bottom = 4.dp)
                                    .drawWithContent {
                                        val p = infoProgress.value.coerceIn(0f, 1f)
                                        val h = size.height
                                        val rp = rowPanelPx.coerceIn(0f, h)
                                        val visible = rp + (h - rp) * p
                                        clipRect(
                                            left = 0f,
                                            top = (h - visible).coerceAtLeast(0f),
                                            right = size.width,
                                            bottom = h
                                        ) {
                                            this@drawWithContent.drawContent()
                                        }
                                    },
                                onBack = onClose, onToggle = { setInfoExpanded(false) }
                            )
                        }
                        }
                    }
                }
            }
        } else {
            // ================= 横屏：固定左右两半 =================
            TerminalView(
                session = session,
                style = style,
                fontSizeSp = fontSize,
                cursorStyle = settings.termCursor,
                longPressCopy = settings.longPressCopy,
                modifier = Modifier.fillMaxSize().padding(start = landLeftPad).statusBarsPadding(),
                onSizeChanged = { rows, cols -> termRows = rows; termCols = cols; session.resize(rows, cols) },
                onCopyRequest = { copyScreen(it) },
                onTap = {},
                onZoom = { ratio -> onZoomRatio(ratio) },
                onSwipeSwitch = { dir -> if (dir > 0) onSwitchNext() else onSwitchPrev() },
                fontPath = settings.termFontPath,
                onPasteRequest = { pasteClipboard() },
                onHistoryRequest = { showTermHistory = true }
            )

            // 左半信息区 / 系统输入法打开时的加宽信息条
            if (infoStrip) {
                TerminalInfoStrip(
                    session = session, memMb = memMb, cpuPct = cpuPct,
                    rows = termRows, cols = termCols,
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding()
                        .padding(start = 6.dp, top = 4.dp).width(stripW),
                    onBack = onClose
                )
            } else {
                // 0.2.3：横屏信息栏。收纳态最上面一行显示名字 + FPS，与竖屏收纳态外观一致，只是方向相反；
                // 展开状态（默认展开）：工具栏/键盘未悬浮时底边停在它上边缘上方一点点，位置不悬浮时铺满到底部边距，
                // 不会顶掉工具栏；工具栏/键盘切到悬浮模式时自动扩散到左半屏全高（左右宽度不变），带高度动画。
                Box(
                    Modifier.align(Alignment.TopStart).statusBarsPadding()
                        .graphicsLayer {
                            val ep = enterProgress().coerceIn(0f, 1f)
                            val ir = FastOutSlowInEasing.transform(((ep - 0.80f) / 0.10f).coerceIn(0f, 1f))
                            alpha = ir
                            translationY = (1f - ir) * infoRisePx
                        }
                        .padding(start = 6.dp, top = 4.dp).width(landPanelW)
                ) {
                    AnimatedContent(
                        targetState = landInfoState,
                        transitionSpec = {
                            ContentTransform(
                                targetContentEnter = fadeIn(tween(220, easing = Motion.EmphasizedDecelerate)),
                                initialContentExit = fadeOut(tween(150)),
                                targetContentZIndex = 0f,
                                sizeTransform = SizeTransform(clip = true) { _, _ -> tween(320, easing = Motion.EmphasizedDecelerate) }
                            )
                        },
                        label = "landInfoPanel"
                    ) { st ->
                        val expanded = st > 0
                        val panelH = when (st) {
                            2 -> landInfoFullH
                            1 -> landInfoBoundedH
                            else -> null
                        }
                        TerminalInfoPanel(
                            session = session, memMb = memMb, cpuPct = cpuPct,
                            rows = termRows, cols = termCols, fontSize = fontSize,
                            landscape = true, expanded = expanded,
                            modifier = Modifier.fillMaxWidth().then(if (panelH != null) Modifier.height(panelH) else Modifier),
                            onBack = onClose,
                            onToggle = if (landFloating) null else { { setInfoExpanded(!infoExpanded) } }
                        )
                    }
                }

                // 左下半：固定工具栏 / 固定电脑键盘。两者使用完全相同的容器尺寸与位置，
                // 切换时在同一个盒子内淡入淡出（无极切换），不再跳尺寸或位置。
                val landPanelVisible = !infoStrip && !imeVisible && !barFloating && !vkFloating && (showSideBar || fixedLeftKeyboard)
                if (landPanelVisible) {
                    Box(
                        Modifier.align(Alignment.BottomStart).navigationBarsPadding()
                            .graphicsLayer {
                                val ep = enterProgress().coerceIn(0f, 1f)
                                val br = FastOutSlowInEasing.transform(((ep - 0.90f) / 0.10f).coerceIn(0f, 1f))
                                alpha = br
                                translationY = (1f - br) * barRisePx
                            }
                            .padding(start = 6.dp, bottom = 4.dp).width(landPanelW).height(landPanelH),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = if (vkMode == 1) 1 else 0,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(200))) togetherWith
                                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.985f, animationSpec = tween(140)))
                            },
                            label = "landPanelMode",
                            modifier = Modifier.fillMaxSize()
                        ) { mode ->
                            Box(
                                Modifier.fillMaxSize()
                                    .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.38f), 18, 10, strokeOn, colors.outline)
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (mode == 0) {
                                    keybar(onHide = { showBar = false }, modifier = Modifier.fillMaxSize(), fillHeight = true)
                                } else {
                                    VirtualKeyboard(
                                        session = session, stroke = settings.keyStroke,
                                        onBack = { vkMode = 0 },
                                        floating = false,
                                        onFloatToggle = { vkFloating = true; vkOffset = IntOffset.Zero },
                                        modifier = Modifier.fillMaxSize(),
                                        fillHeight = true
                                    )
                                }
                            }
                        }
                    }
                }
                if (vkMode == 0 && !showBar && !barFloating && !infoStrip) {
                    Box(
                        Modifier.align(Alignment.BottomStart).navigationBarsPadding()
                            .padding(start = 8.dp, bottom = 8.dp)
                            .clip(squircle(14.dp))
                            .background(colors.surface.copy(alpha = 0.88f))
                            .droidClick { showBar = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) { DText("显示工具栏", size = 11.5.sp, color = colors.primary, weight = FontWeight.SemiBold) }
                }
            }
        }

        // ---------------- 悬浮工具栏 / 悬浮电脑键盘（独立窗口，可实时切换两者） ----------------
        val floatingBarVisible = !imeVisible && vkMode == 0 && barFloating
        val floatingKbVisible = !imeVisible && vkMode == 1 && vkFloating
        if (floatingBarVisible || floatingKbVisible) {
            val dragModifier = if (!vkLocked) {
                val maxX = with(density) { (screenW * 0.35f).toPx().roundToInt() }
                val maxUp = with(density) { (screenH * 0.55f).toPx().roundToInt() }
                Modifier.pointerInput(vkMode, vkLocked) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        vkOffset = IntOffset(
                            (vkOffset.x + drag.x).roundToInt().coerceIn(-maxX, maxX),
                            (vkOffset.y + drag.y).roundToInt().coerceIn(-maxUp, 0)
                        )
                    }
                }
            } else Modifier
            val bottomPad = if (!landscape && infoExpanded) (toolbarAreaH + 8.dp) else 6.dp
            Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = bottomPad)
                        .offset { IntOffset(vkOffset.x, vkOffset.y) }
                        .width(vkFloatWidth)
                        .height(termFloatH)
                        .graphicsLayer {
                            val ep = enterProgress().coerceIn(0f, 1f)
                            val br = FastOutSlowInEasing.transform(((ep - 0.90f) / 0.10f).coerceIn(0f, 1f))
                            scaleX = vkZoom
                            scaleY = vkZoom
                            alpha = br
                            translationY = (1f - br) * barRisePx
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .then(dragModifier)
                        .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.30f), 24, 24, strokeOn, colors.outline)
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    // 悬浮窗口顶栏：左上角直接切换按钮，正中间缩放，右侧锁定（无停靠、无滚动、无已锁定文字）
                    Box(Modifier.fillMaxWidth().height(termTopH).padding(horizontal = 2.dp)) {
                        // 左上角：切换工具栏 / 电脑键盘
                        Box(
                            Modifier.align(Alignment.CenterStart).size(34.dp).clip(squircle(11.dp))
                                .background(colors.primary.copy(alpha = 0.14f))
                                .droidClick {
                                    // 0.2.2：悬浮模式下工具栏/键盘来回切换时保持原位置，不复位（除非手动拖动）
                                    if (vkMode == 0) { vkMode = 1; vkFloating = true; barFloating = false }
                                    else { vkMode = 0; barFloating = true; vkFloating = false }
                                },
                            contentAlignment = Alignment.Center
                        ) { DText(if (vkMode == 0) "⌨" else "▤", size = 15.sp, color = colors.primary, weight = FontWeight.Bold) }
                        // 正中间：缩小 / 百分比 / 放大
                        Row(
                            Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DChip("－", selected = false, onClick = { vkZoom = (vkZoom - 0.06f).coerceIn(0.5f, 1.4f) })
                            DText("${(vkZoom * 100).toInt()}%", size = 9.5.sp, color = colors.textDim)
                            DChip("＋", selected = false, onClick = { vkZoom = (vkZoom + 0.06f).coerceIn(0.5f, 1.4f) })
                        }
                        // 右侧：锁定
                        Box(
                            Modifier.align(Alignment.CenterEnd).size(34.dp).clip(squircle(11.dp))
                                .background(if (vkLocked) colors.primary.copy(alpha = 0.22f) else colors.surfaceHigh.copy(alpha = 0.55f))
                                .droidClick { vkLocked = !vkLocked },
                            contentAlignment = Alignment.Center
                        ) { DText(if (vkLocked) "🔒" else "🔓", size = 13.sp, color = if (vkLocked) colors.primary else colors.textDim) }
                    }
                    // 0.2.0：悬浮工具栏与悬浮电脑键盘共用同一固定尺寸容器，切换时原位同尺寸淡入淡出
                    Box(Modifier.fillMaxWidth().height(floatBodyH)) {
                        AnimatedContent(
                            targetState = if (vkMode == 1) 1 else 0,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(200))) togetherWith
                                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.985f, animationSpec = tween(140)))
                            },
                            label = "floatingPanelMode",
                            modifier = Modifier.fillMaxSize()
                        ) { mode ->
                            if (mode == 0) {
                                keybar(onHide = { barFloating = false; showBar = false }, modifier = Modifier.fillMaxSize(), fillHeight = true)
                            } else {
                                VirtualKeyboard(
                                    session = session,
                                    stroke = settings.keyStroke,
                                    onBack = {
                                        // 实时切回悬浮工具栏
                                        vkMode = 0; barFloating = true; vkFloating = false
                                    },
                                    floating = true,
                                    onFloatToggle = {
                                        vkFloating = false; vkOffset = IntOffset.Zero
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                    fillHeight = true
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---------------- 终端设置面板 ----------------
        // 0.3.2 第 5 条：横屏只占左半屏，左边距/宽度与信息栏、工具栏一致，做成滚动容器（右半屏终端保持可见可预览）
        if (landscape && showQuick) {
            TerminalQuickSettingsPanel(
                modifier = Modifier.align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 4.dp, bottom = 4.dp)
                    .width(landPanelW).fillMaxHeight(),
                onDismiss = { showQuick = false },
                onCopy = { copyScreen(session.emulator.visibleText()) },
                onPaste = { pasteClipboard() }
            )
        }

        if (showTermHistory) {
            TerminalHistoryDialog(
                containerName = session.container.name,
                records = TerminalHistory.sessionsFor(session.container.id),
                onDismiss = { showTermHistory = false },
                onCopy = { t -> copyScreen(t) },
                onInsert = { t ->
                    val n = TerminalHistory.restoreRecord(session, t)
                    if (n > 0) Toast.makeText(ctx, Lang.tr("已把 ${n} 行历史插入当前终端缓冲区"), Toast.LENGTH_SHORT).show()
                    else Toast.makeText(ctx, Lang.tr("这段历史为空或未能插入"), Toast.LENGTH_SHORT).show()
                    showTermHistory = false
                }
            )
        }

        // ---------------- 隐形系统输入法输入框 ----------------
        AndroidView(
            factory = { c ->
                TerminalEditText(c).apply {
                    onText = { t -> forwardText(t, session) }
                    onDelete = { n -> repeat(n.coerceAtMost(16)) { session.write("\u007f") } }
                }.also { imeView = it }
            },
            modifier = Modifier.size(1.dp).alpha(0f)
        )
      }
    }
}

@Composable
private fun TerminalHistoryDialog(
    containerName: String,
    records: List<TerminalHistory.Record>,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onInsert: (String) -> Unit
) {
    val colors = LocalDroid.current
    var selected by remember { mutableStateOf<Long?>(null) }
    val current = records.firstOrNull { it.id == selected } ?: records.firstOrNull()
    DDialog(onDismiss = onDismiss, title = "终端历史 · $containerName") {
        if (records.isEmpty()) {
            DText("这个容器还没有历史记录。每次打开终端的内容都会自动保存一段。", size = 12.5.sp, color = colors.textDim)
            Spacer(Modifier.height(12.dp))
            DConfirmButtons("关闭", onConfirm = onDismiss, onDismiss = onDismiss)
            return@DDialog
        }
        DText("共 ${records.size} 段 · 双指从上往下滑可随时呼出", size = 11.sp, color = colors.textDim)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(0.9f).heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                for (r in records) {
                    val sel = r.id == current?.id
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(squircle(11.dp))
                            .background(if (sel) colors.primary.copy(alpha = 0.16f) else colors.surfaceHigh.copy(alpha = 0.35f))
                            .droidClick { selected = r.id }.padding(horizontal = 9.dp, vertical = 7.dp)
                    ) {
                        DText(TerminalHistory.title(r.time), size = 11.5.sp, weight = if (sel) FontWeight.Bold else FontWeight.Medium)
                        DText("${r.text.lines().size} 行", size = 10.sp, color = colors.textDim)
                    }
                }
            }
            Column(
                Modifier.weight(1.1f).heightIn(max = 320.dp).clip(squircle(11.dp))
                    .background(Color(0xFF050807)).padding(8.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                DText(current?.text.orEmpty().takeLast(6000), size = 10.sp, color = Color(0xFFDDEBDD), family = FontFamily.Monospace)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (current != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DButton("复制这段", onClick = { onCopy(current.text) }, primary = false, modifier = Modifier.weight(1f), height = 38.dp)
                DButton("插入当前终端", onClick = { onInsert(current.text) }, primary = true, modifier = Modifier.weight(1f), height = 38.dp)
            }
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DChip("关闭", selected = false, onClick = onDismiss)
        }
    }
}

@Composable
private fun Modifier.terminalGlass(
    shape: androidx.compose.ui.graphics.Shape,
    tint: Color,
    blur: Int,
    shadow: Int,
    stroke: Boolean,
    outline: Color
): Modifier {
    var m = this.glass(shape, tint, blurRadius = blur.dp, shadowRadius = shadow.dp)
    if (stroke) m = m.border(1.dp, outline, shape)
    return m
}

@Composable
private fun stateDotColor(session: TerminalSession): Color {
    val colors = LocalDroid.current
    return when (session.state) {
        TerminalSession.State.RUNNING -> colors.primary
        TerminalSession.State.STARTING -> Color(0xFFFFB547)
        TerminalSession.State.EXITED -> colors.error
    }
}

private fun stateLabel(session: TerminalSession): String = when (session.state) {
    TerminalSession.State.RUNNING -> "运行中"
    TerminalSession.State.STARTING -> "启动中"
    TerminalSession.State.EXITED -> "已退出 ${session.exitCode}"
}

/**
 * 0.2.2 信息栏（横竖屏共用）：
 *  - 收纳态只渲染一行：最左侧退出箭头 + 状态点 + 容器名/状态 + FPS + 右侧展开/收纳箭头；
 *  - 展开态这一行保持在原位（竖屏在底部、横屏在顶部），内存/CPU 圆环与日志显示在它的上方（竖屏）或下方（横屏）；
 *  - 两个箭头都是同款小号强调色箭头，大小、线宽一致。
 */
@Composable
private fun TerminalInfoPanel(
    session: TerminalSession,
    memMb: Int,
    cpuPct: Float,
    rows: Int,
    cols: Int,
    fontSize: Float,
    landscape: Boolean,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onToggle: (() -> Unit)?
) {
    val colors = LocalDroid.current
    val shape = squircle(18.dp)
    var panel = modifier.clip(shape).background(colors.surface.copy(alpha = if (expanded) 0.96f else 0.92f))
    if (Settings.state.strokeEnabled) panel = panel.border(1.dp, colors.outline, shape)
    Column(panel.padding(horizontal = 4.dp, vertical = 3.dp)) {
        if (expanded && !landscape) {
            ExpandedInfoBody(
                session = session, memMb = memMb, cpuPct = cpuPct,
                rows = rows, cols = cols, fontSize = fontSize, landscape = false,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Spacer(Modifier.height(4.dp))
            TerminalInfoRow(session, landscape, expanded, onBack, onToggle)
        } else {
            TerminalInfoRow(session, landscape, expanded, onBack, onToggle)
            if (expanded) {
                Spacer(Modifier.height(4.dp))
                ExpandedInfoBody(
                    session = session, memMb = memMb, cpuPct = cpuPct,
                    rows = rows, cols = cols, fontSize = fontSize, landscape = true,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TerminalInfoRow(
    session: TerminalSession,
    landscape: Boolean,
    expanded: Boolean,
    onBack: () -> Unit,
    onToggle: (() -> Unit)?
) {
    val colors = LocalDroid.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // 最左侧退出箭头：与右侧收纳/展开箭头同款小号强调色箭头
        TerminalChevron(rotation = 90f, tint = colors.primary, onClick = onBack)
        Box(Modifier.size(7.dp).clip(CircleShape).background(stateDotColor(session)))
        Spacer(Modifier.width(6.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            DText(
                session.container.name, size = 12.5.sp, weight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(5.dp))
            DText(stateLabel(session), size = 10.sp, color = colors.textDim, maxLines = 1)
        }
        // 收纳态右侧显示 FPS（替换原来的内存标签）
        StatusTag("FPS ${FpsMonitor.fps}")
        Spacer(Modifier.width(2.dp))
        // 展开方向：竖屏向上展开、横屏向下展开；箭头指向即将展开的方向
        val rotation = when {
            !landscape -> if (expanded) 0f else 180f
            else -> if (expanded) 180f else 0f
        }
        TerminalChevron(
            rotation = rotation, tint = colors.primary,
            onClick = onToggle,
            dimmed = onToggle == null
        )
    }
}

/** 展开态内容：内存/CPU 圆环与终端行列固定在顶部一行，下面是占满剩余高度的可滚动日志 */
@Composable
private fun ExpandedInfoBody(
    session: TerminalSession,
    memMb: Int,
    cpuPct: Float,
    rows: Int,
    cols: Int,
    fontSize: Float,
    landscape: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalDroid.current
    Column(modifier.padding(horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingStat(value = "${memMb}M", fraction = (memMb / 512f).coerceIn(0f, 1f), label = "内存", sizeDp = if (landscape) 40.dp else 44.dp)
            Spacer(Modifier.width(6.dp))
            RingStat(value = "${"%.1f".format(cpuPct)}%", fraction = (cpuPct / 100f).coerceIn(0f, 1f), label = "CPU", sizeDp = if (landscape) 40.dp else 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                DText(
                    if (rows > 0 && cols > 0) "终端 ${cols}列 × ${rows}行" else "终端大小计算中…",
                    size = 11.sp, color = colors.text, weight = FontWeight.SemiBold, maxLines = 1
                )
                Spacer(Modifier.height(3.dp))
                DText("字号 ${"%.1f".format(fontSize)}sp", size = 10.sp, color = colors.textDim, maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
        // 0.2.0：日志区占满面板剩余高度，容器有多高就显示多少行日志
        SingleLineLogs(Modifier.fillMaxWidth().weight(1f))
    }
}

/** 小号线性箭头：默认画向下箭头，用 rotation 旋转成左/上/下；同一套尺寸与线宽，颜色跟随强调色 */
@Composable
private fun TerminalChevron(
    rotation: Float,
    tint: Color,
    onClick: (() -> Unit)?,
    dimmed: Boolean = false,
    size: Dp = 17.dp
) {
    var box = Modifier.size(34.dp).clip(squircle(11.dp))
    if (onClick != null && !dimmed) box = box.droidClick(onClick)
    Box(box, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size).graphicsLayer { rotationZ = rotation; alpha = if (dimmed) 0.4f else 1f }) {
            val w = this.size.width
            val h = this.size.height
            val sw = 2.2.dp.toPx()
            // 0.2.3：左右两段完全镜像对称（起止高度、水平跨度一致），旋转成向上/向左后视觉一致
            drawLine(tint, Offset(w * 0.16f, h * 0.30f), Offset(w * 0.5f, h * 0.64f), sw, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.5f, h * 0.64f), Offset(w * 0.84f, h * 0.30f), sw, StrokeCap.Round)
        }
    }
}

@Composable
private fun RingStat(value: String, fraction: Float, label: String, sizeDp: Dp = 42.dp) {
    val colors = LocalDroid.current
    val f = fraction.coerceIn(0f, 1f)
    Box(Modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
            val strokeW = 3.6.dp.toPx()
            drawCircle(color = colors.outline.copy(alpha = 0.55f), style = Stroke(strokeW))
            drawArc(
                color = colors.primary,
                startAngle = -90f,
                sweepAngle = 360f * f,
                useCenter = false,
                style = Stroke(strokeW, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DText(value, size = 8.sp, weight = FontWeight.Bold, color = colors.text, maxLines = 1)
            DText(label, size = 7.sp, color = colors.textDim, maxLines = 1)
        }
    }
}

/** 0.2.0：按可用高度显示日志，能显示多少行就显示多少行（可滚动查看更早日志） */
@Composable
private fun SingleLineLogs(modifier: Modifier = Modifier) {
    val colors = LocalDroid.current
    val entries = Logs.entries
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    if (entries.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.CenterStart) {
            DText("暂无日志", size = 9.5.sp, color = colors.textDim, maxLines = 1)
        }
        return
    }
    LazyColumn(state = listState, modifier = modifier) {
        items(entries.reversed()) { e ->
            DText(
                "${e.level}/${e.tag}: ${e.msg}",
                size = 9.5.sp,
                color = if (e.level == "E") colors.error else colors.textDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                family = androidx.compose.ui.text.font.FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
            )
        }
    }
}

/** 横屏悬浮键盘/工具栏/输入法打开时的加宽信息条：名称、状态、终端大小、内存/CPU 圆环（不含设置和日志） */
@Composable
private fun TerminalInfoStrip(
    session: TerminalSession,
    memMb: Int,
    cpuPct: Float,
    rows: Int,
    cols: Int,
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val colors = LocalDroid.current
    val shape = squircle(16.dp)
    var bar = Modifier.clip(shape).background(colors.surface.copy(alpha = 0.94f))
    if (Settings.state.strokeEnabled) bar = bar.border(1.dp, colors.outline, shape)
    Column(modifier.then(bar).padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackChevron(onBack)
            Box(Modifier.size(7.dp).clip(CircleShape).background(stateDotColor(session)))
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                DText(session.container.name, size = 12.sp, weight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                DText(stateLabel(session), size = 9.5.sp, color = colors.textDim, maxLines = 1)
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DText(
                if (rows > 0 && cols > 0) "${cols}列 × ${rows}行" else "大小计算中…",
                size = 10.sp, color = colors.textDim, maxLines = 1, modifier = Modifier.weight(1f)
            )
            RingStat("${memMb}M", (memMb / 512f).coerceIn(0f, 1f), "内存", 36.dp)
            Spacer(Modifier.width(4.dp))
            RingStat("${"%.0f".format(cpuPct)}%", (cpuPct / 100f).coerceIn(0f, 1f), "CPU", 36.dp)
        }
    }
}

@Composable
private fun StatusTag(text: String) {
    val colors = LocalDroid.current
    val shape = squircle(8.dp)
    Box(
        Modifier
            .clip(shape)
            .background(colors.secondary.copy(alpha = 0.14f))
            .then(if (Settings.state.strokeEnabled) Modifier.border(1.dp, colors.outline.copy(alpha = 0.6f), shape) else Modifier)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        DText(text, size = 9.sp, color = colors.secondary, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** 自绘底部抽屉：半透明遮罩 + 从底部滑入的圆角面板 */
@Composable
private fun TerminalQuickSettingsPanel(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit
) {
    val colors = LocalDroid.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(colors.surface.copy(alpha = 0.96f))
            .border(1.dp, colors.outline.copy(alpha = 0.35f), shape)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DText("终端设置", size = 14.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(30.dp).clip(squircle(10.dp))
                    .background(colors.surfaceHigh.copy(alpha = 0.7f))
                    .droidClick(onDismiss),
                contentAlignment = Alignment.Center
            ) { DText("✕", size = 13.sp, color = colors.textDim, weight = FontWeight.Bold) }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp)
                .padding(bottom = 6.dp)
        ) {
            TerminalSettingsUnified(
                scale = 0.86f,
                showClipboard = true,
                onCopy = onCopy,
                onPaste = onPaste
            )
        }
    }
}

@Composable
fun DroidSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = LocalDroid.current
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).droidClick(onDismiss))
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(260, easing = Motion.EmphasizedDecelerate)) { it } + fadeIn(tween(160)),
            exit = slideOutVertically(tween(180, easing = Motion.Emphasized)) { it } + fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val shape = squircle(28.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clip(shape)
                    .background(colors.surfaceHigh)
                    .then(if (Settings.state.strokeEnabled) Modifier.border(1.dp, colors.outline, shape) else Modifier)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(title, size = 17.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    DIconButton(Icons.Rounded.Close, onClick = onDismiss, description = "关闭", tint = colors.textDim, size = 34.dp)
                }
                Spacer(Modifier.height(8.dp))
                content()
            }
        }
    }
}
