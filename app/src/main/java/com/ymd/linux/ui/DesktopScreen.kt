package com.ymd.linux.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import com.ymd.linux.ui.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.ui.theme.LocalDroid

/** 0.0.9 新增「桌面」页面：仅占位，计划支持 Wayland 图形界面，暂时无法使用。 */
@Composable
fun DesktopScreen(bottomPadding: Dp = 118.dp, modifier: Modifier = Modifier) {
    val colors = LocalDroid.current
    Column(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp)) {
        Box(Modifier.fillMaxWidth().staggerItem(0, rise = 20.dp)) {
            DPageHeader("桌面", "计划支持 Wayland 图形界面功能，暂时无法使用")
        }
        DCard(
            modifier = Modifier.fillMaxWidth().staggerItem(1, rise = 24.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 34.dp)
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier.size(76.dp).clip(squircle(26.dp)).background(colors.primary.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    DIcon(Icons.Rounded.Computer, tint = colors.primary, size = 36.dp)
                }
                Spacer(Modifier.height(16.dp))
                DText("Linux 图形桌面", size = 18.sp, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                DText(
                    "计划支持 Wayland 图形界面功能，当前版本暂时无法使用。你可以先到「容器」或「下载」中运行 Linux 终端。",
                    size = 13.sp,
                    color = colors.textDim,
                    align = TextAlign.Center,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(16.dp))
                DText("Coming soon · Wayland", size = 11.sp, color = colors.primary, weight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(bottomPadding))
    }
}
