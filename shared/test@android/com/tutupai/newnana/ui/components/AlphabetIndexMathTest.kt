package com.tutupai.newnana.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlphabetIndexMathTest {
    @Test
    fun `index bar leaves room for scrollbar and card content`() {
        // 胶囊右缘距内容列右缘 17dp：避开滚动条可视拖柄（4..10dp）与鼠标悬停条（0..14dp）。
        val capsuleEnd = IndexBarEndMargin + (IndexBarGutter - IndexBarWidth) / 2
        assertEquals(17.dp, capsuleEnd)
        assertTrue(capsuleEnd > ScrollBarHoverStrip)

        // 气泡位于胶囊左侧并留 12dp；卡片右缘让出槽位后再留 8dp。
        assertEquals(57.dp, IndexBarBubbleEndPadding)
        assertEquals(58.dp, TrackCardIndexedEndPadding)
        val capsuleStart = IndexBarEndMargin + IndexBarGutter - (IndexBarGutter - IndexBarWidth) / 2
        assertEquals(12.dp, IndexBarBubbleEndPadding - capsuleStart)
        assertEquals(8.dp, TrackCardIndexedEndPadding - (IndexBarEndMargin + IndexBarGutter))
        assertEquals(8.dp, IndexBarVerticalMargin)
    }

    @Test
    fun `tick sampling keeps endpoints and stays within max ticks`() {
        val letters = ('A'..'Z').map { it }
        val ticks = indexBarTickLetters(letters, 10)
        assertEquals(10, ticks.size)
        assertEquals('A', ticks.first())
        assertEquals('Z', ticks.last())

        val few = listOf('A', 'B')
        assertEquals(few, indexBarTickLetters(few, 26))
    }

    @Test
    fun `center and hit test are inverse across the tick track`() {
        val ticks = listOf('A', 'B', 'C', 'D', 'E')
        val rowPx = 18f
        val trackPx = 90f
        assertEquals(rowPx / 2f, indexBarCenterPx(ticks, 'A', trackPx, rowPx), 0.001f)
        assertEquals(trackPx - rowPx / 2f, indexBarCenterPx(ticks, 'E', trackPx, rowPx), 0.001f)
        for (letter in ticks) {
            val centerY = indexBarCenterPx(ticks, letter, trackPx, rowPx)
            assertEquals(letter, indexBarLetterAt(ticks, centerY, trackPx, rowPx))
        }
        assertEquals('A', indexBarLetterAt(ticks, 0f, trackPx, rowPx))
        assertEquals('E', indexBarLetterAt(ticks, trackPx, trackPx, rowPx))
        assertNull(indexBarLetterAt(emptyList(), 0f, trackPx, rowPx))
        assertEquals(trackPx / 2f, indexBarCenterPx(listOf('A'), 'A', trackPx, rowPx), 0.001f)
    }
}
