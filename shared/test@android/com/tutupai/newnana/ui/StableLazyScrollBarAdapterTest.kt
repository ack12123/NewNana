package com.tutupai.newnana.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StableLazyScrollBarAdapterTest {
    private val variedHeights = mapOf(0 to 40, 1 to 600, 2 to 80, 3 to 240)

    @Test
    fun `prefix height sums measured heights and spaces between items`() {
        val prefix = estimatedPrefixHeight(index = 4, heights = variedHeights, averageHeight = 100.0, spacing = 8)
        // 40 + 8 + 600 + 8 + 80 + 8 + 240 = 984
        assertEquals(984.0, prefix, 0.001)
        assertEquals(0.0, estimatedPrefixHeight(0, variedHeights, 100.0, 8), 0.001)
        assertEquals(648.0, estimatedPrefixHeight(2, variedHeights, 100.0, 8), 0.001)
    }

    @Test
    fun `prefix height uses average for unmeasured gaps`() {
        val heights = mapOf(0 to 100, 3 to 100)
        // 0..2：100 + (8) + 120 + (8) + 120 = 356
        assertEquals(356.0, estimatedPrefixHeight(3, heights, 120.0, 8), 0.001)
    }

    @Test
    fun `target maps real pixels to item and intra item offset`() {
        // 项 0 起点 0 高度 40；项 1 起点 48 高度 600；项 2 起点 656 高度 80。
        val inFirst = lazyScrollTarget(10.0, 4, variedHeights, 100.0, 8)
        assertEquals(0, inFirst.index)
        assertEquals(10, inFirst.offsetPx)

        val boundary = lazyScrollTarget(48.0, 4, variedHeights, 100.0, 8)
        assertEquals(1, boundary.index)
        assertEquals(0, boundary.offsetPx)

        val insideTall = lazyScrollTarget(300.0, 4, variedHeights, 100.0, 8)
        assertEquals(1, insideTall.index)
        assertEquals(252, insideTall.offsetPx)

        val third = lazyScrollTarget(700.0, 4, variedHeights, 100.0, 8)
        assertEquals(2, third.index)
        assertEquals(44, third.offsetPx)
    }

    @Test
    fun `target clamps to content and tolerates unmeasured tail`() {
        val heights = mapOf(0 to 100, 1 to 200)
        // 项 2 起点 = 100 + 8 + 200 + 8 = 316。
        val inTail = lazyScrollTarget(316.0 + 30.0, 4, heights, 120.0, 8)
        assertEquals(2, inTail.index)
        assertEquals(30, inTail.offsetPx)

        val huge = lazyScrollTarget(1_000_000.0, 4, heights, 120.0, 8)
        assertEquals(3, huge.index)
        assertTrue(huge.offsetPx >= 0)

        val negative = lazyScrollTarget(-50.0, 4, heights, 120.0, 8)
        assertEquals(0, negative.index)
        assertEquals(0, negative.offsetPx)

        val empty = lazyScrollTarget(50.0, 0, emptyMap(), 120.0, 0)
        assertEquals(0, empty.index)
        assertEquals(0, empty.offsetPx)
    }
}
