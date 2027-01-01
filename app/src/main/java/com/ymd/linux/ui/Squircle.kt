package com.ymd.linux.ui

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle

/**
 * 统一圆角入口。
 * 0.0.5：使用 shapes 库的连续曲率圆角矩形（RoundedCornerStyle.Continuous），
 * 不再是普通圆弧圆角。
 */
fun squircle(radius: Dp): Shape = RoundedRectangle(radius, RoundedCornerStyle.Continuous)

/** 连续曲率胶囊 */
val PillShape: Shape = Capsule(RoundedCornerStyle.Continuous)
