package com.ymd.linux.term

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.core.KeybarConfig
import com.ymd.linux.ui.DText
import com.ymd.linux.ui.squircle
import com.ymd.linux.ui.theme.DroidPalette
import com.ymd.linux.ui.theme.LocalDroid
import com.ymd.linux.ui.theme.Motion

/**
 * 终端按键系统（0.0.5 重做）。
 *
 * 1. TerminalKeyBar：7 列 × N 行，第 4 行可自定义，默认：
 *    输入法 / 复制 / 粘贴 / 设置 / 隐藏 / 悬浮 / 键盘
 *    第 4 行在终端设置里可选是否使用淡化强调色背景，文字颜色保持普通文字色。
 *    所有按键根据可用宽度统一缩放字号，文字绝不超出键帽。
 *
 * 2. VirtualKeyboard（0.0.6 重做）：小屏竖屏回归原本的圆角矩形键帽；大屏或横屏使用方形键帽。
 *    布局贴近真实电脑键盘：QWER 三排逐排右移错位，方向键保持倒 T 形在右下角，
 *    特殊键（Esc/Tab/Caps/Shift/Ctrl/Alt/#符号）位置和调出方式按电脑键盘组织。
 */

enum class KeyKind { TEXT, CTRL, ALT, IME, SETTINGS, KEYBOARD, PASTE, COPY, ENTER, HIDE, FLOAT }

data class KeyDef(
    val label: String,
    val kind: KeyKind = KeyKind.TEXT,
    val send: String = label,
    val shifted: String? = null,
    val sub: String? = null,
    val weight: Float = 1f
)

fun controlChar(ch: Char): Char? = when (ch) {
    in 'a'..'z' -> (ch - 'a' + 1).toChar()
    in 'A'..'Z' -> (ch - 'A' + 1).toChar()
    '@', ' ' -> '\u0000'
    '[' -> '\u001b'
    '\\' -> '\u001c'
    ']' -> '\u001d'
    '^' -> '\u001e'
    '_' -> '\u001f'
    '?' -> '\u007f'
    else -> null
}

fun deliverText(session: TerminalSession, text: String, ctrl: Boolean, alt: Boolean) {
    if (text.isEmpty()) return
    var out = text
    if (ctrl && text.length == 1) {
        val c = controlChar(text[0])
        if (c != null) out = c.toString()
    }
    if (alt) out = "\u001b$out"
    session.write(out)
}

/** 把设置里存的一个格子字符串（token）翻译成按键定义；空串返回 null */
fun keyFromToken(token: String): KeyDef? {
    if (token.isEmpty()) return null
    if (token.startsWith("=")) return KeyDef(token.substring(1), send = token.substring(1))
    return when (token) {
        "ESC" -> KeyDef("ESC", send = "\u001b")
        "/" -> KeyDef("/", send = "/")
        "—" -> KeyDef("—", send = "-")
        "-" -> KeyDef("-", send = "-")
        "HOME" -> KeyDef("HOME", send = "\u001b[H")
        "END" -> KeyDef("END", send = "\u001b[F")
        "PGUP" -> KeyDef("PGUP", send = "\u001b[5~")
        "PGDN" -> KeyDef("PGDN", send = "\u001b[6~")
        "↑" -> KeyDef("↑", send = "\u001b[A")
        "↓" -> KeyDef("↓", send = "\u001b[B")
        "←" -> KeyDef("←", send = "\u001b[D")
        "→" -> KeyDef("→", send = "\u001b[C")
        "TAB" -> KeyDef("⇤", send = "\t")
        "CTRL" -> KeyDef("CTRL", kind = KeyKind.CTRL)
        "ALT" -> KeyDef("ALT", kind = KeyKind.ALT)
        "^C" -> KeyDef("^C", send = "\u0003")
        "^D" -> KeyDef("^D", send = "\u0004")
        "^Z" -> KeyDef("^Z", send = "\u001a")
        "^L" -> KeyDef("^L", send = "\u000c")
        "^U" -> KeyDef("^U", send = "\u0015")
        "|" -> KeyDef("|", send = "|")
        "~" -> KeyDef("~", send = "~")
        "\\" -> KeyDef("\\", send = "\\")
        "_" -> KeyDef("_", send = "_")
        "空格" -> KeyDef("空格", send = " ")
        "输入法" -> KeyDef("输入法", kind = KeyKind.IME)
        "设置" -> KeyDef("设置", kind = KeyKind.SETTINGS)
        "键盘" -> KeyDef("键盘", kind = KeyKind.KEYBOARD)
        "复制" -> KeyDef("复制", kind = KeyKind.COPY)
        "粘贴" -> KeyDef("粘贴", kind = KeyKind.PASTE)
        "回车" -> KeyDef("回车", kind = KeyKind.ENTER, send = "\r")
        "隐藏" -> KeyDef("隐藏", kind = KeyKind.HIDE)
        "悬浮" -> KeyDef("悬浮", kind = KeyKind.FLOAT)
        else -> KeyDef(token, send = token)
    }
}

