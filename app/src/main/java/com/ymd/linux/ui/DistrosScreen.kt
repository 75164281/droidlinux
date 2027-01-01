package com.ymd.linux.ui

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.core.Catalog
import com.ymd.linux.core.Container
import com.ymd.linux.core.Distro
import com.ymd.linux.core.Settings
import com.ymd.linux.core.VersionOption
import com.ymd.linux.core.Versions
import com.ymd.linux.ui.theme.LocalDroid
import com.ymd.linux.ui.theme.Motion
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 下载系统（0.0.9）：
 *  - 主页直接展示 11 个系统（原 7 个 + Manjaro ARM、Deepin、openSUSE、Rocky Linux）；
 *  - 其余第一批 / 第二批实验性收进页面底部「更多」，主页不预加载、不实时获取；
 *  - 点开具体系统下载页后才实时获取版本列表；
 *  - 版本列表为页内展开的纵向滚动抽屉，从最老到最新排序；
 *  - 最新版按钮显示「下载最新版」，选择旧版显示「下载 XX 版本」；
 *  - 右上角设置按钮打开统一的下载设置（镜像站 / 自动校验 / 确认导入）。
 */
@Composable
fun DistrosScreen(
    onOpenTerminal: (Container) -> Unit,
    bottomPadding: Dp = 118.dp,
    modifier: Modifier = Modifier,
    onOpenDownloadSettings: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    val scope = rememberCoroutineScope()
    var distros by remember { mutableStateOf<List<Distro>>(emptyList()) }
    var showCustom by remember { mutableStateOf(false) }
    var showLocalImport by remember { mutableStateOf(false) }
    var localUri by remember { mutableStateOf<Uri?>(null) }
    var localFileName by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf<Distro?>(null) }
    var showMoreList by remember { mutableStateOf(false) }
    val tasks = InstallManager.tasks

    fun queryDisplayName(uri: Uri): String {
        return runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "local-rootfs.tar"
    }
    val localPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            localUri = uri
            localFileName = queryDisplayName(uri)
            showLocalImport = true
        }
    }

    val versions = remember { mutableStateMapOf<String, List<VersionOption>>() }
    val loading = remember { mutableStateMapOf<String, Boolean>() }
    val selected = remember { mutableStateMapOf<String, VersionOption>() }
    val resolving = remember { mutableStateMapOf<String, Boolean>() }
    val loaded = remember { mutableStateMapOf<String, Boolean>() }

    fun loadDistro(d: Distro, force: Boolean = false) {
        if (loading[d.id] == true) return
        if (!force && loaded[d.id] == true) return
        loading[d.id] = true
        scope.launch {
            val vs = Versions.fetch(d)
            versions[d.id] = vs
            // 默认选中最新版（0.0.9 列表已按从最新到最老排序，第一个为最新）
            selected[d.id] = vs.firstOrNull() ?: VersionOption("", "", "")
            loaded[d.id] = true
            loading[d.id] = false
        }
    }

    LaunchedEffect(Unit) {
        val list = Catalog.distros(ctx)
        distros = list
        // 只获取主页直显系统；「更多」里的系统点开具体下载页才获取
        for (d in list.filter { !it.more }) loadDistro(d)
    }
    // 点开具体系统下载页时才获取最新版本
    LaunchedEffect(detail?.id) {
        detail?.let { d -> loadDistro(d) }
    }

    fun taskOf(d: Distro): InstallManager.Task? =
        tasks.firstOrNull { it.distro.id == d.id || it.distro.id.startsWith(d.id + "@") }

    fun install(d: Distro, opt: VersionOption?) {
        if (opt == null) {
            Toast.makeText(ctx, "还没有可用的 ARM64 版本", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            if (resolving[d.id] == true) return@launch
            resolving[d.id] = true
            try {
                val url = Versions.resolveUrl(d, opt)
                val slug = opt.label.replace(Regex("[^A-Za-z0-9.]"), "_")
                val real = d.copy(
                    id = "${d.id}@$slug",
                    version = opt.label,
                    url = url,
                    resolver = "static",
                    versions = emptyList()
                )
                InstallManager.install(ctx, real)
            } catch (e: Exception) {
                Toast.makeText(ctx, e.message ?: "解析下载链接失败", Toast.LENGTH_LONG).show()
            } finally {
                resolving[d.id] = false
            }
        }
    }

    val direct = remember(distros) {
        distros.filter { !it.more }.sortedWith(
            compareBy(
                { when (it.id) { "fedora" -> 0; "ubuntu" -> 1; else -> 2 } },
                { it.name.lowercase(Locale.US) }
            )
        )
    }
    val more = remember(distros) { distros.filter { it.more } }
    val customTasks = tasks.filter { t -> distros.none { d -> t.distro.id == d.id || t.distro.id.startsWith(d.id + "@") } }

    val curDetail = detail
    if (curDetail != null) {
        // ---------------- 具体系统下载页（点开后实时获取） ----------------
        DistroDetailPage(
            d = curDetail,
            versions = versions[curDetail.id] ?: emptyList(),
            loading = loading[curDetail.id] == true,
            selected = selected[curDetail.id],
            onSelect = { selected[curDetail.id] = it },
            resolving = resolving[curDetail.id] == true,
            task = taskOf(curDetail),
            onInstall = { opt -> install(curDetail, opt) },
            onBack = { detail = null },
            onDismissTask = { taskOf(curDetail)?.let { InstallManager.dismiss(ctx, it) } },
            onOpen = { taskOf(curDetail)?.let { onOpenTerminal(it.container) } },
            onRetry = { install(curDetail, selected[curDetail.id] ?: versions[curDetail.id]?.firstOrNull()) },
            bottomPadding = bottomPadding
        )
    } else {
        Column(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp)) {
            Box(Modifier.fillMaxWidth()) {
                DPageHeader("下载系统", "主页推荐 11 个系统，实时读取版本；更多发行版在页面底部")
                DIconButton(
                    icon = Icons.Rounded.Settings,
                    onClick = onOpenDownloadSettings,
                    description = "下载设置",
                    tint = colors.textDim,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 66.dp, end = 2.dp)
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(direct.size, key = { direct[it].id }) { i ->
                    val d = direct[i]
                    val vs = versions[d.id] ?: emptyList()
                    val latest = vs.firstOrNull()
                    DistroCard(
                        d = d,
                        versions = vs,
                        selected = selected[d.id],
                        latest = latest,
                        loading = loading[d.id] == true,
                        resolving = resolving[d.id] == true,
                        task = taskOf(d),
                        onSelect = { selected[d.id] = it },
                        onInstall = { opt -> install(d, opt ?: selected[d.id] ?: latest) },
                        onOpenDetail = { detail = d },
                        onOpen = { taskOf(d)?.let { onOpenTerminal(it.container) } },
                        onDismiss = { taskOf(d)?.let { InstallManager.dismiss(ctx, it) } }
                    )
                }
                // 页面底部「更多」：不实时、不预加载
                item {
                    val moreArrow by animateFloatAsState(if (showMoreList) 180f else 0f, Motion.spatial(), label = "moreArrow")
                    val moreProgress by animateFloatAsState(if (showMoreList) 1f else 0f, Motion.spatial(), label = "moreCard")
                    DCard(
                        onClick = { showMoreList = !showMoreList },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        monetProgress = moreProgress
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(42.dp).clip(squircle(14.dp)).background(colors.secondary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                DIcon(Icons.Rounded.Add, tint = colors.secondary, size = 22.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                DText("更多系统", size = 15.sp, weight = FontWeight.Bold)
                                DText("共 ${more.size} 个可读取版本的更多发行版 · 点击展开（不设镜像站，点开具体系统才实时获取）", size = 11.5.sp, color = colors.textDim, maxLines = 2)
                            }
                            DIcon(Icons.Rounded.ExpandMore, contentDescription = if (showMoreList) "收起" else "展开", tint = colors.textDim, size = 22.dp, modifier = Modifier.graphicsLayer { rotationZ = moreArrow })
                        }
                        MonetExpandContent(visible = showMoreList, contentPadding = PaddingValues(top = 10.dp)) {
                            Column(
                                Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()).scrollIsolation(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (m in more) {
                                    Row(
                                        Modifier.fillMaxWidth().clip(squircle(14.dp))
                                            .background(colors.surfaceHigh.copy(alpha = 0.55f))
                                            .droidClick { detail = m }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        DistroLogoBadge(m.id, size = 30.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                DText(m.name, size = 13.sp, weight = FontWeight.SemiBold)
                                                if (m.experimental) {
                                                    Spacer(Modifier.width(6.dp))
                                                    DText("实验性", size = 9.5.sp, color = colors.secondary, weight = FontWeight.Bold)
                                                }
                                            }
                                            DText(m.desc, size = 10.5.sp, color = colors.textDim, maxLines = 1)
                                        }
                                        DText("获取版本 ›", size = 11.sp, color = colors.primary)
                                    }
                                }
                            }
                        }
                    }
                }
                item { DSectionTitle("自定义安装") }
                item {
                    DCard(onClick = { showCustom = true }, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(42.dp).clip(squircle(14.dp)).background(colors.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) { DIcon(Icons.Rounded.Add, tint = colors.primary, size = 22.dp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                DText("填入官方下载链接", size = 15.sp, weight = FontWeight.Bold)
                                DText("支持 .tar.xz / .tar.gz rootfs", size = 12.sp, color = colors.textDim)
                            }
                        }
                    }
                }
                item {
                    DCard(onClick = { localPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(42.dp).clip(squircle(14.dp)).background(colors.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) { DIcon(Icons.Rounded.Upload, tint = colors.primary, size = 22.dp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                DText("本地导入 rootfs", size = 15.sp, weight = FontWeight.Bold)
                                DText("从手机选择 .tar / .tar.xz / .tar.gz 文件", size = 12.sp, color = colors.textDim)
                            }
                        }
                    }
                }
                items(customTasks.size, key = { "custom-" + customTasks[it].container.id }) { i ->
                    val t = customTasks[i]
                    DCard(modifier = Modifier.fillMaxWidth()) {
                        DText(t.distro.name, size = 15.sp, weight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        TaskProgress(t, onOpen = { onOpenTerminal(t.container) }, onDismiss = { InstallManager.dismiss(ctx, t) })
                    }
                }
                item { Spacer(Modifier.height(bottomPadding)) }
            }
        }
    }

    if (showCustom) {
        CustomInstallDialog(onDismiss = { showCustom = false }, onInstall = { d ->
            showCustom = false
            InstallManager.install(ctx, d)
        })
    }
    if (showLocalImport && localUri != null) {
        LocalImportDialog(
            initialName = localFileName,
            onDismiss = { showLocalImport = false; localUri = null },
            onImport = { name, version, pkg, shell ->
                val uri = localUri
                if (uri != null) {
                    InstallManager.installLocal(ctx, uri, name, version, pkg, shell, colors.primary.toArgb())
                }
                showLocalImport = false
                localUri = null
            }
        )
    }
}

