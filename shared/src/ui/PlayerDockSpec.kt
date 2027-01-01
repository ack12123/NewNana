package com.tutupai.newnana.ui

import androidx.compose.ui.unit.dp

/**
 * mini 播放条、细搜索框与展开播放器共享的尺寸规格。
 *
 * 圆角严格遵循同心圆角规律（R_outer = R_inner + inset）：
 * - mini 播放条（高 64dp，封面 44dp，留白 10dp）：外圆角 22dp，内封面圆角 12dp；
 * - 展开播放器（高 244dp，封面 104dp，留白 18dp）：外圆角 32dp，内封面圆角 14dp；
 * - 搜索结果浮层（Miuix GlassPopup 默认 24dp，内边距 12dp）：内曲目卡圆角 12dp。
 */
object PlayerDockSpec {
    val Corner = 22.dp
    val Height = 64.dp
    val MaxWidth = 920.dp
    val MiniCoverSize = 44.dp

    val SearchCorner = 24.dp
    val SearchResultsCorner = UiRadius.Popup
    val SearchHeight = 48.dp

    val ExpandedCorner = 32.dp
    val ExpandedMaxWidth = 460.dp
    val ExpandedHeight = 244.dp
    val ExpandedCoverSize = 104.dp
}
