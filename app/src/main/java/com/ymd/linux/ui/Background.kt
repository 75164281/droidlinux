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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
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
    val density = LocalDensity.current
    val source = s.bgWallpaper
    val blur = s.bgWallpaperBlur.coerceIn(0, 40)
    val sat = s.bgWallpaperSat.coerceIn(0f, 2f)
    val alpha = s.bgWallpaperAlpha.coerceIn(0f, 1f)

    // 0.3.0：饱和 / 模糊 / 透明都不逐帧计算。拖动期间只用旧图，停止变化 180ms 后才统一算一次并缓存。
    var applied by remember { mutableStateOf(WallKey(blur, sat, alpha)) }
    LaunchedEffect(blur, sat, alpha) {
        if (applied.blur != blur || applied.sat != sat || applied.alpha != alpha) {
            delay(180)
            applied = WallKey(blur, sat, alpha)
        }
    }
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val w = size.width
    val h = size.height
    val bmp by produceState<ImageBitmap?>(null, source, applied.blur, applied.sat, w, h, density.density) {
        value = null
        if (source.isNotBlank() && w > 0 && h > 0) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    WallpaperCache.get(ctx, source, w, h, applied.blur, applied.sat, density.density)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    Box(modifier.fillMaxSize().background(colors.bg).onSizeChanged { size = it }) {
        val b = bmp
        if (b != null) {
            Image(
                bitmap = b,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(applied.alpha)
            )
        }
    }
}

data class WallKey(val blur: Int, val sat: Float, val alpha: Float)

/** 壁纸解码 + 居中裁剪 + 饱和度 + 模糊的结果缓存（同一组参数只算一次） */
object WallpaperCache {
    private data class Key(val source: String, val w: Int, val h: Int, val blur: Int, val sat: Float)
    private var key: Key? = null
    private var cached: android.graphics.Bitmap? = null
    private val lock = Any()

    fun get(ctx: android.content.Context, source: String, w: Int, h: Int, blur: Int, sat: Float, density: Float): android.graphics.Bitmap? {
        val k = Key(source, w, h, blur, sat)
        synchronized(lock) {
            if (key == k && cached?.isRecycled == false) return cached
            // 同一时间只算一张，避免拖动过程中多个后台计算互相覆盖；旧图不主动 recycle，
            // 交给 GC 回收，避免 Compose 还在绘制旧 ImageBitmap 时出现 recycled bitmap 崩溃。
            val bmp = runCatching { process(ctx, source, w, h, blur, sat, density) }.getOrNull() ?: return null
            key = k
            cached = bmp
            return bmp
        }
    }

