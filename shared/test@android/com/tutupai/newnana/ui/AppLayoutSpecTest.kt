package com.tutupai.newnana.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLayoutSpecTest {
    @Test
    fun `narrow home without player clears measured nav height`() {
        val geometry = bottomChromeGeometry(hasPlayer = false, navHeight = 75.dp, pageDockHeight = 0.dp)
        assertEquals(83.dp, geometry.miniBottomAnchor)
        assertEquals(75.dp, geometry.overlayInset)
    }

    @Test
    fun `narrow home with player anchors mini above nav gap and clears mini top`() {
        val geometry = bottomChromeGeometry(hasPlayer = true, navHeight = 75.dp, pageDockHeight = 0.dp)
        assertEquals(83.dp, geometry.miniBottomAnchor)
        assertEquals(147.dp, geometry.overlayInset)
    }

    @Test
    fun `wide rail home anchors mini near bottom without nav`() {
        val geometry = bottomChromeGeometry(hasPlayer = true, navHeight = 0.dp, pageDockHeight = 0.dp)
        assertEquals(18.dp, geometry.miniBottomAnchor)
        assertEquals(82.dp, geometry.overlayInset)
    }

    @Test
    fun `library page does not double count its dock and anchors mini above it`() {
        val geometry = bottomChromeGeometry(hasPlayer = true, navHeight = 0.dp, pageDockHeight = 60.dp)
        assertEquals(68.dp, geometry.miniBottomAnchor)
        assertEquals(72.dp, geometry.overlayInset)
    }

    @Test
    fun `library page without player relies on scaffold bottom bar padding only`() {
        val geometry = bottomChromeGeometry(hasPlayer = false, navHeight = 0.dp, pageDockHeight = 60.dp)
        assertEquals(68.dp, geometry.miniBottomAnchor)
        assertEquals(0.dp, geometry.overlayInset)
    }

    @Test
    fun `secondary page without bars and player adds no overlay inset`() {
        val geometry = bottomChromeGeometry(hasPlayer = false, navHeight = 0.dp, pageDockHeight = 0.dp)
        assertEquals(18.dp, geometry.miniBottomAnchor)
        assertEquals(0.dp, geometry.overlayInset)
    }
}
