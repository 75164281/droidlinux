package com.ymd.linux.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ymd.linux.core.AppSettings
import com.ymd.linux.ui.theme.DroidColors
import com.ymd.linux.ui.theme.DroidPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 背景（v0.0.4）。
 *  - 纯色：深色纯黑、浅色纯白
 *  - 主题渐变：由当前主题色自动生成的多层渐变（带柔光，液态玻璃折射/模糊才有东西可看）
 *  - 自定义渐变：自己选两个颜色
 *  - 壁纸：从相册选图，可调主题调色强度（压暗）、模糊度、不透明度
 */
@Composable
fun DroidBackground(colors: DroidColors, s: AppSettings, modifier: Modifier = Modifier) {
    when (s.bgMode) {
        1 -> ThemeGradient(colors, modifier)
        2 -> CustomGradient(colors, s, modifier)
        3 -> WallpaperBackground(colors, s, modifier)
        else -> Box(modifier.fillMaxSize().background(colors.bg))
    }
}

/** 解析多色标（逗号分隔的 ARGB 整数）；不合法项忽略 */
fun parseBgStops(raw: String): List<Int> =
    raw.split(',').mapNotNull { it.trim().toIntOrNull() }

/** 自定义渐变的实际颜色列表：优先多色标，否则回退旧版两个颜色 */
fun customGradientColors(s: AppSettings, colors: DroidColors): List<Color> {
    val stops = parseBgStops(s.bgStops)
    if (stops.size >= 2) return stops.map { Color(it) }
    val c1 = if (stops.size == 1) Color(stops[0]) else if (s.bgColor1 != 0) Color(s.bgColor1) else colors.primary
    val c2 = if (s.bgColor2 != 0) Color(s.bgColor2) else colors.bg
    return listOf(c1, DroidPalette.blend(c1, colors.bg, 0.55f), colors.bg, c2)
}

/** 渐变方向：0..7 八个方向，8 动态渐变 */
val GRAD_DIR_LABELS = listOf(
    "从上到下", "从下到上", "从左到右", "从右到左",
    "左上到右下", "右上到左下", "左下到右上", "右下到左上", "动态渐变"
)

@Composable
private fun CustomGradient(colors: DroidColors, s: AppSettings, modifier: Modifier) {
    val list = customGradientColors(s, colors)
    val dir = s.bgGradDir.coerceIn(0, 8)
    val transition = rememberInfiniteTransition(label = "bgGradient")
    val phase by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "bgPhase"
    )
    Box(modifier.fillMaxSize().drawBehind {
        val w = size.width; val h = size.height
        fun lin(start: Offset, end: Offset) = Brush.linearGradient(list, start = start, end = end)
        when (dir) {
            0 -> drawRect(lin(Offset(w / 2, 0f), Offset(w / 2, h)))
            1 -> drawRect(lin(Offset(w / 2, h), Offset(w / 2, 0f)))
            2 -> drawRect(lin(Offset(0f, h / 2), Offset(w, h / 2)))
            3 -> drawRect(lin(Offset(w, h / 2), Offset(0f, h / 2)))
            4 -> drawRect(lin(Offset(0f, 0f), Offset(w, h)))
            5 -> drawRect(lin(Offset(w, 0f), Offset(0f, h)))
            6 -> drawRect(lin(Offset(0f, h), Offset(w, 0f)))
            7 -> drawRect(lin(Offset(w, h), Offset(0f, 0f)))
            else -> {
                // 动态渐变：渐变方向缓慢平移 + 一层呼吸柔光
                val x = -w + phase * 2f * w
                drawRect(lin(Offset(x, 0f), Offset(x + w, h)))
                drawRect(lin(Offset(x + w, h), Offset(x, 0f)), alpha = 0.35f)
                val cx = w * (0.2f + 0.6f * phase)
                val cy = h * (0.25f + 0.5f * (1f - phase))
                drawRect(
                    Brush.radialGradient(
                        listOf(list.last().copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(cx, cy), radius = maxOf(w, h) * 0.8f
                    )
                )
            }
        }
    })
}

private fun Brush.linearGradient(colors: List<Color>, start: Offset, end: Offset, alpha: Float = 1f): Brush =
    Brush.linearGradient(colors.map { it.copy(alpha = it.alpha * alpha) }, start = start, end = end)

@Composable
private fun ThemeGradient(colors: DroidColors, modifier: Modifier) {
    val p = colors.primary
    val s2 = colors.secondary
    val base = colors.bg
    val k1 = if (colors.dark) 0.58f else 0.42f
    val k2 = if (colors.dark) 0.30f else 0.22f
    val top = DroidPalette.blend(base, p, k1)
    val mid = DroidPalette.blend(base, DroidPalette.blend(p, s2, 0.28f), k2)
    val transition = rememberInfiniteTransition(label = "themeGradient")
    val phase by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "themePhase"
    )
    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width; val h = size.height
                // 主题渐变默认动态渐变：整幅缓慢移动
                val shift = (phase - 0.5f) * w * 0.8f
                drawRect(
                    Brush.linearGradient(
                        listOf(top, base, mid, base),
                        start = Offset(-w * 0.2f + shift, 0f),
                        end = Offset(w * 1.1f + shift, h)
                    )
                )
                val c1 = Offset(w * (0.15f + 0.35f * phase), h * (0.08f + 0.18f * phase))
                drawRect(
                    Brush.radialGradient(
                        listOf(p.copy(alpha = if (colors.dark) 0.34f else 0.30f), Color.Transparent),
                        center = c1, radius = maxOf(w, h) * 0.75f
                    )
                )
                val c2 = Offset(w * (0.9f - 0.45f * phase), h * (0.85f - 0.2f * phase))
                drawRect(
                    Brush.radialGradient(
                        listOf(
                            DroidPalette.blend(s2, Color.White, 0.25f).copy(alpha = if (colors.dark) 0.20f else 0.22f),
                            Color.Transparent
                        ),
                        center = c2, radius = maxOf(w, h) * 0.85f
                    )
                )
            }
    )
}

@Composable
private fun WallpaperBackground(colors: DroidColors, s: AppSettings, modifier: Modifier) {
    val ctx = LocalContext.current
    val uri = s.bgWallpaper
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = if (uri.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                ctx.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
                    BitmapFactory.decodeStream(input)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    Box(modifier.fillMaxSize().background(colors.bg)) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(s.bgWallpaperAlpha.coerceIn(0.1f, 1f))
                    .blur(s.bgWallpaperBlur.coerceIn(0, 60).dp)
            )
        }
        // 主题色薄纱 + 压暗，让前景文字和玻璃控件清晰
        val dim = s.bgWallpaperDim.coerceIn(0f, 1f)
        if (dim > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.bg.copy(alpha = dim))
                    .background(colors.primary.copy(alpha = dim * if (colors.dark) 0.16f else 0.08f))
            )
        }
    }
}
