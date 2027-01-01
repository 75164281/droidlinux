package com.ymd.linux.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.BuildConfig
import com.ymd.linux.core.AppSettings
import com.ymd.linux.core.Backup
import com.ymd.linux.core.Catalog
import com.ymd.linux.core.Container
import com.ymd.linux.core.Logs
import com.ymd.linux.core.Runtime
import com.ymd.linux.core.Settings
import com.ymd.linux.core.MirrorDefaults
import com.ymd.linux.core.SubprocessProbe
import com.ymd.linux.core.Updater
import com.ymd.linux.core.Store
import com.ymd.linux.core.ThemeFile
import com.ymd.linux.ui.theme.DroidPalette
import com.ymd.linux.ui.theme.Motion
import com.ymd.linux.ui.theme.LocalDroid
import com.ymd.linux.ui.theme.TerminalPalettes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 设置页（v0.0.4 自研风格）。
 * 规则：设置项只写简短标题，不写大段说明；只有「关于」页介绍作用、作者、版本、编译日期和开源信息。
 */
@Composable
fun SettingsScreen(
    bottomPadding: Dp = 118.dp,
    modifier: Modifier = Modifier,
    requestedPage: String? = null,
    onRequestConsumed: () -> Unit = {}
) {
    var page by rememberSaveable { mutableStateOf("root") }
    LaunchedEffect(requestedPage) {
        if (requestedPage != null) {
            page = requestedPage
            onRequestConsumed()
        }
    }
    BackHandler(enabled = page != "root") { page = "root" }

    Box(modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState != "root"
                if (forward) {
                    (slideInHorizontally(Motion.spatial()) { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally(Motion.spatial()) { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally(Motion.spatial()) { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally(Motion.spatial()) { it / 4 } + fadeOut())
                }
            },
            label = "settingsPage"
        ) { p ->
            when (p) {
                "appearance" -> AppearancePage(bottomPadding) { page = "root" }
                "keybar" -> TerminalPage(bottomPadding) { page = "root" }
                "terminal" -> TerminalPage(bottomPadding) { page = "root" }
                "download" -> DownloadSettingsPage(bottomPadding) { page = "root" }
                "adbshell" -> AdbShellPage(bottomPadding) { page = "root" }
                "storage" -> StoragePage(bottomPadding) { page = "root" }
                "backup" -> BackupPage(bottomPadding) { page = "root" }
                "advanced" -> AdvancedPage(bottomPadding) { page = "root" }
                "logs" -> LogsPage(bottomPadding) { page = "root" }
                "about" -> AboutPage(bottomPadding) { page = "root" }
                else -> SettingsRoot(bottomPadding) { page = it }
            }
        }
    }
}

@Composable
private fun SettingsRoot(bottomPadding: Dp, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp)) {
        DPageHeader("设置", "外观、终端、存储与应用信息")
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(4.dp)) {
                    NavRow(Icons.Rounded.Palette, "外观") { onOpen("appearance") }
                    NavRow(Icons.Rounded.Terminal, "终端与键盘") { onOpen("terminal") }
                    NavRow(Icons.Rounded.Download, "下载设置") { onOpen("download") }
                }
            }
            item {
                DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(4.dp)) {
                    NavRow(Icons.Rounded.Storage, "存储") { onOpen("storage") }
                    NavRow(Icons.Rounded.Backup, "备份与恢复") { onOpen("backup") }
                }
            }
            item {
                DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(4.dp)) {
                    NavRow(Icons.Rounded.Wifi, "ADB Shell") { onOpen("adbshell") }
                    NavRow(Icons.Rounded.Build, "高级") { onOpen("advanced") }
                    NavRow(Icons.Rounded.BugReport, "诊断日志") { onOpen("logs") }
                    NavRow(Icons.Rounded.Info, "关于") { onOpen("about") }
                }
            }
            item { Spacer(Modifier.height(bottomPadding)) }
        }
    }
}

@Composable
private fun NavRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    val colors = LocalDroid.current
    Row(
        Modifier.fillMaxWidth().droidClick(onClick).padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(squircle(12.dp)).background(colors.primary.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            DIcon(icon, tint = colors.primary, size = 20.dp)
        }
        Spacer(Modifier.width(12.dp))
        DText(title, size = 15.sp, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
        DIcon(Icons.Rounded.ChevronRight, tint = colors.textDim, size = 20.dp)
    }
}

@Composable
private fun BackHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 136.dp).padding(start = 16.dp, end = 96.dp, top = 56.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DIconButton(Icons.Rounded.ArrowBack, onClick = onBack, description = "返回")
        Spacer(Modifier.width(2.dp))
        Column {
            // 0.0.9：标题不再加粗（ExtraBold -> SemiBold），字号比 0.0.8 稍大一点
            DText(title, size = 30.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            // 描述区只预留两行小字空间
            Box(Modifier.height(36.dp)) {
                DText(subtitle, size = 12.5.sp, color = LocalDroid.current.textDim, maxLines = 2, lineHeight = 17.sp)
            }
        }
    }
}

/** 子页面通用骨架：统一间距的标题栏（标题 + 副标题）+ 可滚动内容，底部留足滚动余量 */
@Composable
private fun SubPage(
    title: String,
    subtitle: String,
    bottomPadding: Dp,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackHeader(title, subtitle, onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
            Spacer(Modifier.height(bottomPadding + 12.dp))
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column {
        DSectionTitle(title)
        DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            content()
        }
    }
}

@Composable
private fun SwitchLine(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        DText(title, size = 14.sp, modifier = Modifier.weight(1f))
        DSwitch(checked, onChange)
    }
}

// ============================ 外观 ============================

