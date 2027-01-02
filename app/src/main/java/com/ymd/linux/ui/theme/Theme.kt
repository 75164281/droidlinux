package com.ymd.linux.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ymd.linux.core.AppSettings
import kotlin.math.abs

/**
 * 自研主题系统：由强调色种子与辅助色种子推导完整配色。
 * 0.0.9：强调色 / 辅助色分离；饱和度分级（高/中/低），大面积界面使用中低饱和，
 * 重要按钮才使用高饱和；边缘描边维持原降饱和值。
 */
data class DroidColors(
    val dark: Boolean,
    val primary: Color,          // 强调色（高饱和，重要位置）
    val onPrimary: Color,
    val secondary: Color,        // 辅助色（小按钮 / 底部导航 / 小面积高亮）
    val onSecondary: Color,
    val primaryHigh: Color,      // 强调色层级：高（主按钮、选中态）
    val primaryMid: Color,       // 中（普通图标、标题点缀）
    val primaryLow: Color,       // 低（大面积浅底、次要装饰）
    val secondaryMid: Color,
    val secondaryLow: Color,
    val bg: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfacePress: Color,
    val text: Color,
    val textDim: Color,
    val outline: Color,
    val outlineStrong: Color,
    val error: Color,
    val glassTint: Color
)

data class ThemeSlot(val name: String, val dark: Int, val light: Int)

object DroidPalette {
    const val DEFAULT_THEME1_DARK = 0xFF9CC48A.toInt()
    const val DEFAULT_THEME1_LIGHT = 0xFFE0457B.toInt()
    const val DEFAULT_THEME2_DARK = 0xFF3FD9A4.toInt()
    const val DEFAULT_THEME2_LIGHT = 0xFFE3949C.toInt()

    fun seedOf(s: AppSettings, dark: Boolean): Int = when (s.themeId) {
        1 -> if (dark) s.theme2Dark else s.theme2Light
        2 -> if (dark) s.customDark else s.customLight
        else -> if (dark) s.theme1Dark else s.theme1Light
    }

    fun secondarySeedOf(s: AppSettings, dark: Boolean): Int = when (s.themeId) {
        1 -> if (dark) s.theme2SecDark else s.theme2SecLight
        2 -> if (dark) s.customSecDark else s.customSecLight
        else -> if (dark) s.theme1SecDark else s.theme1SecLight
    }

    /** 莫奈预设：强调色 + 基于强调色自动推导的对比辅助色（深/浅两套） */
    data class MonetPreset(
        val name: String,
        val dark: Int,
        val light: Int,
        val secDark: Int = complement(dark, true),
        val secLight: Int = complement(light, false)
    )

