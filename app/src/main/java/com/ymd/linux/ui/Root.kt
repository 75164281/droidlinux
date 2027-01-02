package com.ymd.linux.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.ymd.linux.core.Container
import com.ymd.linux.core.Logs
import com.ymd.linux.core.Runtime
import com.ymd.linux.core.Settings
import com.ymd.linux.term.TerminalSession
import com.ymd.linux.ui.theme.DroidPalette
import com.ymd.linux.ui.theme.DroidTheme
import com.ymd.linux.ui.theme.Motion
import kotlinx.coroutines.delay

/**
 * 0.0.9 根界面：
 *  - 全局缩放（百分比 / 自动适配）+ 应用内三档文字大小（不跟随系统字体）；
 *  - 多后台终端：退出终端只是回到后台，主页卡片显示运行中，可同时开当前页 + 后台悬浮窗；
 *  - 卡片透明/磨砂默认关闭，纯色模式；透明度 0.1s 结算，磨砂按帧率 0.5/1/2s 节流；
 *  - 底部隐形边界统一为较长的一条，不绘制任何分界线，背景壁纸整屏连续。
 */
@Composable
fun DroidRoot() {
    val ctx = LocalContext.current
    var settingsPageRequest by remember { mutableStateOf<String?>(null) }
    val settings = Settings.state
    val cfg = LocalConfiguration.current
    val dark = when (settings.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val seed = DroidPalette.seedOf(settings, dark)
    val secSeed = DroidPalette.secondarySeedOf(settings, dark)
    val colors = remember(seed, secSeed, dark) { DroidPalette.build(seed, dark, secSeed) }

    // 全局缩放 + 三档文字大小（忽略系统字体缩放）
    val baseDensity = LocalDensity.current
    val autoScale = when {
        cfg.smallestScreenWidthDp < 360 -> 0.88f
        cfg.smallestScreenWidthDp >= 600 -> 1.12f
        else -> 1f
    }
    val uiScale = (if (settings.uiScaleAuto) autoScale else settings.uiScale).coerceIn(0.6f, 1.5f)
    val fontMult = when (settings.textSize) { 0 -> 0.88f; 2 -> 1.15f; else -> 1f }

    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density * uiScale, fontMult)) {
        DroidTheme(colors) {
            FrameRateTicker(Settings.state.showFps || Settings.state.showStatusInfo)

            // 卡片渲染节流
            LaunchedEffect(settings.pureColorMode, settings.cardAlpha) {
                while (true) {
                    val s = Settings.state
                    CardPerf.alpha = if (s.pureColorMode) 1f else s.cardAlpha
                    delay(100)
                }
            }
            LaunchedEffect(settings.pureColorMode, settings.cardBlur) {
                while (true) {
                    val s = Settings.state
                    if (s.pureColorMode) {
                        CardPerf.blur = 0f
                        delay(500)
                    } else {
                        val fps = FpsMonitor.fps
                        val ms = when {
                            fps >= 50 -> 500
                            fps >= 35 -> 1000
                            else -> 2000
                        }
                        CardPerf.intervalMs = ms
                        CardPerf.blur = s.cardBlur
                        delay(ms.toLong())
                    }
                }
            }

            val bgBackdrop = rememberLayerBackdrop()
            val pageBackdrop = rememberLayerBackdrop()
            val dockBackdrop = rememberCombinedBackdrop(bgBackdrop, pageBackdrop)
            var tabIndex by rememberSaveable { mutableIntStateOf(0) }
            val tab = DockTab.entries[tabIndex.coerceIn(0, DockTab.entries.size - 1)]

            // 多后台终端会话
            val sessions = remember { mutableStateListOf<TerminalSession>() }
            var activeSession by remember { mutableStateOf<TerminalSession?>(null) }
            var floatingId by remember { mutableStateOf<String?>(null) }

            fun runningSessions(): List<TerminalSession> =
                sessions.filter { it.state == TerminalSession.State.RUNNING || it.state == TerminalSession.State.STARTING }

            fun orderedSessions(): List<TerminalSession> {
                val running = runningSessions()
                val rest = sessions.filter { !running.contains(it) }
                return running + rest
            }

            fun openContainer(c: Container, chroot: Boolean) {
                val existing = sessions.firstOrNull { it.container.id == c.id && it.state != TerminalSession.State.EXITED }
                if (existing != null) {
                    activeSession = existing
                    return
                }
                sessions.removeAll { it.container.id == c.id }
                val s = TerminalSession(
                    ctx = ctx.applicationContext,
                    container = c,
                    command = Runtime.defaultCommand(c),
                    useChroot = chroot
                )
                s.startAsync()
                sessions.add(s)
                activeSession = s
            }

            fun stopContainer(c: Container) {
                val s = sessions.firstOrNull { it.container.id == c.id } ?: return
                s.terminate()
                Logs.i("终端", "停止终端：${c.name}")
                sessions.remove(s)
                if (activeSession === s) activeSession = null
                if (floatingId == c.id) floatingId = null
            }

            fun toggleFloatingFor(c: Container) {
                val s = sessions.firstOrNull { it.container.id == c.id } ?: return
                // 0.2.0：悬浮窗只能打开正在运行/启动中的容器，已退出的会话不允许弹出悬浮窗
                if (s.state != TerminalSession.State.RUNNING && s.state != TerminalSession.State.STARTING) {
                    Logs.w("终端", "容器 ${c.name} 当前未运行，无法打开悬浮窗")
                    return
                }
                floatingId = if (floatingId == c.id) null else c.id
                if (floatingId != null && activeSession === s) activeSession = null
            }

            fun cycleFloating() {
                // 悬浮窗切换只在正在运行的容器之间循环
                val list = runningSessions()
                if (list.isEmpty()) { floatingId = null; return }
                val curIdx = list.indexOfFirst { it.container.id == floatingId }
                val next = list[(curIdx + 1).mod(list.size)]
                floatingId = next.container.id
            }

            val isLandscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE
            // 0.2.0：只有手机横屏才使用左侧导航栏；平板/折叠屏/大屏无论横竖都保持底部导航栏
            val isPhoneLandscape = isLandscape && cfg.smallestScreenWidthDp < 600
            val contentBottom = 6.dp
            val runningMap = sessions.associateBy { it.container.id }

            CompositionLocalProvider(LocalBackdrop provides bgBackdrop) {
                Box(Modifier.fillMaxSize()) {
                    // 背景层
                    Box(Modifier.fillMaxSize().layerBackdrop(bgBackdrop)) {
                        DroidBackground(colors, settings, Modifier.fillMaxSize())
                    }
                    // 页面内容层：底部统一使用较长隐形边界（不再叠加上短边界），无任何分界线
                    Box(Modifier.fillMaxSize().layerBackdrop(pageBackdrop)) {
                        Box(
                            if (isPhoneLandscape) Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                                .padding(start = 76.dp, bottom = 6.dp)
                                .clipToBounds()
                            else Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                                .padding(bottom = 84.dp)
                                .clipToBounds()
                        ) {
                            AnimatedContent(
                                targetState = tabIndex.coerceIn(0, DockTab.entries.size - 1),
                                transitionSpec = { Motion.pageIn() },
                                label = "mainTab",
                                modifier = Modifier.fillMaxSize()
                            ) { idx ->
                                when (idx) {
                                    DockTab.CONTAINERS.ordinal -> ContainersScreen(
                                        onOpen = { c, chroot -> openContainer(c, chroot) },
                                        onGoDistros = { tabIndex = DockTab.DISTROS.ordinal },
                                        bottomPadding = contentBottom,
                                        running = runningMap,
                                        onStop = { c -> stopContainer(c) },
                                        onFloat = { c -> toggleFloatingFor(c) }
                                    )
                                    DockTab.DESKTOP.ordinal -> DesktopScreen(bottomPadding = contentBottom)
                                    DockTab.DISTROS.ordinal -> DistrosScreen(
                                        onOpenTerminal = { c -> openContainer(c, false) },
                                        bottomPadding = contentBottom,
                                        onOpenDownloadSettings = {
                                            settingsPageRequest = "download"
                                            tabIndex = DockTab.SETTINGS.ordinal
                                        }
                                    )
                                    DockTab.SOFTWARE.ordinal -> SoftwareScreen(
                                        bottomPadding = contentBottom,
                                        running = runningMap
                                    )
                                    else -> SettingsScreen(
                                        bottomPadding = contentBottom,
                                        requestedPage = settingsPageRequest,
                                        onRequestConsumed = { settingsPageRequest = null }
                                    )
                                }
                            }
                        }
                    }

                    // 当前终端（全屏覆盖，带打开/关闭/切换动画）；返回只是进入后台，不结束会话
                    val cur = activeSession
                    AnimatedContent(
                        targetState = cur,
                        transitionSpec = {
                            // 0.2.0：容器卡片放大进入全屏终端；退出时反向缩回，非线性缓动且略放慢
                            (fadeIn(tween(280, easing = Motion.EmphasizedDecelerate)) + androidx.compose.animation.scaleIn(
                                initialScale = 0.84f, animationSpec = tween(440, easing = Motion.EmphasizedDecelerate)
                            )) togetherWith
                                (fadeOut(tween(240, easing = Motion.Emphasized)) + androidx.compose.animation.scaleOut(
                                    targetScale = 0.84f, animationSpec = tween(360, easing = Motion.Emphasized)
                                ))
                        },
                        label = "terminalOverlay",
                        modifier = Modifier.fillMaxSize()
                    ) { s ->
                        if (s != null) {
                            TerminalScreen(
                                session = s,
                                onClose = {
                                    Logs.i("终端", "终端进入后台：${s.container.name}")
                                    activeSession = null
                                },
                                onOpenSettings = {
                                    activeSession = null
                                    tabIndex = DockTab.SETTINGS.ordinal
                                },
                                onStop = { stopContainer(s.container) },
                                onSwitchPrev = {
                                    val list = orderedSessions()
                                    val i = list.indexOf(s)
                                    if (list.size > 1 && i >= 0) activeSession = list[(i - 1 + list.size) % list.size]
                                },
                                onSwitchNext = {
                                    val list = orderedSessions()
                                    val i = list.indexOf(s)
                                    if (list.size > 1 && i >= 0) activeSession = list[(i + 1) % list.size]
                                }
                            )
                        }
                    }
                    if (cur == null) {
                        // Dock：0.2.0 仅手机横屏使用左侧液态玻璃导航栏（无拖动滑块，仅选中）；其余全部底部导航
                        if (isPhoneLandscape) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .navigationBarsPadding()
                                    .padding(start = 10.dp)
                            ) {
                                DroidDock(dockBackdrop, vertical = true, selected = tab, compact = true, onSelect = { tabIndex = it.ordinal })
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                DroidDock(dockBackdrop, vertical = false, selected = tab, onSelect = { tabIndex = it.ordinal })
                            }
                        }
                        if (settings.showFps) {
                            FpsBadge(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 10.dp, end = 14.dp)
                            )
                        }
                    }

                    // 后台终端悬浮窗（当前页 + 悬浮窗可同时操作两个终端）
                    val fs = sessions.firstOrNull { it.container.id == floatingId }
                    if (fs != null && fs !== activeSession) {
                        FloatingTerminalWindow(
                            session = fs,
                            allSessions = runningSessions(),
                            onCycle = { cycleFloating() },
                            onFullScreen = {
                                // 0.2.0：回到全屏终端样式
                                floatingId = null
                                activeSession = fs
                            },
                            // 0.2.0：关闭按钮在左上角，只关闭悬浮窗，不结束后台终端会话
                            onClose = {
                                Logs.i("终端", "关闭悬浮窗（后台会话继续运行）：${fs.container.name}")
                                floatingId = null
                            }
                        )
                    } else if (floatingId != null && fs == null) {
                        floatingId = null
                    }

                    // 切到后台/悬浮窗后回主页时刷新列表大小等不影响
                    if (sessions.isEmpty() && floatingId != null) floatingId = null
                }
            }
        }
    }
}
