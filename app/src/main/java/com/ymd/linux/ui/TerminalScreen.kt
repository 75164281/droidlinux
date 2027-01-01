package com.ymd.linux.ui

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ymd.linux.core.KeybarConfig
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
 * 终端页面（0.0.8）。
 *
 * 布局：
 *  - 竖屏：运行状态栏固定在底部；常用键盘栏在状态栏上方（即工具栏上抬、状态栏在工具栏下）。
 *    工具栏隐藏时底部是「显示键盘栏」按钮，其上是运行状态栏。
 *  - 横屏：运行状态栏放左侧；键盘默认悬浮并缩小，终端占满全屏；
 *    关闭悬浮后键盘固定在左侧并以它为分界，终端只在右侧，左上角区域承担标题栏功能。
 *  - 状态栏与键盘共用一个「悬浮」开关（竖屏也可悬浮）。
 *  - 悬浮时按住键盘空白处即可拖动（不再有专用拖动键）；输入法仍只由工具栏调出。
 *  - 双指捏合缩放字号并保存；双指横向滑动切换终端。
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

    var vkMode by remember { mutableStateOf(0) }      // 0 常用按键栏 / 1 电脑虚拟键盘
    var showBar by remember { mutableStateOf(!settings.keybarHidden) }
    var showLogs by remember { mutableStateOf(false) }
    var showQuick by remember { mutableStateOf(false) }
    var imeView by remember { mutableStateOf<TerminalEditText?>(null) }
    var memMb by remember { mutableIntStateOf(0) }
    var vkOffset by remember { mutableStateOf(IntOffset.Zero) }
    var vkZoom by remember { mutableFloatStateOf(if (landscape) 0.84f else 0.9f) }
    var vkLocked by remember { mutableStateOf(false) }
    // 横屏默认悬浮并缩小；竖屏默认不悬浮。状态栏与键盘共用这个开关
    var vkFloating by remember { mutableStateOf(landscape) }
    var fontSize by remember(session) { mutableFloatStateOf(settings.termFontSize) }
    var lastZoomAt by remember { mutableLongStateOf(0L) }
    val imeVisible = WindowInsets.isImeVisible

    DisposableEffect(session) {
        TerminalHistory.attach(session.emulator)
        onDispose { TerminalHistory.detach(session.emulator) }
    }
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(settings.showStatusInfo) {
        if (settings.showStatusInfo) {
            while (true) {
                memMb = memInfo(ctx).first.toInt()
                delay(2000)
            }
        } else memMb = 0
    }
    // 外部设置页调整字号时同步；双指缩放期间不回写冲突
    LaunchedEffect(settings.termFontSize) {
        if (System.currentTimeMillis() - lastZoomAt > 500 && abs(settings.termFontSize - fontSize) > 0.01f) {
            fontSize = settings.termFontSize
        }
    }

    fun showIme() = ImeHelper.show(imeView)
    fun hideIme() = ImeHelper.hide(imeView)

    BackHandler {
        when {
            imeVisible -> hideIme()
            vkMode == 1 -> { vkFloating = landscape; vkMode = 0 }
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
    fun onZoomRatio(ratio: Float) {
        fontSize = (fontSize * ratio).coerceIn(8f, 24f)
        lastZoomAt = System.currentTimeMillis()
        Settings.update { it.copy(termFontSize = fontSize) }
    }
    fun toggleFloating() {
        vkFloating = !vkFloating
        if (vkFloating && vkMode == 0) vkMode = 1
        if (!vkFloating) vkOffset = IntOffset.Zero
    }

    val shapePanel = RoundedCornerShape(20.dp)
    val strokeOn = settings.strokeEnabled

    val sideWidth = if (isTablet) 390.dp else minOf(300.dp, screenW * 0.36f).coerceAtLeast(210.dp)
    val showSideBar = landscape && showBar && vkMode == 0 && !imeVisible
    // 横屏固定左侧键盘宽度（以它为分界）
    val fixedLeftWidth = if (isTablet) 420.dp else (screenW * 0.42f).coerceIn(280.dp, 400.dp)

    val vkWidth = when {
        !vkFloating -> if (landscape) (screenW - 12.dp) else minOf(screenW - 12.dp, 680.dp)
        landscape -> minOf(screenW * 0.56f, 600.dp).coerceAtLeast(360.dp)
        else -> minOf(screenW - 20.dp, 540.dp)
    }

    @Composable
    fun keybar(onHide: () -> Unit) {
        TerminalKeyBar(
            rows = remember(settings.keybarRows) { KeybarConfig.decode(settings.keybarRows) },
            session = session,
            stroke = settings.keyStroke,
            accentRow = settings.keybarAccent,
            onCopy = { copyScreen(session.emulator.visibleText()) },
            onPaste = { pasteClipboard() },
            onIme = { showIme() },
            onSettings = { showQuick = true },
            onKeyboard = { vkMode = 1 },
            onHide = onHide,
            onFloat = { toggleFloating() }
        )
    }

    // 根层拦截所有触摸
    Box(Modifier.fillMaxSize().background(style.bg)) {
        val fixedLeftKeyboard = landscape && vkMode == 1 && !vkFloating && !imeVisible
        Column(Modifier.fillMaxSize().imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                // 终端显示区
                TerminalView(
                    session = session,
                    style = style,
                    fontSizeSp = fontSize,
                    cursorStyle = settings.termCursor,
                    longPressCopy = settings.longPressCopy,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .then(if (fixedLeftKeyboard) Modifier.padding(start = fixedLeftWidth + 8.dp) else Modifier)
                        .then(if (showSideBar) Modifier.padding(start = sideWidth + 12.dp) else Modifier),
                    onSizeChanged = { rows, cols -> session.resize(rows, cols) },
                    onCopyRequest = { copyScreen(it) },
                    onTap = {},
                    onZoom = { ratio -> onZoomRatio(ratio) },
                    onSwipeSwitch = { dir -> if (dir > 0) onSwitchNext() else onSwitchPrev() }
                )

                // 横屏固定左侧键盘：状态栏在左上角（承担标题栏），键盘在它下面
                if (fixedLeftKeyboard) {
                    Column(
                        Modifier
                            .align(Alignment.TopStart)
                            .width(fixedLeftWidth)
                            .fillMaxHeight()
                            .background(colors.surface.copy(alpha = 0.94f))
                            .padding(6.dp)
                    ) {
                        TerminalStatusBar(
                            session = session,
                            showStatus = settings.showStatusInfo,
                            memMb = memMb,
                            floating = vkFloating,
                            landscape = true,
                            onBack = onClose,
                            onLogs = { showLogs = true },
                            onSettings = onOpenSettings,
                            onToggleFloat = { toggleFloating() }
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.30f), 20, 12, strokeOn, colors.outline)
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            VirtualKeyboard(
                                session = session,
                                stroke = settings.keyStroke,
                                onBack = { vkMode = 0 },
                                floating = false,
                                onFloatToggle = { toggleFloating() }
                            )
                        }
                    }
                }

                // 横屏非固定键盘时的状态栏：放左侧悬浮
                if (landscape && !fixedLeftKeyboard && !imeVisible) {
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(start = 6.dp, top = 4.dp)
                            .width(minOf(screenW * 0.46f, 360.dp))
                    ) {
                        TerminalStatusBar(
                            session = session,
                            showStatus = settings.showStatusInfo,
                            memMb = memMb,
                            floating = vkFloating,
                            landscape = true,
                            onBack = onClose,
                            onLogs = { showLogs = true },
                            onSettings = onOpenSettings,
                            onToggleFloat = { toggleFloating() }
                        )
                    }
                }

                // 横屏常用按键栏（固定左下角）
                if (showSideBar) {
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .navigationBarsPadding()
                            .padding(start = 6.dp, bottom = 4.dp)
                            .width(sideWidth)
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.38f), 22, 16, strokeOn, colors.outline)
                                .padding(horizontal = 3.dp, vertical = 3.dp)
                        ) { keybar(onHide = { showBar = false }) }
                    }
                }
            }

            // ---------------- 竖屏底部：工具栏 + 运行状态栏 ----------------
            if (!landscape && !imeVisible) {
                if (vkMode == 0) {
                    if (showBar) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            // 工具栏上抬
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.34f), 18, 12, strokeOn, colors.outline)
                                    .padding(vertical = 2.dp)
                            ) { keybar(onHide = { showBar = false }) }
                            Spacer(Modifier.height(4.dp))
                            // 运行状态栏在工具栏下方
                            TerminalStatusBar(
                                session = session,
                                showStatus = settings.showStatusInfo,
                                memMb = memMb,
                                floating = vkFloating,
                                landscape = false,
                                onBack = onClose,
                                onLogs = { showLogs = true },
                                onSettings = onOpenSettings,
                                onToggleFloat = { toggleFloating() }
                            )
                        }
                    } else {
                        // 工具栏隐藏：底部是「显示键盘栏」按钮，其上是状态栏
                        Column(
                            Modifier
                                .align(Alignment.CenterHorizontally)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TerminalStatusBar(
                                session = session,
                                showStatus = settings.showStatusInfo,
                                memMb = memMb,
                                floating = vkFloating,
                                landscape = false,
                                onBack = onClose,
                                onLogs = { showLogs = true },
                                onSettings = onOpenSettings,
                                onToggleFloat = { toggleFloating() }
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier
                                    .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.45f), 14, 8, strokeOn, colors.outline)
                                    .droidClick { showBar = true }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                DText("显示键盘栏", size = 12.sp, color = colors.primary, weight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    // 电脑键盘模式：状态栏仍固定在底部
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                        TerminalStatusBar(
                            session = session,
                            showStatus = settings.showStatusInfo,
                            memMb = memMb,
                            floating = vkFloating,
                            landscape = false,
                            onBack = onClose,
                            onLogs = { showLogs = true },
                            onSettings = onOpenSettings,
                            onToggleFloat = { toggleFloating() }
                        )
                    }
                }
            }
        }

        // ---------------- 电脑虚拟键盘：悬浮窗或底部固定 ----------------
        if (vkMode == 1 && !imeVisible && !fixedLeftKeyboard) {
            val dragModifier = if (vkFloating && !vkLocked) {
                val maxX = with(density) { (screenW * 0.40f).toPx().roundToInt() }
                val maxUp = with(density) { (screenH * 0.55f).toPx().roundToInt() }
                Modifier.pointerInput(vkFloating, vkLocked) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        vkOffset = IntOffset(
                            (vkOffset.x + drag.x).roundToInt().coerceIn(-maxX, maxX),
                            (vkOffset.y + drag.y).roundToInt().coerceIn(-maxUp, 0)
                        )
                    }
                }
            } else Modifier
            Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (vkFloating) 6.dp else 44.dp)
                        .offset { if (vkFloating) IntOffset(vkOffset.x, vkOffset.y) else IntOffset.Zero }
                        .width(vkWidth)
                        .graphicsLayer {
                            val z = if (vkFloating) vkZoom else 1f
                            scaleX = z
                            scaleY = z
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .then(dragModifier)
                        .terminalGlass(shapePanel, colors.surface.copy(alpha = 0.30f), 24, 24, strokeOn, colors.outline)
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    if (vkFloating) {
                        Row(
                            Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // 空白拖动区（无专用拖动柄文字）
                            Spacer(Modifier.weight(1f).fillMaxHeight())
                            if (vkLocked) DText("已锁定", size = 10.sp, color = colors.textDim)
                            DChip("－", selected = false, onClick = { vkZoom = (vkZoom - 0.1f).coerceIn(0.6f, 1.5f) })
                            DText("${(vkZoom * 100).toInt()}%", size = 10.sp, color = colors.textDim)
                            DChip("＋", selected = false, onClick = { vkZoom = (vkZoom + 0.1f).coerceIn(0.6f, 1.5f) })
                            DChip(if (vkLocked) "解锁" else "锁定", selected = vkLocked, onClick = { vkLocked = !vkLocked })
                            DChip("悬浮", selected = true, onClick = { toggleFloating() })
                            DChip("复位", selected = false, onClick = { vkOffset = IntOffset.Zero; vkZoom = if (landscape) 0.84f else 0.9f })
                        }
                    }
                    VirtualKeyboard(
                        session = session,
                        stroke = settings.keyStroke,
                        onBack = { vkMode = 0 },
                        floating = vkFloating,
                        onFloatToggle = { toggleFloating() }
                    )
                }
            }
        }

        // ---------------- 日志面板 ----------------
        DroidSheet(visible = showLogs, title = "运行日志", onDismiss = { showLogs = false }) {
            DLogsPanel(Modifier.fillMaxWidth().heightIn(max = 420.dp))
        }
        // ---------------- 终端设置 ----------------
        DroidSheet(visible = showQuick, title = "终端设置", onDismiss = { showQuick = false }) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())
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

