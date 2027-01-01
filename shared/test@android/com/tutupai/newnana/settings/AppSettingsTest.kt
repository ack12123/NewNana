package com.tutupai.newnana.settings

import androidx.test.core.app.ApplicationProvider
import com.tutupai.newnana.platform.PlatformContext
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * AppSettings 单测：主题 / 玻璃 / 行为三个设置组的默认值、Monet 配色、平滑圆角、毛玻璃与持久化。
 * 保留 enable_squircle 存储键，兼容已有用户的平滑圆角设置。
 *
 * SettingsStore.prefs 是 lazy 单例且 SharedPreferences 带内存缓存，
 * 测试方法/类之间不清零——@Before 经公共 API 写回默认值（与 AppSettings 读路径同一实例）。
 */
@RunWith(RobolectricTestRunner::class)
class AppSettingsTest {
    @Before
    fun injectContext() {
        PlatformContext.init(ApplicationProvider.getApplicationContext())
        SettingsStore.putInt("theme_mode", ThemeMode.SYSTEM.value)
        SettingsStore.putInt("key_color", 0)
        SettingsStore.putInt("color_style", 0)
        SettingsStore.putInt("color_spec", 0)
        SettingsStore.putBoolean("enable_squircle", true)
        SettingsStore.putBoolean("enable_blur", true)
        SettingsStore.putInt("glass_alpha", 75)
        SettingsStore.putBoolean("enable_progressive_blur", true)
        SettingsStore.putBoolean("enable_fuzzy_search", false)
        SettingsStore.putBoolean("enable_swipe_dismiss", true)
    }

    @Test
    fun defaultsMatchLegacyStorageDefaults() {
        val s = AppSettings()
        val theme = s.theme
        val glass = s.glass
        val behavior = s.behavior
        assertEquals(ThemeMode.SYSTEM.value, theme.themeMode)
        assertFalse(theme.dynamicColor, "默认非 Monet")
        assertEquals(0, theme.themeModeTabIndex)
        assertEquals(0, theme.keyColor, "keyColor 0 = 默认色")
        assertEquals(0, theme.colorStyleIndex)
        assertEquals(0, theme.colorSpecIndex)
        assertTrue(theme.enableContinuousCorners)
        assertTrue(glass.enableBlur)
        assertEquals(75, glass.glassAlphaPercent, "首次访问默认玻璃透明值为 75%")
        assertTrue(glass.enableProgressiveBlur)
        assertTrue(behavior.enableSwipeDismiss)
    }

    @Test
    fun setThemeModeTabUpdatesModeWithoutMonet() {
        val theme = AppSettings().theme
        theme.setThemeModeTab(1)
        assertEquals(ThemeMode.LIGHT.value, theme.themeMode)
        assertEquals(1, theme.themeModeTabIndex)
        theme.setThemeModeTab(2)
        assertEquals(ThemeMode.DARK.value, theme.themeMode)
    }

    @Test
    fun setThemeModeTabKeepsMonetVariant() {
        val theme = AppSettings().theme
        theme.setMonet(true)
        assertEquals(ThemeMode.MONET_SYSTEM.value, theme.themeMode)
        theme.setThemeModeTab(2)
        assertEquals(ThemeMode.MONET_DARK.value, theme.themeMode, "Monet 开启时切 Tab 应落在 Monet 变体")
        assertEquals(2, theme.themeModeTabIndex, "Tab 索引需折叠回 0..2")
    }

    @Test
    fun setMonetTogglesSameBrightnessVariant() {
        val theme = AppSettings().theme
        theme.setThemeModeTab(2)
        theme.setMonet(true)
        assertEquals(ThemeMode.MONET_DARK.value, theme.themeMode)
        assertTrue(theme.dynamicColor)
        theme.setMonet(false)
        assertEquals(ThemeMode.DARK.value, theme.themeMode)
        assertFalse(theme.dynamicColor)
    }

    @Test
    fun keyColorPersists() {
        val theme = AppSettings().theme
        val blue = 0xFF2196F3.toInt()
        theme.updateKeyColor(blue)
        assertEquals(blue, theme.keyColor)
        assertEquals(blue, AppSettings().theme.keyColor, "keyColor 应持久化")
    }

    @Test
    fun colorStyleAndSpecClampAndPersist() {
        val theme = AppSettings().theme
        theme.setColorStyle(Int.MAX_VALUE)
        theme.setColorSpec(Int.MAX_VALUE)
        assertEquals(ThemePaletteStyle.entries.lastIndex, theme.colorStyleIndex)
        assertEquals(ThemeColorSpec.entries.lastIndex, theme.colorSpecIndex)
        val reloaded = AppSettings().theme
        assertEquals(ThemePaletteStyle.entries.lastIndex, reloaded.colorStyleIndex)
        assertEquals(ThemeColorSpec.entries.lastIndex, reloaded.colorSpecIndex)
    }

    @Test
    fun blurPersists() {
        val glass = AppSettings().glass
        glass.setBlur(false)
        assertFalse(glass.enableBlur)
        assertFalse(AppSettings().glass.enableBlur)
    }

    @Test
    fun continuousCornersPersist() {
        val theme = AppSettings().theme
        theme.setContinuousCorners(false)
        assertFalse(theme.enableContinuousCorners)
        assertFalse(AppSettings().theme.enableContinuousCorners)
    }

    @Test
    fun progressiveBlurPersists() {
        val glass = AppSettings().glass
        glass.setProgressiveBlur(false)
        assertFalse(glass.enableProgressiveBlur)
        assertFalse(AppSettings().glass.enableProgressiveBlur, "渐进式模糊开关应持久化")
    }

    @Test
    fun swipeDismissPersists() {
        val behavior = AppSettings().behavior
        behavior.setSwipeDismiss(false)
        assertFalse(behavior.enableSwipeDismiss)
        assertFalse(AppSettings().behavior.enableSwipeDismiss, "滑动关闭开关应持久化")
    }

    @Test
    fun injectedStorageIsSharedAcrossReloadAndKeepsGroupsIndependent() {
        val storage = InMemorySettingsStorage()
        val first = AppSettings(storage)
        first.theme.setThemeModeTab(1)
        first.glass.setGlassAlpha(70)
        first.behavior.setFuzzySearch(true)

        val reloaded = AppSettings(storage)
        assertEquals(ThemeMode.LIGHT.value, reloaded.theme.themeMode)
        assertEquals(70, reloaded.glass.glassAlphaPercent)
        assertTrue(reloaded.behavior.enableFuzzySearch)
        assertTrue(reloaded.behavior.enableSwipeDismiss)
        assertEquals(storage.snapshot()["theme_mode"], ThemeMode.LIGHT.value.toString())
    }

    private class InMemorySettingsStorage : SettingsStorage {
        private val values = mutableMapOf<String, String>()

        fun snapshot(): Map<String, String> = values.toMap()

        override fun getInt(
            key: String,
            default: Int,
        ): Int = values[key]?.toIntOrNull() ?: default

        override fun putInt(
            key: String,
            value: Int,
        ) {
            values[key] = value.toString()
        }

        override fun getBoolean(
            key: String,
            default: Boolean,
        ): Boolean = values[key]?.toBooleanStrictOrNull() ?: default

        override fun putBoolean(
            key: String,
            value: Boolean,
        ) {
            values[key] = value.toString()
        }
    }
}
