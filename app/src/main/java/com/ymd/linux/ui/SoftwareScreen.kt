package com.ymd.linux.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import com.ymd.linux.ui.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.core.Catalog
import com.ymd.linux.core.Container
import com.ymd.linux.core.Recipe
import com.ymd.linux.core.SilentInstaller
import com.ymd.linux.core.Store
import com.ymd.linux.term.TerminalSession
import com.ymd.linux.ui.theme.LocalDroid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 0.2.0 软件市场：
 *  - 默认内置一批纯终端软件（开发 / 网络 / 编辑器 / 终端工具 / 终端小游戏）；
 *  - 按当前选中容器的包管理器（apt / apk / pacman / dnf / zypper / xbps）自动匹配安装配方；
 *  - 点击「静默安装」后在后台独立会话中下载并安装，不打断当前终端页面；
 *  - 图形界面软件会醒目标注「当前版本暂无图形界面，无法运行」并禁用安装。
 */
@Composable
fun SoftwareScreen(
    bottomPadding: Dp = 6.dp,
    modifier: Modifier = Modifier,
    running: Map<String, TerminalSession> = emptyMap()
) {
    val ctx = LocalContext.current
    val colors = LocalDroid.current
    var recipes by remember { mutableStateOf<List<Recipe>>(emptyList()) }
    var containers by remember { mutableStateOf<List<Container>>(emptyList()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var category by remember { mutableStateOf("全部") }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                Triple(Catalog.recipes(ctx), Store.list(), Unit)
            }.getOrNull()
        }
        if (loaded != null) {
            recipes = loaded.first
            containers = loaded.second
            if (selectedId == null) selectedId = containers.firstOrNull()?.id
        }
    }
    // 0.3.0：只能安装到「当前正在运行」的容器；已停止的容器不出现在选项里
    val runningContainers = containers.filter {
        val st = running[it.id]?.state
        st == TerminalSession.State.RUNNING || st == TerminalSession.State.STARTING
    }
    if (selectedId == null || runningContainers.none { it.id == selectedId }) selectedId = runningContainers.firstOrNull()?.id
    val cur = runningContainers.firstOrNull { it.id == selectedId }
    val categories = remember(recipes) { listOf("全部") + recipes.map { it.category }.distinct() }
    val shown = remember(recipes, cur, category) {
        recipes.filter { category == "全部" || it.category == category }
            .sortedWith(compareBy({ if (cur == null) 0 else if (SilentInstaller.supports(cur, it)) 0 else 1 }, { it.name.lowercase() }))
    }
    val tasks = SilentInstaller.tasks

    Column(modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Box(Modifier.fillMaxWidth().staggerItem(0, rise = 20.dp)) {
                DPageHeader("软件市场", "纯终端软件 · 按容器自动匹配 · 后台静默安装")
            }
            if (runningContainers.isNotEmpty()) {
                DText("安装到哪个运行中的容器", size = 11.5.sp, color = colors.textDim, weight = FontWeight.SemiBold, modifier = Modifier.staggerItem(1, rise = 16.dp).padding(start = 4.dp, bottom = 4.dp))
                Row(
                    Modifier.fillMaxWidth().staggerItem(1, rise = 18.dp).horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (c in runningContainers) {
                        val sel = c.id == selectedId
                        DChip(
                            text = c.name + " ● · " + c.pkg,
                            selected = sel,
                            onClick = { selectedId = c.id }
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().staggerItem(2, rise = 18.dp).horizontalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (cat in categories) {
                        DChip(text = cat, selected = category == cat, onClick = { category = cat }, accent = true)
                    }
                }
            }
        }
        if (runningContainers.isEmpty()) {
            Box(Modifier.fillMaxSize().staggerItem(3, rise = 22.dp), contentAlignment = Alignment.Center) {
                DEmptyState(
                    icon = Icons.Rounded.Apps,
                    title = if (containers.isEmpty()) "还没有容器" else "没有正在运行的容器",
                    desc = if (containers.isEmpty()) "先在「下载」里安装一个 Linux 系统，再回来打开软件市场，会根据容器的包管理器自动匹配可安装的软件。"
                    else "软件只能静默安装到正在运行的容器里。请先回主页打开一个容器，保持它运行，再回到这里选择它安装。"
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 12.dp + bottomPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown.size, key = { shown[it].id }) { i ->
                    val r = shown[i]
                    val c = cur
                    val task = c?.let { SilentInstaller.taskFor(it.id, r.id) }
                    Box(Modifier.fillMaxWidth().staggerItem(3 + i, rise = 24.dp)) {
                        SoftwareCard(recipe = r, container = c, task = task, onInstall = {
                            if (c != null) SilentInstaller.install(ctx, c, r)
                        }, onDismiss = { task?.let { SilentInstaller.dismiss(it.key) } })
                    }
                }
                item { Spacer(Modifier.height(bottomPadding)) }
            }
        }
    }
}

