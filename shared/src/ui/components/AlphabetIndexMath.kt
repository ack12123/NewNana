package com.tutupai.newnana.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val IndexBarWidth: Dp = 28.dp
val IndexBarGutter: Dp = 38.dp

/** 索引条胶囊右缘距内容列右缘的留白：避开右侧滚动条拖柄（4..10dp）与鼠标悬停条（0..14dp）。 */
val IndexBarEndMargin: Dp = 12.dp

/**
 * Miuix VerticalScrollBar 的指针热区（距窗口右缘）：鼠标悬停条 = DragThumbWidth 6dp + endPadding 4dp×2，
 * 手指触摸条 = TouchTargetWidth 24dp。索引条手势层据此让出指针，不抢滚动条拖拽。
 */
val ScrollBarHoverStrip: Dp = 14.dp
val ScrollBarTouchStrip: Dp = 24.dp

/** overlay 上下给索引条留出的安全边距，避免顶部压住“更多”分段 Tab、底部贴住底栏。 */
val IndexBarVerticalMargin: Dp = 8.dp

/** 拖拽气泡（正圆）直径与距列右缘的间距：位于胶囊左侧，与胶囊留出 12dp。 */
val IndexBarBubbleSize: Dp = 56.dp
val IndexBarBubbleGap: Dp = 12.dp
val IndexBarBubbleEndPadding: Dp =
    IndexBarEndMargin + (IndexBarGutter - IndexBarWidth) / 2 + IndexBarWidth + IndexBarBubbleGap

/** 索引态曲目卡片的右内边距：卡片右缘让出胶囊与滚动条，并与胶囊左缘保留间隙。 */
val IndexBarCardGap: Dp = 8.dp
val TrackCardIndexedEndPadding: Dp = IndexBarEndMargin + IndexBarGutter + IndexBarCardGap

private const val DEFAULT_MAX_TICKS = 26

/** 刻度槽内字母中心到轨道顶部的像素偏移：首字母中心在 rowPx/2，末字母在 trackPx - rowPx/2。 */
internal fun indexBarCenterPx(
    ticks: List<Char>,
    letter: Char,
    trackHeightPx: Float,
    rowPx: Float,
): Float {
    if (ticks.size <= 1) return trackHeightPx / 2f
    val idx = ticks.indexOf(letter).coerceAtLeast(0)
    val inset = rowPx / 2f
    val usable = (trackHeightPx - rowPx).coerceAtLeast(1f)
    return inset + usable * idx.toFloat() / (ticks.size - 1).toFloat()
}

/** 把轨道内的本地 y 坐标映射到刻度字母；与 [indexBarCenterPx] 严格互逆，首格必须命中第一个字母。 */
internal fun indexBarLetterAt(
    ticks: List<Char>,
    localY: Float,
    trackHeightPx: Float,
    rowPx: Float,
): Char? {
    if (ticks.isEmpty()) return null
    val inset = rowPx / 2f
    val usable = (trackHeightPx - rowPx).coerceAtLeast(1f)
    val fraction = ((localY - inset) / usable).coerceIn(0f, 1f)
    val idx = (fraction * ticks.lastIndex + 0.5f).toInt().coerceIn(0, ticks.lastIndex)
    return ticks[idx]
}

/** 字母抽样：最多 [maxTicks] 个均匀刻度（首尾必保留），保证窄屏仍可读。 */
fun indexBarTickLetters(
    letters: List<Char>,
    maxTicks: Int = DEFAULT_MAX_TICKS,
): List<Char> {
    if (letters.size <= maxTicks || maxTicks < 2) return letters
    val lastIndex = letters.lastIndex
    val result = ArrayList<Char>(maxTicks)
    for (i in 0 until maxTicks) {
        val idx = ((i.toLong() * lastIndex) + (maxTicks - 1) / 2) / (maxTicks - 1)
        val c = letters[idx.toInt().coerceIn(0, lastIndex)]
        if (result.lastOrNull() != c) result.add(c)
    }
    return result
}
