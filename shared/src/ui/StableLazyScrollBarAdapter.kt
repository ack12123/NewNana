package com.tutupai.newnana.ui

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.basic.ScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import kotlin.math.abs
import kotlin.math.roundToInt

/** 尚未测量到任何列表项时的兜底项高（px 量级由实际测量很快替换）。 */
private const val DEFAULT_ITEM_HEIGHT_PX = 96.0

/** 大跳目标：落在第 [index] 项，并从该项顶部滚入 [offsetPx] 像素。 */
internal data class LazyScrollTarget(
    val index: Int,
    val offsetPx: Int,
)

/**
 * 从实测项高表估算「第 [index] 项顶部到列表内容开头的距离」：
 * 已测项用真实高度，未测项用当前已测均值，项间补 mainAxisItemSpacing。
 */
internal fun estimatedPrefixHeight(
    index: Int,
    heights: Map<Int, Int>,
    averageHeight: Double,
    spacing: Int,
): Double {
    var sum = 0.0
    for (i in 0 until index) {
        sum += heights[i]?.toDouble() ?: averageHeight
        if (i < index - 1) sum += spacing
    }
    return sum
}

/** 把像素刻度换算成 [LazyListState.scrollToItem] 的目标项与项内偏移。 */
internal fun lazyScrollTarget(
    offsetPx: Double,
    totalItems: Int,
    heights: Map<Int, Int>,
    averageHeight: Double,
    spacing: Int,
): LazyScrollTarget {
    if (totalItems <= 0) return LazyScrollTarget(0, 0)
    val clamped = offsetPx.coerceAtLeast(0.0)
    var start = 0.0
    for (i in 0 until totalItems) {
        val height = (heights[i]?.toDouble() ?: averageHeight).coerceAtLeast(1.0)
        val end = start + height
        if (clamped < end || i == totalItems - 1) {
            val within = (clamped - start).coerceIn(0.0, (height - 1.0).coerceAtLeast(0.0))
            return LazyScrollTarget(i, within.roundToInt())
        }
        start = end + spacing
    }
    return LazyScrollTarget(totalItems - 1, 0)
}

/**
 * 以「实测项高前缀 + 真实像素」为刻度的官方 [ScrollBarAdapter]。
 *
 * 官方 adapter 用当前可见项平均高度估算 scrollOffset / contentSize，卡片与小标题混排时
 * 平均值随可见项组成跳变，拖柄位置、长度与拖拽比例尺被拖拽闭环放大成抽搐。
 * 本适配器按 index 缓存每项实测高度，顺序滚动经过的项都有真实高度：
 * - scrollOffset / contentSize / viewportSize 都是真实像素，与顶栏 contentOffset、模糊进度一致；
 * - 小增量走 [LazyListState.scrollBy] 像素滚动，大跳按前缀高度定位到目标项后一次落位；
 * - 列表项数变化（刷新、筛选）时清空高度缓存，重新按新列表测量。
 */
@OptIn(ExperimentalScrollBarApi::class)
internal class StableLazyScrollBarAdapter(
    private val listState: LazyListState,
) : ScrollBarAdapter {
    private val heights = HashMap<Int, Int>()
    private var heightSum = 0L
    private var recordedTotal = -1
    private var recordedWidth = -1
    private var lastLayout: LazyListLayoutInfo? = null
    private var spacing = 0

    override val contentSize: Double
        get() {
            val info = observe()
            val total = info.totalItemsCount
            if (total == 0) return 0.0
            val average = averageHeight()
            val unmeasured = (total - heights.size).coerceAtLeast(0)
            val itemsHeight = heightSum + unmeasured * average
            val spacingHeight = spacing * (total - 1).coerceAtLeast(0)
            val padding = info.beforeContentPadding + info.afterContentPadding
            return itemsHeight + spacingHeight + padding
        }

    override val viewportSize: Double
        get() {
            val info = observe()
            return if (info.totalItemsCount == 0) 0.0 else info.viewportSize.height.toDouble()
        }

    override val scrollOffset: Double
        get() {
            val info = observe()
            if (info.totalItemsCount == 0) return 0.0
            val firstIndex = listState.firstVisibleItemIndex.coerceIn(0, info.totalItemsCount - 1)
            val prefix =
                estimatedPrefixHeight(
                    index = firstIndex,
                    heights = heights,
                    averageHeight = averageHeight(),
                    spacing = spacing,
                )
            val offset = prefix + (if (firstIndex > 0) spacing else 0) + listState.firstVisibleItemScrollOffset
            val max = (contentSize - viewportSize).coerceAtLeast(0.0)
            return when {
                !listState.canScrollBackward -> 0.0
                !listState.canScrollForward -> max
                else -> offset.coerceIn(0.0, max)
            }
        }

    override suspend fun scrollTo(scrollOffset: Double) {
        val info = observe()
        val total = info.totalItemsCount
        if (total <= 0) return
        val max = (contentSize - viewportSize).coerceAtLeast(0.0)
        if (max <= 0.0) return
        val target = scrollOffset.coerceIn(0.0, max)
        if (target == 0.0 && listState.canScrollBackward) return listState.scrollToItem(0)
        if (target == max && listState.canScrollForward) return listState.scrollToItem(total - 1, info.viewportSize.height)
        val delta = target - this.scrollOffset
        if (abs(delta) <= 0.5) return
        if (abs(delta) <= viewportSize) {
            listState.scrollBy(delta.toFloat())
            return
        }
        val targetInfo =
            lazyScrollTarget(
                offsetPx = target,
                totalItems = total,
                heights = heights,
                averageHeight = averageHeight(),
                spacing = spacing,
            )
        listState.scrollToItem(targetInfo.index, targetInfo.offsetPx)
    }

    /** 读取当前布局并记录新出现的可见项真实高度；列表项数变化时重置缓存。 */
    private fun observe(): LazyListLayoutInfo {
        val info = listState.layoutInfo
        if (info === lastLayout) return info
        lastLayout = info
        val total = info.totalItemsCount
        val width = info.viewportSize.width
        if (total != recordedTotal || width != recordedWidth) {
            heights.clear()
            heightSum = 0L
            recordedTotal = total
            recordedWidth = width
        }
        spacing = info.mainAxisItemSpacing
        info.visibleItemsInfo.forEach { item ->
            val index = item.index
            if (index in 0 until total && item.size > 0 && heights[index] != item.size) {
                val previous = heights.put(index, item.size) ?: 0
                heightSum += item.size - previous
            }
        }
        return info
    }

    private fun averageHeight(): Double = if (heights.isEmpty()) DEFAULT_ITEM_HEIGHT_PX else heightSum.toDouble() / heights.size
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun rememberStableScrollBarAdapter(listState: LazyListState): StableLazyScrollBarAdapter = remember(listState) { StableLazyScrollBarAdapter(listState) }
