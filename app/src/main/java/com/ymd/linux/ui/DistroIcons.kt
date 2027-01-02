package com.ymd.linux.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.R
import com.ymd.linux.ui.theme.LocalDroid

/** 发行版官方 Logo 资源与品牌色（Simple Icons 单 path 矢量） */
data class DistroLogo(@DrawableRes val res: Int, val brand: Long)

private fun normalizeDistroKey(distroId: String): String {
    val base = distroId.substringBefore('@').lowercase()
    return when {
        base.startsWith("local") || base.startsWith("custom") -> "local"
        base.startsWith("arch") -> "arch"
        base.startsWith("fedora") -> "fedora"
        base.startsWith("ubuntu") -> "ubuntu"
        base.startsWith("debian") -> "debian"
        base.startsWith("alpine") -> "alpine"
        base.startsWith("kali") -> "kali"
        base.startsWith("void") -> "void"
        base.startsWith("opensuse") -> "opensuse"
        base.startsWith("rocky") -> "rocky"
        base.startsWith("manjaro") -> "manjaro"
        base.startsWith("deepin") -> "deepin"
        base.startsWith("almalinux") -> "almalinux"
        base.startsWith("oracle") -> "oracle"
        base.startsWith("centos") -> "centos"
        base.startsWith("devuan") -> "devuan"
        base.startsWith("gentoo") -> "gentoo"
        base.startsWith("openeuler") -> "openeuler"
        base.startsWith("nixos") -> "nixos"
        base.startsWith("openwrt") -> "openwrt"
        base.startsWith("busybox") -> "busybox"
        base == "alt" || base.startsWith("altlinux") -> "alt"
        else -> "unknown"
    }
}

fun distroLogo(distroId: String): DistroLogo? = when (normalizeDistroKey(distroId)) {
    "fedora" -> DistroLogo(R.drawable.ic_distro_fedora, 0xFF51A2DA)
    "ubuntu" -> DistroLogo(R.drawable.ic_distro_ubuntu, 0xFFE95420)
    "debian" -> DistroLogo(R.drawable.ic_distro_debian, 0xFFA81D33)
    "alpine" -> DistroLogo(R.drawable.ic_distro_alpine, 0xFF0D597F)
    "kali" -> DistroLogo(R.drawable.ic_distro_kali, 0xFF557C94)
    "arch" -> DistroLogo(R.drawable.ic_distro_arch, 0xFF1793D1)
    "void" -> DistroLogo(R.drawable.ic_distro_void, 0xFF478061)
    "opensuse" -> DistroLogo(R.drawable.ic_distro_opensuse, 0xFF73BA25)
    "rocky" -> DistroLogo(R.drawable.ic_distro_rocky, 0xFF10B981)
    "manjaro" -> DistroLogo(R.drawable.ic_distro_manjaro, 0xFF35BF5C)
    "deepin" -> DistroLogo(R.drawable.ic_distro_deepin, 0xFF2B73B6)
    "almalinux" -> DistroLogo(R.drawable.ic_distro_almalinux, 0xFFE62DBB)
    "oracle" -> DistroLogo(R.drawable.ic_distro_oracle, 0xFFF80000)
    "centos" -> DistroLogo(R.drawable.ic_distro_centos, 0xFF8B3F9B)
    "devuan" -> DistroLogo(R.drawable.ic_distro_devuan, 0xFF7A8B98)
    "gentoo" -> DistroLogo(R.drawable.ic_distro_gentoo, 0xFF54487A)
    "openeuler" -> DistroLogo(R.drawable.ic_distro_openeuler, 0xFF1D2AA6)
    "nixos" -> DistroLogo(R.drawable.ic_distro_nixos, 0xFF5277C3)
    "openwrt" -> DistroLogo(R.drawable.ic_distro_openwrt, 0xFF00B5E2)
    "busybox" -> DistroLogo(R.drawable.ic_distro_busybox, 0xFFE8A33D)
    else -> null
}

private fun desaturate(c: Color, amount: Float, dark: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(android.graphics.Color.rgb((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()), hsv)
    val s = (hsv[1] * (1f - amount)).coerceIn(0f, 1f)
    val v = if (dark) (hsv[2] * 0.92f + 0.10f).coerceIn(0f, 1f) else hsv[2]
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], s, v)))
}

/** 版本列表左侧色点使用的发行版主色（与图标徽章同一品牌色，略降饱和） */
@Composable
fun distroAccent(distroId: String): Color {
    val colors = LocalDroid.current
    val logo = distroLogo(distroId) ?: return colors.primary
    var c = Color(logo.brand)
    if (colors.dark && c.luminance() < 0.22f) c = lerp(c, Color.White, 0.32f)
    return desaturate(c, 0.12f, colors.dark)
}

/** 下载系统/容器列表左上角的官方图标徽章；未知/本地导入回退到终端图标 */
@Composable
fun DistroLogoBadge(distroId: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = LocalDroid.current
    val logo = distroLogo(distroId)
    val rawBrand = when {
        logo == null -> colors.primary
        colors.dark && Color(logo.brand).luminance() < 0.22f ->
            lerp(Color(logo.brand), Color.White, 0.32f)
        else -> Color(logo.brand)
    }
    // 0.2.0：图标主色略微降饱和，背景色降更多饱和度，整体更柔和统一
    val brand = desaturate(rawBrand, 0.12f, colors.dark)
    val bgBrand = desaturate(rawBrand, 0.38f, colors.dark)
    val shape = squircle(15.dp)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(bgBrand.copy(alpha = if (colors.dark) 0.18f else 0.13f)),
        contentAlignment = Alignment.Center
    ) {
        if (logo != null) {
            Image(
                painter = painterResource(logo.res),
                contentDescription = null,
                modifier = Modifier.size(size * 0.54f),
                colorFilter = ColorFilter.tint(brand)
            )
        } else if (normalizeDistroKey(distroId) == "alt") {
            DText("ALT", size = (size.value * 0.23f).sp, color = brand, weight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
        } else {
            DIcon(Icons.Rounded.Terminal, tint = brand, size = size * 0.5f)
        }
    }
}
