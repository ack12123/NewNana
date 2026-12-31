package com.tutupai.newnana.settings

import android.content.Context
import com.tutupai.newnana.platform.PlatformContext

actual object SettingsStore {
    private val prefs by lazy {
        PlatformContext.appContext.getSharedPreferences("newnana_settings", Context.MODE_PRIVATE)
    }

    actual fun getInt(
        key: String,
        default: Int,
    ): Int = prefs.getInt(key, default)

    actual fun putInt(
        key: String,
        value: Int,
    ) {
        prefs.edit().putInt(key, value).apply()
    }

    actual fun getBoolean(
        key: String,
        default: Boolean,
    ): Boolean = prefs.getBoolean(key, default)

    actual fun putBoolean(
        key: String,
        value: Boolean,
    ) {
        prefs.edit().putBoolean(key, value).apply()
    }
}
