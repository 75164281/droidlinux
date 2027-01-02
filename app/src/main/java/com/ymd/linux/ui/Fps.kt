package com.ymd.linux.ui

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ymd.linux.ui.theme.LocalDroid
import kotlin.math.roundToInt

/** 实时帧率监测：每 0.5 秒算一次平均 FPS */
object FpsMonitor {
    var fps by mutableIntStateOf(0)
}

@Composable
fun FrameRateTicker(enabled: Boolean) {
    LaunchedEffect(enabled) {
        if (!enabled) {
            FpsMonitor.fps = 0
            return@LaunchedEffect
        }
        var frames = 0
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                frames++
                val dt = now - last
                if (dt >= 500_000_000L) {
                    FpsMonitor.fps = (frames * 1_000_000_000f / dt).roundToInt()
                    frames = 0
                    last = now
                }
            }
        }
    }
}

@Composable
fun FpsBadge(modifier: Modifier = Modifier) {
    val colors = LocalDroid.current
    val shape = squircle(10.dp)
    Box(
        modifier
            .background(colors.surfaceHigh, shape)
            .then(if (com.ymd.linux.core.Settings.state.strokeEnabled) Modifier.border(1.dp, colors.outline, shape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        DText("FPS ${FpsMonitor.fps}", size = 10.sp, color = colors.primary, weight = androidx.compose.ui.text.font.FontWeight.Bold)
    }
}

/** 读取系统内存信息：已用内存（MiB）、总内存（MiB） */
fun memInfo(ctx: Context): Pair<Long, Long> {
    return try {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val total = mi.totalMem / 1048576L
        val avail = mi.availMem / 1048576L
        (total - avail) to total
    } catch (t: Throwable) {
        0L to 0L
    }
}