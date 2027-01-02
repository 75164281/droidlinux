package com.ymd.linux.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.PathData
import androidx.compose.ui.unit.dp

/**
 * 0.3.0：自研线性图标集（24dp 视口，圆头描边）。
 * 不再依赖 material-icons-extended，只保留应用实际用到的 23 个图标，避免把几千个未用图标打进 APK。
 */
object Icons {
    object Rounded {
        val Add = icon("Add") {
            moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f)
        }
        val Close = icon("Close") {
            moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f)
        }
        val Terminal = icon("Terminal") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(8f, 9.5f); lineTo(11.2f, 12.2f); lineTo(8f, 14.9f)
            moveTo(13f, 15f); lineTo(16.2f, 15f)
        }
        val Download = icon("Download") {
            moveTo(12f, 4f); lineTo(12f, 15f)
            moveTo(7.5f, 10.8f); lineTo(12f, 15.3f); lineTo(16.5f, 10.8f)
            moveTo(5f, 19f); lineTo(19f, 19f)
        }
        val Upload = icon("Upload") {
            moveTo(12f, 16f); lineTo(12f, 5f)
            moveTo(7.5f, 9.5f); lineTo(12f, 5f); lineTo(16.5f, 9.5f)
            moveTo(5f, 19f); lineTo(19f, 19f)
        }
        val Delete = icon("Delete") {
            moveTo(5f, 7f); lineTo(19f, 7f)
            moveTo(9.5f, 7f); lineTo(9.5f, 4.5f); lineTo(14.5f, 4.5f); lineTo(14.5f, 7f)
            moveTo(7f, 7f); lineTo(8f, 20f); lineTo(16f, 20f); lineTo(17f, 7f)
            moveTo(10.3f, 10.5f); lineTo(10.6f, 16.5f)
            moveTo(13.7f, 10.5f); lineTo(13.4f, 16.5f)
        }
        val Edit = icon("Edit") {
            moveTo(4.5f, 19.5f); lineTo(8.5f, 18.5f); lineTo(19f, 8f); lineTo(16f, 5f); lineTo(5.5f, 15.5f); close()
            moveTo(14f, 7f); lineTo(17f, 10f)
        }
        val Check = icon("Check") {
            moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
        }
        val ExpandMore = icon("ExpandMore") {
            moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
        }
        val ChevronRight = icon("ChevronRight") {
            moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
        }
        val ArrowBack = icon("ArrowBack") {
            moveTo(15f, 5.5f); lineTo(8.5f, 12f); lineTo(15f, 18.5f)
        }
        val Wifi = icon("Wifi") {
            moveTo(4.5f, 9.5f); curveTo(8.8f, 5.8f, 15.2f, 5.8f, 19.5f, 9.5f)
            moveTo(7.8f, 13f); curveTo(10.2f, 10.9f, 13.8f, 10.9f, 16.2f, 13f)
            moveTo(12f, 17.2f); lineTo(12.15f, 17.35f)
        }
        val Settings = icon("Settings") {
            circle(12f, 12f, 3.1f)
            val spokes = listOf(
                0f to 1f, 45f to 1f, 90f to 1f, 135f to 1f, 180f to 1f, 225f to 1f, 270f to 1f, 315f to 1f
            )
            for ((deg, _) in spokes) {
                val a = Math.toRadians(deg.toDouble())
                val dx = kotlin.math.cos(a).toFloat(); val dy = kotlin.math.sin(a).toFloat()
                moveTo(12f + dx * 6f, 12f + dy * 6f); lineTo(12f + dx * 8.2f, 12f + dy * 8.2f)
            }
            circle(12f, 12f, 5.8f)
        }
        val Palette = icon("Palette") {
            moveTo(12f, 4.2f)
            curveTo(7.4f, 4.2f, 4.2f, 7.5f, 4.2f, 11.8f)
            curveTo(4.2f, 16.2f, 7.6f, 19.6f, 12f, 19.6f)
            curveTo(13.5f, 19.6f, 14.3f, 18.7f, 14.3f, 17.7f)
            curveTo(14.3f, 16.9f, 13.9f, 16.4f, 13.9f, 15.7f)
            curveTo(13.9f, 14.8f, 14.7f, 14.2f, 15.7f, 14.2f)
            lineTo(17.3f, 14.2f)
            curveTo(18.6f, 14.2f, 19.7f, 13.2f, 19.7f, 11.8f)
            curveTo(19.7f, 7.6f, 16.3f, 4.2f, 12f, 4.2f); close()
            dot(8.2f, 10.2f); dot(11.2f, 7.8f); dot(15.0f, 9.0f)
        }
        val Info = icon("Info") {
            circle(12f, 12f, 8.2f)
            moveTo(12f, 11f); lineTo(12f, 16.2f)
            moveTo(12f, 7.7f); lineTo(12.15f, 7.85f)
        }
        val Star = icon("Star") {
            moveTo(12f, 4.5f); lineTo(14.3f, 9.2f); lineTo(19.5f, 9.9f); lineTo(15.7f, 13.6f)
            lineTo(16.6f, 18.8f); lineTo(12f, 16.4f); lineTo(7.4f, 18.8f); lineTo(8.3f, 13.6f)
            lineTo(4.5f, 9.9f); lineTo(9.7f, 9.2f); close()
        }
        val Fullscreen = icon("Fullscreen") {
            moveTo(4.5f, 9f); lineTo(4.5f, 4.5f); lineTo(9f, 4.5f)
            moveTo(15f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 9f)
            moveTo(19.5f, 15f); lineTo(19.5f, 19.5f); lineTo(15f, 19.5f)
            moveTo(9f, 19.5f); lineTo(4.5f, 19.5f); lineTo(4.5f, 15f)
        }
        val FolderOpen = icon("FolderOpen") {
            moveTo(4f, 7f); lineTo(4f, 18f); lineTo(19.5f, 18f); lineTo(21f, 10f); lineTo(8.5f, 10f); lineTo(7f, 18f)
            moveTo(4f, 7f); lineTo(9.5f, 7f); lineTo(11.2f, 9f); lineTo(17f, 9f)
        }
        val MoreVert = icon("MoreVert") { dot(12f, 6f); dot(12f, 12f); dot(12f, 18f) }
        val Computer = icon("Computer") {
            moveTo(4f, 5.5f); lineTo(20f, 5.5f); lineTo(20f, 16f); lineTo(4f, 16f); close()
            moveTo(9f, 19.5f); lineTo(15f, 19.5f)
            moveTo(12f, 16f); lineTo(12f, 19.5f)
        }
        val Apps = icon("Apps") {
            roundRect(4.5f, 4.5f, 6f, 6f, 1.6f); roundRect(13.5f, 4.5f, 6f, 6f, 1.6f)
            roundRect(4.5f, 13.5f, 6f, 6f, 1.6f); roundRect(13.5f, 13.5f, 6f, 6f, 1.6f)
        }
        val Storage = icon("Storage") {
            moveTo(5f, 7f); curveTo(5f, 5.6f, 8.1f, 4.5f, 12f, 4.5f); curveTo(15.9f, 4.5f, 19f, 5.6f, 19f, 7f)
            curveTo(19f, 8.4f, 15.9f, 9.5f, 12f, 9.5f); curveTo(8.1f, 9.5f, 5f, 8.4f, 5f, 7f); close()
            moveTo(5f, 7f); lineTo(5f, 17f); curveTo(5f, 18.4f, 8.1f, 19.5f, 12f, 19.5f)
            curveTo(15.9f, 19.5f, 19f, 18.4f, 19f, 17f); lineTo(19f, 7f)
            moveTo(5f, 12f); curveTo(5f, 13.4f, 8.1f, 14.5f, 12f, 14.5f); curveTo(15.9f, 14.5f, 19f, 13.4f, 19f, 12f)
        }
        val Build = icon("Build") {
            moveTo(14.5f, 5.2f)
            curveTo(12.6f, 5.2f, 11f, 6.8f, 11f, 8.7f)
            curveTo(11f, 9.4f, 11.2f, 10f, 11.5f, 10.5f)
            lineTo(5f, 17f); lineTo(7f, 19f); lineTo(13.5f, 12.5f)
            curveTo(14f, 12.8f, 14.6f, 13f, 15.3f, 13f)
            curveTo(17.2f, 13f, 18.8f, 11.4f, 18.8f, 9.5f)
            curveTo(18.8f, 8.9f, 18.6f, 8.4f, 18.3f, 8f)
            lineTo(16f, 10.3f); lineTo(14.3f, 8.6f); lineTo(16.6f, 6.3f)
            curveTo(16f, 5.6f, 15.3f, 5.2f, 14.5f, 5.2f); close()
        }
        val BugReport = icon("BugReport") {
            moveTo(8f, 10f); curveTo(8f, 7.8f, 9.8f, 6f, 12f, 6f); curveTo(14.2f, 6f, 16f, 7.8f, 16f, 10f)
            lineTo(16f, 16f); curveTo(16f, 18.2f, 14.2f, 20f, 12f, 20f); curveTo(9.8f, 20f, 8f, 18.2f, 8f, 16f); close()
            moveTo(9.5f, 6.8f); lineTo(8.2f, 4.5f); moveTo(14.5f, 6.8f); lineTo(15.8f, 4.5f)
            moveTo(8f, 11.5f); lineTo(4.5f, 11.5f); moveTo(16f, 11.5f); lineTo(19.5f, 11.5f)
            moveTo(8f, 15.5f); lineTo(4.5f, 17f); moveTo(16f, 15.5f); lineTo(19.5f, 17f)
            moveTo(12f, 9.5f); lineTo(12f, 17.5f)
        }
        val Backup = icon("Backup") {
            moveTo(5f, 17.5f); lineTo(18.5f, 17.5f); lineTo(18.5f, 6f); lineTo(15.5f, 6f)
            moveTo(8.5f, 6f); lineTo(5f, 6f); lineTo(5f, 17.5f)
            moveTo(12f, 10f); lineTo(12f, 15.5f)
            moveTo(9.8f, 12.2f); lineTo(12f, 10f); lineTo(14.2f, 12.2f)
        }
    }
}

private fun icon(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathData(block),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }.build()

private fun PathBuilder.dot(x: Float, y: Float) {
    moveTo(x, y)
    lineTo(x + 0.12f, y + 0.12f)
}

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    val k = 0.5522848f * r
    moveTo(cx, cy - r)
    curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
    curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
    curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
    curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
    close()
}

private fun PathBuilder.roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
    val k = 0.5522848f * r
    moveTo(x + r, y)
    lineTo(x + w - r, y)
    curveTo(x + w - r + k, y, x + w, y + r - k, x + w, y + r)
    lineTo(x + w, y + h - r)
    curveTo(x + w, y + h - r + k, x + w - r + k, y + h, x + w - r, y + h)
    lineTo(x + r, y + h)
    curveTo(x + r - k, y + h, x, y + h - r + k, x, y + h - r)
    lineTo(x, y + r)
    curveTo(x, y + r - k, x + r - k, y, x + r, y)
    close()
}
