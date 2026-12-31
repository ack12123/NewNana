package com.tutupai.newnana.settings

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag

/** 外观与主题设置：颜色模式、Monet、主题色、配色风格与平滑圆角。 */
@Stable
class ThemeSettings internal constructor(
    private val storage: SettingsStorage,
) {
    var themeMode by mutableIntStateOf(ThemeMode.fromValue(storage.getInt(KEY_THEME_MODE, 0)).value)
        private set
    val dynamicColor: Boolean get() = ThemeMode.fromValue(themeMode).isMonet
    val themeModeTabIndex: Int get() = ThemeMode.fromValue(themeMode).toNonMonetMode().value
    var keyColor by mutableIntStateOf(storage.getInt(KEY_KEY_COLOR, DEFAULT_KEY_COLOR))
        private set
    var colorStyleIndex by mutableIntStateOf(
        storage.getInt(KEY_COLOR_STYLE, 0).coerceIn(0, ThemePaletteStyle.entries.lastIndex),
    )
        private set
    var colorSpecIndex by mutableIntStateOf(
        storage.getInt(KEY_COLOR_SPEC, 0).coerceIn(0, ThemeColorSpec.entries.lastIndex),
    )
        private set
    var enableContinuousCorners by mutableStateOf(storage.getBoolean(KEY_CONTINUOUS_CORNERS, true))
        private set

    fun setThemeModeTab(index: Int) {
        val mode = ThemeMode.fromTabIndex(index, monet = dynamicColor)
        themeMode = mode.value
        storage.putInt(KEY_THEME_MODE, themeMode)
        AppLog.i(AppLogTag.THEME) { "主题模式 tab=$index → ${mode.name}（themeMode=$themeMode）" }
    }

    fun setMonet(enabled: Boolean) {
        val mode = ThemeMode.fromValue(themeMode)
        themeMode = if (enabled) mode.toMonetMode().value else mode.toNonMonetMode().value
        storage.putInt(KEY_THEME_MODE, themeMode)
        AppLog.i(AppLogTag.THEME) { "Monet 取色 → $enabled（themeMode=$themeMode）" }
    }

    fun updateKeyColor(argb: Int) {
        keyColor = argb
        storage.putInt(KEY_KEY_COLOR, argb)
        AppLog.i(AppLogTag.THEME) { "主题色 keyColor=#${argb.toUInt().toString(16)}" }
    }

    fun setColorStyle(index: Int) {
        colorStyleIndex = index.coerceIn(0, ThemePaletteStyle.entries.lastIndex)
        storage.putInt(KEY_COLOR_STYLE, colorStyleIndex)
        AppLog.i(AppLogTag.THEME) { "配色风格 → ${ThemePaletteStyle.entries[colorStyleIndex].name}" }
    }

    fun setColorSpec(index: Int) {
        colorSpecIndex = index.coerceIn(0, ThemeColorSpec.entries.lastIndex)
        storage.putInt(KEY_COLOR_SPEC, colorSpecIndex)
        AppLog.i(AppLogTag.THEME) { "色彩规格 → ${ThemeColorSpec.entries[colorSpecIndex].name}" }
    }

    fun setContinuousCorners(enabled: Boolean) {
        enableContinuousCorners = enabled
        storage.putBoolean(KEY_CONTINUOUS_CORNERS, enabled)
        AppLog.i(AppLogTag.THEME) { "平滑圆角 → $enabled" }
    }

    private companion object {
        const val DEFAULT_KEY_COLOR = 0
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_KEY_COLOR = "key_color"
        const val KEY_COLOR_STYLE = "color_style"
        const val KEY_COLOR_SPEC = "color_spec"

        // 历史键名保留，兼容旧版本用户设置。
        const val KEY_CONTINUOUS_CORNERS = "enable_squircle"
    }
}
