package com.tutupai.newnana.feature.player

import androidx.compose.ui.unit.dp
import com.tutupai.newnana.ui.PlayerDockSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerPopupScrollTest {
    @Test
    fun miniAndTransitionKeepPanelHeightUntilFullyExpanded() {
        assertEquals(64.dp, playerPopupContentHeight(panelHeight = 64.dp, progress = 0f))
        assertEquals(210.dp, playerPopupContentHeight(panelHeight = 210.dp, progress = 0.98f))
        assertFalse(playerPopupScrollEnabled(0.98f))
    }

    @Test
    fun normalExpandedPanelDoesNotCreateExtraContentOverflow() {
        assertEquals(
            PlayerDockSpec.ExpandedHeight,
            playerPopupContentHeight(panelHeight = PlayerDockSpec.ExpandedHeight, progress = 1f),
        )
        assertTrue(playerPopupScrollEnabled(1f))
    }

    @Test
    fun constrainedExpandedPanelKeepsFullContentHeightForScrolling() {
        val contentHeight = playerPopupContentHeight(panelHeight = 210.dp, progress = 1f)
        assertEquals(PlayerDockSpec.ExpandedHeight, contentHeight)
        assertTrue(contentHeight > 210.dp)
        assertTrue(playerPopupScrollEnabled(1f))
    }
}