    val MONET_PRESETS: List<MonetPreset> = listOf(
        MonetPreset("苔绿", 0xFFFF9CC48A.toInt(), 0xFFFFE0457B.toInt()),
        MonetPreset("鸢尾", 0xFFFFB3A3FF.toInt(), 0xFFFF7A66E8.toInt()),
        MonetPreset("海盐", 0xFFFF7FD0EC.toInt(), 0xFFFF2F9FD6.toInt()),
        MonetPreset("琥珀", 0xFFFFF2BC66.toInt(), 0xFFFFD98B2B.toInt()),
        MonetPreset("葡萄", 0xFFFFC99BEF.toInt(), 0xFFFF9B5BD6.toInt()),
        MonetPreset("青瓷", 0xFFFF7FD3B8.toInt(), 0xFFFF3FA68E.toInt()),
        MonetPreset("珊瑚", 0xFFFFF39A88.toInt(), 0xFFFFE0604B.toInt()),
        MonetPreset("雾粉", 0xFFFFE9A6C4.toInt(), 0xFFFFD9538C.toInt()),
        MonetPreset("薄荷", 0xFFFF8FE3C0.toInt(), 0xFFFF2BB673.toInt()),
        MonetPreset("柠檬", 0xFFFFF4E27A.toInt(), 0xFFFFC9A227.toInt()),
        MonetPreset("蜜桃", 0xFFFFFFC2A1.toInt(), 0xFFFFF47C48.toInt()),
        MonetPreset("樱花", 0xFFFFF7B7D2.toInt(), 0xFFFFD95F95.toInt()),
        MonetPreset("暮紫", 0xFFFFC4B5FD.toInt(), 0xFFFF7C5CE0.toInt()),
        MonetPreset("深海", 0xFFFF7FB7E8.toInt(), 0xFFFF2563A8.toInt()),
        MonetPreset("松石", 0xFFFF6FE0D2.toInt(), 0xFFFF19A89A.toInt()),
        MonetPreset("抹茶", 0xFFFFB8D89A.toInt(), 0xFFFF6E9E3F.toInt()),
        MonetPreset("焦糖", 0xFFFFE8B78A.toInt(), 0xFFFFB87236.toInt()),
        MonetPreset("玫瑰", 0xFFFFF2A2B4.toInt(), 0xFFFFC94568.toInt()),
        MonetPreset("湖蓝", 0xFFFF86C5F2.toInt(), 0xFFFF2E86C1.toInt()),
        MonetPreset("薰衣草", 0xFFFFC9B8F5.toInt(), 0xFFFF8064D8.toInt()),
        MonetPreset("落日", 0xFFFFFFB07C.toInt(), 0xFFFFE85D3D.toInt()),
        MonetPreset("青柠", 0xFFFFCDEB7A.toInt(), 0xFFFF87B324.toInt()),
        MonetPreset("紫藤", 0xFFFFD9B8F0.toInt(), 0xFFFF9B59C9.toInt()),
        MonetPreset("珊瑚橙", 0xFFFFFFB59E.toInt(), 0xFFFFEB6B4E.toInt()),
        MonetPreset("豆沙", 0xFFFFE8B4B8.toInt(), 0xFFFFB76E79.toInt()),
        MonetPreset("雾霾蓝", 0xFFFF9FB6C9.toInt(), 0xFFFF56768F.toInt()),
        MonetPreset("橄榄", 0xFFFFBFC98A.toInt(), 0xFFFF7B8B2E.toInt()),
        MonetPreset("可可", 0xFFFFD4B29A.toInt(), 0xFFFF8B5E3C.toInt()),
        MonetPreset("莓果", 0xFFFFE7A6D0.toInt(), 0xFFFFA63D86.toInt()),
        MonetPreset("冰川", 0xFFFFA9D6E5.toInt(), 0xFFFF4A90A4.toInt()),
        MonetPreset("银杏", 0xFFFFF3D98B.toInt(), 0xFFFFC99A1E.toInt()),
        MonetPreset("森林", 0xFFFF8FC9A8.toInt(), 0xFFFF2F7D5B.toInt()),
        MonetPreset("紫罗兰", 0xFFFFC8A8F0.toInt(), 0xFFFF7E4FC4.toInt()),
        MonetPreset("柿子", 0xFFFFFFB38A.toInt(), 0xFFFFDD6B20.toInt()),
        MonetPreset("奶油", 0xFFFFF5E6C8.toInt(), 0xFFFFB8894A.toInt()),
        MonetPreset("石墨蓝", 0xFFFFA8B8D0.toInt(), 0xFFFF4B5F80.toInt())
    )

    fun slots(s: AppSettings): List<ThemeSlot> = listOf(
        ThemeSlot("主题一", s.theme1Dark, s.theme1Light),
        ThemeSlot("主题二", s.theme2Dark, s.theme2Light),
        ThemeSlot("自定义", s.customDark, s.customLight)
    )

    /** 由强调色推导一个协调的对比辅助色：色相旋转 ±150°，同时改变明度，深浅模式分别适配 */
    fun complement(seed: Int, dark: Boolean): Int {
        val c = Color(seed)
        // 0.3.0：无彩色（白/黑/灰）没有色相，不能凭空旋转出绿色；给一个同色相的灰阶
        if (saturation(c) < 0.05f) {
            val l = if (dark) 0.62f else 0.42f
            return argb(hsl(0f, 0f, l))
        }
        val h = (hue(c) + 150f) % 360f
        val sat = saturation(c).coerceIn(0.28f, 0.72f) * if (dark) 0.82f else 0.78f
        val lum = if (dark) 0.68f else 0.50f
        val out = hsl(h, sat, lum)
        return argb(out)
    }

