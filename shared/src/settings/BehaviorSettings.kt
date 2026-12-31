package com.tutupai.newnana.settings

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag

/** 交互行为设置：搜索匹配与手势返回。 */
@Stable
class BehaviorSettings internal constructor(
    private val storage: SettingsStorage,
) {
    var enableFuzzySearch by mutableStateOf(storage.getBoolean(KEY_FUZZY_SEARCH, false))
        private set
    var enableSwipeDismiss by mutableStateOf(storage.getBoolean(KEY_SWIPE_DISMISS, true))
        private set

    fun setFuzzySearch(enabled: Boolean) {
        enableFuzzySearch = enabled
        storage.putBoolean(KEY_FUZZY_SEARCH, enabled)
        AppLog.i(AppLogTag.BEHAVIOR) { "拼音/模糊搜索 → $enabled" }
    }

    fun setSwipeDismiss(enabled: Boolean) {
        enableSwipeDismiss = enabled
        storage.putBoolean(KEY_SWIPE_DISMISS, enabled)
        AppLog.i(AppLogTag.BEHAVIOR) { "滑动返回 → $enabled" }
    }

    private companion object {
        const val KEY_FUZZY_SEARCH = "enable_fuzzy_search"
        const val KEY_SWIPE_DISMISS = "enable_swipe_dismiss"
    }
}
