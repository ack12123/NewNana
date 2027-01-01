package com.tutupai.newnana.feature.player

import androidx.compose.ui.unit.dp
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PlayerPopupMetricsTest {
    @Test
    fun miniGeometryAnchorsToRightEdgeAndHidesExpandedOnlyContent() {
        val m = playerPopupMetrics(panelWidth = 360.dp, panelHeight = 64.dp, p = 0f)
        assertEquals(40.dp, m.actionButtonSize)
        assertEquals(m.actionButtonSize, m.collapseSize)
        assertEquals(360.dp - 78.dp, m.playCenterX)
        assertEquals(0f, m.subtitleAlpha)
        assertEquals(0f, m.collapseAlpha)
        assertEquals(64.dp - 41.dp, m.titleCenterY)
        assertEquals(64.dp - 18.dp, m.progressCenterY)
    }

    @Test
    fun expandedButtonsAreEqualSizedAndSymmetricalAroundCenter() {
        val m = playerPopupMetrics(panelWidth = 460.dp, panelHeight = 244.dp, p = 1f)
        assertEquals(56.dp, m.actionButtonSize)
        assertEquals(56.dp, m.collapseSize)
        assertEquals(460.dp / 2, m.playCenterX)
        assertEquals(1f, m.subtitleAlpha)
        assertEquals(1f, m.collapseAlpha)
        val leftGap = m.playCenterX - m.collapseCenterX
        val rightGap = m.stopCenterX - m.playCenterX
        assertEquals(leftGap.value, rightGap.value, 0.001f)
        assertEquals(m.playCenterX.value - leftGap.value / 2, m.collapseCenterX.value + leftGap.value / 2, 0.001f)
        assertTrue(abs(m.stopIconSize.value - m.playIconSize.value * 1.07f) < 0.001f)
    }

    @Test
    fun coverKeepsConcentricCornersAndEqualInsetsDuringExpansion() {
        for (step in 0..20) {
            val progress = step / 20f
            val metrics = playerPopupMetrics(360.dp, 64.dp + 180.dp * progress, progress)
            assertEquals(metrics.coverLeft, metrics.coverTop)
            assertEquals(metrics.corner.value, (metrics.coverLeft + metrics.coverCorner).value, 0.001f)
        }
    }

    @Test
    fun everyIntermediateProgressStaysInsideThePanel() {
        val panelWidth = 460.dp
        val panelHeight = 244.dp
        for (step in 0..20) {
            val m = playerPopupMetrics(panelWidth, panelHeight, p = step / 20f)
            assertNotNull(m)
            assertTrue(m.coverLeft >= 0.dp, "coverLeft 越界 @ $step")
            assertTrue(m.coverTop >= 0.dp, "coverTop 越界 @ $step")
            assertTrue(m.coverLeft + m.coverSize <= panelWidth, "cover right 越界 @ $step")
            assertTrue(m.coverTop + m.coverSize <= panelHeight, "cover bottom 越界 @ $step")
            assertTrue(m.contentLeft + m.contentWidth <= panelWidth, "content 越界 @ $step")
            assertTrue(m.contentWidth >= 40.dp, "contentWidth 过窄 @ $step")
            assertTrue(m.titleCenterY > 0.dp, "title 越界 @ $step")
            assertTrue(m.progressCenterY > 0.dp, "progress 越界 @ $step")
            assertTrue(m.playCenterX - m.actionButtonSize / 2 >= 0.dp, "play 按钮左越界 @ $step")
            assertTrue(m.stopCenterX + m.actionButtonSize / 2 <= panelWidth, "stop 按钮右越界 @ $step")
            assertTrue(m.collapseCenterX - m.collapseSize / 2 >= 0.dp, "collapse 按钮左越界 @ $step")
            assertTrue(m.collapseAlpha in 0f..1f)
            assertTrue(m.subtitleAlpha in 0f..1f)
        }
    }

    @Test
    fun smoothCurveAndVelocityHandleEdgeCases() {
        assertEquals(0f, smoothCurve(-1f))
        assertEquals(0f, smoothCurve(0f))
        assertEquals(0.5f, smoothCurve(0.5f), 0.0001f)
        assertEquals(1f, smoothCurve(1f))
        assertEquals(1f, smoothCurve(2f))

        assertEquals(0f, computeVelocity(emptyList()))
        assertEquals(0f, computeVelocity(listOf(0L to 10f)))
        assertEquals(0f, computeVelocity(listOf(100L to 10f, 100L to 20f)))
        assertEquals(100f, computeVelocity(listOf(0L to 0f, 100L to 10f)), 0.001f)
    }
}
