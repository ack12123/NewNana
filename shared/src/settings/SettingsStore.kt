package com.tutupai.newnana.settings

/** 轻量键值持久化：Android 用 SharedPreferences，Web 用 localStorage。 */
expect object SettingsStore {
    fun getInt(
        key: String,
        default: Int,
    ): Int

    fun putInt(
        key: String,
        value: Int,
    )

    fun getBoolean(
        key: String,
        default: Boolean,
    ): Boolean

    fun putBoolean(
        key: String,
        value: Boolean,
    )
}
