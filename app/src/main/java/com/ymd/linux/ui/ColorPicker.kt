package com.ymd.linux.ui

import android.graphics.Color as AColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.ui.theme.LocalDroid
import kotlin.math.roundToInt

/**
 * 0.0.6 全功能无级取色器：
 *  - 上方一大块 HSV 明度/饱和度取色区，手指按住拖动可选任意颜色
 *  - 中间色相渐变条 + 原颜色/新颜色两个色块
 *  - 下方可直接输入 HEX 颜色代码（#RRGGBB 或 #AARRGGBB）
 */
@Composable
fun ColorPickerDialog(
    title: String,
    initialColor: Int,
    onDismiss: () -> Unit,
    widthMax: Dp = 400.dp,
    onPick: (Int) -> Unit
) {
    val colors = LocalDroid.current
    val initialHsv = remember(initialColor) {
        FloatArray(3).also { AColor.colorToHSV(initialColor, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var alpha by remember { mutableFloatStateOf((initialColor ushr 24 and 0xFF) / 255f) }
    var hexText by remember { mutableStateOf(toHex(initialColor)) }
    var hexError by remember { mutableStateOf(false) }

    fun currentArgb(): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        val rgb = AColor.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))) and 0x00FFFFFF
        return (a shl 24) or rgb
    }

    fun syncHexFromHsv() {
        hexText = toHex(currentArgb())
        hexError = false
    }

    val working = Color(currentArgb())
    val original = Color(initialColor)

    // 0.2.0：取消/使用按钮固定在弹窗底部不随内容滚动；可滚动取色区高度自适应剩余空间，
    // 即使系统字体调大也能直接看到并点到两个按钮，且不会超出卡片范围。
    val maxPickerHeight = (LocalConfiguration.current.screenHeightDp * 0.46f).dp.coerceAtLeast(150.dp)
    DDialog(onDismiss = onDismiss, title = title, widthMax = widthMax) {
      Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = maxPickerHeight).scrollIsolation().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ———— 大面积任意取色区（饱和度 × 明度） ————
            val pureHue = Color(AColor.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), 1f, 1f)))
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(squircle(18.dp))
                    .border(1.dp, colors.outline, squircle(18.dp))
                    .pointerInput(Unit) {
                        fun update(pos: Offset) {
                            sat = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            value = 1f - (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            syncHexFromHsv()
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            update(down.position)
                            drag(down.id) { change ->
                                update(change.position)
                                change.consume()
                            }
                        }
                    }
            ) {
                drawRect(Brush.horizontalGradient(listOf(Color.White, pureHue)))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val px = sat * size.width
                val py = (1f - value) * size.height
                drawCircle(Color.Black.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = Offset(px, py), style = Stroke(4.dp.toPx()))
                drawCircle(Color.White, radius = 11.dp.toPx(), center = Offset(px, py), style = Stroke(2.5.dp.toPx()))
                drawCircle(working, radius = 8.dp.toPx(), center = Offset(px, py))
            }

            // ———— 色相渐变条（彩虹渐变 + 滑块） ————
            val hueColors = listOf(
                Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00),
                Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000)
            )
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .pointerInput(Unit) {
                        fun update(pos: Offset) {
                            hue = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f
                            syncHexFromHsv()
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            update(down.position)
                            drag(down.id) { change ->
                                update(change.position)
                                change.consume()
                            }
                        }
                    }
            ) {
                val barTop = 6.dp.toPx()
                val barH = size.height - 12.dp.toPx()
                drawRoundRect(
                    brush = Brush.horizontalGradient(hueColors),
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width, barH),
                    cornerRadius = CornerRadius(barH / 2f)
                )
                val cx = (hue.coerceIn(0f, 360f) / 360f) * size.width
                val cy = size.height / 2f
                val r = 10.dp.toPx()
                drawCircle(Color.White.copy(alpha = 0.9f), radius = r + 3.dp.toPx(), center = Offset(cx, cy))
                drawCircle(Color(AColor.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), 1f, 1f))), radius = r, center = Offset(cx, cy))
                drawCircle(Color.White, radius = r, center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
            }

            // ———— 两个色块：原颜色 / 新颜色 ————
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SwatchBlock("原颜色", original, toHex(initialColor), Modifier.weight(1f))
                SwatchBlock("新颜色", working, toHex(currentArgb()), Modifier.weight(1f))
            }

            // ———— HEX 输入 ————
            DText("颜色代码（HEX）", size = 12.sp, color = colors.textDim, weight = FontWeight.SemiBold)
            DTextField(
                value = hexText,
                onChange = { raw ->
                    val filtered = raw.uppercase().filter { it in "0123456789ABCDEF#" }.take(9)
                    hexText = filtered
                    val p = parseHex(filtered)
                    if (p != null) {
                        hexError = false
                        alpha = ((p ushr 24 and 0xFF) / 255f)
                        val hsv = FloatArray(3).also { AColor.colorToHSV(p, it) }
                        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                    } else {
                        hexError = filtered.length > 1
                    }
                },
                placeholder = "#RRGGBB",
                modifier = Modifier.fillMaxWidth()
            )
            if (hexError) {
                DText("请输入 6 位（RRGGBB）或 8 位（AARRGGBB）十六进制颜色", size = 11.sp, color = colors.error)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                DText("预设", size = 12.sp, color = colors.textDim, weight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0xFF3FD9A4, 0xFF9CC48A, 0xFFE0457B, 0xFF5B8DEF, 0xFFFF9F43, 0xFF9B6BFF).forEach { v ->
                        val c = Color(v.toInt())
                        Box(
                            Modifier
                                .weight(1f)
                                .height(26.dp)
                                .clip(squircle(9.dp))
                                .background(c)
                                .border(1.dp, colors.outline, squircle(9.dp))
                                .droidClick {
                                    val p = v.toInt()
                                    alpha = ((p ushr 24 and 0xFF) / 255f)
                                    val hsv = FloatArray(3).also { AColor.colorToHSV(p, it) }
                                    hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                    syncHexFromHsv()
                                }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // 固定在可滚动区域之外：始终直接可见、可直接点击
        DConfirmButtons(
            confirmText = "使用这个颜色",
            onConfirm = {
                val p = parseHex(hexText)
                if (p == null) {
                    hexError = true
                } else {
                    onPick(p)
                }
            },
            onDismiss = onDismiss
        )
      }
    }
}

@Composable
private fun SwatchBlock(label: String, color: Color, hex: String, modifier: Modifier = Modifier) {
    val colors = LocalDroid.current
    Column(modifier) {
        DText(label, size = 11.sp, color = colors.textDim, weight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(squircle(13.dp))
                .background(color)
                .border(1.dp, colors.outlineStrong, squircle(13.dp))
        )
        Spacer(Modifier.height(3.dp))
        DText(hex, size = 11.sp, color = colors.textDim, family = androidx.compose.ui.text.font.FontFamily.Monospace)
    }
}

fun toHex(argb: Int): String {
    val h = Integer.toHexString(argb).uppercase().padStart(8, '0')
    // 不透明颜色显示 #RRGGBB，带透明度显示 #AARRGGBB
    return if (h.startsWith("FF")) "#" + h.substring(2) else "#$h"
}

fun parseHex(raw: String): Int? {
    val s = raw.trim().removePrefix("#")
    if (s.length != 6 && s.length != 8) return null
    return try {
        if (s.length == 6) (0xFF000000L or s.toLong(16)).toInt()
        else java.lang.Long.parseLong(s, 16).toInt()
    } catch (_: Throwable) {
        null
    }
}
