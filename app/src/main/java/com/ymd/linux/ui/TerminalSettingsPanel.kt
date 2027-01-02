package com.ymd.linux.ui

import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.ymd.linux.ui.icons.Icons
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.core.Container
import com.ymd.linux.core.KeybarConfig
import com.ymd.linux.core.Store
import com.ymd.linux.core.Settings
import com.ymd.linux.term.TerminalHistory
import com.ymd.linux.ui.theme.DroidPalette
import com.ymd.linux.ui.theme.LocalDroid
import com.ymd.linux.ui.theme.TerminalPalettes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 终端设置统一面板（0.0.5）。
 * 设置页和终端快捷设置共用；配色改为标准 Accordion 折叠面板；
 * 历史支持无限行、导出、二次确认清除；移除“横屏/平板悬浮键盘”开关。
 */
@Composable
fun TerminalSettingsUnified(
    scale: Float = 1f,
    showClipboard: Boolean = false,
    onCopy: () -> Unit = {},
    onPaste: () -> Unit = {}
) {
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) {
        TerminalSettingsInner(showClipboard, onCopy, onPaste)
    }
}

private val TERM_PRESETS: List<String> = listOf(
    "ESC", "/", "—", "HOME", "END", "PGUP", "PGDN",
    "↑", "↓", "←", "→", "TAB", "CTRL", "ALT",
    "^C", "^D", "^Z", "^L", "^U", "|", "~", "\\", "-", "_",
    "输入法", "设置", "键盘", "复制", "粘贴", "回车", "隐藏", "悬浮", "空格"
)

private fun keyTokenDisplay(token: String): String = when {
    token.isEmpty() -> "空"
    token == "TAB" -> "⇤"
    token.startsWith("=") -> token.removePrefix("=")
    else -> token
}

