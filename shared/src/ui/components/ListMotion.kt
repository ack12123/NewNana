package com.tutupai.newnana.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.ui.Modifier

/**
 * 列表项的轻量增删淡入淡出：只负责搜索结果、导入分组等动态增删的出现/消失，
 * 明确关闭 placementSpec，静态滚动的列表项不会因位置变化播放弹簧位移动画。
 */
internal fun LazyItemScope.fadeItem(): Modifier =
    Modifier.animateItem(
        fadeInSpec = tween(durationMillis = 180),
        placementSpec = null,
        fadeOutSpec = tween(durationMillis = 120),
    )
