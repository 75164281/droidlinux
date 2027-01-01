package com.ymd.linux.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.ymd.linux.core.AppSettings

/**
 * 终端配色：每种预设包含 背景色 / 前景色 / 光标色 / 16 种 ANSI 颜色。
 * "theme"（跟随主题）会从全局自研配色里取背景、前景和光标色。
 */
data class TerminalStyle(
    val id: String,
    val label: String,
    val bg: Color,
    val fg: Color,
    val cursor: Color,
    val palette: IntArray
)

object TerminalPalettes {

    val presets: List<Pair<String, String>> = listOf(
        "theme" to "跟随主题",
        "midnight" to "午夜蓝",
        "dracula" to "德古拉",
        "tokyo" to "东京夜",
        "forest" to "森林",
        "amber" to "琥珀",
        "custom" to "自定义"
    )

    private val midnight = intArrayOf(
        0xFF484F58.toInt(), 0xFFFF7B72.toInt(), 0xFF3FB950.toInt(), 0xFFD29922.toInt(),
        0xFF58A6FF.toInt(), 0xFFBC8CFF.toInt(), 0xFF39C5CF.toInt(), 0xFFB1BAC4.toInt(),
        0xFF6E7681.toInt(), 0xFFFFA198.toInt(), 0xFF56D364.toInt(), 0xFFE3B341.toInt(),
        0xFF79C0FF.toInt(), 0xFFD2A8FF.toInt(), 0xFF56D4DD.toInt(), 0xFFF0F6FC.toInt()
    )
    private val dracula = intArrayOf(
        0xFF21222C.toInt(), 0xFFFF5555.toInt(), 0xFF50FA7B.toInt(), 0xFFF1FA8C.toInt(),
        0xFFBD93F9.toInt(), 0xFFFF79C6.toInt(), 0xFF8BE9FD.toInt(), 0xFFF8F8F2.toInt(),
        0xFF6272A4.toInt(), 0xFFFF6E6E.toInt(), 0xFF69FF94.toInt(), 0xFFFFFFA5.toInt(),
        0xFFD6ACFF.toInt(), 0xFFFF92DF.toInt(), 0xFFA4FFFF.toInt(), 0xFFFFFFFF.toInt()
    )
    private val tokyo = intArrayOf(
        0xFF15161E.toInt(), 0xFFF7768E.toInt(), 0xFF9ECE6A.toInt(), 0xFFE0AF68.toInt(),
        0xFF7AA2F7.toInt(), 0xFFBB9AF7.toInt(), 0xFF7DCFFF.toInt(), 0xFFA9B1D6.toInt(),
        0xFF414868.toInt(), 0xFFF7768E.toInt(), 0xFF9ECE6A.toInt(), 0xFFE0AF68.toInt(),
        0xFF7AA2F7.toInt(), 0xFFBB9AF7.toInt(), 0xFF7DCFFF.toInt(), 0xFFC0CAF5.toInt()
    )
    private val forest = intArrayOf(
        0xFF1B2E24.toInt(), 0xFFE06C75.toInt(), 0xFF7FD88F.toInt(), 0xFFE5C07B.toInt(),
        0xFF61AFEF.toInt(), 0xFFC678DD.toInt(), 0xFF56B6C2.toInt(), 0xFFD8F3DC.toInt(),
        0xFF3E5C4B.toInt(), 0xFFFF8A8A.toInt(), 0xFF95D5B2.toInt(), 0xFFF5D68A.toInt(),
        0xFF82AAFF.toInt(), 0xFFDDA0EE.toInt(), 0xFF7AD7E0.toInt(), 0xFFF1FFF5.toInt()
    )
    private val amber = intArrayOf(
        0xFF3A2A14.toInt(), 0xFFFF6B5E.toInt(), 0xFF9BCB5A.toInt(), 0xFFFFB547.toInt(),
        0xFF6FA8FF.toInt(), 0xFFE08BC9.toInt(), 0xFF56C8C8.toInt(), 0xFFFFE8C2.toInt(),
        0xFF6B5230.toInt(), 0xFFFF8A7E.toInt(), 0xFFB6DE78.toInt(), 0xFFFFC86B.toInt(),
        0xFF8CBBFF.toInt(), 0xFFEEA5DA.toInt(), 0xFF74DADA.toInt(), 0xFFFFF5E3.toInt()
    )
    private val lightAnsi = intArrayOf(
        0xFF1F2328.toInt(), 0xFFCF222E.toInt(), 0xFF116329.toInt(), 0xFF9A6700.toInt(),
        0xFF0969DA.toInt(), 0xFF8250DF.toInt(), 0xFF1B7C83.toInt(), 0xFF6E7781.toInt(),
        0xFF57606A.toInt(), 0xFFA40E26.toInt(), 0xFF1A7F37.toInt(), 0xFFBF8700.toInt(),
        0xFF218BFF.toInt(), 0xFFA475F9.toInt(), 0xFF3192AA.toInt(), 0xFF8C959F.toInt()
    )

    fun resolve(s: AppSettings, colors: DroidColors): TerminalStyle {
        return when (s.termPalette) {
            "midnight" -> TerminalStyle("midnight", "午夜蓝", Color(0xFF0D1117), Color(0xFFE6EDF3), Color(0xFF58A6FF), midnight)
            "dracula" -> TerminalStyle("dracula", "德古拉", Color(0xFF282A36), Color(0xFFF8F8F2), Color(0xFFFF79C6), dracula)
            "tokyo" -> TerminalStyle("tokyo", "东京夜", Color(0xFF1A1B26), Color(0xFFC0CAF5), Color(0xFF7AA2F7), tokyo)
            "forest" -> TerminalStyle("forest", "森林", Color(0xFF0F1A14), Color(0xFFD8F3DC), Color(0xFF7FD88F), forest)
            "amber" -> TerminalStyle("amber", "琥珀", Color(0xFF1A130A), Color(0xFFFFE8C2), Color(0xFFFFB547), amber)
            "custom" -> TerminalStyle("custom", "自定义", Color(s.termCustomBg), Color(s.termCustomFg), Color(s.termCustomCursor), if (colors.dark) forest else lightAnsi)
            else -> TerminalStyle(
                id = "theme", label = "跟随主题",
                bg = colors.bg, fg = colors.text, cursor = colors.primary,
                palette = if (colors.dark) forest else lightAnsi
            )
        }
    }
}

fun Color.toArgbInt(): Int = this.toArgb()