/** 设置里可选的预设按键 */
val KEY_PRESETS: List<String> = listOf(
    "ESC", "/", "—", "|", "~", "\\", "-", "_", "HOME", "END", "PGUP", "PGDN",
    "↑", "↓", "←", "→", "TAB", "CTRL", "ALT", "^C", "^D", "^Z", "^L", "^U",
    "输入法", "设置", "键盘", "复制", "粘贴", "回车", "隐藏", "悬浮", "空格"
)

/** 计算一个字号，让最拥挤的那个按键也能完整放进键帽，然后统一给所有按键使用 */
@Composable
private fun rememberUniformFontSp(
    candidates: List<Pair<String, Float>>,
    cellPx: Float,
    gapPx: Float,
    innerPaddingPx: Float,
    capSp: Float
): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(cellPx, gapPx, candidates, capSp, density) {
        var best = capSp
        for ((text, slots) in candidates) {
            if (text.isEmpty()) continue
            val avail = cellPx * slots + gapPx * (slots - 1f) - innerPaddingPx
            if (avail <= 0f) continue
            val widthAt100 = measurer.measure(
                text = text,
                style = TextStyle(fontSize = 100.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
                softWrap = false
            ).size.width.toFloat()
            if (widthAt100 > 0f) {
                best = minOf(best, 100f * avail / widthAt100 * 0.92f)
            }
        }
        best.coerceAtLeast(5f)
    }
}

/**
 * 终端常用按键栏。
 * @param rows 每行 7 个 token（空串 = 空格子）
 * @param stroke 是否给每个键加描边
 * @param accentRow 第 4 行是否使用淡化的主题强调色背景
 */
