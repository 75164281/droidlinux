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
    else -> null
}

/** 下载系统/容器列表左上角的官方图标徽章；未知/本地导入回退到终端图标 */
@Composable
fun DistroLogoBadge(distroId: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = LocalDroid.current
    val logo = distroLogo(distroId)
    val brand = when {
        logo == null -> colors.primary
        colors.dark && Color(logo.brand).luminance() < 0.22f ->
            lerp(Color(logo.brand), Color.White, 0.32f)
        else -> Color(logo.brand)
    }
    val shape = squircle(15.dp)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(brand.copy(alpha = if (colors.dark) 0.16f else 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        if (logo != null) {
            Image(
                painter = painterResource(logo.res),
                contentDescription = null,
                modifier = Modifier.size(size * 0.54f),
                colorFilter = ColorFilter.tint(brand)
            )
        } else {
            DIcon(Icons.Rounded.Terminal, tint = brand, size = size * 0.5f)
        }
    }
}