    fun decode(ctx: android.content.Context, source: String, reqW: Int, reqH: Int): android.graphics.Bitmap? {
        if (source.startsWith("official:")) {
            val res = ctx.resources
            val id = when (source.removePrefix("official:")) {
                "1" -> com.ymd.linux.R.drawable.wallpaper_official_01
                else -> com.ymd.linux.R.drawable.wallpaper_official_02
            }
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeResource(res, id, opts)
            opts.inSampleSize = sampleSize(opts.outWidth, opts.outHeight, reqW, reqH)
            opts.inJustDecodeBounds = false
            return android.graphics.BitmapFactory.decodeResource(res, id, opts)
        }
        val uri = Uri.parse(source)
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
        opts.inSampleSize = sampleSize(opts.outWidth, opts.outHeight, reqW, reqH)
        opts.inJustDecodeBounds = false
        return ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun sampleSize(w: Int, h: Int, reqW: Int, reqH: Int): Int {
        var s = 1
        if (w <= 0 || h <= 0) return 1
        while (w / (s * 2) >= reqW && h / (s * 2) >= reqH) s *= 2
        return s
    }

    private fun process(ctx: android.content.Context, source: String, w: Int, h: Int, blur: Int, sat: Float, density: Float): android.graphics.Bitmap? {
        // 模糊越大越用低分辨率处理再放大绘制，避免在手机上做大图卷积卡顿
        val scale = if (blur > 0) 0.5f else 1f
        val tw = (w * scale).toInt().coerceAtLeast(16)
        val th = (h * scale).toInt().coerceAtLeast(16)
        val src = decode(ctx, source, tw, th) ?: return null
        val out = android.graphics.Bitmap.createBitmap(tw, th, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        // 居中裁剪（cover）
        val scaleF = maxOf(tw.toFloat() / src.width, th.toFloat() / src.height)
        val dw = src.width * scaleF
        val dh = src.height * scaleF
        val left = (tw - dw) / 2f
        val top = (th - dh) / 2f
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG)
        if (kotlin.math.abs(sat - 1f) > 0.005f) {
            val cm = android.graphics.ColorMatrix()
            cm.setSaturation(sat.coerceIn(0f, 2f))
            paint.colorFilter = android.graphics.ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(src, android.graphics.Rect(0, 0, src.width, src.height), android.graphics.RectF(left, top, left + dw, top + dh), paint)
        if (src !== out) runCatching { src.recycle() }
        if (blur > 0) {
            // 半径按 dp 换算到处理后的分辨率，3 遍盒式模糊近似高斯
            val radius = (blur * density * scale).toInt().coerceIn(1, 80)
            boxBlur(out, radius)
        }
        return out
    }

    private fun boxBlur(bmp: android.graphics.Bitmap, radius: Int) {
        val w = bmp.width; val h = bmp.height
        val pix = IntArray(w * h)
        bmp.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        repeat(3) {
            blurPass(pix, tmp, w, h, radius)
            blurPassVertical(tmp, pix, w, h, radius)
        }
        bmp.setPixels(pix, 0, w, 0, 0, w, h)
    }

    /** 一维滑动窗口模糊（src 宽 w 高 h，按行处理；转置后即可处理列） */
    private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = (r * 2 + 1).toFloat()
        for (y in 0 until h) {
            val row = y * w
            var a = 0L; var rr = 0L; var gg = 0L; var bb = 0L
            for (i in -r..r) {
                val idx = row + i.coerceIn(0, w - 1)
                val c = src[idx]
                a += (c ushr 24) and 0xFF; rr += (c shr 16) and 0xFF; gg += (c shr 8) and 0xFF; bb += c and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = (((a / (r * 2 + 1)).toInt()) shl 24) or
                    (((rr / (r * 2 + 1)).toInt()) shl 16) or
                    (((gg / (r * 2 + 1)).toInt()) shl 8) or
                    ((bb / (r * 2 + 1)).toInt())
                val outIdx = row + (x - r).coerceIn(0, w - 1)
                val inIdx = row + (x + r + 1).coerceIn(0, w - 1)
                val co = src[outIdx]; val ci = src[inIdx]
                a += ((ci ushr 24) and 0xFF) - ((co ushr 24) and 0xFF)
                rr += ((ci shr 16) and 0xFF) - ((co shr 16) and 0xFF)
                gg += ((ci shr 8) and 0xFF) - ((co shr 8) and 0xFF)
                bb += (ci and 0xFF) - (co and 0xFF)
            }
        }
    }

    private fun blurPassVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = (r * 2 + 1).toLong()
        for (x in 0 until w) {
            var a = 0L; var rr = 0L; var gg = 0L; var bb = 0L
            for (i in -r..r) {
                val c = src[i.coerceIn(0, h - 1) * w + x]
                a += (c ushr 24) and 0xFF; rr += (c shr 16) and 0xFF; gg += (c shr 8) and 0xFF; bb += c and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (((a / div).toInt()) shl 24) or
                    (((rr / div).toInt()) shl 16) or
                    (((gg / div).toInt()) shl 8) or
                    ((bb / div).toInt())
                val co = src[(y - r).coerceIn(0, h - 1) * w + x]
                val ci = src[(y + r + 1).coerceIn(0, h - 1) * w + x]
                a += ((ci ushr 24) and 0xFF) - ((co ushr 24) and 0xFF)
                rr += ((ci shr 16) and 0xFF) - ((co shr 16) and 0xFF)
                gg += ((ci shr 8) and 0xFF) - ((co shr 8) and 0xFF)
                bb += (ci and 0xFF) - (co and 0xFF)
            }
        }
    }
}

/** 官方壁纸库缩略图：0 / 1 对应两张内置图，-1 其他 */
fun officialWallpaperRes(index: Int): Int? = when (index) {
    1 -> com.ymd.linux.R.drawable.wallpaper_official_01
    2 -> com.ymd.linux.R.drawable.wallpaper_official_02
    else -> null
}

fun wallpaperLabel(source: String): String = when (source) {
    "official:1" -> "官方 · 流体丝带"
    "official:2" -> "官方 · 黑银液态"
    "" -> "未选择"
    else -> "本地图片"
}
