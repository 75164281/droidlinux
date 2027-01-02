package com.ymd.linux.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.ymd.linux.core.Store
import com.ymd.linux.term.TerminalSession
import com.ymd.linux.ui.theme.DroidPalette
import com.ymd.linux.ui.theme.DroidTheme
import com.ymd.linux.ui.theme.Motion
import com.ymd.linux.ui.theme.TerminalPalettes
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
    val uiScale = (if (settings.uiScaleAuto) autoScale else settings.uiScale).coerceIn(0.5f, 1.8f)
    val fontMult = when (settings.textSize) { 0 -> 0.88f; 2 -> 1.15f; else -> 1f }

    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density * uiScale, fontMult)) {
        DroidTheme(colors) {
            // 0.2.2：终端信息栏需要实时 FPS，帧率监测保持常开
            FrameRateTicker(true)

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

            /** 0.3.1：先只把容器跑起来（主页卡片随之展开显示内存/CPU/悬浮窗），不立刻进入全屏转场 */
            fun startContainer(c: Container, chroot: Boolean = false): TerminalSession {
                val existing = sessions.firstOrNull { it.container.id == c.id && it.state != TerminalSession.State.EXITED }
                if (existing != null) return existing
                sessions.removeAll { it.container.id == c.id }
                val s = TerminalSession(
                    ctx = ctx.applicationContext,
                    container = c,
                    command = Runtime.defaultCommand(c),
                    useChroot = chroot
                )
                s.startAsync()
                sessions.add(s)
                return s
            }

            fun openContainer(c: Container, chroot: Boolean) {
                val existing = sessions.firstOrNull { it.container.id == c.id && it.state != TerminalSession.State.EXITED }
                if (existing != null) {
                    activeSession = existing
                    return
                }
                val s = startContainer(c, chroot)
                activeSession = s
            }

            fun stopContainer(c: Container) {
                val s = sessions.firstOrNull { it.container.id == c.id } ?: return
                s.terminate()
                Logs.i("终端", "停止终端：${c.name}")
                sessions.remove(s)
                // 0.3.0：退出容器时重新计算一次容器占用并写缓存
                Store.recalcSizeAsync(c.id)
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

            // 0.2.2：终端卡片扩散转场状态
            var zoomSession by remember { mutableStateOf<TerminalSession?>(null) }
            var zoomOrigin by remember { mutableStateOf<Rect?>(null) }
            var zoomRadiusPx by remember { mutableStateOf(0f) }
            var zoomCardColor by remember { mutableStateOf(Color(0xFF101010)) }
            var zoomBorderColor by remember { mutableStateOf(Color.White) }
            var rootWindowPos by remember { mutableStateOf(Offset.Zero) }
            // 终端背景色：卡片扩散时底色从卡片色渐变到它
            val zoomTermBg = remember(settings.termPalette, settings.termCustomBg, settings.termCustomFg, settings.termCustomCursor, colors) {
                TerminalPalettes.resolve(settings, colors).bg
            }
            val zoomProgress = remember { Animatable(0f) }
            // 0.3.1 开屏：大 Logo 落位后主页面组件才依次浮上来
            var showSplash by remember { mutableStateOf(true) }
            var homeReady by remember { mutableStateOf(false) }
            var splashLanded by remember { mutableStateOf(false) }
            LaunchedEffect(homeReady) {
                if (homeReady) {
                    delay((1250 / settings.animSpeed.coerceIn(0.5f, 2f)).toLong())
                    splashLanded = false
                }
            }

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
                                // 0.3.1：页面切换不再整页缩放淡入，交给页面内组件依次浮上来
                                transitionSpec = {
                                    val sp = settings.animSpeed.coerceIn(0.5f, 2f)
                                    if (settings.pageAnimStyle == 1) {
                                        // 0.3.2 第 1 条：简单切换 —— 只做短淡入淡出，不播组件依次浮动
                                        fadeIn(tween((180 / sp).toInt().coerceAtLeast(60))) togetherWith
                                            fadeOut(tween((140 / sp).toInt().coerceAtLeast(60)))
                                    } else {
                                        ContentTransform(
                                            targetContentEnter = EnterTransition.None,
                                            initialContentExit = fadeOut(tween((130 / sp).toInt().coerceAtLeast(50), easing = Motion.Emphasized))
                                        )
                                    }
                                },
                                label = "mainTab",
                                modifier = Modifier.fillMaxSize()
                            ) { idx ->
                                val isHome = idx == DockTab.CONTAINERS.ordinal
                                StaggerHost(
                                    key = if (isHome) "home-$homeReady" else "tab-$idx",
                                    enabled = if (isHome) homeReady else true,
                                    itemCount = 22,
                                    stepMs = 55,
                                    itemMs = 420
                                ) {
                                    when (idx) {
                                        DockTab.CONTAINERS.ordinal -> ContainersScreen(
                                            onOpen = { c, chroot -> openContainer(c, chroot) },
                                            onGoDistros = { tabIndex = DockTab.DISTROS.ordinal },
                                            bottomPadding = contentBottom,
                                            running = runningMap,
                                            onStop = { c -> stopContainer(c) },
                                            onFloat = { c -> toggleFloatingFor(c) },
                                            onStart = { c -> startContainer(c) },
                                            logoLanded = splashLanded,
                                            directFadeOpen = settings.containerOpenStyle == 1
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
                    }

                    val cur = activeSession
                    // 0.2.2：终端转场 —— 点击卡片后，卡片带圆角从原位置扩散到屏幕四边，无缝全屏显示终端；
                    // 退出时反向缩回卡片。转场期间这一层拦截全部触摸，底层主界面按钮不会被误触。
                    // 0.3.0 第 3 条：进入先快后慢（Emphasized decelerate），退出先慢后快（Emphasized accelerate），
                    // 时长在 0.2.x（460 / 340ms）基础上整体放慢，让扩散变色过程看得更清楚
                    // 0.3.1 第 2 条：关闭越到后面越慢、不回弹（值先快降后慢落，使用减速曲线）
                    val animSp = settings.animSpeed.coerceIn(0.5f, 2f)
                    val fadeOpen = settings.containerOpenStyle == 1
                    // 0.3.2 第 2 条：进入/返回同速，约 0.48s（受全局动画速度缩放），跟手、干净利落
                    val zoomEnterMs = if (fadeOpen) (220 / animSp).toInt().coerceAtLeast(70)
                        else (480 / animSp).toInt().coerceAtLeast(160)
                    val zoomExitMs = if (fadeOpen) (200 / animSp).toInt().coerceAtLeast(70) else zoomEnterMs
                    LaunchedEffect(cur) {
                        if (cur != null) {
                            if (zoomSession == null) {
                                if (fadeOpen) {
                                    // 直接全屏淡入淡出：不需要卡片矩形起点的缩放壳
                                    zoomOrigin = null
                                    zoomRadiusPx = 0f
                                    zoomCardColor = zoomTermBg
                                    zoomBorderColor = colors.primary.copy(alpha = 0f)
                                } else {
                                    val info = EnterZoom.take()
                                    zoomOrigin = info?.rect
                                    zoomRadiusPx = info?.radiusPx ?: 0f
                                    zoomCardColor = info?.cardColor ?: zoomTermBg
                                    zoomBorderColor = info?.borderColor ?: colors.primary.copy(alpha = 0.62f)
                                }
                                zoomSession = cur
                                zoomProgress.snapTo(0f)
                                zoomProgress.animateTo(1f, tween(zoomEnterMs, easing = LinearEasing))
                            } else {
                                // 已在终端内切换会话（双指横滑 / 返回后台再打开）：直接切换内容，不重播放大
                                zoomSession = cur
                                if (zoomProgress.value < 0.999f) {
                                    zoomProgress.animateTo(
                                        1f,
                                        tween((if (fadeOpen) 160 else 260).coerceAtMost(260), easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        } else if (zoomSession != null) {
                            // 返回与进入同速，线性回放各阶段，不做加速收尾
                            zoomProgress.animateTo(0f, tween(zoomExitMs, easing = LinearEasing))
                            zoomSession = null
                        }
                    }
                    zoomSession?.let { zs ->
                        Box(
                            Modifier
                                .fillMaxSize()
                                .onGloballyPositioned { rootWindowPos = it.boundsInWindow().topLeft }
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) awaitPointerEvent(PointerEventPass.Initial)
                                    }
                                }
                        ) {
                            val overlayMod = if (fadeOpen) {
                                Modifier.fillMaxSize().background(zoomTermBg).graphicsLayer { alpha = zoomProgress.value }
                            } else {
                                Modifier.fillMaxSize().drawWithContent {
                                    val p = zoomProgress.value.coerceIn(0f, 1f)
                                    val w = size.width
                                    val h = size.height
                                    val base = zoomOrigin?.let { r ->
                                        Rect(
                                            left = (r.left - rootWindowPos.x).coerceIn(0f, w),
                                            top = (r.top - rootWindowPos.y).coerceIn(0f, h),
                                            right = (r.right - rootWindowPos.x).coerceIn(0f, w),
                                            bottom = (r.bottom - rootWindowPos.y).coerceIn(0f, h)
                                        )
                                    } ?: Rect(w * 0.16f, h * 0.22f, w * 0.84f, h * 0.78f)
                                    // 阶段 A（0~0.30）：矩形保持卡片大小，平滑过渡到终端背景色（不闪烁）
                                    val colorRaw = (p / 0.30f).coerceIn(0f, 1f)
                                    val colorT = colorRaw * colorRaw * (3f - 2f * colorRaw)
                                    // 阶段 B（0.30~0.82）：自然放大到全屏（先快后稳的减速缓动，跟手利落）
                                    val expandRaw = ((p - 0.30f) / 0.52f).coerceIn(0f, 1f)
                                    val expand = Motion.EmphasizedDecelerate.transform(expandRaw)
                                    val rect = Rect(
                                        base.left + (0f - base.left) * expand,
                                        base.top + (0f - base.top) * expand,
                                        base.right + (w - base.right) * expand,
                                        base.bottom + (h - base.bottom) * expand
                                    )
                                    val corner = (zoomRadiusPx * (1f - expand)).coerceAtLeast(0f)
                                    val path = Path().apply {
                                        addRoundRect(RoundRect(rect, CornerRadius(corner, corner)))
                                    }
                                    val surface = lerp(zoomCardColor, zoomTermBg, colorT)
                                    drawPath(path, surface)
                                    clipPath(path) {
                                        this@drawWithContent.drawContent()
                                    }
                                    val borderAlpha = (1f - ((expandRaw - 0.72f) / 0.28f)).coerceIn(0f, 1f)
                                    if (borderAlpha > 0.01f && expandRaw < 0.999f) {
                                        drawPath(
                                            path = path,
                                            color = zoomBorderColor.copy(alpha = zoomBorderColor.alpha * borderAlpha),
                                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }
                            }
                            Box(overlayMod) {
                                val innerMod = if (fadeOpen) Modifier.fillMaxSize() else Modifier.fillMaxSize().graphicsLayer {
                                    val p = zoomProgress.value.coerceIn(0f, 1f)
                                    val expandRaw = ((p - 0.30f) / 0.52f).coerceIn(0f, 1f)
                                    val expand = Motion.EmphasizedDecelerate.transform(expandRaw)
                                    val sc = 0.965f + 0.035f * expand
                                    scaleX = sc
                                    scaleY = sc
                                    // 放大过程中（0.36~0.74）终端内容逐渐浮现，0.74 后完全显示
                                    val ca = ((p - 0.36f) / 0.38f).coerceIn(0f, 1f)
                                    alpha = ca * ca * (3f - 2f * ca)
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                }
                                Box(innerMod) {
                                    key(zs) {
                                        TerminalScreen(
                                            session = zs,
                                            onClose = {
                                                Logs.i("终端", "终端进入后台：${zs.container.name}")
                                                activeSession = null
                                            },
                                            onOpenSettings = {
                                                activeSession = null
                                                tabIndex = DockTab.SETTINGS.ordinal
                                            },
                                            onStop = { stopContainer(zs.container) },
                                            onSwitchPrev = {
                                                val list = orderedSessions()
                                                val i = list.indexOf(zs)
                                                if (list.size > 1 && i >= 0) activeSession = list[(i - 1 + list.size) % list.size]
                                            },
                                            onSwitchNext = {
                                                val list = orderedSessions()
                                                val i = list.indexOf(zs)
                                                if (list.size > 1 && i >= 0) activeSession = list[(i + 1) % list.size]
                                            },
                                            enterProgress = { if (fadeOpen) 1f else zoomProgress.value }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (cur == null && zoomSession == null) {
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

                    // 0.3.1 第 1 条：开屏动画（大 Logo 弹出 → 整体缩小飞到左上角 → 页面组件依次浮上来）
                    if (showSplash) {
                        SplashOverlay(colors = colors, onFinished = {
                            showSplash = false
                            splashLanded = true
                            homeReady = true
                        })
                    }
                }
            }
        }
    }
}
