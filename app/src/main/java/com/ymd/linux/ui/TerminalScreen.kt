package com.ymd.linux.ui

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
    onSwitchNext: () -> Unit = {}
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
    var vkOffset by remember { mutableStateOf(IntOffset.Zero) }
    var vkZoom by remember { mutableFloatStateOf(if (landscape) 0.76f else 0.86f) }
    var vkLocked by remember { mutableStateOf(false) }
    // 电脑键盘：横屏默认悬浮；工具栏有自己的悬浮状态
    var vkFloating by remember { mutableStateOf(false) }
    var barFloating by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible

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
        infoExpanded = landscape
        stripOpen = false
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
            collapseFloatingPanels()
        } else {
            stripOpen = false
            // 0.2.0：收起信息栏时自动重新打开工具栏，而不是把工具栏留在隐藏状态
            showBar = true
        }
        vkOffset = IntOffset.Zero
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
        Toast.makeText(ctx, "已复制屏幕文字", Toast.LENGTH_SHORT).show()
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
    // 横屏工具栏与键盘统一为同一宽度和占用高度（再缩小）
    val landPanelW = (leftHalf - 14.dp).coerceIn(230.dp, 336.dp)
    // 0.2.0：横屏固定工具栏/键盘使用同一容器高度；按钮不缩小，改为行高分摊填满容器
    val landPanelH = 156.dp
    val stripW = 176.dp
    val landLeftPad = if (infoStrip) stripW + 8.dp else leftHalf + 8.dp

    val vkFloatWidth = if (landscape) {
        landPanelW
    } else {
        minOf(screenW - 20.dp, 540.dp)
    }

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
                if (barFloating) { barFloating = false; vkFloating = true }
                else vkFloating = false
                vkMode = 1
                vkOffset = IntOffset.Zero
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

    Box(Modifier.fillMaxSize().background(style.bg)) {
      // 0.1.0 系统栏/刘海/输入法统一安全区：背景仍铺满到系统栏后面，所有终端内容与键盘不穿模
      BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        // 0.2.0：横屏左侧信息栏展开高度 = 安全区总高度 - 下方工具栏高度 - 小间隔，几乎贴着工具栏且左右对齐
        val landscapeInfoH = (maxHeight - landPanelH - 16.dp).coerceAtLeast(140.dp)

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
                    onSwipeSwitch = { dir -> if (dir > 0) onSwitchNext() else onSwitchPrev() }
                )

                if (!imeVisible) {
                    // 0.2.0：竖屏不再用 AnimatedContent 重叠新旧底部面板（避免切换键盘/展开收起时闪退）；
                    // 展开信息栏时高度等于原「工具栏 + 收起态信息栏」的总高度，顶部正好对齐原工具栏顶线。
                    if (infoExpanded) {
                        TerminalInfoExpanded(
                            session = session, memMb = memMb, cpuPct = cpuPct,
                            rows = termRows, cols = termCols, fontSize = fontSize,
                            landscape = false, modifier = Modifier.fillMaxWidth().height(toolbarAreaH)
                                .navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
                            onBack = onClose, onToggle = { setInfoExpanded(false) }
                        )
                    } else {
                        Column(
                            Modifier.fillMaxWidth().onSizeChanged { sz ->
                                // 只在非悬浮、工具栏模式收起态记录，作为信息栏展开高度基准
                                if (vkMode == 0 && showBar && !barFloating) {
                                    val h = with(density) { sz.height.toDp() }
                                    if (h > 90.dp) toolbarAreaH = h
                                }
                            }
                        ) {
                            // 固定工具栏（非悬浮）
                            if (vkMode == 0 && showBar && !barFloating) {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Column(
                                        Modifier.fillMaxWidth()
                                            .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.34f), 18, 12, strokeOn, colors.outline)
                                            .padding(vertical = 2.dp)
                                    ) { keybar(onHide = { showBar = false }, modifier = Modifier.fillMaxWidth()) }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                            // 固定屏幕键盘（非悬浮）
                            if (vkMode == 1 && !vkFloating) {
                                Box(
                                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)
                                        .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.34f), 18, 12, strokeOn, colors.outline)
                                        .padding(horizontal = 2.dp, vertical = 2.dp)
                                ) {
                                    VirtualKeyboard(
                                        session = session, stroke = settings.keyStroke,
                                        onBack = { vkMode = 0 },
                                        floating = false,
                                        onFloatToggle = { vkFloating = true; vkOffset = IntOffset.Zero }
                                    )
                                }
                            }
                            if (vkMode == 0 && !showBar && !barFloating) {
                                Box(
                                    Modifier.padding(top = 2.dp)
                                        .clip(squircle(14.dp))
                                        .background(colors.surface.copy(alpha = 0.86f))
                                        .droidClick { showBar = true }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) { DText("显示工具栏", size = 11.5.sp, color = colors.primary, weight = FontWeight.SemiBold) }
                                Spacer(Modifier.height(4.dp))
                            }
                            // 底部状态栏（收起态）：运行状态 + 容器名 + 内存 + 向上展开三角
                            TerminalInfoCompact(
                                session = session, memMb = memMb, rows = termRows, cols = termCols,
                                landscape = false,
                                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
                                onBack = onClose, onToggle = { setInfoExpanded(true) }
                            )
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
                onSwipeSwitch = { dir -> if (dir > 0) onSwitchNext() else onSwitchPrev() }
            )

            // 左半信息区 / 悬浮模式下加宽的信息条
            if (infoStrip) {
                TerminalInfoStrip(
                    session = session, memMb = memMb, cpuPct = cpuPct,
                    rows = termRows, cols = termCols,
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding()
                        .padding(start = 6.dp, top = 4.dp).width(stripW),
                    onBack = onClose
                )
            } else {
                // 左上半：信息栏（与工具栏同宽同左边界，默认展开；展开时延伸到几乎贴着下方工具栏）
                Box(
                    Modifier.align(Alignment.TopStart).statusBarsPadding()
                        .padding(start = 6.dp, top = 4.dp).width(landPanelW)
                        .then(if (infoExpanded) Modifier.height(landscapeInfoH) else Modifier)
                ) {
                    if (infoExpanded) {
                        TerminalInfoExpanded(
                            session = session, memMb = memMb, cpuPct = cpuPct,
                            rows = termRows, cols = termCols, fontSize = fontSize,
                            landscape = true, modifier = Modifier.fillMaxSize(),
                            onBack = onClose, onToggle = { setInfoExpanded(false) }
                        )
                    } else {
                        TerminalInfoCompact(
                            session = session, memMb = memMb, rows = termRows, cols = termCols,
                            landscape = true, modifier = Modifier.fillMaxWidth(),
                            onBack = onClose, onToggle = { setInfoExpanded(true) }
                        )
                    }
                }

                // 左下半：固定工具栏 / 固定电脑键盘。两者使用完全相同的容器尺寸与位置，
                // 切换时在同一个盒子内淡入淡出（无极切换），不再跳尺寸或位置。
                val landPanelVisible = !infoStrip && !imeVisible && !barFloating && !vkFloating && (showSideBar || fixedLeftKeyboard)
                if (landPanelVisible) {
                    Box(
                        Modifier.align(Alignment.BottomStart).navigationBarsPadding()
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
                        .graphicsLayer {
                            scaleX = vkZoom
                            scaleY = vkZoom
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .then(dragModifier)
                        .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.30f), 24, 24, strokeOn, colors.outline)
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    // 悬浮窗口顶栏：左上角直接切换按钮，正中间缩放，右侧锁定（无停靠、无滚动、无已锁定文字）
                    Box(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 2.dp)) {
                        // 左上角：切换工具栏 / 电脑键盘
                        Box(
                            Modifier.align(Alignment.CenterStart).size(34.dp).clip(squircle(11.dp))
                                .background(colors.primary.copy(alpha = 0.14f))
                                .droidClick {
                                    if (vkMode == 0) { vkMode = 1; vkFloating = true; barFloating = false }
                                    else { vkMode = 0; barFloating = true; vkFloating = false }
                                    vkOffset = IntOffset.Zero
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
                    Box(Modifier.fillMaxWidth().height(132.dp)) {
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
        DroidSheet(visible = showQuick, title = "终端设置", onDismiss = { showQuick = false }) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).scrollIsolation().verticalScroll(rememberScrollState())
            ) {
                TerminalSettingsUnified(
                    scale = 0.86f,
                    showClipboard = true,
                    onCopy = { copyScreen(session.emulator.visibleText()) },
                    onPaste = { pasteClipboard() }
                )
            }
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
 * 收起态信息栏：
 *  - 竖屏底部状态栏：运行状态点 + 容器名/状态 + 内存 + 向上展开三角（没有 FPS/设置/日志按钮）；
 *  - 横屏左上：运行状态 + 容器名 + 终端大小（不显示内存/FPS）+ 展开箭头。
 */
@Composable
private fun TerminalInfoCompact(
    session: TerminalSession,
    memMb: Int,
    rows: Int,
    cols: Int,
    landscape: Boolean,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onToggle: () -> Unit
) {
    val colors = LocalDroid.current
    val shape = squircle(18.dp)
    var bar = Modifier.fillMaxWidth().clip(shape).background(colors.surface.copy(alpha = 0.92f))
    if (Settings.state.strokeEnabled) bar = bar.border(1.dp, colors.outline, shape)
    Row(bar.padding(horizontal = 4.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        BackChevron(onBack)
        Box(Modifier.size(7.dp).clip(CircleShape).background(stateDotColor(session)))
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DText(session.container.name, size = 12.5.sp, weight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(5.dp))
                DText(stateLabel(session), size = 10.sp, color = colors.textDim, maxLines = 1)
            }
            if (landscape) {
                DText(
                    if (rows > 0 && cols > 0) "终端 ${cols}列 × ${rows}行" else "终端大小计算中…",
                    size = 9.5.sp, color = colors.textDim, maxLines = 1
                )
            }
        }
        if (!landscape) {
            StatusTag("${memMb}M")
            Spacer(Modifier.width(2.dp))
        }
        Box(
            Modifier.size(34.dp).clip(squircle(12.dp)).droidClick(onToggle),
            contentAlignment = Alignment.Center
        ) {
            // 向上三角形展开符号
            DIcon(
                Icons.Rounded.ExpandMore, contentDescription = "展开信息栏", tint = colors.primary, size = 22.dp,
                modifier = Modifier.graphicsLayer { rotationZ = 180f }
            )
        }
    }
}

/** 展开态信息面板：内存/CPU 圆环、终端行列/字号 + 单行可滚动实时日志 */
@Composable
private fun TerminalInfoExpanded(
    session: TerminalSession,
    memMb: Int,
    cpuPct: Float,
    rows: Int,
    cols: Int,
    fontSize: Float,
    landscape: Boolean,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onToggle: () -> Unit
) {
    val colors = LocalDroid.current
    val shape = squircle(18.dp)
    var panel = modifier.clip(shape).background(colors.surface.copy(alpha = 0.96f))
    if (Settings.state.strokeEnabled) panel = panel.border(1.dp, colors.outline, shape)
    Column(panel.padding(if (landscape) 8.dp else 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackChevron(onBack)
            Box(Modifier.size(7.dp).clip(CircleShape).background(stateDotColor(session)))
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                DText(session.container.name, size = 12.5.sp, weight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                DText(stateLabel(session), size = 9.5.sp, color = colors.textDim, maxLines = 1)
            }
            Box(
                Modifier.size(30.dp).clip(squircle(11.dp)).droidClick(onToggle),
                contentAlignment = Alignment.Center
            ) {
                DIcon(Icons.Rounded.ExpandMore, contentDescription = "收起信息栏", tint = colors.primary, size = 20.dp)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingStat(value = "${memMb}M", fraction = (memMb / 512f).coerceIn(0f, 1f), label = "内存", sizeDp = if (landscape) 42.dp else 46.dp)
            Spacer(Modifier.width(6.dp))
            RingStat(value = "${"%.1f".format(cpuPct)}%", fraction = (cpuPct / 100f).coerceIn(0f, 1f), label = "CPU", sizeDp = if (landscape) 42.dp else 46.dp)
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