@Composable
private fun DistroCard(
    d: Distro,
    versions: List<VersionOption>,
    selected: VersionOption?,
    latest: VersionOption?,
    loading: Boolean,
    resolving: Boolean,
    task: InstallManager.Task?,
    onSelect: (VersionOption) -> Unit,
    onInstall: (VersionOption?) -> Unit,
    onOpenDetail: () -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalDroid.current
    var expanded by remember { mutableStateOf(false) }
    var sized by remember(d.id) { mutableStateOf(versions) }
    LaunchedEffect(versions) { sized = versions }
    LaunchedEffect(expanded, versions) {
        if (expanded && versions.isNotEmpty() && versions.any { it.sizeBytes <= 0L }) {
            val filled = runCatching { Versions.fillSizes(d, versions) }.getOrDefault(versions)
            sized = filled
        }
    }
    val chosen = selected ?: latest
    val isLatest = chosen == null || latest == null || (chosen.label == latest.label && chosen.url == latest.url)
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, Motion.spatial(), label = "versionArrow")
    DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp), monetProgress = if (expanded) 1f else 0f) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DistroLogoBadge(d.id, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(d.name, size = 16.sp, weight = FontWeight.Bold, maxLines = 1)
                    if (d.id == "fedora") {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.clip(squircle(50.dp)).background(colors.primary.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            DText("置顶推荐", size = 10.sp, color = colors.primary, weight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                DText(
                    when {
                        loading -> "正在获取最新版本…"
                        latest == null -> "暂无可用 ARM64 版本"
                        else -> "最新版本 ${latest.label}"
                    },
                    size = 12.sp, color = if (latest == null && !loading) colors.textDim else colors.primary, weight = FontWeight.SemiBold
                )
                DText(d.desc, size = 12.sp, color = colors.textDim, maxLines = 2)
            }
        }
        // 0.0.9 版本抽屉：莫奈配色展开动画 + 嵌套滚动隔离 + 最新在最上/最老在最下 + 显示大小 MB
        MonetExpandContent(visible = expanded, contentPadding = PaddingValues(top = 8.dp)) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 210.dp).verticalScroll(rememberScrollState()).scrollIsolation(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (loading) DText("正在获取版本列表…", size = 11.5.sp, color = colors.textDim)
                if (!loading && versions.isEmpty()) DText("这个系统暂时没有可用的 ARM64 rootfs", size = 11.5.sp, color = colors.textDim)
                for ((idx, v) in sized.withIndex()) {
                    val isSel = chosen?.label == v.label && chosen?.url == v.url
                    val isNewest = idx == 0
                    Row(
                        Modifier.fillMaxWidth().clip(squircle(12.dp))
                            .background(if (isSel) colors.primary.copy(alpha = 0.16f) else colors.surfaceHigh.copy(alpha = 0.45f))
                            .droidClick { onSelect(v); expanded = false }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DText(v.label, size = 12.5.sp, weight = if (isSel) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                        if (v.note.isNotBlank()) DText(v.note, size = 10.sp, color = colors.textDim)
                        if (v.sizeText.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            DText(v.sizeText, size = 10.sp, color = colors.textDim)
                        }
                        if (isNewest) {
                            Spacer(Modifier.width(6.dp))
                            DText("最新", size = 10.sp, color = colors.secondary, weight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (task == null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DButton(
                    text = when {
                        loading -> "获取版本中…"
                        chosen == null -> "暂无可用版本"
                        isLatest -> "下载最新版"
                        else -> "下载 ${chosen.label} 版本"
                    },
                    onClick = { onInstall(chosen) },
                    icon = Icons.Rounded.Download,
                    height = 40.dp,
                    enabled = chosen != null && !loading && !resolving,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(squircle(14.dp))
                        .background(colors.surfaceHigh.copy(alpha = 0.60f))
                        .then(if (Settings.state.strokeEnabled) Modifier.border(1.dp, colors.outline, squircle(14.dp)) else Modifier)
                        .droidClick {
                            expanded = !expanded
                            if (versions.isEmpty() && !loading) onOpenDetail()
                        }
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DText("版本选择", size = 13.sp, color = colors.text, weight = FontWeight.SemiBold, maxLines = 1)
                    Spacer(Modifier.width(4.dp))
                    DIcon(Icons.Rounded.ExpandMore, contentDescription = if (expanded) "收起版本" else "展开版本", tint = colors.textDim, size = 19.dp, modifier = Modifier.graphicsLayer { rotationZ = arrow })
                }
            }
        } else {
            TaskProgress(task, onOpen = onOpen, onDismiss = onDismiss, onRetry = { onInstall(chosen) })
        }
    }
}

@Composable
private fun DistroDetailPage(
    d: Distro,
    versions: List<VersionOption>,
    loading: Boolean,
    selected: VersionOption?,
    onSelect: (VersionOption) -> Unit,
    resolving: Boolean,
    task: InstallManager.Task?,
    onInstall: (VersionOption?) -> Unit,
    onBack: () -> Unit,
    onDismissTask: () -> Unit,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    bottomPadding: Dp
) {
    val colors = LocalDroid.current
    val scope = rememberCoroutineScope()
    var customUrl by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var finding by remember { mutableStateOf(false) }
    var sized by remember(d.id) { mutableStateOf(versions) }
    LaunchedEffect(versions) {
        if (versions.isNotEmpty() && versions.any { it.sizeBytes <= 0L }) {
            sized = runCatching { Versions.fillSizes(d, versions) }.getOrDefault(versions)
        } else sized = versions
    }
    val latest = versions.firstOrNull()
    val chosen = selected ?: latest
    val isLatest = chosen != null && latest != null && chosen.label == latest.label && chosen.url == latest.url
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 0.dp, end = 4.dp, top = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            DIconButton(Icons.Rounded.ArrowBack, onClick = onBack, description = "返回", tint = colors.text)
            DistroLogoBadge(d.id, size = 38.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                DText(d.name, size = 27.sp, weight = FontWeight.SemiBold)
                Box(Modifier.height(36.dp)) {
                    DText(d.desc, size = 12.sp, color = colors.textDim, maxLines = 2, lineHeight = 17.sp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText("版本列表（实时读取，从最新到最老）", size = 12.5.sp, color = colors.textDim, modifier = Modifier.weight(1f))
                    if (loading) DText("获取中…", size = 11.sp, color = colors.primary)
                }
                Spacer(Modifier.height(6.dp))
                if (!loading && versions.isEmpty()) {
                    DText("暂无可用 ARM64 版本（未获取到可启动的 rootfs）", size = 12.sp, color = colors.textDim)
                } else {
                    MonetExpandContent(visible = true, contentPadding = PaddingValues(top = 6.dp)) {
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = 250.dp).verticalScroll(rememberScrollState()).scrollIsolation(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for ((idx, v) in sized.withIndex()) {
                                val isSel = chosen?.label == v.label && chosen?.url == v.url
                                Row(
                                    Modifier.fillMaxWidth().clip(squircle(12.dp))
                                        .background(if (isSel) colors.primary.copy(alpha = 0.16f) else colors.surfaceHigh.copy(alpha = 0.45f))
                                        .droidClick { onSelect(v) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DText(v.label, size = 13.sp, weight = if (isSel) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                                    if (v.note.isNotBlank()) DText(v.note, size = 10.sp, color = colors.textDim)
                                    if (v.sizeText.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        DText(v.sizeText, size = 10.sp, color = colors.textDim)
                                    }
                                    if (idx == 0) {
                                        Spacer(Modifier.width(6.dp))
                                        Box(Modifier.clip(squircle(8.dp)).background(colors.secondary.copy(alpha = 0.18f)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                                            DText("最新", size = 10.sp, color = colors.secondary, weight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // 输入版本号实时检索
            if (d.resolver != "static" && d.resolver != "unavailable") {
                DCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    DText("按版本号检索", size = 12.5.sp, color = colors.textDim)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DTextField(query, { query = it }, placeholder = "例如 26.10 / 3.25 / 9", modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(6.dp))
                        DButton(if (finding) "检索中" else "检索", onClick = {
                            val q = query.trim()
                            if (q.isEmpty() || finding) return@DButton
                            finding = true
                            scope.launch {
                                val url = runCatching { Versions.resolveUrl(d, VersionOption(q)) }.getOrNull().orEmpty()
                                finding = false
                                if (url.isNotBlank()) { onSelect(VersionOption(q, url, "检索")); error = "" }
                                else error = "官方源里未找到版本 $q 的 ARM64 rootfs"
                            }
                        }, primary = false, height = 40.dp, enabled = !finding)
                    }
                    if (error.isNotBlank()) DText(error, size = 11.5.sp, color = colors.error)
                }
            }
            DCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                DText("或使用自定义下载链接", size = 12.5.sp, color = colors.textDim)
                Spacer(Modifier.height(6.dp))
                DTextField(customUrl, { customUrl = it; error = "" }, placeholder = "https://…/rootfs.tar.xz", modifier = Modifier.fillMaxWidth())
                if (error.isNotBlank()) DText(error, size = 11.5.sp, color = colors.error)
            }
            if (task != null) {
                DCard(Modifier.fillMaxWidth()) {
                    TaskProgress(task, onOpen = onOpen, onDismiss = onDismissTask, onRetry = onRetry)
                }
            }
            Spacer(Modifier.height(bottomPadding))
        }
        // 底部固定下载按钮：最新版/旧版文案实时同步
        DButton(
            text = when {
                customUrl.isNotBlank() -> "下载自定义链接"
                task?.running == true -> "正在处理…"
                chosen == null -> "暂无可用版本"
                isLatest -> "下载最新版"
                else -> "下载 ${chosen.label} 版本"
            },
            onClick = {
                val u = customUrl.trim()
                when {
                    u.isNotEmpty() && !u.startsWith("http://") && !u.startsWith("https://") -> error = "链接必须以 http:// 或 https:// 开头"
                    u.isNotEmpty() && !u.contains(".tar") -> error = "目前只支持 tar 格式 rootfs"
                    u.isNotEmpty() -> onInstall(VersionOption("自定义", u, "自定义"))
                    chosen != null -> onInstall(chosen)
                    else -> error = "请选择一个版本，或填写自定义下载链接"
                }
            },
            icon = Icons.Rounded.Download,
            modifier = Modifier.fillMaxWidth(),
            height = 48.dp,
            enabled = task?.running != true && (customUrl.isNotBlank() || chosen != null)
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TaskProgress(
    task: InstallManager.Task,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onRetry: (() -> Unit)? = null
) {
    val colors = LocalDroid.current
    when {
        task.running -> {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(task.stage, size = 13.sp, color = colors.primary, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (task.progress >= 0 && task.progress <= 100) DText("${task.progress}%", size = 12.sp, color = colors.textDim)
                }
                Spacer(Modifier.height(6.dp))
                DProgress(if (task.progress in 0..100) task.progress / 100f else 0.35f)
                Spacer(Modifier.height(6.dp))
                DText(task.detail, size = 12.sp, color = colors.textDim)
                if (task.awaitingConfirm) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DButton("确认导入", onClick = { InstallManager.confirmTask(task) }, height = 38.dp, modifier = Modifier.weight(1f))
                        DButton("取消", onClick = { InstallManager.cancelConfirm(task) }, primary = false, height = 38.dp)
                    }
                }
            }
        }
        task.error != null -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    DText(if (task.error == "已取消") "已取消" else "安装失败", size = 13.sp, color = if (task.error == "已取消") colors.textDim else colors.error, weight = FontWeight.Bold)
                    DText(task.detail, size = 12.sp, color = colors.textDim, maxLines = 2)
                }
                DIconButton(Icons.Rounded.Close, onClick = onDismiss, description = "移除", tint = colors.textDim)
                if (onRetry != null) DButton("重试", onClick = onRetry, primary = false, height = 38.dp)
            }
        }
        else -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DIcon(Icons.Rounded.Check, tint = colors.primary, size = 18.dp)
                Spacer(Modifier.width(6.dp))
                DText("已安装", size = 13.sp, color = colors.primary, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                DIconButton(Icons.Rounded.Close, onClick = onDismiss, description = "隐藏", tint = colors.textDim)
                DButton("进入终端", onClick = onOpen, height = 38.dp)
            }
        }
    }
}

@Composable
private fun DProgress(fraction: Float) {
    val colors = LocalDroid.current
    Box(
        Modifier.fillMaxWidth().height(8.dp).clip(PillShape).background(colors.surfaceHigh)
    ) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp).clip(PillShape).background(colors.primary)
        )
    }
}

@Composable
private fun CustomInstallDialog(onDismiss: () -> Unit, onInstall: (Distro) -> Unit) {
    val colors = LocalDroid.current
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("apt") }
    val pkgs = listOf("apt", "apk", "dnf", "pacman", "zypper", "xbps")
    var error by remember { mutableStateOf("") }
    DDialog(onDismiss = onDismiss, title = "自定义安装") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DTextField(name, { name = it }, placeholder = "名称（例如 My Linux）")
            DTextField(url, { url = it; error = "" }, placeholder = "rootfs 下载链接 http(s)://…tar.xz / .tar.gz")
            DTextField(version, { version = it }, placeholder = "版本号（可留空）")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (p in pkgs) DChip(p, selected = pkg == p, onClick = { pkg = p })
            }
            if (error.isNotEmpty()) DText(error, size = 12.sp, color = colors.error)
            Spacer(Modifier.height(4.dp))
            DConfirmButtons("开始下载", onConfirm = {
                val u = url.trim()
                if (!u.startsWith("http://") && !u.startsWith("https://")) {
                    error = "链接必须以 http:// 或 https:// 开头"
                } else if (!(u.contains(".tar.xz") || u.contains(".tar.gz") || u.endsWith(".tar"))) {
                    error = "目前只支持 .tar.xz / .tar.gz 格式的 rootfs"
                } else {
                    val shell = if (pkg == "apk") "/bin/sh" else "/bin/bash"
                    val nm = name.trim().ifEmpty { "Custom Linux" }
                    onInstall(
                        Distro(
                            id = "custom-" + System.currentTimeMillis().toString(36),
                            name = nm,
                            version = version.trim().ifEmpty { "custom" },
                            desc = "自定义安装",
                            url = u,
                            sizeMb = 0,
                            pkg = pkg,
                            shell = shell,
                            color = colors.primary.toArgb()
                        )
                    )
                }
            }, onDismiss = onDismiss, confirmEnabled = url.isNotBlank())
        }
    }
}

