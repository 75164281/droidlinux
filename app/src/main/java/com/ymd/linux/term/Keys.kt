package com.ymd.linux.term

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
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
private val KEY_SPACE = k("空格", send = " ", slots = 6.0f)
private val KEY_BAR = k("▤", send = "__BAR__", slots = 1.5f)
private val KEY_UP = k("↑", send = "\u001b[A", slots = 1f)
private val KEY_LEFT = k("←", send = "\u001b[D", slots = 1f)
private val KEY_DOWN = k("↓", send = "\u001b[B", slots = 1f)
private val KEY_RIGHT = k("→", send = "\u001b[C", slots = 1f)
private val KEY_NONE = KeyDef("", send = EMPTY, weight = 1f)

private fun gap(w: Float): Pair<KeyDef?, Float> = null to w

private data class KeyPlacement(
    val def: KeyDef,
    val col: Float,
    val row: Int,
    val w: Float = 1f,
    val h: Int = 1,
    val lShape: Boolean = false
)

private val KEY_SLASH = k("/", shifted = "?")

/** 0.3.3 第 5 条：16 列栅格键盘。回车占右下 2×2 栅格中的三个格，连成 L 形；
 *  方向键为倒梯形（上键居中，左/下/右在同一排）；斜杠移到最右下角。 */
private fun buildKeyboard(layer: Int): List<KeyPlacement> {
    val out = ArrayList<KeyPlacement>()
    fun row(r: Int, vararg sl: Pair<KeyDef?, Float>) {
        var x = 0f
        for ((d, w) in sl) {
            if (d != null && d.send != EMPTY) out.add(KeyPlacement(d, x, r, w))
            x += w
        }
    }
    if (layer == 0) {
        row(
            0,
            KEY_ESC to 1f,
            k("1", shifted = "!") to 1f, k("2", shifted = "@") to 1f, k("3", shifted = "#") to 1f,
            k("4", shifted = "$") to 1f, k("5", shifted = "%") to 1f, k("6", shifted = "^") to 1f,
            k("7", shifted = "&") to 1f, k("8", shifted = "*") to 1f, k("9", shifted = "(") to 1f,
            k("0", shifted = ")") to 1f, k("-", shifted = "_") to 1f, k("=", shifted = "+") to 1f,
            KEY_BS to 3f
        )
        row(
            1,
            gap(0.5f), KEY_TAB to 1.5f,
            k("q") to 1f, k("w") to 1f, k("e") to 1f, k("r") to 1f, k("t") to 1f,
            k("y") to 1f, k("u") to 1f, k("i") to 1f, k("o") to 1f, k("p") to 1f,
            k("[", shifted = "{") to 1f, k("]", shifted = "}") to 1f, k("\\", shifted = "|") to 1.5f,
            gap(0.5f)
        )
        row(
            2,
            gap(0.6f), KEY_CAPS to 1.6f,
            k("a") to 1f, k("s") to 1f, k("d") to 1f, k("f") to 1f, k("g") to 1f,
            k("h") to 1f, k("j") to 1f, k("k") to 1f, k("l") to 1f,
            k(";", shifted = ":") to 1f, k("'", shifted = "\"") to 1f, gap(0.8f)
        )
        row(
            3,
            gap(0.55f), KEY_SHIFT to 1.45f,
            k("z") to 1f, k("x") to 1f, k("c") to 1f, k("v") to 1f, k("b") to 1f,
            k("n") to 1f, k("m") to 1f,
            k(",", shifted = "<") to 1f, k(".", shifted = ">") to 1f,
            gap(1f), gap(1f), KEY_UP to 1f
        )
        row(
            4,
            KEY_CTRL to 1.5f, KEY_ALT to 1.5f, KEY_SYMLAYER to 1.5f, KEY_SPACE to 6f, KEY_BAR to 1.5f,
            KEY_LEFT to 1f, KEY_DOWN to 1f, KEY_RIGHT to 1f, KEY_SLASH to 1f
        )
    } else {
        row(
            0,
            KEY_ESC to 1f,
            k("!") to 1f, k("@") to 1f, k("#") to 1f, k("$") to 1f, k("%") to 1f,
            k("^") to 1f, k("&") to 1f, k("*") to 1f, k("(") to 1f, k(")") to 1f,
            k("_") to 1f, k("+") to 1f, KEY_BS to 3f
        )
        row(
            1,
            gap(0.5f), KEY_TAB to 1.5f,
            k("~") to 1f, k("`") to 1f, k("|") to 1f, k("\\") to 1f, k("/") to 1f,
            k("{") to 1f, k("}") to 1f, k("[") to 1f, k("]") to 1f, k(";") to 1f,
            k(":") to 1f, k("\"") to 1f, k("'") to 1f, gap(1f)
        )
        row(
            2,
            gap(0.6f), KEY_CAPS to 1.6f,
            k("-") to 1f, k("=") to 1f, k("<") to 1f, k(">") to 1f, k(",") to 1f,
            k(".") to 1f, k("?") to 1f, k("!") to 1f, k("@") to 1f, k("#") to 1f, k("$") to 1f,
            gap(0.8f)
        )
        row(
            3,
            gap(0.55f), KEY_SHIFT to 1.45f,
            k("(") to 1f, k(")") to 1f, k("{") to 1f, k("}") to 1f, k("[") to 1f,
            k("]") to 1f, k("*") to 1f, k("&") to 1f, k("%") to 1f,
            gap(1f), gap(1f), KEY_UP to 1f
        )
        row(
            4,
            KEY_CTRL to 1.5f, KEY_ALT to 1.5f, KEY_ABCLAYER to 1.5f, KEY_SPACE to 6f, KEY_BAR to 1.5f,
            KEY_LEFT to 1f, KEY_DOWN to 1f, KEY_RIGHT to 1f, KEY_SLASH to 1f
        )
    }
    // L 形回车：占第 3 行最右 1 格 + 第 4 行最右 2 格，外接框 2×2
    out.add(KeyPlacement(KEY_ENTER, 14f, 2, 2f, 2, lShape = true))
    return out
}

