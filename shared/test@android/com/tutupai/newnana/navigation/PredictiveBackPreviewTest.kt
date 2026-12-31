package com.tutupai.newnana.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PredictiveBackPreviewTest {
    @Test
    fun linearRampKeepsMovingPastHalfway() {
        val clock = FrozenBackProgress()
        clock.seed(0f)
        var frameNanos = 1_000_000_000L
        var progress = 0f
        assertEquals(0f, clock.advance(frameNanos))
        repeat(15) {
            frameNanos += 16_000_000L
            progress = clock.advance(frameNanos)
        }
        assertTrue(progress > 0.55f, "240ms 时预览应过 55%，不再停在半程，实际 $progress")
        repeat(30) {
            frameNanos += 16_000_000L
            progress = clock.advance(frameNanos)
        }
        assertEquals(0.92f, progress, 0.0001f)
    }

    @Test
    fun seededElapsedCatchesUpToStartTime() {
        val clock = FrozenBackProgress()
        clock.seed(32f)
        assertEquals(0.082f, clock.advance(3_000_000_000L), 0.002f)
    }

    @Test
    fun longFrameGapDoesNotJumpToCompletion() {
        val clock = FrozenBackProgress()
        clock.seed(0f)
        clock.advance(1_000_000_000L)
        val afterLongGap = clock.advance(6_000_000_000L)
        assertEquals(0.123f, afterLongGap, 0.002f)
    }
}