@Composable
private fun SoftwareCard(
    recipe: Recipe,
    container: Container?,
    task: SilentInstaller.Task?,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalDroid.current
    val supported = container != null && SilentInstaller.supports(container, recipe)
    DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(recipe.name, size = 15.sp, weight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.clip(squircle(8.dp)).background(colors.primary.copy(alpha = 0.14f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        DText(recipe.category, size = 9.5.sp, color = colors.primary, weight = FontWeight.SemiBold, maxLines = 1)
                    }
                    if (recipe.gui) {
                        Spacer(Modifier.width(5.dp))
                        Box(Modifier.clip(squircle(8.dp)).background(colors.error.copy(alpha = 0.16f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            DText("图形界面", size = 9.5.sp, color = colors.error, weight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                DText(recipe.desc, size = 12.sp, color = colors.textDim, maxLines = 2, lineHeight = 17.sp)
                Spacer(Modifier.height(4.dp))
                val pkg = container?.let { recipe.packages[it.pkg]?.takeIf { p -> p.isNotBlank() } }
                val pkgText = when {
                    recipe.gui -> "图形界面软件"
                    pkg != null -> "包：$pkg"
                    recipe.extra.isNotBlank() -> "官方安装脚本"
                    else -> "当前系统不支持（${container?.pkg ?: "?"} 包管理器下暂无适配配方）"
                }
                DText(pkgText, size = 10.5.sp, color = colors.textDim.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (recipe.gui) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().clip(squircle(10.dp)).background(colors.error.copy(alpha = 0.10f))
                    .then(if (SafeStroke()) Modifier.border(1.dp, colors.error.copy(alpha = 0.35f), squircle(10.dp)) else Modifier)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                DText("注意：当前版本暂无图形界面，无法运行（需要 X11 / Wayland 桌面环境）", size = 11.5.sp, color = colors.error, weight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        when {
            task?.state == SilentInstaller.State.RUNNING -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(task.detail, size = 12.sp, color = colors.primary, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                DProgressBar()
                val tail = task.log.trim().lines().takeLast(4).joinToString("\n")
                if (tail.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    DText(tail, size = 9.5.sp, color = colors.textDim, maxLines = 4, overflow = TextOverflow.Ellipsis, family = androidx.compose.ui.text.font.FontFamily.Monospace, lineHeight = 13.sp)
                }
            }
            task?.state == SilentInstaller.State.SUCCESS -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DIcon(Icons.Rounded.Check, tint = colors.primary, size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                    DText("已静默安装", size = 12.5.sp, color = colors.primary, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    DButton("重新安装", onClick = onInstall, primary = false, height = 34.dp)
                    Spacer(Modifier.width(6.dp))
                    DIconButton(Icons.Rounded.Close, onClick = onDismiss, description = "隐藏", tint = colors.textDim, size = 32.dp, iconSize = 18.dp)
                }
            }
            task?.state == SilentInstaller.State.FAILED -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(task.detail, size = 12.sp, color = colors.error, weight = FontWeight.SemiBold, maxLines = 2, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    DButton("重试", onClick = onInstall, primary = false, height = 34.dp)
                    Spacer(Modifier.width(4.dp))
                    DIconButton(Icons.Rounded.Close, onClick = onDismiss, description = "隐藏", tint = colors.textDim, size = 32.dp, iconSize = 18.dp)
                }
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(
                        if (recipe.gui) "当前版本不可安装" else if (supported) "将按容器包管理器（${container?.pkg ?: "?"}）自动匹配软件包并在后台安装" else "当前系统不支持：${recipe.packages.keys.joinToString("/")} 有配方，${container?.pkg ?: "?"} 暂无",
                        size = 10.5.sp, color = colors.textDim, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    DButton(
                        text = if (recipe.gui) "无法运行" else "静默安装",
                        onClick = onInstall,
                        height = 38.dp,
                        enabled = supported && !recipe.gui
                    )
                }
            }
        }
    }
}

@Composable
private fun SafeStroke(): Boolean = com.ymd.linux.core.Settings.state.strokeEnabled

@Composable
private fun DProgressBar() {
    val colors = LocalDroid.current
    Box(Modifier.fillMaxWidth().height(6.dp).clip(squircle(3.dp)).background(colors.surfaceHigh)) {
        Box(Modifier.fillMaxWidth(0.45f).height(6.dp).clip(squircle(3.dp)).background(colors.primary))
    }
}
