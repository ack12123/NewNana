package com.tutupai.newnana.ui

import androidx.compose.ui.unit.dp

/** 共享间距刻度，避免页面与组件里散落裸 dp 值。 */
internal object UiSpacing {
    val None = 0.dp
    val Xxs = 2.dp
    val Xs = 4.dp
    val XsPlus = 6.dp
    val Sm = 8.dp
    val SmPlus = 10.dp
    val Md = 12.dp
    val MdPlus = 14.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
    val Page = 28.dp
}

/**
 * 共享圆角刻度：遵循同心圆角规律（R_outer = R_inner + inset），
 * 让卡片、悬浮玻璃面板与内部按钮/封面保持等宽视觉间距。
 */
internal object UiRadius {
    val Small = 10.dp
    val Tile = 12.dp
    val Medium = 14.dp
    val Large = 16.dp
    val Card = 20.dp
    val Popup = 24.dp
}