@Composable
fun TerminalKeyBar(
    rows: List<List<String>>,
    session: TerminalSession,
    stroke: Boolean,
    accentRow: Boolean,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onIme: () -> Unit,
    onSettings: () -> Unit,
    onKeyboard: () -> Unit,
    onHide: () -> Unit,
    onFloat: () -> Unit,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false
) {
    val colors = LocalDroid.current
    val density = LocalDensity.current
    var ctrl by remember { mutableStateOf(false) }
    var alt by remember { mutableStateOf(false) }

    val gapRatio = 0.14f
    val heightRatio = 0.78f

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val availPx = constraints.maxWidth.toFloat()
        val cols = KeybarConfig.COLS.toFloat()
        val cellPx = availPx / (cols + (cols - 1f) * gapRatio)
        val gapPx = cellPx * gapRatio
        val cellDp = with(density) { cellPx.toDp() }
        val gapDp = with(density) { gapPx.toDp() }
        // 0.2.0：只有调用方明确要求填满固定容器（横屏固定面板 / 悬浮面板）时，才把行高分摊到容器高度。
        // 0.2.1 修复：竖屏固定工具栏位于普通 Column 中，maxHeight 等于整屏剩余高度（有界但并非固定高度），
        // 之前用 hasBoundedHeight 判断会导致键高被算成「整屏高度 / 行数」，工具栏被撑满全屏。
        val boundedH = fillHeight && constraints.hasBoundedHeight && constraints.maxHeight in 1..100000
        val naturalKeyHeight = with(density) { (cellPx * heightRatio).toDp() }
        val maxKeyHeight = with(density) { cellPx.toDp() } * 1.15f
        val keyHeightDp = if (boundedH && rows.isNotEmpty()) {
            val padV = with(density) { 6.dp.toPx() }
            val avail = (constraints.maxHeight - padV - gapPx * (rows.size - 1)).coerceAtLeast(0f)
            with(density) { (avail / rows.size).toDp() }.coerceIn(18.dp, maxOf(18.dp, maxKeyHeight))
        } else naturalKeyHeight
        val keyRadius = (cellDp.value * 0.26f).coerceIn(7f, 12f).dp
        val innerPadPx = with(density) { 4.dp.toPx() }

        val candidates = remember(rows) {
            rows.flatMap { row ->
                row.mapNotNull { token -> keyFromToken(token)?.let { it.label to 1f } }
            } + listOf("输入法" to 1f, "CTRL" to 1f, "PGUP" to 1f, "回车" to 1f)
        }
        val fontSp = rememberUniformFontSp(
            candidates = candidates,
            cellPx = cellPx,
            gapPx = gapPx,
            innerPaddingPx = innerPadPx,
            capSp = 14f
        )

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(gapDp)
        ) {
            rows.forEachIndexed { rowIndex, tokens ->
                val accent = accentRow && rowIndex == KeybarConfig.ACCENT_ROW
                val accentBg = if (accent) {
                    DroidPalette.desaturate(colors.primary, 0.45f).copy(alpha = if (colors.dark) 0.20f else 0.16f)
                } else Color.Transparent
                Row(
                    Modifier.fillMaxWidth().height(keyHeightDp),
                    horizontalArrangement = Arrangement.spacedBy(gapDp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until KeybarConfig.COLS) {
                        val kd = keyFromToken(tokens.getOrElse(i) { "" })
                        if (kd == null) {
                            Spacer(Modifier.weight(1f).height(keyHeightDp))
                        } else {
                            val active = (kd.kind == KeyKind.CTRL && ctrl) || (kd.kind == KeyKind.ALT && alt)
                            DroidKey(
                                label = kd.label,
                                modifier = Modifier.weight(1f),
                                fg = colors.text,
                                bg = accentBg,
                                preserveFgOnPress = accent,
                                stroke = stroke,
                                active = active,
                                fontSize = fontSp.sp,
                                height = keyHeightDp,
                                radius = keyRadius,
                                onClick = {
                                    when (kd.kind) {
                                        KeyKind.CTRL -> ctrl = !ctrl
                                        KeyKind.ALT -> alt = !alt
                                        KeyKind.IME -> onIme()
                                        KeyKind.SETTINGS -> onSettings()
                                        KeyKind.KEYBOARD -> onKeyboard()
                                        KeyKind.COPY -> onCopy()
                                        KeyKind.PASTE -> onPaste()
                                        KeyKind.HIDE -> onHide()
                                        KeyKind.FLOAT -> onFloat()
                                        KeyKind.ENTER -> deliverText(session, "\r", ctrl, alt)
                                        KeyKind.TEXT -> {
                                            deliverText(session, kd.send, ctrl, alt)
                                            if (ctrl || alt) {
                                                ctrl = false
                                                alt = false
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 单个按键：文字绝不超过键帽，描边低调，按下时缩放反馈由外部布局统一保证 */
@Composable
fun DroidKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fg: Color = LocalDroid.current.text,
    stroke: Boolean = false,
    active: Boolean = false,
    sub: String? = null,
    fontSize: TextUnit = 13.sp,
    height: Dp = 36.dp,
    mono: Boolean = false,
    bg: Color = Color.Transparent,
    radius: Dp = 10.dp,
    preserveFgOnPress: Boolean = false
) {
    val colors = LocalDroid.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val textColor by animateColorAsState(
        if (active || (pressed && !preserveFgOnPress)) colors.primary else fg,
        Motion.fastSpatial(), label = "keyColor"
    )
    val shape = squircle(radius)
    val pressBg = when {
        pressed || active -> colors.primary.copy(alpha = if (preserveFgOnPress) 0.14f else 0.18f)
        else -> bg
    }
    var m = modifier
        .height(height)
        .clip(shape)
        .background(pressBg)
    if (stroke) {
        m = m.border(
            1.dp,
            if (active) colors.primary.copy(alpha = 0.75f) else colors.outline,
            shape
        )
    }
    Box(
        m.clickable(interactionSource = src, indication = null, onClick = onClick).padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (sub != null) {
            DText(
                sub,
                size = (fontSize.value - 3f).coerceAtLeast(6f).sp,
                color = textColor.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.TopStart).padding(start = 3.dp, top = 1.dp),
                maxLines = 1
            )
        }
        DText(
            text = label,
            size = fontSize,
            color = textColor,
            weight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            align = TextAlign.Center,
            family = if (mono) FontFamily.Monospace else null
        )
    }
}

// ============================ 电脑式虚拟键盘（响应式：小屏矩形键帽 / 大屏横屏方形键帽） ============================

private fun k(
    label: String,
    send: String = label,
    kind: KeyKind = KeyKind.TEXT,
    slots: Float = 1f,
    shifted: String? = null
): KeyDef = KeyDef(label = label, kind = kind, send = send, shifted = shifted, weight = slots)

private const val EMPTY = "__EMPTY__"

private val KEY_SHIFT = k("Shift", send = "__SHIFT__", slots = 1.45f)
private val KEY_CAPS = k("Caps", send = "__CAPS__", slots = 1.6f)
private val KEY_TAB = k("Tab", send = "\t", slots = 1.4f)
private val KEY_ESC = k("Esc", send = "\u001b", slots = 1f)
private val KEY_BS = k("⌫", send = "\u007f", slots = 2f)
private val KEY_ENTER = k("Enter", send = "\r", slots = 1.75f)
private val KEY_CTRL = k("Ctrl", kind = KeyKind.CTRL, slots = 1.5f)
private val KEY_ALT = k("Alt", kind = KeyKind.ALT, slots = 1.5f)
private val KEY_SYMLAYER = k("符号", send = "__SYM__", slots = 1.5f)
private val KEY_ABCLAYER = k("ABC", send = "__SYM__", slots = 1.5f)
private val KEY_SPACE = k("空格", send = " ", slots = 7.5f)
private val KEY_UP = k("↑", send = "\u001b[A", slots = 1f)
private val KEY_LEFT = k("←", send = "\u001b[D", slots = 1f)
private val KEY_DOWN = k("↓", send = "\u001b[B", slots = 1f)
private val KEY_RIGHT = k("→", send = "\u001b[C", slots = 1f)
private val KEY_NONE = KeyDef("", send = EMPTY, weight = 1f)

private fun sp(w: Float): KeyDef = KeyDef("", send = EMPTY, weight = w)
private fun rowOf(vararg defs: KeyDef): List<KeyDef> = defs.toList()

/** 每行权重之和必须等于 15；QWERTY 三排逐排右移 0.35 / 0.65 / 0.55 格，模拟真实键盘错位 */
private val WIN_ABC_ROWS: List<List<KeyDef>> = listOf(
    rowOf(
        KEY_ESC,
        k("1", shifted = "!"), k("2", shifted = "@"), k("3", shifted = "#"), k("4", shifted = "$"),
        k("5", shifted = "%"), k("6", shifted = "^"), k("7", shifted = "&"), k("8", shifted = "*"),
        k("9", shifted = "("), k("0", shifted = ")"),
        k("-", shifted = "_"), k("=", shifted = "+"), KEY_BS
    ),
    rowOf(
        sp(0.35f), KEY_TAB,
        k("q"), k("w"), k("e"), k("r"), k("t"), k("y"), k("u"), k("i"), k("o"), k("p"),
        k("[", shifted = "{"), k("]", shifted = "}"), k("\\", shifted = "|"), sp(0.25f)
    ),
    rowOf(
        sp(0.65f), KEY_CAPS,
        k("a"), k("s"), k("d"), k("f"), k("g"), k("h"), k("j"), k("k"), k("l"),
        k(";", shifted = ":"), k("'", shifted = "\""), KEY_ENTER
    ),
    rowOf(
        sp(0.55f), KEY_SHIFT,
        k("z"), k("x"), k("c"), k("v"), k("b"), k("n"), k("m"),
        k(",", shifted = "<"), k(".", shifted = ">"), k("/", shifted = "?"),
        KEY_NONE, KEY_UP, KEY_NONE
    ),
    rowOf(
        KEY_CTRL, KEY_ALT, KEY_SYMLAYER, KEY_SPACE, KEY_LEFT, KEY_DOWN, KEY_RIGHT
    )
)

private val WIN_SYM_ROWS: List<List<KeyDef>> = listOf(
    rowOf(
        KEY_ESC,
        k("!"), k("@"), k("#"), k("$"), k("%"), k("^"), k("&"), k("*"), k("("), k(")"),
        k("_"), k("+"), KEY_BS
    ),
    rowOf(
        sp(0.35f), KEY_TAB,
        k("~"), k("`"), k("|"), k("\\"), k("/"), k("{"), k("}"), k("["), k("]"), k(";"), k(":"), k("\""), k("'"), sp(0.25f)
    ),
    rowOf(
        sp(0.65f), KEY_CAPS,
        k("-"), k("="), k("<"), k(">"), k(","), k("."), k("?"), k("!"), k("@"), k("#"), k("$"),
        KEY_ENTER
    ),
    rowOf(
        sp(0.55f), KEY_SHIFT,
        k("("), k(")"), k("{"), k("}"), k("["), k("]"), k("*"), k("&"), k("%"), k("^"),
        KEY_NONE, KEY_UP, KEY_NONE
    ),
    rowOf(
        KEY_CTRL, KEY_ALT, KEY_ABCLAYER, KEY_SPACE, KEY_LEFT, KEY_DOWN, KEY_RIGHT
    )
)

@Composable
fun VirtualKeyboard(
    session: TerminalSession,
    stroke: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onFloatToggle: (() -> Unit)? = null,
    floating: Boolean = false,
    fillHeight: Boolean = false
) {
    val colors = LocalDroid.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    var ctrl by remember { mutableStateOf(false) }
    var alt by remember { mutableStateOf(false) }
    var shift by remember { mutableStateOf(false) }
    var caps by remember { mutableStateOf(false) }
    var layer by remember { mutableStateOf(0) }

    val rows = if (layer == 0) WIN_ABC_ROWS else WIN_SYM_ROWS
    val cols = 15f
    val gapRatio = 0.16f
    // 只有大屏（>=600dp）或悬浮模式使用宽高一致的正方形键帽；
    // 小屏设备无论竖屏/横屏都用横向更长一点的键帽（高度 < 宽度），避免按键过高占空间
    val squareKeys = floating || configuration.screenWidthDp >= 600
    val keyAspect = if (squareKeys) 1.0f else 0.74f

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val availPx = constraints.maxWidth.toFloat()
        val cellPx = availPx / (cols + (cols - 1f) * gapRatio)
        val gapPx = cellPx * gapRatio
        val keyPx = cellPx * keyAspect
        val cellDp = with(density) { cellPx.toDp() }
        val gapDp = with(density) { gapPx.toDp() }
        val keyHeightDp = with(density) { keyPx.toDp() }
        val keyRadius = (cellDp.value * (if (squareKeys) 0.32f else 0.27f)).coerceIn(6f, 12f).dp
        val innerPadPx = with(density) { 4.dp.toPx() }

        // 收集两个图层所有可能出现的文字，按各自键宽（支持小数格）计算统一字号
        val candidates = remember {
            val list = ArrayList<Pair<String, Float>>()
            fun add(text: String, slots: Float) { if (text.isNotEmpty()) list.add(text to slots) }
            for (r in WIN_ABC_ROWS + WIN_SYM_ROWS) {
                for (key in r) {
                    val slots = key.weight
                    when {
                        key.send == EMPTY -> {}
                        key.send == "__SHIFT__" -> add("Shift", slots)
                        key.send == "__CAPS__" -> add("Caps", slots)
                        key.send == "__SYM__" -> {
                            add("符号", slots); add("ABC", slots)
                        }
                        key.kind == KeyKind.CTRL -> add("Ctrl", slots)
                        key.kind == KeyKind.ALT -> add("Alt", slots)
                        key.label.length == 1 && key.label[0] in 'a'..'z' -> {
                            add(key.label.lowercase(), slots)
                            add(key.label.uppercase(), slots)
                        }
                        else -> {
                            add(key.label, slots)
                            key.shifted?.let { add(it, slots) }
                        }
                    }
                }
            }
            list
        }
        val fontSp = rememberUniformFontSp(
            candidates = candidates,
            cellPx = cellPx,
            gapPx = gapPx,
            innerPaddingPx = innerPadPx,
            capSp = if (squareKeys) 13.5f else 12.5f
        )

        // 0.2.1 修复：只有调用方明确要求填满固定容器（横屏固定面板 / 悬浮面板）才拉伸行高；
        // 竖屏固定键盘位于普通 Column，maxHeight 是整屏剩余高度，不能被当成固定高度。
        val boundedH = fillHeight && constraints.hasBoundedHeight && constraints.maxHeight in 1..100000
        val outerPadPx = with(density) { 8.dp.toPx() }
        val headerHeightPx = if (!floating) with(density) { 24.dp.toPx() } else 0f
        val rowGapCount = (rows.size - 1) + (if (!floating) 1 else 0)
        // 0.2.0：有固定高度时，电脑键盘按键自动拉高（不要求正方形），把整个容器高度填满，
        // 从而与工具栏容器长宽完全一致；切换时在同一位置以同样大小淡入淡出。
        val boundedKeyHeightPx = if (boundedH) {
            val avail = constraints.maxHeight - outerPadPx - headerHeightPx - gapPx * rowGapCount
            (avail / rows.size).coerceIn(
                with(density) { 12.dp.toPx() },
                maxOf(with(density) { 12.dp.toPx() }, cellPx * 1.15f)
            )
        } else -1f
        val keyHeightDpFinal = if (boundedKeyHeightPx > 0f) with(density) { boundedKeyHeightPx.toDp() } else keyHeightDp
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(gapDp)
        ) {
            if (!floating) {
                Row(
                    Modifier.fillMaxWidth().height(with(density) { headerHeightPx.toDp() }),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DText(
                        if (floating) "电脑键盘 · 悬浮" else "电脑键盘",
                        size = 12.sp,
                        color = colors.textDim,
                        weight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.weight(1f))
                    if (floating && onFloatToggle != null) {
                        val chipShape = squircle(9.dp)
                        Box(
                            Modifier
                                .clip(chipShape)
                                .background(DroidPalette.desaturate(colors.primary, 0.4f).copy(alpha = 0.18f))
                                .then(if (stroke) Modifier.border(1.dp, colors.outline, chipShape) else Modifier)
                                .clickable(onClick = onFloatToggle)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            DText("悬浮●", size = 11.5.sp, color = colors.text, weight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    val chipShape = squircle(9.dp)
                    Box(
                        Modifier
                            .clip(chipShape)
                            .then(if (stroke) Modifier.border(1.dp, colors.outline, chipShape) else Modifier)
                            .clickable(onClick = onBack)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        DText("返回工具栏", size = 11.5.sp, color = colors.text.copy(alpha = 0.86f), weight = FontWeight.SemiBold)
                    }
                }

            }

            rows.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(keyHeightDpFinal),
                    horizontalArrangement = Arrangement.spacedBy(gapDp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (key in row) {
                        if (key.send == EMPTY) {
                            Spacer(Modifier.weight(key.weight).height(keyHeightDpFinal))
                            continue
                        }
                        val upper = shift xor caps
                        val isLayerKey = key.send == "__SYM__"
                        val isCaps = key.send == "__CAPS__"
                        val isShift = key.send == "__SHIFT__"
                        val active = (key.kind == KeyKind.CTRL && ctrl) || (key.kind == KeyKind.ALT && alt) ||
                            (isShift && shift) || (isCaps && caps)
                        val label = when {
                            isLayerKey -> if (layer == 0) "符号" else "ABC"
                            key.kind == KeyKind.CTRL -> "Ctrl"
                            key.kind == KeyKind.ALT -> "Alt"
                            key.label.length == 1 && key.label[0] in 'a'..'z' -> if (upper) key.label.uppercase() else key.label
                            else -> key.label
                        }
                        DroidKey(
                            label = label,
                            modifier = Modifier.weight(key.weight),
                            fg = colors.text,
                            stroke = stroke,
                            active = active,
                            fontSize = fontSp.sp,
                            height = keyHeightDpFinal,
                            radius = keyRadius,
                            onClick = {
                                when {
                                    key.kind == KeyKind.CTRL -> ctrl = !ctrl
                                    key.kind == KeyKind.ALT -> alt = !alt
                                    isShift -> shift = !shift
                                    isCaps -> caps = !caps
                                    isLayerKey -> layer = if (layer == 0) 1 else 0
                                    else -> {
                                        var text = key.send
                                        if (layer == 0 && key.label.length == 1) {
                                            val c = key.label[0]
                                            if (c in 'a'..'z') {
                                                text = if (upper) c.uppercaseChar().toString() else c.toString()
                                            } else if (shift && key.shifted != null) {
                                                text = key.shifted
                                            }
                                        }
                                        deliverText(session, text, ctrl, alt)
                                        if (ctrl || alt || shift) {
                                            ctrl = false
                                            alt = false
                                            shift = false
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