private fun roundedLPath(w: Float, h: Float, x0: Float, y0: Float, radius: Float): Path {
    val r = minOf(radius, x0 * 0.42f, (w - x0) * 0.42f, y0 * 0.42f, (h - y0) * 0.42f).coerceAtLeast(1f)
    val pts = listOf(
        Offset(x0, 0f), Offset(w, 0f), Offset(w, h),
        Offset(0f, h), Offset(0f, y0), Offset(x0, y0)
    )
    fun unit(dx: Float, dy: Float): Offset {
        val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.0001f)
        return Offset(dx / len, dy / len)
    }
    val path = Path()
    for (i in pts.indices) {
        val cur = pts[i]
        val prev = pts[(i - 1 + pts.size) % pts.size]
        val next = pts[(i + 1) % pts.size]
        val uIn = unit(prev.x - cur.x, prev.y - cur.y)
        val uOut = unit(next.x - cur.x, next.y - cur.y)
        val pIn = Offset(cur.x + uIn.x * r, cur.y + uIn.y * r)
        val pOut = Offset(cur.x + uOut.x * r, cur.y + uOut.y * r)
        if (i == 0) path.moveTo(pIn.x, pIn.y) else path.lineTo(pIn.x, pIn.y)
        path.quadraticBezierTo(cur.x, cur.y, pOut.x, pOut.y)
    }
    path.close()
    return path
}