/** 圆角矩形分段滑动选择器（类 Dock 滑动但不用液态玻璃）：滑块边缘经过时文字实时变色 */
@Composable
private fun DSlideSelector(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalDroid.current
    val n = options.size.coerceAtLeast(1)
    var widthPx by remember { mutableStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var rawPos by remember { mutableFloatStateOf(selected.coerceIn(0, n - 1).toFloat()) }
    val animPos by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (dragging) rawPos else selected.coerceIn(0, n - 1).toFloat(),
        animationSpec = Motion.spatial(),
        label = "slideSelectorPos"
    )
    val shape = squircle(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(42.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .clip(shape)
            .background(colors.surfaceHigh.copy(alpha = 0.55f))
            .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, shape) else Modifier)
            .then(
                Modifier.pointerInput(n) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        dragging = true
                        rawPos = ((down.position.x / w) * n - 0.5f).coerceIn(0f, (n - 1).toFloat())
                        down.consume()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val dx = ch.position.x
                            rawPos = ((dx / w) * n - 0.5f).coerceIn(0f, (n - 1).toFloat())
                            ch.consume()
                        }
                        val idx = rawPos.roundToInt().coerceIn(0, n - 1)
                        dragging = false
                        onSelect(idx)
                    }
                }
            )
    ) {
        // 滑块（高亮圆角矩形）
        Box(
            Modifier
                .padding(3.dp)
                .fillMaxWidth(1f / n)
                .height(36.dp)
                .graphicsLayer { translationX = animPos * (widthPx / n) }
                .clip(squircle(13.dp))
                .background(colors.primary)
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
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
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearancePage(bottomPadding: Dp, onBack: () -> Unit) {
    val colors = LocalDroid.current
    val ctx = LocalContext.current
    val s = Settings.state
    var pick by remember { mutableStateOf<String?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(ThemeFile.exportJson().toByteArray(Charsets.UTF_8))
                } ?: error("无法写入")
            }.isSuccess
            Toast.makeText(ctx, if (ok) "主题已导出" else "导出失败", Toast.LENGTH_SHORT).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text == null) Toast.makeText(ctx, "无法读取文件", Toast.LENGTH_SHORT).show()
            else Toast.makeText(ctx, runCatching { ThemeFile.importJson(text) }.getOrElse { "导入失败：主题文件格式不正确" }, Toast.LENGTH_LONG).show()
        }
    }
    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            Settings.update { it.copy(bgMode = 3, bgWallpaper = uri.toString()) }
        }
    }
    var monetOpen by remember { mutableStateOf(false) }
    var dirOpen by remember { mutableStateOf(false) }
    var scaleCustom by remember { mutableStateOf(false) }

    val darkCur = when (s.themeId) { 1 -> s.theme2Dark; 2 -> s.customDark; else -> s.theme1Dark }
    val lightCur = when (s.themeId) { 1 -> s.theme2Light; 2 -> s.customLight; else -> s.theme1Light }
    val secDarkCur = when (s.themeId) { 1 -> s.theme2SecDark; 2 -> s.customSecDark; else -> s.theme1SecDark }
    val secLightCur = when (s.themeId) { 1 -> s.theme2SecLight; 2 -> s.customSecLight; else -> s.theme1SecLight }
    val stops = parseBgStops(s.bgStops).let {
        if (it.size >= 2) it else listOf(
            if (s.bgColor1 != 0) s.bgColor1 else colors.primary.toArgb(),
            if (s.bgColor2 != 0) s.bgColor2 else colors.bg.toArgb()
        )
    }
    fun updateStops(list: List<Int>) {
        Settings.update { it.copy(bgStops = list.joinToString(","), bgColor1 = list.firstOrNull() ?: 0, bgColor2 = list.lastOrNull() ?: 0) }
    }
    val scaleOptions = listOf("75%", "100%", "125%", "150%", "自动", "自定义")
    val scaleSelected = when {
        s.uiScaleAuto -> 4
        scaleCustom -> 5
        abs(s.uiScale - 0.75f) < 0.01f -> 0
        abs(s.uiScale - 1f) < 0.01f -> 1
        abs(s.uiScale - 1.25f) < 0.01f -> 2
        abs(s.uiScale - 1.5f) < 0.01f -> 3
        else -> 5
    }

    SubPage("外观", "主题、全局缩放、背景与卡片效果", bottomPadding, onBack) {
        Group("主题模式") {
            DSlideSelector(
                options = listOf("跟随系统", "浅色", "深色"),
                selected = s.themeMode,
                onSelect = { i -> Settings.update { it.copy(themeMode = i) } }
            )
        }
        Group("主题") {
            DSlideSelector(
                options = listOf("主题一", "主题二", "自定义"),
                selected = s.themeId,
                onSelect = { i -> Settings.update { it.copy(themeId = i) } }
            )
            Spacer(Modifier.height(10.dp))
            DText("强调色", size = 12.sp, color = colors.textDim, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorRow(
                    "深色强调色", Color(darkCur), Modifier.weight(1f),
                    onClick = { pick = when (s.themeId) { 1 -> "t2d"; 2 -> "cd"; else -> "t1d" } }
                )
                ColorRow(
                    "浅色强调色", Color(lightCur), Modifier.weight(1f),
                    onClick = { pick = when (s.themeId) { 1 -> "t2l"; 2 -> "cl"; else -> "t1l" } }
                )
            }
            Spacer(Modifier.height(8.dp))
            DText("辅助色（小按钮 / 底部导航点缀）", size = 12.sp, color = colors.textDim, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorRow(
                    "深色辅助色", Color(secDarkCur), Modifier.weight(1f),
                    onClick = { pick = when (s.themeId) { 1 -> "t2sd"; 2 -> "csd"; else -> "t1sd" } }
                )
                ColorRow(
                    "浅色辅助色", Color(secLightCur), Modifier.weight(1f),
                    onClick = { pick = when (s.themeId) { 1 -> "t2sl"; 2 -> "csl"; else -> "t1sl" } }
                )
            }
        }
        // 莫奈取色：页内纵向滚动小框，不再是 4 列大网格
        DCollapsible(
            title = "莫奈取色",
            subtitle = "${DroidPalette.MONET_PRESETS.size} 组预设 · 每组含强调色 + 对比辅助色（深浅各一套）",
            expanded = monetOpen,
            monet = true,
            onToggle = { monetOpen = !monetOpen }
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()).scrollIsolation(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (p in DroidPalette.MONET_PRESETS) {
                    val isCur = s.themeId == 2 && s.customDark == p.dark && s.customLight == p.light
                    Row(
                        Modifier.fillMaxWidth().clip(squircle(13.dp))
                            .background(if (isCur) colors.primary.copy(alpha = 0.16f) else colors.surfaceHigh.copy(alpha = 0.45f))
                            .droidClick {
                                Settings.update {
                                    it.copy(
                                        customDark = p.dark, customLight = p.light,
                                        customSecDark = p.secDark, customSecLight = p.secLight,
                                        themeId = 2
                                    )
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(Modifier.width(86.dp).height(24.dp).clip(squircle(7.dp))) {
                            Box(Modifier.weight(1f).height(24.dp).background(Color(p.dark)))
                            Box(Modifier.weight(1f).height(24.dp).background(Color(p.light)))
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            DText(p.name, size = 12.5.sp, weight = FontWeight.SemiBold)
                            DText("辅助色", size = 9.5.sp, color = colors.textDim)
                        }
                        Row(Modifier.width(64.dp).height(20.dp).clip(squircle(6.dp))) {
                            Box(Modifier.weight(1f).height(20.dp).background(Color(p.secDark)))
                            Box(Modifier.weight(1f).height(20.dp).background(Color(p.secLight)))
                        }
                        if (isCur) {
                            Spacer(Modifier.width(6.dp))
                            DText("当前", size = 10.sp, color = colors.primary, weight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Group("主题文件") {
            DSegmentedActions(
                actions = listOf(
                    "导出主题" to { exporter.launch("DroidLinux-theme.json") },
                    "导入主题" to { importer.launch(arrayOf("*/*")) }
                )
            )
        }
        // 全局缩放与文字大小（第 4 项）
        Group("全局缩放与文字") {
            DSlideSelector(
                options = scaleOptions,
                selected = scaleSelected,
                onSelect = { i ->
                    scaleCustom = i == 5
                    when (i) {
                        0 -> Settings.update { it.copy(uiScale = 0.75f, uiScaleAuto = false) }
                        1 -> Settings.update { it.copy(uiScale = 1f, uiScaleAuto = false) }
                        2 -> Settings.update { it.copy(uiScale = 1.25f, uiScaleAuto = false) }
                        3 -> Settings.update { it.copy(uiScale = 1.5f, uiScaleAuto = false) }
                        4 -> Settings.update { it.copy(uiScaleAuto = true) }
                        5 -> Settings.update { it.copy(uiScaleAuto = false) }
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DText("自定义", size = 12.5.sp, modifier = Modifier.width(52.dp))
                DSlider(
                    value = s.uiScale,
                    onChange = { v ->
                        scaleCustom = true
                        Settings.update { it.copy(uiScale = ((v * 100).roundToInt() / 100f).coerceIn(0.6f, 2f), uiScaleAuto = false) }
                    },
                    range = 0.6f..2f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                DText("${(s.uiScale * 100).roundToInt()}%", size = 12.sp, color = colors.primary, modifier = Modifier.width(42.dp))
            }
            Spacer(Modifier.height(6.dp))
            DText("应用内文字大小（不跟随系统字体）", size = 12.sp, color = colors.textDim, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            DSlideSelector(
                options = listOf("小", "标准", "大"),
                selected = s.textSize.coerceIn(0, 2),
                onSelect = { i -> Settings.update { it.copy(textSize = i) } }
            )
        }
        Group("背景") {
            DSlideSelector(
                options = listOf("纯色", "主题渐变", "自定义", "壁纸"),
                selected = s.bgMode,
                onSelect = { i -> Settings.update { it.copy(bgMode = i) } }
            )
            if (s.bgMode == 3) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DButton("选择壁纸", onClick = { wallpaperPicker.launch(arrayOf("image/*")) }, primary = false, modifier = Modifier.weight(1f))
                    if (s.bgWallpaper.isNotBlank()) {
                        DButton("清除", onClick = { Settings.update { it.copy(bgWallpaper = "") } }, primary = false, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText("调色", size = 13.sp, modifier = Modifier.width(48.dp))
                    DSlider(s.bgWallpaperDim, { v -> Settings.update { it.copy(bgWallpaperDim = v) } }, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText("模糊", size = 13.sp, modifier = Modifier.width(48.dp))
                    DSlider(s.bgWallpaperBlur.toFloat(), { v -> Settings.update { it.copy(bgWallpaperBlur = v.toInt()) } }, range = 0f..40f, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    DText("${s.bgWallpaperBlur}", size = 12.sp, color = colors.primary, modifier = Modifier.width(24.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText("透明", size = 13.sp, modifier = Modifier.width(48.dp))
                    DSlider(s.bgWallpaperAlpha, { v -> Settings.update { it.copy(bgWallpaperAlpha = v) } }, range = 0.2f..1f, modifier = Modifier.weight(1f))
                }
            }
            if (s.bgMode == 2) {
                Spacer(Modifier.height(12.dp))
                // 渐变方向抽屉：8 方向 + 动态渐变
                DCard(
                    onClick = { dirOpen = !dirOpen },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp),
                    radius = 14.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DText("渐变方向", size = 13.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        DText(GRAD_DIR_LABELS.getOrElse(s.bgGradDir.coerceIn(0, 8)) { "动态渐变" }, size = 12.sp, color = colors.primary)
                        Spacer(Modifier.width(4.dp))
                        DText(if (dirOpen) "▴" else "▾", size = 12.sp, color = colors.textDim)
                    }
                }
                if (dirOpen) {
                    Spacer(Modifier.height(6.dp))
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 210.dp).verticalScroll(rememberScrollState()).scrollIsolation(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for ((idx, label) in GRAD_DIR_LABELS.withIndex()) {
                            val sel = s.bgGradDir.coerceIn(0, 8) == idx
                            Row(
                                Modifier.fillMaxWidth().clip(squircle(12.dp))
                                    .background(if (sel) colors.primary.copy(alpha = 0.16f) else colors.surfaceHigh.copy(alpha = 0.45f))
                                    .droidClick { Settings.update { it.copy(bgGradDir = idx) }; dirOpen = false }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DText(label, size = 12.5.sp, weight = if (sel) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                                if (sel) DText("当前", size = 10.5.sp, color = colors.primary, weight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                DText("渐变颜色 · ${stops.size} 个色标（2–8 个）", size = 12.sp, color = colors.textDim, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                stops.forEachIndexed { i, c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DCard(onClick = { pick = "bgStop$i" }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(10.dp), radius = 14.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(24.dp).clip(squircle(8.dp)).background(Color(c)))
                                Spacer(Modifier.width(8.dp))
                                DText("色标 ${i + 1}", size = 13.sp)
                            }
                        }
                        if (stops.size > 2) {
                            Spacer(Modifier.width(6.dp))
                            DIconButton(Icons.Rounded.Close, onClick = { updateStops(stops.filterIndexed { idx, _ -> idx != i }) }, tint = colors.textDim, description = "删除色标", size = 36.dp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                if (stops.size < 8) {
                    DButton("添加颜色", onClick = { updateStops(stops + stops.last()) }, primary = false, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), height = 40.dp)
                }
            }
        }
        CardSettingsGroup(s) { pick = "card" }
        Group("界面") {
            SwitchLine("主题色描边", s.strokeEnabled) { v -> Settings.update { it.copy(strokeEnabled = v) } }
            SwitchLine("显示帧率", s.showFps) { v -> Settings.update { it.copy(showFps = v) } }
        }
    }

    pick?.let { key ->
        val cur = when {
            key == "t1d" -> s.theme1Dark; key == "t1l" -> s.theme1Light
            key == "t2d" -> s.theme2Dark; key == "t2l" -> s.theme2Light
            key == "cd" -> s.customDark; key == "cl" -> s.customLight
            key == "t1sd" -> s.theme1SecDark; key == "t1sl" -> s.theme1SecLight
            key == "t2sd" -> s.theme2SecDark; key == "t2sl" -> s.theme2SecLight
            key == "csd" -> s.customSecDark; key == "csl" -> s.customSecLight
            key == "bg1" -> if (s.bgColor1 != 0) s.bgColor1 else colors.primary.toArgb()
            key == "bg2" -> if (s.bgColor2 != 0) s.bgColor2 else colors.bg.toArgb()
            key.startsWith("bgStop") -> {
                val idx = key.removePrefix("bgStop").toIntOrNull() ?: 0
                stops.getOrNull(idx) ?: colors.primary.toArgb()
            }
            else -> if (s.cardColor != 0) s.cardColor else colors.primary.toArgb()
        }
        ColorPickerDialog("选择颜色", cur, onDismiss = { pick = null }) { c ->
            Settings.update {
                when {
                    key == "t1d" -> it.copy(theme1Dark = c); key == "t1l" -> it.copy(theme1Light = c)
                    key == "t2d" -> it.copy(theme2Dark = c); key == "t2l" -> it.copy(theme2Light = c)
                    key == "cd" -> it.copy(customDark = c); key == "cl" -> it.copy(customLight = c)
                    key == "t1sd" -> it.copy(theme1SecDark = c); key == "t1sl" -> it.copy(theme1SecLight = c)
                    key == "t2sd" -> it.copy(theme2SecDark = c); key == "t2sl" -> it.copy(theme2SecLight = c)
                    key == "csd" -> it.copy(customSecDark = c); key == "csl" -> it.copy(customSecLight = c)
                    key == "bg1" -> it.copy(bgColor1 = c, bgStops = "")
                    key == "bg2" -> it.copy(bgColor2 = c, bgStops = "")
                    key.startsWith("bgStop") -> {
                        val idx = key.removePrefix("bgStop").toIntOrNull() ?: 0
                        val base = parseBgStops(it.bgStops).let { l -> if (l.size >= 2) l else stops }
                        val next = base.toMutableList().also { l -> if (idx in l.indices) l[idx] = c }
                        it.copy(bgStops = next.joinToString(","), bgColor1 = next.first(), bgColor2 = next.last())
                    }
                    else -> it.copy(cardColor = c, cardFollowTheme = false)
                }
            }
            pick = null
        }
    }
}

@Composable
private fun CardSettingsGroup(s: AppSettings, onPickCard: () -> Unit) {
    val colors = LocalDroid.current
    Group("卡片") {
        SwitchLine("纯色模式（关闭全部透明与磨砂计算）", s.pureColorMode) { v -> Settings.update { it.copy(pureColorMode = v) } }
        Spacer(Modifier.height(4.dp))
        DText("透明度每 0.1s 结算一次；磨砂按性能自动选择 0.5 / 1 / 2s 节流刷新", size = 10.5.sp, color = colors.textDim)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DText("透明度", size = 13.sp, modifier = Modifier.width(48.dp))
            DSlider(
                value = s.cardAlpha,
                onChange = { v -> Settings.update { it.copy(cardAlpha = v) } },
                range = 0.15f..1f,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            DText("${(s.cardAlpha * 100).toInt()}%", size = 12.sp, color = colors.primary, modifier = Modifier.width(38.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            DText("磨砂度", size = 13.sp, modifier = Modifier.width(48.dp))
            DSlider(
                value = s.cardBlur,
                onChange = { v -> Settings.update { it.copy(cardBlur = v) } },
                range = 0f..40f,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            DText("${s.cardBlur.toInt()}", size = 12.sp, color = colors.primary, modifier = Modifier.width(38.dp))
        }
        SwitchLine("跟随主题色", s.cardFollowTheme) { v -> Settings.update { it.copy(cardFollowTheme = v) } }
        Spacer(Modifier.height(4.dp))
        DText("卡片外观默认关闭透明和磨砂；打开纯色模式后以上滑块不参与计算。", size = 10.5.sp, color = colors.textDim)
        Spacer(Modifier.height(4.dp))
        val effectiveCardColor = when {
            s.cardColor != 0 -> Color(s.cardColor)
            s.cardFollowTheme -> colors.primary
            else -> if (colors.dark) Color(0xFF090909) else Color.White
        }
        ColorRow(
            if (s.cardFollowTheme && s.cardColor == 0) "卡片颜色 · 跟随主题" else "卡片颜色",
            effectiveCardColor,
            Modifier.fillMaxWidth(),
            onClick = onPickCard
        )
        if (s.cardColor != 0) {
            Spacer(Modifier.height(6.dp))
            DButton(
                "恢复自动颜色",
                onClick = { Settings.update { it.copy(cardColor = 0) } },
                primary = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ============================ 终端 ============================

@Composable
private fun TerminalPage(bottomPadding: Dp, onBack: () -> Unit) {
    SubPage("终端与键盘", "终端配色、历史与按键栏", bottomPadding, onBack) {
        TerminalSettingsUnified(scale = 1f)
    }
}

@Composable
private fun ColorRow(name: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    DCard(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(8.dp), radius = 14.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(24.dp).clip(squircle(9.dp)).background(color))
            Spacer(Modifier.height(4.dp))
            DText(name, size = 11.sp)
        }
    }
}

// ============================ 存储 ============================

@Composable
private fun StoragePage(bottomPadding: Dp, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    var containers by remember { mutableStateOf<List<Container>>(emptyList()) }
    var total by remember { mutableStateOf(0L) }
    var downloads by remember { mutableStateOf(0L) }
    var shared by remember { mutableStateOf(0L) }
    var refresh by remember { mutableIntStateOf(0) }
    var deleteTarget by remember { mutableStateOf<Container?>(null) }
    var logCount by remember { mutableStateOf(0) }
    var exportSize by remember { mutableStateOf(0L) }

    LaunchedEffect(refresh) {
        val data = withContext(Dispatchers.IO) {
            runCatching {
                val list = Store.list()
                val tot = list.sumOf { Store.dirSize(Store.dir(it)) }
                val dl = Store.dirSize(File(ctx.filesDir, "downloads"))
                val sh = Store.dirSize(Runtime.sharedDir(ctx))
                val ex = Store.dirSize(com.ymd.linux.core.Exports.exportDir(ctx))
                Triple(list, tot, Triple(dl, sh, ex))
            }.getOrNull()
        }
        if (data != null) {
            containers = data.first
            total = data.second
            downloads = data.third.first
            shared = data.third.second
            exportSize = data.third.third
            logCount = Logs.entries.size
        }
    }

    SubPage("存储", "容器、下载缓存、日志与共享目录", bottomPadding, onBack) {
        DCard(modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth()) {
                Stat("容器", Store.fmtSize(total), Modifier.weight(1f))
                Stat("下载缓存", Store.fmtSize(downloads), Modifier.weight(1f))
                Stat("共享目录", Store.fmtSize(shared), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("应用日志", "$logCount 条", Modifier.weight(1f))
                Stat("日志文件缓存", Store.fmtSize(exportSize), Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DButton("清理下载缓存", onClick = {
                File(ctx.filesDir, "downloads").listFiles()?.forEach { it.deleteRecursively() }
                refresh++
            }, primary = false, modifier = Modifier.weight(1f))
            DButton("清理日志", onClick = {
                Logs.clear()
                logCount = 0
                File(ctx.filesDir, "logs").deleteRecursively()
                refresh++
            }, primary = false, modifier = Modifier.weight(1f))
        }
        DSectionTitle("容器")
        if (containers.isEmpty()) DText("暂无容器", size = 13.sp, color = colors.textDim)
        for (c in containers) {
            DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        DText(c.name, size = 14.sp, weight = FontWeight.SemiBold)
                        DText(c.distroId, size = 11.sp, color = colors.textDim)
                    }
                    DIconButton(Icons.Rounded.Delete, onClick = { deleteTarget = c }, tint = colors.error, description = "删除")
                }
            }
        }
    }
    deleteTarget?.let { target ->
        DDialog(onDismiss = { deleteTarget = null }, title = "删除容器？") {
            DText("将永久删除「${target.name}」以及里面的所有文件。", size = 13.sp, color = colors.textDim)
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
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalDroid.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        DText(value, size = 16.sp, weight = FontWeight.Bold, color = colors.primary)
        Spacer(Modifier.height(2.dp))
        DText(label, size = 11.sp, color = colors.textDim)
    }
}

// ============================ 备份 ============================

@Composable
private fun BackupPage(bottomPadding: Dp, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    var containers by remember { mutableStateOf<List<Container>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    val settingsImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val msg = Backup.import(ctx, uri)
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
        }
    }
    val containerImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val msg = Backup.importContainer(ctx, uri)
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            refresh++
        }
    }
    LaunchedEffect(refresh) {
        containers = withContext(Dispatchers.IO) { Store.list() }
    }
    SubPage("备份与恢复", "单个容器完整导出/导入、设置备份、日志与终端历史", bottomPadding, onBack) {
        Group("设置备份") {
            DButton("导出设置备份（JSON）", onClick = {
                val name = Backup.export(ctx)
                Toast.makeText(ctx, "已导出到 Download/DroidLinux/backup/$name", Toast.LENGTH_LONG).show()
            }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            DButton("导入设置备份", onClick = { settingsImporter.launch(arrayOf("*/*")) }, primary = false, modifier = Modifier.fillMaxWidth())
        }
        Group("容器完整备份") {
            DText("导出整个容器（含系统与全部文件）为独立 tar.gz，可随时导入恢复为新容器。", size = 11.5.sp, color = colors.textDim)
            Spacer(Modifier.height(8.dp))
            if (containers.isEmpty()) DText("暂无容器", size = 12.5.sp, color = colors.textDim)
            for (c in containers) {
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        DText(c.name, size = 13.5.sp, weight = FontWeight.SemiBold)
                        DText("${c.distroId} · ${Store.fmtSize(Store.dirSize(Store.dir(c)))}", size = 10.5.sp, color = colors.textDim)
                    }
                    DButton("导出容器", onClick = {
                        val name = Backup.exportContainer(ctx, c)
                        Toast.makeText(ctx, "已导出到 Download/DroidLinux/backup/$name", Toast.LENGTH_LONG).show()
                    }, primary = false, height = 36.dp)
                }
            }
            Spacer(Modifier.height(8.dp))
            DButton("导入容器备份（tar.gz）", onClick = { containerImporter.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth())
        }
        Group("其他导出") {
            DButton("导出诊断日志", onClick = {
                val name = Backup.exportLogs(ctx)
                Toast.makeText(ctx, "已导出到 Download/DroidLinux/log/$name", Toast.LENGTH_LONG).show()
            }, primary = false, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            DButton("导出终端历史", onClick = {
                val name = Backup.exportTerminalHistory(ctx)
                Toast.makeText(ctx, "已导出到 Download/DroidLinux/terminal_history/$name", Toast.LENGTH_LONG).show()
            }, primary = false, modifier = Modifier.fillMaxWidth())
        }
        DText("所有导出统一保存在手机 Download/DroidLinux/ 下：log/、terminal_history/、backup/。", size = 11.5.sp, color = colors.textDim)
    }
}

// ============================ 下载设置 ============================

@Composable
private fun DownloadSettingsPage(bottomPadding: Dp, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    val s = Settings.state
    var editOpen by remember { mutableStateOf(false) }
    var editList by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var editValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val status = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val testing = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val scope = rememberCoroutineScope()

    fun loadEdit() {
        val list = runCatching { Catalog.distros(ctx) }.getOrDefault(emptyList())
            .filter { !it.more }
            .map { it.id to it.name }
        editList = list
        editValues = list.associate { (id, _) -> id to Settings.mirror(id) }
        status.clear()
        testing.clear()
    }

    SubPage("下载设置", "镜像站总开关、编辑镜像站、断点续传、自动校验与确认导入", bottomPadding, onBack) {
        Group("镜像站") {
            SwitchLine("使用镜像站（默认开启）", s.useMirror) { v -> Settings.update { it.copy(useMirror = v) } }
            Spacer(Modifier.height(4.dp))
            DText(
                if (s.useMirror) "已开启：下载主页推荐系统时默认使用镜像站加速；没有镜像站配置的系统自动走原版源。"
                else "已关闭：全部使用官方原版下载源（原本没有镜像站的系统不受影响）。",
                size = 11.5.sp, color = colors.textDim
            )
            Spacer(Modifier.height(10.dp))
            DButton(
                "编辑镜像站",
                onClick = { loadEdit(); editOpen = true },
                icon = Icons.Rounded.Edit,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
                height = 42.dp
            )
            Spacer(Modifier.height(6.dp))
            DText("主要针对下载主页推荐系统；已内置可用公共镜像站默认值，可自行修改。", size = 11.sp, color = colors.textDim)
        }
        Group("下载行为") {
            SwitchLine("自动校验（下载完成后计算 SHA-256 并校验）", s.autoVerify) { v -> Settings.update { it.copy(autoVerify = v) } }
            SwitchLine("下载完先确认再导入", s.confirmImport) { v -> Settings.update { it.copy(confirmImport = v) } }
            DText("下载支持断点续传与断线自动重连，不设固定超时上限；关闭确认后会直接导入。", size = 11.sp, color = colors.textDim)
        }
    }

    if (editOpen) {
        DDialog(onDismiss = { editOpen = false }, title = "编辑镜像站") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DText("只列出主页推荐系统；留空表示使用内置默认镜像站。所有地址只接受 http(s):// 开头的完整根地址。", size = 11.sp, color = colors.textDim)
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()).scrollIsolation(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for ((id, name) in editList) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DText(name, size = 12.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                val st = status[id]
                                if (!st.isNullOrBlank()) {
                                    DText(st, size = 10.sp, color = if (st == "连接成功") colors.primary else colors.error)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DTextField(
                                    value = editValues[id] ?: "",
                                    onChange = { editValues = editValues + (id to it); status.remove(id) },
                                    placeholder = MirrorDefaults.mirrorFor(id).ifBlank { "https://mirror.example.com/" },
                                    modifier = Modifier.weight(1f)
                                )
                                DChip(if (testing[id] == true) "测试中" else "测试", selected = false, onClick = {
                                    val m = (editValues[id] ?: "").trim().trimEnd('/')
                                    if (m.isBlank() || !m.startsWith("http")) { status[id] = "地址无效"; return@DChip }
                                    if (testing[id] == true) return@DChip
                                    testing[id] = true
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val c = (java.net.URL(m).openConnection() as java.net.HttpURLConnection)
                                                c.connectTimeout = 8000; c.readTimeout = 10000
                                                c.requestMethod = "HEAD"
                                                c.setRequestProperty("User-Agent", "DroidLinux/0.0.9 (Android)")
                                                val code = c.responseCode
                                                c.disconnect()
                                                code in 200..399
                                            }.getOrDefault(false)
                                        }
                                        testing[id] = false
                                        status[id] = if (ok) "连接成功" else "连接失败"
                                    }
                                })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                DChip("恢复默认值", selected = false, onClick = {
                    editValues = editList.associate { (id, _) -> id to MirrorDefaults.mirrorFor(id) }
                    status.clear()
                })
                DConfirmButtons("保存镜像站", onConfirm = {
                        for ((id, _) in editList) {
                            val v = (editValues[id] ?: "").trim()
                            if (v.isNotEmpty() && !v.startsWith("http://") && !v.startsWith("https://")) {
                                Toast.makeText(ctx, "${editList.firstOrNull { it.first == id }?.second ?: id} 地址格式不正确", Toast.LENGTH_SHORT).show()
                                return@DConfirmButtons
                            }
                            Settings.putMirror(id, v)
                        }
                        editOpen = false
                        Toast.makeText(ctx, "镜像站已保存", Toast.LENGTH_SHORT).show()
                }, onDismiss = { editOpen = false })
            }
        }
    }
}

// ============================ ADB Shell ============================

private fun shellExec(cmd: Array<String>, timeoutSec: Long = 12): String {
    return try {
        val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        val out = StringBuilder()
        val reader = Thread {
            runCatching { p.inputStream.bufferedReader().use { r -> out.append(r.readText()) } }
        }.apply { isDaemon = true; start() }
        val finished = p.waitFor(timeoutSec, java.util.concurrent.TimeUnit.SECONDS)
        if (!finished) { p.destroy(); return "执行超时（${timeoutSec}s）" }
        reader.join(800)
        out.toString().trim().ifBlank { "（无输出）" }
    } catch (t: Throwable) {
        "执行失败：${t.message}"
    }
}

@Composable
private fun AdbShellPage(bottomPadding: Dp, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    val scope = rememberCoroutineScope()
    var shizukuInstalled by remember { mutableStateOf(false) }
    var wirelessStatus by remember { mutableStateOf("未连接") }
    var shizukuStatus by remember { mutableStateOf("未连接") }
    var subprocessStatus by remember { mutableStateOf("正在本机实测子进程限制…") }
    var subprocessDetail by remember { mutableStateOf("") }
    var probing by remember { mutableStateOf(false) }
    var showWireless by remember { mutableStateOf(false) }
    var host by remember { mutableStateOf("192.168.1.100:5555") }
    var pairCode by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        shizukuInstalled = runCatching {
            ctx.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
        if (shizukuInstalled) shizukuStatus = "已安装，未授权（需在 Shizuku 中授权本应用）"
        probing = true
        val res = withContext(Dispatchers.IO) { runCatching { SubprocessProbe.probe(ctx) }.getOrNull() }
        probing = false
        if (res != null) {
            subprocessStatus = res.summary
            subprocessDetail = res.detail
        } else {
            subprocessStatus = "本机实测失败，请重试"
            subprocessDetail = ""
        }
    }

    SubPage("ADB Shell", "连接无线调试 / Shizuku、子进程设置与临时命令终端", bottomPadding, onBack) {
        Group("连接方式") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DButton("连接无线调试", onClick = { showWireless = true }, icon = Icons.Rounded.Wifi, modifier = Modifier.weight(1f))
                DButton("连接 Shizuku", onClick = {
                    if (!shizukuInstalled) {
                        shizukuStatus = "未安装 Shizuku"
                        Toast.makeText(ctx, "未检测到 Shizuku，请先安装 Shizuku", Toast.LENGTH_LONG).show()
                    } else {
                        shizukuStatus = "已检测到 Shizuku（Binder 授权需在 Shizuku 应用中确认）"
                    }
                }, primary = false, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            DText("无线调试：$wirelessStatus", size = 12.sp, color = colors.textDim)
            DText("Shizuku：$shizukuStatus", size = 12.sp, color = colors.textDim)
        }
        Group("子进程设置") {
            DText("当前状态（本机新建几十个真实子进程后观察存活结果）", size = 12.sp, color = colors.textDim)
            Spacer(Modifier.height(4.dp))
            DText(if (probing) "正在本机实测，约等待 10 秒观察子进程是否被系统杀掉…" else subprocessStatus, size = 13.sp, color = colors.text, weight = FontWeight.SemiBold)
            if (subprocessDetail.isNotBlank() && !probing) {
                Spacer(Modifier.height(4.dp))
                DText(subprocessDetail, size = 11.sp, color = colors.textDim, lineHeight = 16.sp)
            }
            Spacer(Modifier.height(6.dp))
            DButton("重新实测", onClick = {
                if (probing) return@DButton
                scope.launch {
                    probing = true
                    subprocessStatus = "正在本机实测子进程限制…"
                    val res = withContext(Dispatchers.IO) { runCatching { SubprocessProbe.probe(ctx) }.getOrNull() }
                    probing = false
                    if (res != null) { subprocessStatus = res.summary; subprocessDetail = res.detail }
                    else subprocessStatus = "本机实测失败，请重试"
                }
            }, primary = false, height = 38.dp, enabled = !probing)
            Spacer(Modifier.height(10.dp))
            DText("方案一 · Android 14+（开发者选项）", size = 13.sp, weight = FontWeight.Bold, color = colors.primary)
            DText("进入「设置 → 开发者选项」，开启无线调试后，在“后台检查/子进程限制”相关选项中允许本应用后台运行；或执行下方命令解除 phantom 进程限制：", size = 11.5.sp, color = colors.textDim)
            Spacer(Modifier.height(4.dp))
            DText("adb shell device_config put activity_manager max_phantom_processes 2147483647\nadb shell settings put global settings_enable_monitor_phantom_procs false", size = 10.5.sp, color = colors.textDim)
            Spacer(Modifier.height(10.dp))
            DText("方案二 · Android 13 及以下（无线调试 / Shizuku）", size = 13.sp, weight = FontWeight.Bold, color = colors.primary)
            DText("通过无线调试配对（配对码 / 端口）或 Shizuku 授权后，本应用辅助执行同样的子进程限制解除命令；无需自动判断系统版本，两套方案可任选。", size = 11.5.sp, color = colors.textDim)
            Spacer(Modifier.height(8.dp))
            DButton("尝试解除限制（需已授权 shell 权限）", onClick = {
                scope.launch {
                    val out = withContext(Dispatchers.IO) {
                        shellExec(arrayOf("/system/bin/sh", "-c", "device_config put activity_manager max_phantom_processes 2147483647 2>&1; settings put global settings_enable_monitor_phantom_procs false 2>&1"))
                    }
                    Toast.makeText(ctx, out.take(200), Toast.LENGTH_LONG).show()
                }
            }, primary = false, modifier = Modifier.fillMaxWidth())
        }
        Group("ADB 命令执行") {
            DText("下方临时终端可直接执行命令并查看输出，不影响主终端会话。", size = 11.5.sp, color = colors.textDim)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DTextField(command, { command = it }, placeholder = "例如 pm list packages | head", modifier = Modifier.weight(1f))
                DButton(if (running) "执行中" else "执行", onClick = {
                    val cmd = command.trim()
                    if (cmd.isEmpty() || running) return@DButton
                    running = true
                    scope.launch {
                        val out = withContext(Dispatchers.IO) { shellExec(arrayOf("/system/bin/sh", "-c", cmd)) }
                        output = out
                        running = false
                    }
                }, height = 42.dp, enabled = !running)
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 260.dp).verticalScroll(rememberScrollState()).scrollIsolation()
                    .clip(squircle(14.dp)).background(Color(0xFF050807)).padding(10.dp)
            ) {
                DText(output.ifBlank { "输出会显示在这里…" }, size = 11.5.sp, color = Color(0xFFDDEBDD), family = androidx.compose.ui.text.font.FontFamily.Monospace)
            }
        }
    }

    if (showWireless) {
        DDialog(onDismiss = { showWireless = false }, title = "连接无线调试") {
            DText("在系统「无线调试」中查看 IP:端口 与配对码。输入后测试连接。", size = 12.sp, color = colors.textDim)
            Spacer(Modifier.height(8.dp))
            DTextField(host, { host = it }, placeholder = "IP:端口，例如 192.168.1.100:5555")
            Spacer(Modifier.height(8.dp))
            DTextField(pairCode, { pairCode = it }, placeholder = "配对码（可选）")
            Spacer(Modifier.height(8.dp))
            DText(wirelessStatus, size = 12.sp, color = colors.textDim)
            Spacer(Modifier.height(10.dp))
            DConfirmButtons("测试连接", onConfirm = {
                val target = host.trim()
                scope.launch {
                    wirelessStatus = "正在连接 $target…"
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            val parts = target.split(":")
                            val h = parts[0]
                            val port = parts.getOrNull(1)?.toIntOrNull() ?: 5555
                            val sock = java.net.Socket()
                            sock.connect(java.net.InetSocketAddress(h, port), 4000)
                            sock.close()
                            true
                        }.getOrDefault(false)
                    }
                    wirelessStatus = if (ok) "已连接 $target（TCP 可达，ADB 配对协议需系统无线调试授权）" else "连接失败：$target 不可达"
                }
            }, onDismiss = { showWireless = false })
        }
    }
}

// ============================ 高级 ============================

@Composable
private fun AdvancedPage(bottomPadding: Dp, onBack: () -> Unit) {
    val colors = LocalDroid.current
    val ctx = LocalContext.current
    val s = Settings.state
    SubPage("高级", "进阶与隐藏设置（复用现有高级区）", bottomPadding, onBack) {
        Group("兼容") {
            SwitchLine("PROOT_NO_SECCOMP", s.prootNoSeccomp) { v -> Settings.update { it.copy(prootNoSeccomp = v) } }
            SwitchLine("实验性 chroot 容器", s.chrootExperimental) { v -> Settings.update { it.copy(chrootExperimental = v) } }
        }
        Group("隐藏 / 进阶") {
            SwitchLine("详细运行日志", s.detailLog) { v -> Settings.update { it.copy(detailLog = v) } }
            SwitchLine("下载自动校验", s.autoVerify) { v -> Settings.update { it.copy(autoVerify = v) } }
            SwitchLine("下载完确认再导入", s.confirmImport) { v -> Settings.update { it.copy(confirmImport = v) } }
            SwitchLine("纯色模式（关闭透明与磨砂）", s.pureColorMode) { v -> Settings.update { it.copy(pureColorMode = v) } }
            SwitchLine("显示状态栏实时信息", s.showStatusInfo) { v -> Settings.update { it.copy(showStatusInfo = v) } }
            SwitchLine("长按复制", s.longPressCopy) { v -> Settings.update { it.copy(longPressCopy = v) } }
            SwitchLine("显示帧率", s.showFps) { v -> Settings.update { it.copy(showFps = v) } }
        }
        Group("说明") {
            DText("镜像站、自动校验、确认导入等下载相关统一在「下载设置」中配置；此处仅保留进阶开关。", size = 11.5.sp, color = colors.textDim)
        }
        Group("重置") {
            DButton("恢复默认设置", onClick = {
                Settings.update { com.ymd.linux.core.AppSettings() }
                Toast.makeText(ctx, "已恢复默认设置", Toast.LENGTH_SHORT).show()
            }, primary = false, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ============================ 日志 ============================

@Composable
private fun LogsPage(bottomPadding: Dp, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    // 注意：日志本身是 LazyColumn，不能再塞进 verticalScroll 里（同方向嵌套滚动会直接崩溃）
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackHeader("诊断日志", "运行记录与错误排查", onBack)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DButton("导出", onClick = {
                val name = Backup.exportLogs(ctx)
                Toast.makeText(ctx, "已导出到 Download/DroidLinux/log/$name", Toast.LENGTH_LONG).show()
            }, primary = false)
            DButton("清空", onClick = { Logs.clear() }, primary = false)
        }
        val shape = squircle(24.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomPadding + 8.dp)
                .clip(shape)
                .background(colors.surface)
                .then(if (Settings.state.strokeEnabled) Modifier.border(1.dp, colors.outline, shape) else Modifier)
                .padding(12.dp)
        ) {
            DLogsPanel(Modifier.fillMaxSize())
        }
    }
}

// ============================ 关于 ============================

@Composable
private fun AboutPage(bottomPadding: Dp, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val upState = Updater.state
    var lastAutoCheck by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        // 进入关于页自动检查一次；正在下载/已下载时不打断
        if (upState is Updater.UpdateState.Idle || upState is Updater.UpdateState.UpToDate || upState is Updater.UpdateState.Failed) {
            Updater.check(ctx, auto = true)
        }
    }

    SubPage("关于", "应用信息、自动更新与开源许可", bottomPadding, onBack) {
        // ---------- 顶部：左侧应用信息块 + 右侧单独圆角矩形（一分为二，中间留间隔） ----------
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            DCard(modifier = Modifier.weight(1.12f), contentPadding = PaddingValues(13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(52.dp).clip(squircle(17.dp)).background(colors.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        // 使用真实应用图标（不是占位符号）
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { c ->
                                android.widget.ImageView(c).apply {
                                    setImageResource(com.ymd.linux.R.mipmap.ic_launcher)
                                    scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                                }
                            },
                            modifier = Modifier.size(52.dp).clip(squircle(17.dp))
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        DText("DroidLinux", size = 19.sp, weight = FontWeight.Bold, maxLines = 1)
                        DText("版本 ${BuildConfig.VERSION_NAME}", size = 12.sp, color = colors.primary, weight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(9.dp))
                DText("编译日期 ${BuildConfig.BUILD_DATE} · ${BuildConfig.BUILD_TIME}", size = 11.sp, color = colors.textDim, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                DText("作者 YMD", size = 11.sp, color = colors.textDim)
            }
            // 右半部分：一个独立圆角矩形，内部一分为二，中间留 8dp 间隔
            DCard(modifier = Modifier.weight(0.88f), contentPadding = PaddingValues(7.dp)) {
                Row(
                    Modifier.fillMaxWidth().height(108.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 左半：检查更新 / 安装更新
                    val tileShape = squircle(16.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(tileShape)
                            .background(colors.primary.copy(alpha = 0.13f))
                            .droidClick {
                                val st = Updater.state
                                if (st is Updater.UpdateState.Ready) {
                                    Updater.install(ctx, File(st.file))
                                } else if (st !is Updater.UpdateState.Checking && st !is Updater.UpdateState.Downloading) {
                                    Updater.check(ctx, auto = true)
                                }
                            }
                            .padding(horizontal = 5.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        DIcon(Icons.Rounded.SystemUpdate, tint = colors.primary, size = 22.dp)
                        Spacer(Modifier.height(5.dp))
                        DText(
                            when (upState) {
                                is Updater.UpdateState.Ready -> "安装更新"
                                is Updater.UpdateState.Downloading -> "更新中"
                                is Updater.UpdateState.Checking -> "检查中"
                                else -> "检查更新"
                            },
                            size = 11.5.sp, weight = FontWeight.SemiBold, maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        DText(
                            when (upState) {
                                is Updater.UpdateState.Ready -> upState.release.tag
                                is Updater.UpdateState.Downloading -> "${upState.progress}%"
                                is Updater.UpdateState.UpToDate -> "已是最新"
                                is Updater.UpdateState.Checking -> "…"
                                else -> "GitHub"
                            },
                            size = 9.sp, color = colors.textDim, maxLines = 1
                        )
                    }
                    // 右半：GitHub 仓库 / 点 Star
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(tileShape)
                            .background(colors.secondary.copy(alpha = 0.14f))
                            .droidClick { runCatching { uriHandler.openUri(Updater.REPO_URL) } }
                            .padding(horizontal = 5.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        DIcon(Icons.Rounded.Star, tint = colors.secondary, size = 22.dp)
                        Spacer(Modifier.height(5.dp))
                        DText("GitHub", size = 11.5.sp, weight = FontWeight.SemiBold, maxLines = 1)
                        Spacer(Modifier.height(2.dp))
                        DText("点个 Star", size = 9.sp, color = colors.textDim, maxLines = 1)
                    }
                }
            }
        }

        // ---------- 自动更新状态 ----------
        DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    DText("自动更新", size = 13.5.sp, weight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    DText(
                        when (upState) {
                            is Updater.UpdateState.Idle -> "打开应用后自动检测 GitHub Releases，发现新版本自动下载"
                            is Updater.UpdateState.Checking -> "正在检查 GitHub 最新版本…"
                            is Updater.UpdateState.UpToDate -> "当前已是最新版本 ${upState.current}"
                            is Updater.UpdateState.Downloading -> "发现新版本 ${upState.release.tag}，正在自动下载 ${upState.progress}%"
                            is Updater.UpdateState.Ready -> "新版本 ${upState.release.tag} 已下载完成，点击「安装更新」即可安装"
                            is Updater.UpdateState.Failed -> upState.message
                        },
                        size = 11.5.sp,
                        color = when (upState) {
                            is Updater.UpdateState.Ready -> colors.primary
                            is Updater.UpdateState.Failed -> colors.error
                            else -> colors.textDim
                        }
                    )
                }
                if (upState is Updater.UpdateState.Ready) {
                    Spacer(Modifier.width(8.dp))
                    DButton("安装更新", onClick = { Updater.install(ctx, File(upState.file)) }, height = 36.dp)
                } else if (upState !is Updater.UpdateState.Checking && upState !is Updater.UpdateState.Downloading) {
                    Spacer(Modifier.width(8.dp))
                    DChip("检查", selected = false, onClick = { Updater.check(ctx, auto = true) })
                }
            }
            if (upState is Updater.UpdateState.Downloading) {
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(squircle(8.dp)).background(colors.surfaceHigh)) {
                    Box(Modifier.fillMaxWidth((upState.progress / 100f).coerceIn(0f, 1f)).height(6.dp).clip(squircle(8.dp)).background(colors.primary))
                }
            }
            Spacer(Modifier.height(8.dp))
            DText("检测源：${Updater.RELEASE_URL}", size = 10.sp, color = colors.textDim, maxLines = 2)
        }

        // ---------- GitHub 仓库与 Star 提示 ----------
        DCard(
            onClick = { runCatching { uriHandler.openUri(Updater.REPO_URL) } },
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).clip(squircle(12.dp)).background(colors.secondary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) { DIcon(Icons.Rounded.Star, tint = colors.secondary, size = 20.dp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    DText("GitHub 仓库", size = 14.sp, weight = FontWeight.SemiBold)
                    DText("https://github.com/75164281/droidlinux", size = 11.5.sp, color = colors.primary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    DText("如果觉得好用，欢迎点一个 Star ★", size = 11.5.sp, color = colors.textDim)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(squircle(12.dp)).background(colors.surfaceHigh.copy(alpha = 0.45f))
                    .droidClick { runCatching { uriHandler.openUri(Updater.RELEASE_URL) } }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DText("Release 更新页面", size = 12.sp, color = colors.text, modifier = Modifier.weight(1f))
                DText(Updater.RELEASE_URL, size = 10.sp, color = colors.primary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1.2f))
            }
        }

        // ---------- 开源信息 ----------
        DSectionTitle("开源信息")
        DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            OssRow("AndroidLiquidGlass (backdrop)", "Apache-2.0", "液态玻璃实时模糊、高光、投影", "https://github.com/Kyant0/AndroidLiquidGlass")
            OssRow("Jetpack Compose / Material 3", "Apache-2.0", "声明式原生界面与 Material 组件", "https://github.com/androidx/androidx")
            OssRow("Kotlin", "Apache-2.0", "开发语言", "https://github.com/JetBrains/kotlin")
            OssRow("Termux proot（本地修补）", "GPL-2.0", "免 root 运行 Linux 容器；0.0.9 修补 /proc/self/exe 与 uutils coreutils 兼容", "https://github.com/termux/proot")
            OssRow("libandroid-shmem", "Apache-2.0", "proot SysV 共享内存支持", "https://github.com/termux/libandroid-shmem")
            OssRow("Samba talloc", "LGPL-3.0", "proot 内存分配库", "https://talloc.samba.org/")
            OssRow("Apache Commons Compress", "Apache-2.0", "tar 解压", "https://github.com/apache/commons-compress")
            OssRow("XZ for Java", "Public Domain", "xz 解压", "https://github.com/tukaani-project/xz-java")
            OssRow("aShell You（Ashallu / DP-Hridayan）", "GPL-3.0", "Material You 终端 / ADB 工具，界面与交互设计参考", "https://github.com/DP-Hridayan/aShellYou")
            OssRow("AndroidX Activity / Core / Lifecycle", "Apache-2.0", "安卓基础库", "https://github.com/androidx/androidx")
        }
    }
}

@Composable
private fun OssRow(name: String, license: String, desc: String, url: String) {
    val colors = LocalDroid.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    Column(Modifier.fillMaxWidth().droidClick { runCatching { uriHandler.openUri(url) } }.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DText(name, size = 13.5.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            DText(license, size = 11.sp, color = colors.primary)
        }
        DText(desc, size = 11.5.sp, color = colors.textDim)
        Spacer(Modifier.height(2.dp))
        DText(url, size = 10.5.sp, color = colors.primary.copy(alpha = 0.85f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}
