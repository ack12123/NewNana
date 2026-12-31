package com.tutupai.newnana.ui

import androidx.compose.ui.unit.dp

/**
 * mini 播放条、细搜索框与展开播放器共享的尺寸规格。
 *
 * 放在基础 `ui` 层，供页面壳、共享组件与播放器 feature 共同引用，避免 `ui` 反向依赖
 * `feature.player` 造成包级循环依赖。
 */
object PlayerDockSpec {
    val Corner = 16.dp
    val Height = 64.dp
    val MaxWidth = 920.dp
    val MiniCoverSize = 44.dp

    val SearchCorner = 16.dp
    val SearchHeight = 48.dp

    val ExpandedCorner = 16.dp
    val ExpandedMaxWidth = 460.dp
    val ExpandedHeight = 244.dp
    val ExpandedCoverSize = 108.dp
}