@Composable
private fun LocalImportDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onImport: (name: String, version: String, pkg: String, shell: String) -> Unit
) {
    val colors = LocalDroid.current
    var name by remember { mutableStateOf(initialName.substringBeforeLast('.').ifBlank { "Local Linux" }) }
    var version by remember { mutableStateOf("local") }
    var pkg by remember { mutableStateOf("apt") }
    val pkgs = listOf("apt", "apk", "dnf", "pacman", "zypper", "xbps")
    DDialog(onDismiss = onDismiss, title = "本地导入 rootfs") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DText(initialName, size = 12.sp, color = colors.textDim, maxLines = 1)
            DTextField(name, { name = it }, placeholder = "名称（例如 My Linux）")
            DTextField(version, { version = it }, placeholder = "版本号（可留空）")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (p in pkgs) DChip(p, selected = pkg == p, onClick = { pkg = p })
            }
            Spacer(Modifier.height(4.dp))
            DConfirmButtons(
                confirmText = "导入并安装",
                onConfirm = {
                    if (name.isNotBlank()) {
                        val shell = if (pkg == "apk") "/bin/sh" else "/bin/bash"
                        onImport(name.trim(), version.trim().ifEmpty { "local" }, pkg, shell)
                    }
                },
                onDismiss = onDismiss,
                confirmEnabled = name.isNotBlank()
            )
        }
    }
}
