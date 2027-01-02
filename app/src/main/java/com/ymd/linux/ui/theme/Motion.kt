package com.ymd.linux.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith

/**
 * 全局动效参数。
 * 用户的要求：每一步动画都要"丝滑"，不能是均匀线性的，要有加速/减速。
 * 所以：
 *  - 位置、大小、缩放类变化用弹簧（spring）—— 有回弹、有加减速
 *  - 淡入淡出用 Material 的 Emphasized 曲线（起步快、收尾慢）
 *  - 不提供"减少动画"开关
 */
object Motion {
    /** Material 3 的 Emphasized 减速曲线（CubicBezier(0.2, 0, 0, 1)） */
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

    /** 0.3.0：Material 3 的 Emphasized 加速曲线（先慢后快，用于退出/收起） */
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    /** Material 3 的 Emphasized 标准曲线 */
    val Emphasized = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    /** 有弹性的"空间"弹簧：适合图标、卡片的移动和缩放 */
    fun <T> spatial() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 380f
    )

    /** 更"紧"的弹簧：适合颜色、透明度等小变化 */
    fun <T> fastSpatial() = spring<T>(
        dampingRatio = 0.85f,
        stiffness = 700f
    )

    /** 页面切换的进出场动画：淡入 + 轻微放大，同时旧页面淡出缩小 */
    fun pageIn(): ContentTransform {
        val enter = fadeIn(tween(240, easing = EmphasizedDecelerate)) +
            scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 300f))
        val exit = fadeOut(tween(160, easing = Emphasized)) +
            scaleOut(targetScale = 0.96f, animationSpec = tween(180, easing = Emphasized))
        return enter togetherWith exit
    }
}