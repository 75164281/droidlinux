package com.ymd.linux.ui

import androidx.compose.ui.geometry.Rect

/**
 * 0.2.2：进入终端时的「卡片边缘扩散到全屏」转场记录点。
 *
 * 容器卡片在点击那一刻把自身在窗口中的矩形与圆角半径登记进来，
 * Root 打开终端时取走这份数据，作为放大动画的起点；
 * 没有登记来源（例如从下载页、悬浮窗全屏进入）时由 Root 用屏幕中间的一块矩形兜底。
 */
object EnterZoom {
    private var pendingRect: Rect? = null
    private var pendingRadiusPx: Float = 0f

    fun remember(rect: Rect, radiusPx: Float) {
        pendingRect = rect
        pendingRadiusPx = radiusPx
    }

    /** 取走并清空登记信息，避免下一次打开终端复用上一次的起点 */
    fun take(): Pair<Rect, Float>? {
        val r = pendingRect ?: return null
        val rad = pendingRadiusPx
        pendingRect = null
        pendingRadiusPx = 0f
        return r to rad
    }

    fun clear() {
        pendingRect = null
        pendingRadiusPx = 0f
    }
}
