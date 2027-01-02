package com.ymd.linux.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.ymd.linux.ui.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.core.Container
import com.ymd.linux.core.Settings
import com.ymd.linux.core.Store
import com.ymd.linux.term.TerminalSession
import com.ymd.linux.ui.theme.Motion
import com.ymd.linux.ui.theme.LocalDroid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 主界面第 1 栏：容器列表。
 * 自研风格：连续曲率圆角卡片 + 主题色描边，点卡片进入全屏终端。
 */
@Composable
fun ContainersScreen(
    onOpen: (Container, Boolean) -> Unit,
    onGoDistros: () -> Unit,
    bottomPadding: Dp = 118.dp,
    modifier: Modifier = Modifier,
    running: Map<String, TerminalSession> = emptyMap(),
    onStop: (Container) -> Unit = {},
    onFloat: (Container) -> Unit = {},
    onStart: (Container) -> Unit = {},
    logoLanded: Boolean = false,
    directFadeOpen: Boolean = false
) {
    val colors = LocalDroid.current
    var containers by remember { mutableStateOf<List<Container>>(emptyList()) }
    var refresh by remember { mutableStateOf(0) }
    val sizes = remember { mutableStateMapOf<String, Long>() }
    var renameTarget by remember { mutableStateOf<Container?>(null) }
    var deleteTarget by remember { mutableStateOf<Container?>(null) }
    var menuTarget by remember { mutableStateOf<Container?>(null) }
    var stopConfirmId by remember { mutableStateOf<String?>(null) }
    var badgePlay by remember { mutableIntStateOf(0) }

    val sizeVersion = Store.sizeVersion
    LaunchedEffect(refresh, sizeVersion) {
        val list = withContext(Dispatchers.IO) { Store.list() }
        containers = list
        // 0.3.0：优先读缓存；只有从未计算过的新容器才在后台补算一次，不再每次进主页全量扫描
        val map = withContext(Dispatchers.IO) {
            val out = HashMap<String, Long>()
            for (it in list) {
                val cached = Store.cachedSize(it.id)
                if (cached != null) out[it.id] = cached
                else out[it.id] = Store.recalcSize(it.id)
            }
            out
        }
        sizes.clear()
        sizes.putAll(map)
    }

    val compactHeader = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val titleIndex = if (logoLanded) 0 else 1
    val subIndex = titleIndex + 1
    val contentIndex = subIndex + 1
    Box(modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            // 0.3.1：标题栏拆开做进入动画 —— 开屏飞来的徽标保持静止，标题 / 介绍 / 卡片依次浮上来
            val colorsHeader = colors
            Column(
                Modifier.fillMaxWidth().heightIn(min = if (compactHeader) 78.dp else 136.dp)
                    .padding(start = 4.dp, end = 76.dp, top = if (compactHeader) 14.dp else 56.dp, bottom = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedTerminalGlyphBadge(
                        size = 28.dp,
                        playKey = badgePlay,
                        autoStart = false,
                        onClick = { badgePlay++ },
                        modifier = if (logoLanded) Modifier else Modifier.staggerItem(0, rise = 18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    DText(
                        "DroidLinux", size = 30.sp, weight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        modifier = Modifier.staggerItem(titleIndex, rise = 22.dp)
                    )
                }
                Spacer(Modifier.height(if (compactHeader) 2.dp else 4.dp))
                Box(Modifier.height(if (compactHeader) 20.dp else 36.dp)) {
                    DText(
                        "随身 Linux 容器", size = 12.5.sp, color = colorsHeader.textDim,
                        maxLines = if (compactHeader) 1 else 2, lineHeight = 17.sp,
                        modifier = Modifier.staggerItem(subIndex, rise = 18.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 64.dp + bottomPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            if (containers.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().staggerItem(contentIndex, rise = 22.dp)) {
                        DEmptyState(
                            icon = Icons.Rounded.Terminal,
                            title = "还没有容器",
                            desc = "去「下载」挑一个 Linux 发行版，下载解压后就能在这里看到它。",
                            action = { DButton("去下载系统", onGoDistros) }
                        )
                    }
                }
            } else {
                itemsIndexed(containers, key = { _, c -> c.id }) { index, c ->
                    val rs = running[c.id]?.takeIf { it.state == TerminalSession.State.RUNNING || it.state == TerminalSession.State.STARTING }
                    Box(Modifier.fillMaxWidth().staggerItem(contentIndex + index, rise = 24.dp)) {
                        ContainerCard(
                            c = c,
                            sizeBytes = sizes[c.id] ?: -1L,
                            session = rs,
                            onStart = { onStart(c) },
                            onOpen = { onOpen(c, false) },
                            onStop = { onStop(c) },
                            onFloat = { onFloat(c) },
                            onMenu = { menuTarget = c },
                            directFadeOpen = directFadeOpen,
                            confirming = stopConfirmId == c.id,
                            onAskStop = { stopConfirmId = c.id },
                            onCancelStop = { if (stopConfirmId == c.id) stopConfirmId = null },
                            onConfirmStop = { stopConfirmId = null; onStop(c) }
                        )
                    }
                }
            }
                item { Spacer(Modifier.height(4.dp)) }
            }
        }
        // 新建按钮：屏幕水平居中、靠下（底部边界线之上），不挡标题栏
        DButton(
            text = "新建",
            onClick = onGoDistros,
            icon = Icons.Rounded.Add,
            height = 42.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .staggerItem(contentIndex + containers.size + 1, rise = 22.dp)
                .padding(bottom = bottomPadding + 2.dp)
        )
    }

    menuTarget?.let { target ->
        val showChroot = Settings.state.chrootExperimental
        DDialog(onDismiss = { menuTarget = null }, title = target.name) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuRow("进入终端", Icons.Rounded.Terminal) { menuTarget = null; onOpen(target, false) }
                if (running.containsKey(target.id)) {
                    MenuRow("停止运行", Icons.Rounded.Delete, danger = true) {
                        menuTarget = null
                        // 0.3.2 第 6 条：不弹窗，回到主页面卡片内淡入淡出确认
                        stopConfirmId = target.id
                    }
                }
                if (showChroot) {
                    MenuRow("用 chroot 启动（需 root）", Icons.Rounded.Terminal) { menuTarget = null; onOpen(target, true) }
                }
                MenuRow("重命名", Icons.Rounded.Edit) { menuTarget = null; renameTarget = target }
                MenuRow("删除", Icons.Rounded.Delete, danger = true) { menuTarget = null; deleteTarget = target }
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        DDialog(onDismiss = { renameTarget = null }, title = "重命名容器") {
            DTextField(value = text, onChange = { text = it }, placeholder = "容器名称")
            Spacer(Modifier.height(14.dp))
            DConfirmButtons("保存", onConfirm = {
                Store.rename(target, text)
                renameTarget = null
                refresh++
            }, onDismiss = { renameTarget = null }, confirmEnabled = text.isNotBlank())
        }
    }

    deleteTarget?.let { target ->
        DDialog(onDismiss = { deleteTarget = null }, title = "删除容器？") {
            DText("将永久删除「${target.name}」以及里面的所有文件，无法恢复。", size = 13.sp, color = colors.textDim)
            Spacer(Modifier.height(14.dp))
            DConfirmButtons("删除", onConfirm = {
                Store.delete(target)
                deleteTarget = null
                refresh++
            }, onDismiss = { deleteTarget = null }, danger = true)
        }
    }
}

@Composable
private fun MenuRow(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, danger: Boolean = false, onClick: () -> Unit) {
    val colors = LocalDroid.current
    val shape = squircle(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .glass(shape, colors.surface.copy(alpha = 0.6f), blurRadius = 12.dp, shadowRadius = 4.dp)
            .then(if (Settings.state.strokeEnabled) Modifier.border(1.dp, colors.outline, shape) else Modifier)
            .droidClick(onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DIcon(icon, tint = if (danger) colors.error else colors.primary, size = 20.dp)
        Spacer(Modifier.width(10.dp))
        DText(text, size = 14.sp, color = if (danger) colors.error else colors.text, weight = androidx.compose.ui.text.font.FontWeight.Medium)
    }
}

@Composable
private fun ContainerCard(
    c: Container,
    sizeBytes: Long,
    session: TerminalSession?,
    onStart: () -> Unit,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    onFloat: () -> Unit,
    onMenu: () -> Unit,
    directFadeOpen: Boolean,
    confirming: Boolean,
    onAskStop: () -> Unit,
    onCancelStop: () -> Unit,
    onConfirmStop: () -> Unit
) {
    val colors = LocalDroid.current
    val date = remember(c.createdAt) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(c.createdAt))
    }
    val running = session != null
    val animSpeed = Settings.state.animSpeed.coerceIn(0.5f, 2f)
    var stats by remember { mutableStateOf(0 to 0f) }
    LaunchedEffect(session) {
        while (session != null && (session.state == TerminalSession.State.RUNNING || session.state == TerminalSession.State.STARTING)) {
            stats = session.sampleStats()
            delay(1000)
        }
    }
    LaunchedEffect(running) {
        if (!running && confirming) onCancelStop()
    }
    // 0.2.2 / 0.2.3：记录卡片在窗口中的位置、圆角、底色与描边色，进入终端时作为「卡片边缘扩散到全屏」动画的起点
    val density = LocalDensity.current
    val cardTint = cardGlassTint().copy(alpha = 1f)
    var normalContentHeightPx by remember { mutableStateOf(0) }
    var cardRect by remember { mutableStateOf<Rect?>(null) }
    var opening by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun captureZoom() {
        cardRect?.let { r ->
            EnterZoom.remember(
                rect = r,
                radiusPx = with(density) { 24.dp.toPx() },
                cardColor = cardTint,
                borderColor = colors.primary.copy(alpha = 0.62f)
            )
        }
    }
    DCard(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { cardRect = it.boundsInWindow() }
            .animateContentSize(tween((220 / animSpeed).toInt().coerceAtLeast(70), easing = FastOutSlowInEasing)),
        onClick = if (confirming) null else {
            {
                if (!opening) {
                    opening = true
                    if (running) {
                        if (directFadeOpen) {
                            onOpen()
                        } else {
                            captureZoom()
                            onOpen()
                        }
                        opening = false
                    } else if (directFadeOpen) {
                        // 直接全屏淡入淡出模式：不等待卡片展开
                        onStart()
                        onOpen()
                        opening = false
                    } else {
                        // 先让卡片快速展开露出内存 / CPU / 悬浮窗等信息，再开始卡片扩散转场
                        onStart()
                        scope.launch {
                            delay((235 / animSpeed).toLong().coerceAtLeast(80))
                            captureZoom()
                            onOpen()
                            opening = false
                        }
                    }
                }
            }
        },
        contentPadding = PaddingValues(start = 14.dp, top = if (running) 14.dp else 12.dp, bottom = if (running) 14.dp else 12.dp, end = 4.dp)
    ) {
        Crossfade(
            targetState = confirming,
            animationSpec = tween((180 / animSpeed).toInt().coerceAtLeast(50)),
            label = "cardStopConfirm"
        ) { conf ->
            // 0.3.3 第 4 条：确认卡片与运行中卡片保持完全同宽同高，切换时只做淡入淡出
            val fixedHeight = if (conf && normalContentHeightPx > 0) with(density) { normalContentHeightPx.toDp() } else null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (fixedHeight != null) Modifier.height(fixedHeight)
                        else Modifier.onSizeChanged { if (!conf) normalContentHeightPx = it.height }
                    ),
                contentAlignment = if (conf) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (conf) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(46.dp).clip(squircle(15.dp)).background(colors.error.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) { DIcon(Icons.Rounded.Delete, tint = colors.error, size = 24.dp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                DText("停止运行？", size = 15.sp, weight = androidx.compose.ui.text.font.FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                DText(
                                    "将结束「${c.name}」的后台终端进程",
                                    size = 11.5.sp, color = colors.textDim, maxLines = 2
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth().padding(end = 10.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DChip("取消", selected = false, onClick = onCancelStop)
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier.clip(squircle(13.dp))
                                    .background(colors.primary)
                                    .droidClick(onConfirmStop)
                                    .padding(horizontal = 16.dp, vertical = 7.dp)
                            ) {
                                DText("停止", size = 12.5.sp, color = colors.onPrimary, weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DistroLogoBadge(c.distroId, size = if (running) 46.dp else 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    DText(
                                        c.name,
                                        size = if (running) 15.sp else 16.sp,
                                        weight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (running) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            Modifier.clip(squircle(8.dp)).background(colors.secondary.copy(alpha = 0.18f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            DText("运行中", size = 10.5.sp, color = colors.secondary, weight = androidx.compose.ui.text.font.FontWeight.Bold)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                DText(
                                    "${c.distroId} · ${c.pkg.uppercase()}",
                                    size = 12.sp, color = colors.textDim, maxLines = 1
                                )
                                DText(
                                    (if (sizeBytes >= 0) Store.fmtSize(sizeBytes) else "计算中…") + " · 创建于 $date",
                                    size = 11.sp, color = colors.textDim.copy(alpha = 0.7f), maxLines = 1
                                )
                            }
                            DIconButton(Icons.Rounded.MoreVert, onClick = onMenu, tint = colors.textDim, description = "更多")
                        }
                        if (running) {
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                DText("内存 ${stats.first} M", size = 11.5.sp, color = colors.textDim)
                                Spacer(Modifier.width(12.dp))
                                DText("CPU ${"%.0f".format(stats.second)}%", size = 11.5.sp, color = colors.textDim)
                                Spacer(Modifier.weight(1f))
                                DChip("悬浮窗", selected = false, onClick = onFloat)
                                Spacer(Modifier.width(6.dp))
                                DChip("停止", selected = true, onClick = onAskStop)
                            }
                        }
                    }
                }
            }
        }
    }
}
