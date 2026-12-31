package com.tutupai.newnana.util

import kotlin.test.Test
import kotlin.test.assertEquals

/** formatTime：播放器进度 / 时长的纯格式化函数单测。 */
class TimeFormatTest {
    @Test
    fun zeroAndNegativeFallBackToZeroSecond() {
        assertEquals("0:00", formatTime(0L))
        assertEquals("0:00", formatTime(-1L))
        assertEquals("0:00", formatTime(-1_000L))
    }

    @Test
    fun secondsAreZeroPadded() {
        assertEquals("0:05", formatTime(5_000L))
        assertEquals("0:09", formatTime(9_999L))
    }

    @Test
    fun minutesAreNotPadded() {
        assertEquals("1:00", formatTime(60_000L))
        assertEquals("1:30", formatTime(90_000L))
        assertEquals("12:05", formatTime(12 * 60_000L + 5_000L))
    }

    @Test
    fun hoursUseColonSeparatedPartsAndMinutesZeroPadded() {
        assertEquals("1:00:00", formatTime(3_600_000L))
        assertEquals("1:01:01", formatTime(3_600_000L + 60_000L + 1_000L))
        assertEquals("10:09:09", formatTime(10 * 3_600_000L + 9 * 60_000L + 9_000L))
    }
}