@Composable
private fun DroidLKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cellW: Dp,
    gap: Dp,
    rowH: Dp,
    fontSize: TextUnit,
    stroke: Boolean
) {
    val colors = LocalDroid.current
    val density = LocalDensity.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val textColor by animateColorAsState(
        if (pressed) colors.primary else colors.text,
        Motion.fastSpatial(), label = "lKeyColor"
    )
    val wPx = with(density) { (cellW * 2 + gap).toPx() }
    val hPx = with(density) { (rowH * 2 + gap).toPx() }
    val x0Px = with(density) { (cellW + gap).toPx() }
    val y0Px = with(density) { (rowH + gap).toPx() }
    val rPx = with(density) { (cellW.value * 0.32f).coerceIn(6f, 12f).dp.toPx() }
    val shape = remember(wPx, hPx, x0Px, y0Px, rPx) {
        object : Shape {
            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
                Outline.Generic(roundedLPath(size.width, size.height, x0Px, y0Px, rPx))
        }
    }
    var m = modifier.clip(shape).background(if (pressed) colors.primary.copy(alpha = 0.18f) else Color.Transparent)
    if (stroke) m = m.border(1.dp, colors.outline, shape)
    Box(m.clickable(interactionSource = src, indication = null, onClick = onClick)) {
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(rowH),
            contentAlignment = Alignment.Center
        ) {
            DText(label, size = fontSize, color = textColor, weight = if (pressed) FontWeight.Bold else FontWeight.Medium, maxLines = 1, align = TextAlign.Center)
        }
    }
}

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
    var ctrl by remember { mutableStateOf(false) }
    var alt by remember { mutableStateOf(false) }
    var shift by remember { mutableStateOf(false) }
    var caps by remember { mutableStateOf(false) }
    var layer by remember { mutableStateOf(0) }

    val placements = remember(layer) { buildKeyboard(layer) }
    val cols = 16f
    val gapRatio = 0.16f

    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
        val availPx = constraints.maxWidth.toFloat()
        val cellPx = availPx / (cols + (cols - 1f) * gapRatio)
        val gapPx = cellPx * gapRatio
        val boundedH = fillHeight && constraints.hasBoundedHeight && constraints.maxHeight in 1..100000
        val rowHPx = if (boundedH) {
            ((constraints.maxHeight - gapPx * 4f) / 5f).coerceAtLeast(with(density) { 12.dp.toPx() })
        } else cellPx
        val cellDp = with(density) { cellPx.toDp() }
        val gapDp = with(density) { gapPx.toDp() }
        val rowHDp = with(density) { rowHPx.toDp() }
        val totalHDp = rowHDp * 5 + gapDp * 4
        val keyRadius = (cellDp.value * 0.32f).coerceIn(6f, 12f).dp
        val innerPadPx = with(density) { 4.dp.toPx() }

        val candidates = remember(placements) {
            val list = ArrayList<Pair<String, Float>>()
            for (p in placements) {
                val d = p.def
                if (d.send == EMPTY) continue
                val slots = p.w
                when {
                    d.send == "__SHIFT__" -> list.add("Shift" to slots)
                    d.send == "__BAR__" -> list.add("▤" to slots)
                    d.send == "__CAPS__" -> list.add("Caps" to slots)
                    d.send == "__SYM__" -> { list.add("符号" to slots); list.add("ABC" to slots) }
                    d.kind == KeyKind.CTRL -> list.add("Ctrl" to slots)
                    d.kind == KeyKind.ALT -> list.add("Alt" to slots)
                    else -> {
                        list.add(d.label to slots)
                        if (d.label.length == 1 && d.label[0] in 'a'..'z') {
                            list.add(d.label.lowercase() to slots)
                            list.add(d.label.uppercase() to slots)
                        }
                        d.shifted?.let { list.add(it to slots) }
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
            capSp = 13.5f
        )

        fun labelOf(key: KeyDef): String {
            val isLayer = key.send == "__SYM__"
            return when {
                isLayer -> if (layer == 0) "符号" else "ABC"
                key.kind == KeyKind.CTRL -> "Ctrl"
                key.kind == KeyKind.ALT -> "Alt"
                key.label.length == 1 && key.label[0] in 'a'..'z' -> {
                    if (shift xor caps) key.label.uppercase() else key.label
                }
                else -> key.label
            }
        }

        fun handleKey(key: KeyDef) {
            val isLayer = key.send == "__SYM__"
            val isCaps = key.send == "__CAPS__"
            val isShift = key.send == "__SHIFT__"
            when {
                key.send == "__BAR__" -> onBack()
                key.kind == KeyKind.CTRL -> ctrl = !ctrl
                key.kind == KeyKind.ALT -> alt = !alt
                isShift -> shift = !shift
                isCaps -> caps = !caps
                isLayer -> layer = if (layer == 0) 1 else 0
                else -> {
                    var text = key.send
                    val upper = shift xor caps
                    if (layer == 0 && key.label.length == 1) {
                        val c = key.label[0]
                        if (c in 'a'..'z') text = if (upper) c.uppercaseChar().toString() else c.toString()
                        else if (shift && key.shifted != null) text = key.shifted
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

        Box(Modifier.fillMaxWidth().height(totalHDp)) {
            for (p in placements) {
                if (p.def.send == EMPTY) continue
                val xDp = with(density) { (p.col * (cellPx + gapPx)).toDp() }
                val yDp = with(density) { (p.row * (rowHPx + gapPx)).toDp() }
                val wDp = with(density) { (p.w * (cellPx + gapPx) - gapPx).toDp() }
                val hDp = with(density) { (p.h * rowHPx + (p.h - 1) * gapPx).toDp() }
                val active = (p.def.kind == KeyKind.CTRL && ctrl) || (p.def.kind == KeyKind.ALT && alt) ||
                    (p.def.send == "__SHIFT__" && shift) || (p.def.send == "__CAPS__" && caps)
                if (p.lShape) {
                    DroidLKey(
                        label = p.def.label,
                        onClick = { handleKey(p.def) },
                        modifier = Modifier.offset(xDp, yDp).width(wDp).height(hDp),
                        cellW = cellDp,
                        gap = gapDp,
                        rowH = rowHDp,
                        fontSize = fontSp.sp,
                        stroke = stroke
                    )
                } else {
                    DroidKey(
                        label = labelOf(p.def),
                        modifier = Modifier.offset(xDp, yDp).width(wDp),
                        fg = colors.text,
                        stroke = stroke,
                        active = active,
                        fontSize = fontSp.sp,
                        height = hDp,
                        radius = keyRadius,
                        onClick = { handleKey(p.def) }
                    )
                }
            }
        }
    }
}
