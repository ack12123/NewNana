package com.tutupai.newnana.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial

class GlassEffectsTest {
    @Test
    fun `blur strength scales style and material radius`() {
        val style = GlassDefaults.Style
        val lighter = style.withBlurStrength(0.5f)
        val stronger = style.withBlurStrength(1.35f)

        assertTrue(lighter.blur.small < style.blur.small)
        assertTrue(stronger.blur.small > style.blur.small)
        assertTrue(stronger.blur.big > style.blur.big)

        val blend = GlassColorBlendMode.entries.first()
        val material =
            GlassMaterial(
                blurRadius = 20.dp,
                first = GlassColorLayer(color = Color.Black.copy(alpha = 0.05f), mode = blend),
            )
        assertEquals(10.dp, material.withBlurStrength(0.5f).blurRadius)
        assertEquals(27.dp, material.withBlurStrength(1.35f).blurRadius)
        assertEquals(60.dp, material.withBlurStrength(4f).blurRadius)
    }

    @Test
    fun `glass style clarity blends from clear toward official regular and keeps shader alpha opaque`() {
        val standard = glassStyleFor(false, 1f)
        val mid = glassStyleFor(false, 0.5f)
        val clear = glassStyleFor(false, 0f)

        assertEquals(GlassDefaults.style(false), standard)
        assertEquals(1f, clear.inner.alpha, 0.001f)
        assertEquals(1f, mid.inner.alpha, 0.001f)
        assertTrue(clear.inner.tintStrength < mid.inner.tintStrength)
        assertTrue(mid.inner.tintStrength < standard.inner.tintStrength)
        assertTrue(clear.inner.colorMix < standard.inner.colorMix)
        assertTrue(clear.inner.tintStrength < standard.inner.tintStrength * 0.95f)
    }

    @Test
    fun `glass material clarity scales all veil layers and keeps blur radius`() {
        val blend = GlassColorBlendMode.entries.first()
        val base =
            GlassMaterial(
                blurRadius = 20.dp,
                first = GlassColorLayer(color = Color.Black.copy(alpha = 0.1f), mode = blend),
                second = GlassColorLayer(color = Color.White.copy(alpha = 0.6f), mode = blend),
                third = GlassColorLayer(color = Color.White.copy(alpha = 0.4f), mode = blend),
            )
        val standard = base.withGlassClarity(1f)
        val mid = base.withGlassClarity(0.5f)
        val clear = base.withGlassClarity(0f)

        assertEquals(base, standard)
        assertEquals(base.blurRadius, clear.blurRadius)
        val firstBase = base.first.color.alpha
        val firstClear = clear.first.color.alpha
        val secondBase = base.second?.color?.alpha ?: 0f
        val secondMid = mid.second?.color?.alpha ?: 0f
        val secondClear = clear.second?.color?.alpha ?: 0f
        val thirdBase = base.third?.color?.alpha ?: 0f
        val thirdClear = clear.third?.color?.alpha ?: 0f
        assertEquals(firstBase * 0.45f, firstClear, 0.01f)
        assertEquals(secondBase * 0.45f, secondClear, 0.01f)
        assertEquals(thirdBase * 0.45f, thirdClear, 0.01f)
        assertTrue(secondClear < secondMid)
        assertTrue(secondMid < secondBase)
    }
}
