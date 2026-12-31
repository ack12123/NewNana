package com.tutupai.newnana.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** ThemeMode：颜色模式 / Monet 变体的状态机与存档序号一致性单测。 */
class ThemeModeTest {
    @Test
    fun storageValuesAreTheLegacyZeroToFiveOrder() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5), ThemeMode.entries.map { it.value })
    }

    @Test
    fun fromValueRoundTripsAndUnknownFallsBackToSystem() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromValue(1))
        assertEquals(ThemeMode.MONET_DARK, ThemeMode.fromValue(5))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromValue(-1))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromValue(42))
    }

    @Test
    fun systemBrightnessFlagsMatchValue() {
        assertTrue(ThemeMode.SYSTEM.isSystem)
        assertTrue(ThemeMode.MONET_SYSTEM.isSystem)
        assertFalse(ThemeMode.LIGHT.isSystem)
        assertFalse(ThemeMode.MONET_LIGHT.isSystem)

        assertTrue(ThemeMode.DARK.isDark)
        assertTrue(ThemeMode.MONET_DARK.isDark)
        assertFalse(ThemeMode.LIGHT.isDark)
        assertFalse(ThemeMode.MONET_LIGHT.isDark)

        assertTrue(ThemeMode.MONET_SYSTEM.isMonet)
        assertTrue(ThemeMode.MONET_LIGHT.isMonet)
        assertTrue(ThemeMode.MONET_DARK.isMonet)
        assertFalse(ThemeMode.SYSTEM.isMonet)
        assertFalse(ThemeMode.LIGHT.isMonet)
        assertFalse(ThemeMode.DARK.isMonet)
    }

    @Test
    fun toNonMonetModeFoldsVariantBackToMatchingBrightness() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.MONET_SYSTEM.toNonMonetMode())
        assertEquals(ThemeMode.LIGHT, ThemeMode.MONET_LIGHT.toNonMonetMode())
        assertEquals(ThemeMode.DARK, ThemeMode.MONET_DARK.toNonMonetMode())
        assertEquals(ThemeMode.LIGHT, ThemeMode.LIGHT.toNonMonetMode())
    }

    @Test
    fun toMonetModeMapsToMatchingBrightnessVariant() {
        assertEquals(ThemeMode.MONET_SYSTEM, ThemeMode.SYSTEM.toMonetMode())
        assertEquals(ThemeMode.MONET_LIGHT, ThemeMode.LIGHT.toMonetMode())
        assertEquals(ThemeMode.MONET_DARK, ThemeMode.DARK.toMonetMode())
        assertEquals(ThemeMode.MONET_DARK, ThemeMode.MONET_DARK.toMonetMode())
    }

    @Test
    fun fromTabIndexKeepsOrSwitchesMonetVariant() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromTabIndex(0, monet = false))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromTabIndex(1, monet = false))
        assertEquals(ThemeMode.DARK, ThemeMode.fromTabIndex(2, monet = false))
        assertEquals(ThemeMode.MONET_SYSTEM, ThemeMode.fromTabIndex(0, monet = true))
        assertEquals(ThemeMode.MONET_LIGHT, ThemeMode.fromTabIndex(1, monet = true))
        assertEquals(ThemeMode.MONET_DARK, ThemeMode.fromTabIndex(2, monet = true))
    }

    @Test
    fun fromTabIndexClampsOutOfRangeIndex() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromTabIndex(99, monet = false))
        assertEquals(ThemeMode.MONET_SYSTEM, ThemeMode.fromTabIndex(-3, monet = true))
    }
}