@Composable
private fun TerminalSettingsInner(showClipboard: Boolean, onCopy: () -> Unit, onPaste: () -> Unit) {
    val colors = LocalDroid.current
    val ctx = LocalContext.current
    val s = Settings.state
    var pick by remember { mutableStateOf<String?>(null) }
    var palettePicker by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var exportPick by remember { mutableStateOf(false) }
    var containers by remember { mutableStateOf<List<Container>>(emptyList()) }
    var fontSizeEdit by remember { mutableStateOf(false) }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val res = runCatching {
                val dir = java.io.File(ctx.filesDir, "terminal_fonts").apply { mkdirs() }
                val name = (ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) c.getString(idx) else null
                    } else null
                } ?: "font.ttf").replace(Regex("[^A-Za-z0-9._-]"), "_")
                val dest = java.io.File(dir, name)
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                } ?: return@runCatching null
                // 校验：能创建 Typeface 且能测出宽度才接受，失败自动回退系统等宽字体
                val tf = android.graphics.Typeface.createFromFile(dest)
                val p = android.graphics.Paint().apply { typeface = tf; textSize = 24f }
                if (dest.length() > 30L * 1024 * 1024 || p.measureText("M") <= 0.5f) {
                    dest.delete(); null
                } else dest
            }.getOrNull()
            if (res == null) {
                Toast.makeText(ctx, Lang.tr("字体文件无效或过大（>30MB），已保留原字体"), Toast.LENGTH_LONG).show()
            } else {
                Settings.update { it.copy(termFontPath = res.absolutePath) }
                Toast.makeText(ctx, Lang.tr("已应用字体：${res.name}"), Toast.LENGTH_SHORT).show()
            }
        }
    }
    LaunchedEffect(Unit) {
        containers = withContext(Dispatchers.IO) { runCatching { Store.list() }.getOrDefault(emptyList()) }
    }
    val rows = remember(s.keybarRows) { KeybarConfig.decode(s.keybarRows) }

    fun saveRows(newRows: List<List<String>>) {
        Settings.update { it.copy(keybarRows = KeybarConfig.encode(newRows)) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // ---------------- 显示 ----------------
        DSectionTitle("显示")
        DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DText("字号", size = 14.sp, modifier = Modifier.width(48.dp))
                DSlider(
                    value = s.termFontSize,
                    onChange = { v -> Settings.update { it.copy(termFontSize = (v * 10).toInt() / 10f) } },
                    range = 4f..24f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                DText(String.format(Locale.US, "%.1f", s.termFontSize), size = 12.sp, color = colors.primary, modifier = Modifier.width(38.dp).droidClick { fontSizeEdit = true })
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DText("光标", size = 14.sp, modifier = Modifier.width(42.dp))
                DSlideSelector(
                    options = listOf("方块", "竖线", "下划线"),
                    selected = s.termCursor.coerceIn(0, 2),
                    onSelect = { i -> Settings.update { it.copy(termCursor = i) } },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    DText("终端字体", size = 14.sp)
                    DText(
                        if (s.termFontPath.isBlank()) "系统等宽字体" else java.io.File(s.termFontPath).name,
                        size = 11.sp, color = colors.textDim, maxLines = 1
                    )
                }
                DButton("导入字体", onClick = { fontPicker.launch(arrayOf("*/*")) }, primary = false, height = 36.dp)
                if (s.termFontPath.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    DButton("恢复", onClick = {
                        Settings.update { it.copy(termFontPath = "") }
                        Toast.makeText(ctx, Lang.tr("已恢复系统等宽字体"), Toast.LENGTH_SHORT).show()
                    }, primary = false, height = 36.dp)
                }
            }
            Spacer(Modifier.height(4.dp))
            DText("支持 .ttf / .otf 等字体文件；格式不对会拒绝并回退，宽字符按 2 格对齐。", size = 10.5.sp, color = colors.textDim)
        }

        // ---------------- 配色：与「莫奈取色」统一的莫奈配色展开抽屉 ----------------
        DSectionTitle("配色方案")
        val paletteName = TerminalPalettes.presets.firstOrNull { it.first == s.termPalette }?.second ?: "自定义"
        val curStyle = TerminalPalettes.resolve(s, colors)
        DCollapsible(
            title = "终端配色",
            subtitle = paletteName,
            expanded = palettePicker,
            onToggle = { palettePicker = !palettePicker },
            monet = true,
            trailing = {
                Box(
                    Modifier.size(56.dp, 34.dp).clip(squircle(10.dp)).background(curStyle.bg)
                        .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, squircle(10.dp)) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(curStyle.cursor))
                        Spacer(Modifier.width(5.dp))
                        DText("Aa", color = curStyle.fg, size = 11.sp, weight = FontWeight.Bold)
                    }
                }
            }
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 220.dp).scrollIsolation().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for ((id, name) in TerminalPalettes.presets) {
                    val selected = s.termPalette == id
                    val st = TerminalPalettes.resolve(s.copy(termPalette = id), colors)
                    Row(
                        Modifier.fillMaxWidth().clip(squircle(13.dp))
                            .background(if (selected) colors.primary.copy(alpha = 0.16f) else colors.surfaceHigh.copy(alpha = 0.45f))
                            .droidClick {
                                Settings.update { it.copy(termPalette = id) }
                                palettePicker = false
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(58.dp, 30.dp).clip(squircle(8.dp)).background(st.bg)
                                .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, squircle(8.dp)) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(st.cursor))
                                Spacer(Modifier.width(5.dp))
                                DText("Aa", color = st.fg, size = 11.sp, weight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            DText(name, size = 13.sp, weight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            DText("终端配色", size = 9.5.sp, color = colors.textDim)
                        }
                        if (selected) DText("当前", size = 10.5.sp, color = colors.primary, weight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (s.termPalette == "custom") {
            DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TermColorRow("背景", Color(s.termCustomBg), Modifier.weight(1f)) { pick = "bg" }
                    TermColorRow("文字", Color(s.termCustomFg), Modifier.weight(1f)) { pick = "fg" }
                    TermColorRow("光标", Color(s.termCustomCursor), Modifier.weight(1f)) { pick = "cursor" }
                }
            }
        }

        // ---------------- 历史 ----------------
        DSectionTitle("历史")
        DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            val historyOptions = listOf("无限", "1000 行", "2000 行", "5000 行", "10000 行")
            val historyValues = listOf(-1, 1000, 2000, 5000, 10000)
            val historyIndex = historyValues.indexOf(s.termScrollback).let { if (it < 0) 0 else it }
            DSlideSelector(
                options = historyOptions,
                selected = historyIndex,
                onSelect = { i ->
                    val n = historyValues[i]
                    Settings.update { it.copy(termScrollback = n) }
                    TerminalHistory.setMaxHistory(n)
                }
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DButton(
                    "导出历史",
                    onClick = {
                        if (TerminalHistory.text().isBlank() && containers.none { TerminalHistory.textFor(it.id).isNotBlank() }) {
                            Toast.makeText(ctx, Lang.tr("暂无终端历史"), Toast.LENGTH_SHORT).show()
                        } else {
                            exportPick = true
                        }
                    },
                    primary = false,
                    modifier = Modifier.weight(1f)
                )
                DButton(
                    "清除历史",
                    onClick = { confirmClearHistory = true },
                    primary = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ---------------- 操作 ----------------
        DSectionTitle("操作")
        DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            TermSwitchLine("保持屏幕常亮", s.keepScreenOn) { v -> Settings.update { it.copy(keepScreenOn = v) } }
            TermSwitchLine("长按复制", s.longPressCopy) { v -> Settings.update { it.copy(longPressCopy = v) } }
            TermSwitchLine("顶栏实时状态", s.showStatusInfo) { v -> Settings.update { it.copy(showStatusInfo = v) } }
            TermSwitchLine("详细日志（诊断日志记录完整运行细节）", s.detailLog) { v -> Settings.update { it.copy(detailLog = v) } }
        }

        if (showClipboard) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DButton("复制屏幕", onCopy, primary = false, modifier = Modifier.weight(1f))
                DButton("粘贴", onPaste, primary = false, modifier = Modifier.weight(1f))
            }
        }

        // ---------------- 键盘栏自定义 ----------------
        DSectionTitle("工具栏 / 键盘栏")
        DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            TermSwitchLine("隐藏按键栏", s.keybarHidden) { v -> Settings.update { it.copy(keybarHidden = v) } }
            TermSwitchLine("按键描边", s.keyStroke) { v -> Settings.update { it.copy(keyStroke = v) } }
            TermSwitchLine("第四行强调色", s.keybarAccent) { v -> Settings.update { it.copy(keybarAccent = v) } }
        }
        rows.forEachIndexed { r, row ->
            DCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DText(
                        when (r) {
                            0 -> "第 1 行 · 功能键"
                            1 -> "第 2 行 · 功能键"
                            2 -> "第 3 行 · 自定义"
                            KeybarConfig.ACCENT_ROW -> "第 4 行 · 功能栏"
                            else -> "第 ${r + 1} 行 · 自定义"
                        },
                        size = 12.sp, color = colors.textDim,
                        weight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                    )
                    if (true) {
                        DChip("删除此行", selected = false, onClick = {
                            val nr = rows.toMutableList()
                            nr.removeAt(r)
                            saveRows(nr)
                        })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (c in 0 until KeybarConfig.COLS) {
                        val token = row.getOrElse(c) { "" }
                        val shape = squircle(10.dp)
                        val accentCell = r == KeybarConfig.ACCENT_ROW && s.keybarAccent && token.isNotEmpty()
                        Box(
                            Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(shape)
                                .background(
                                    when {
                                        accentCell -> DroidPalette.desaturate(colors.primary, 0.45f).copy(alpha = 0.18f)
                                        token.isEmpty() -> colors.surfaceHigh.copy(alpha = 0.35f)
                                        else -> colors.surfaceHigh.copy(alpha = 0.62f)
                                    }
                                )
                                .then(if (s.keyStroke) Modifier.border(1.dp, colors.outline, shape) else Modifier)
                                .droidClick { editing = r to c },
                            contentAlignment = Alignment.Center
                        ) {
                            DText(
                                keyTokenDisplay(token),
                                size = 11.sp,
                                color = if (token.isEmpty()) colors.textDim.copy(alpha = 0.4f) else colors.text,
                                maxLines = 1,
                                weight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DButton(
                "增加一行",
                onClick = { val nr = rows.toMutableList(); nr.add(List(KeybarConfig.COLS) { "" }); saveRows(nr) },
                primary = false, modifier = Modifier.weight(1f)
            )
            DButton("恢复默认", onClick = { saveRows(KeybarConfig.DEFAULT_ROWS) }, primary = false, modifier = Modifier.weight(1f))
        }
    }

    // 0.2.0：选择容器导出历史
    if (exportPick) {
        DDialog(onDismiss = { exportPick = false }, title = "选择容器导出历史") {
            Column(Modifier.scrollIsolation().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(squircle(12.dp)).background(colors.surfaceHigh.copy(alpha = 0.55f))
                        .droidClick {
                            val name = com.ymd.linux.core.Backup.exportTerminalHistory(ctx, null, "latest")
                            exportPick = false
                            Toast.makeText(ctx, Lang.tr("终端历史已导出到 Download/DroidLinux/terminal_history/$name"), Toast.LENGTH_LONG).show()
                        }.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DText("当前 / 最近一次会话", size = 13.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    DText("${TerminalHistory.text().lines().size} 行", size = 10.5.sp, color = colors.textDim)
                }
                for (c in containers) {
                    val hist = TerminalHistory.textFor(c.id)
                    Row(
                        Modifier.fillMaxWidth().clip(squircle(12.dp)).background(colors.surfaceHigh.copy(alpha = 0.40f))
                            .droidClick {
                                if (hist.isBlank()) {
                                    Toast.makeText(ctx, Lang.tr("这个容器还没有保存的历史"), Toast.LENGTH_SHORT).show()
                                } else {
                                    val name = com.ymd.linux.core.Backup.exportTerminalHistory(ctx, c.id, c.name)
                                    exportPick = false
                                    Toast.makeText(ctx, Lang.tr("终端历史已导出到 Download/DroidLinux/terminal_history/$name"), Toast.LENGTH_LONG).show()
                                }
                            }.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            DText(c.name, size = 13.sp, weight = FontWeight.SemiBold, maxLines = 1)
                            DText(if (hist.isBlank()) "暂无保存的历史" else "${hist.lines().size} 行", size = 10.5.sp, color = colors.textDim)
                        }
                    }
                }
            }
        }
    }

    // 清除历史二次确认
    if (confirmClearHistory) {
        DDialog(onDismiss = { confirmClearHistory = false }, title = "清除终端历史") {
            DText(
                "确定清除当前会话及最近一次保存的终端历史吗？此操作不可撤销。",
                size = 13.5.sp,
                color = colors.textDim
            )
            Spacer(Modifier.height(14.dp))
            DConfirmButtons(
                confirmText = "确认清除",
                danger = true,
                onConfirm = {
                    TerminalHistory.clear()
                    confirmClearHistory = false
                    Toast.makeText(ctx, Lang.tr("终端历史已清除"), Toast.LENGTH_SHORT).show()
                },
                onDismiss = { confirmClearHistory = false }
            )
        }
    }

    // 按键格子编辑弹窗
    editing?.let { (r, c) ->
        val cur = rows.getOrNull(r)?.getOrElse(c) { "" } ?: ""
        var custom by remember(r, c) { mutableStateOf("") }
        DDialog(onDismiss = { editing = null }, title = "第 ${r + 1} 行 · 第 ${c + 1} 格") {
            Column(Modifier.scrollIsolation().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DChip("留空", selected = cur.isEmpty(), onClick = {
                        val nr = rows.map { it.toMutableList() }
                        nr[r][c] = ""
                        saveRows(nr.map { it.toList() })
                        editing = null
                    })
                    if (cur.startsWith("=")) DChip(cur.removePrefix("="), selected = true, onClick = {})
                }
                for (chunk in TERM_PRESETS.chunked(4)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (p in chunk) {
                            DChip(p, selected = cur == p, onClick = {
                                val nr = rows.map { it.toMutableList() }
                                nr[r][c] = p
                                saveRows(nr.map { it.toList() })
                                editing = null
                            })
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DTextField(custom, { custom = it }, placeholder = "自定义文字", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    DButton("确定", onClick = {
                        if (custom.isNotEmpty()) {
                            val nr = rows.map { it.toMutableList() }
                            nr[r][c] = "=" + custom
                            saveRows(nr.map { it.toList() })
                        }
                        editing = null
                    }, height = 40.dp)
                }
            }
        }
    }

    if (fontSizeEdit) {
        DNumberInputDialog(
            title = "自定义终端字号",
            initial = String.format(Locale.US, "%.1f", s.termFontSize),
            suffix = "sp",
            hint = "输入范围：4 – 24",
            onDismiss = { fontSizeEdit = false }
        ) { raw ->
            val v = (Math.round(raw * 10f) / 10f).coerceIn(4f, 24f)
            Settings.update { it.copy(termFontSize = v) }
            fontSizeEdit = false
        }
    }

    // 终端自定义配色弹窗
    pick?.let { which ->
        val cur = when (which) {
            "bg" -> s.termCustomBg
            "fg" -> s.termCustomFg
            else -> s.termCustomCursor
        }
        ColorPickerDialog("终端颜色", cur, onDismiss = { pick = null }) { c ->
            Settings.update {
                when (which) {
                    "bg" -> it.copy(termCustomBg = c, termPalette = "custom")
                    "fg" -> it.copy(termCustomFg = c, termPalette = "custom")
                    else -> it.copy(termCustomCursor = c, termPalette = "custom")
                }
            }
            pick = null
        }
    }
}

@Composable
private fun TermSwitchLine(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        DText(title, size = 14.sp, modifier = Modifier.weight(1f))
        DSwitch(checked, onChange)
    }
}

@Composable
private fun TermColorRow(name: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalDroid.current
    val shape = squircle(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceHigh.copy(alpha = 0.55f))
            .then(if (safeStrokeEnabled()) Modifier.border(1.dp, colors.outline, shape) else Modifier)
            .droidClick(onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().height(24.dp).clip(squircle(9.dp)).background(color))
        Spacer(Modifier.height(4.dp))
        DText(name, size = 11.sp)
    }
}