    fun argb(c: Color): Int {
        val a = (c.alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
        val r = (c.red * 255f + 0.5f).toInt().coerceIn(0, 255)
        val g = (c.green * 255f + 0.5f).toInt().coerceIn(0, 255)
        val b = (c.blue * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun build(seed: Int, dark: Boolean, secondarySeed: Int = complement(seed, dark)): DroidColors {
        val c = Color(seed)
        val h = hue(c)
        val sat = saturation(c)
        val sc = Color(secondarySeed)
        val sh = hue(sc)
        val ssat = saturation(sc)

        // 0.3.0：无彩色（纯白 / 纯黑 / 灰）不再被 hue()=0 当成红色、也不再硬抬饱和度。
        // 高/中/低几层只按明度区分深浅，保证选白得到白灰、选灰得到灰，而不是淡红。
        val achromatic = sat < 0.05f
        val p: Color
        val pMid: Color
        val pLow: Color
        if (achromatic) {
            val white = c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f
            val baseL = if (dark) (0.55f + white * 0.36f).coerceIn(0.55f, 0.92f)
                        else (0.28f + white * 0.30f).coerceIn(0.28f, 0.60f)
            p = hsl(0f, 0f, baseL)
            pMid = hsl(0f, 0f, baseL * 0.80f)
            pLow = hsl(0f, 0f, baseL * 0.62f)
        } else {
            p = if (dark) hsl(h, sat.coerceIn(0.30f, 0.82f) * 0.86f, 0.66f)
                else hsl(h, sat.coerceIn(0.30f, 0.78f) * 0.82f, 0.55f)
            pMid = desaturate(p, 0.24f)
            pLow = desaturate(p, 0.46f)
        }
        val achromaticSec = ssat < 0.05f
        val s2: Color
        val sMid: Color
        val sLow: Color
        if (achromaticSec) {
            val baseL = if (dark) 0.66f else 0.45f
            s2 = hsl(0f, 0f, baseL)
            sMid = hsl(0f, 0f, baseL * 0.80f)
            sLow = hsl(0f, 0f, baseL * 0.64f)
        } else {
            s2 = if (dark) hsl(sh, ssat.coerceIn(0.26f, 0.72f) * 0.86f, 0.68f)
                 else hsl(sh, ssat.coerceIn(0.26f, 0.70f) * 0.82f, 0.50f)
            sMid = desaturate(s2, 0.22f)
            sLow = desaturate(s2, 0.44f)
        }

        return if (dark) {
            val bg = Color(0xFF000000)
            DroidColors(
                dark = true,
                primary = p,
                onPrimary = if (p.luminance() > 0.45f) Color(0xFF06120C) else Color.White,
                secondary = s2,
                onSecondary = if (s2.luminance() > 0.45f) Color(0xFF0A1014) else Color.White,
                primaryHigh = p,
                primaryMid = pMid,
                primaryLow = pLow,
                secondaryMid = sMid,
                secondaryLow = sLow,
                bg = bg,
                surface = blend(bg, pMid, 0.075f),
                surfaceHigh = blend(bg, pMid, 0.13f),
                surfacePress = blend(bg, pMid, 0.22f),
                text = blend(Color.White, pMid, 0.04f),
                textDim = blend(Color.White, pMid, 0.10f).copy(alpha = 0.62f),
                // 边缘描边保持 0.0.7 的降饱和强度不变
                outline = desaturate(Color(seed), 0.35f).copy(alpha = 0.30f),
                outlineStrong = desaturate(Color(seed), 0.20f).copy(alpha = 0.52f),
                error = Color(0xFFFF6B6B),
                glassTint = Color.White.copy(alpha = 0.085f)
            )
        } else {
            val bg = Color(0xFFFFFFFF)
            DroidColors(
                dark = false,
                primary = p,
                onPrimary = Color.White,
                secondary = s2,
                onSecondary = if (s2.luminance() > 0.55f) Color(0xFF161414) else Color.White,
                primaryHigh = p,
                primaryMid = pMid,
                primaryLow = pLow,
                secondaryMid = sMid,
                secondaryLow = sLow,
                bg = bg,
                surface = blend(bg, pMid, 0.065f),
                surfaceHigh = blend(bg, pMid, 0.12f),
                surfacePress = blend(bg, pMid, 0.20f),
                text = blend(Color(0xFF181314), pMid, 0.05f),
                textDim = blend(Color(0xFF6F6466), pMid, 0.08f),
                outline = desaturate(Color(seed), 0.35f).copy(alpha = 0.26f),
                outlineStrong = desaturate(Color(seed), 0.20f).copy(alpha = 0.48f),
                error = Color(0xFFC62828),
                glassTint = Color.White.copy(alpha = 0.55f)
            )
        }
    }

    fun blend(a: Color, b: Color, t: Float): Color {
        val k = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * k,
            green = a.green + (b.green - a.green) * k,
            blue = a.blue + (b.blue - a.blue) * k,
            alpha = a.alpha + (b.alpha - a.alpha) * k
        )
    }

    fun desaturate(c: Color, amount: Float): Color {
        val k = amount.coerceIn(0f, 1f)
        val g = c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f
        return Color(
            red = c.red + (g - c.red) * k,
            green = c.green + (g - c.green) * k,
            blue = c.blue + (g - c.blue) * k,
            alpha = c.alpha
        )
    }

    private fun hue(c: Color): Float {
        val r = c.red; val g = c.green; val b = c.blue
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
        if (d < 1e-5f) return 0f
        var h = when (mx) {
            r -> ((g - b) / d) % 6f
            g -> ((b - r) / d) + 2f
            else -> ((r - g) / d) + 4f
        }
        h *= 60f
        if (h < 0f) h += 360f
        return h
    }

    private fun saturation(c: Color): Float {
        val mx = maxOf(c.red, c.green, c.blue); val mn = minOf(c.red, c.green, c.blue)
        val l = (mx + mn) / 2f
        if (mx - mn < 1e-5f) return 0f
        return (mx - mn) / (1f - abs(2f * l - 1f))
    }

    private fun hsl(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(red = (r + m).coerceIn(0f, 1f), green = (g + m).coerceIn(0f, 1f), blue = (b + m).coerceIn(0f, 1f))
    }
}

val LocalDroid = staticCompositionLocalOf { DroidPalette.build(DroidPalette.DEFAULT_THEME2_DARK, true) }

@Composable
fun DroidTheme(colors: DroidColors, content: @Composable () -> Unit) {
    // 0.0.9：主题/莫奈配色/深浅切换时，所有颜色平滑过渡而不是瞬间跳变
    @Composable fun anim(c: Color): Color = animateColorAsState(c, tween(300), label = "themeColor").value
    val animated = colors.copy(
        primary = anim(colors.primary),
        onPrimary = anim(colors.onPrimary),
        secondary = anim(colors.secondary),
        onSecondary = anim(colors.onSecondary),
        primaryHigh = anim(colors.primaryHigh),
        primaryMid = anim(colors.primaryMid),
        primaryLow = anim(colors.primaryLow),
        secondaryMid = anim(colors.secondaryMid),
        secondaryLow = anim(colors.secondaryLow),
        bg = anim(colors.bg),
        surface = anim(colors.surface),
        surfaceHigh = anim(colors.surfaceHigh),
        surfacePress = anim(colors.surfacePress),
        text = anim(colors.text),
        textDim = anim(colors.textDim),
        outline = anim(colors.outline),
        outlineStrong = anim(colors.outlineStrong),
        error = anim(colors.error),
        glassTint = anim(colors.glassTint)
    )
    CompositionLocalProvider(LocalDroid provides animated, content = content)
}
