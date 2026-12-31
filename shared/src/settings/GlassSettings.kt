package com.tutupai.newnana.settings

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag

/** 液态玻璃与悬浮栏相关设置。 */
@Stable
class GlassSettings internal constructor(
    private val storage: SettingsStorage,
) {
    var enableBlur by mutableStateOf(storage.getBoolean(KEY_BLUR, true))
        private set
    var enableProgressiveBlur by mutableStateOf(storage.getBoolean(KEY_PROGRESSIVE_BLUR, true))
        private set
    var enableFloatingBar by mutableStateOf(storage.getBoolean(KEY_FLOATING_BAR, true))
        private set
    var enableFloatingBarBlur by mutableStateOf(storage.getBoolean(KEY_FLOATING_BAR_BLUR, true))
        private set
    var blurStrengthIndex by mutableIntStateOf(
        storage
            .getInt(KEY_BLUR_STRENGTH, DEFAULT_BLUR_STRENGTH_INDEX)
            .coerceIn(MIN_BLUR_STRENGTH_INDEX, MAX_BLUR_STRENGTH_INDEX),
    )
        private set
    var glassAlphaPercent by mutableIntStateOf(
        storage
            .getInt(KEY_GLASS_ALPHA, DEFAULT_GLASS_ALPHA_PERCENT)
            .coerceIn(MIN_GLASS_ALPHA_PERCENT, MAX_GLASS_ALPHA_PERCENT),
    )
        private set
    var enableGlassStroke by mutableStateOf(storage.getBoolean(KEY_GLASS_STROKE, true))
        private set

    fun setBlur(enabled: Boolean) {
        enableBlur = enabled
        storage.putBoolean(KEY_BLUR, enabled)
        AppLog.i(AppLogTag.GLASS) { "液态玻璃模糊 → $enabled" }
    }

    fun setProgressiveBlur(enabled: Boolean) {
        enableProgressiveBlur = enabled
        storage.putBoolean(KEY_PROGRESSIVE_BLUR, enabled)
        AppLog.i(AppLogTag.GLASS) { "渐进式模糊 → $enabled" }
    }

    fun setFloatingBar(enabled: Boolean) {
        enableFloatingBar = enabled
        storage.putBoolean(KEY_FLOATING_BAR, enabled)
        AppLog.i(AppLogTag.GLASS) { "悬浮底栏 → $enabled" }
    }

    fun setFloatingBarBlur(enabled: Boolean) {
        enableFloatingBarBlur = enabled
        storage.putBoolean(KEY_FLOATING_BAR_BLUR, enabled)
        AppLog.i(AppLogTag.GLASS) { "悬浮栏模糊 → $enabled" }
    }

    fun setBlurStrength(index: Int) {
        blurStrengthIndex = index.coerceIn(MIN_BLUR_STRENGTH_INDEX, MAX_BLUR_STRENGTH_INDEX)
        storage.putInt(KEY_BLUR_STRENGTH, blurStrengthIndex)
        AppLog.i(AppLogTag.GLASS) { "模糊强度档位 → $blurStrengthIndex" }
    }

    fun setGlassAlpha(percent: Int) {
        glassAlphaPercent = percent.coerceIn(MIN_GLASS_ALPHA_PERCENT, MAX_GLASS_ALPHA_PERCENT)
        storage.putInt(KEY_GLASS_ALPHA, glassAlphaPercent)
        AppLog.i(AppLogTag.GLASS) { "玻璃不透明度 → $glassAlphaPercent%" }
    }

    fun setGlassStroke(enabled: Boolean) {
        enableGlassStroke = enabled
        storage.putBoolean(KEY_GLASS_STROKE, enabled)
        AppLog.i(AppLogTag.GLASS) { "玻璃描边 → $enabled" }
    }

    private companion object {
        const val MIN_BLUR_STRENGTH_INDEX = 0
        const val MAX_BLUR_STRENGTH_INDEX = 3
        const val DEFAULT_BLUR_STRENGTH_INDEX = 1
        const val MIN_GLASS_ALPHA_PERCENT = 70
        const val MAX_GLASS_ALPHA_PERCENT = 100
        const val DEFAULT_GLASS_ALPHA_PERCENT = 100
        const val KEY_BLUR = "enable_blur"
        const val KEY_PROGRESSIVE_BLUR = "enable_progressive_blur"
        const val KEY_FLOATING_BAR = "enable_floating_bar"
        const val KEY_FLOATING_BAR_BLUR = "enable_floating_bar_blur"
        const val KEY_BLUR_STRENGTH = "blur_strength"
        const val KEY_GLASS_ALPHA = "glass_alpha"
        const val KEY_GLASS_STROKE = "glass_stroke"
    }
}