/** 运行状态栏：竖屏在底部、横屏在左侧；带返回、标题、运行状态、FPS/内存、悬浮开关、设置、日志 */
@Composable
private fun TerminalStatusBar(
    session: TerminalSession,
    showStatus: Boolean,
    memMb: Int,
    floating: Boolean,
    landscape: Boolean,
    onBack: () -> Unit,
    onLogs: () -> Unit,
    onSettings: () -> Unit,
    onToggleFloat: () -> Unit
) {
    val colors = LocalDroid.current
    val shape = squircle(18.dp)
    val stateColor = when (session.state) {
        TerminalSession.State.RUNNING -> colors.primary
        TerminalSession.State.STARTING -> Color(0xFFFFB547)
        TerminalSession.State.EXITED -> colors.error
    }
    val stateText = when (session.state) {
        TerminalSession.State.RUNNING -> "运行中"
        TerminalSession.State.STARTING -> "启动中"
        TerminalSession.State.EXITED -> "已退出 ${session.exitCode}"
    }
    val subtitle = buildString {
        append(session.container.name).append(" · ").append(stateText)
        val t = session.emulator.title
        if (t.isNotBlank() && t != "终端") append(" · ").append(t)
    }
    var bar = Modifier
        .fillMaxWidth()
        .clip(shape)
        .background(colors.surface.copy(alpha = 0.90f))
    if (Settings.state.strokeEnabled) bar = bar.border(1.dp, colors.outline, shape)
    Row(
        bar.padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DIconButton(Icons.Rounded.ArrowBack, onClick = onBack, description = "返回后台", tint = colors.text, size = 34.dp)
        Box(Modifier.size(7.dp).clip(CircleShape).background(stateColor))
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!landscape) {
                    DText("终端", size = 13.5.sp, weight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(6.dp))
                }
                DText(subtitle, size = 10.5.sp, color = colors.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (showStatus) {
                    Spacer(Modifier.width(5.dp))
                    StatusTag("${FpsMonitor.fps}FPS")
                    Spacer(Modifier.width(3.dp))
                    StatusTag("${memMb}M")
                }
            }
        }
        DChip(if (floating) "悬浮" else "悬浮", selected = floating, onClick = onToggleFloat)
        DIconButton(Icons.Rounded.Settings, onClick = onSettings, description = "设置", tint = colors.textDim, size = 32.dp)
        DIconButton(Icons.Rounded.BugReport, onClick = onLogs, description = "日志", tint = colors.textDim, size = 32.dp)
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
