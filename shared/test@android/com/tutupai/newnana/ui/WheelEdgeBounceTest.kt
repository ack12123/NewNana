package com.tutupai.newnana.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WheelEdgeBounceTest {
    @Test
    fun cubicRubberBandIsSymmetricMonotonicAndBounded() {
        val range = 240f
        assertEquals(0f, cubicRubberBand(0f, range), 0.001f)
        // 小位移接近 1:1 跟手，无生硬死区。
        assertTrue(cubicRubberBand(10f, range) > 9f)
        assertTrue(cubicRubberBand(10f, range) < 10f)
        // 最大偏移收敛至 range / 3。
        assertEquals(range / 3f, cubicRubberBand(range, range), 0.01f)
        assertEquals(range / 3f, cubicRubberBand(range * 3f, range), 0.01f)
        // 正负方向完全对称。
        assertEquals(-cubicRubberBand(80f, range), cubicRubberBand(-80f, range), 0.001f)
    }
}
