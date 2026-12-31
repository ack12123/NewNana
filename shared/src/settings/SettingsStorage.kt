package com.tutupai.newnana.settings

/**
 * 设置持久化的最小存储接口：主题 / 玻璃 / 行为分组只依赖该接口，测试可注入内存实现，
 * 默认实现沿用既有跨平台 [SettingsStore] 与旧存档键名。
 */
interface SettingsStorage {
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

/** 默认实现：沿用既有跨平台 [SettingsStore]，保证旧存档键名与行为不变。 */
internal object PlatformSettingsStorage : SettingsStorage {
    override fun getInt(
        key: String,
        default: Int,
    ): Int = SettingsStore.getInt(key, default)

    override fun putInt(
        key: String,
        value: Int,
    ) = SettingsStore.putInt(key, value)

    override fun getBoolean(
        key: String,
        default: Boolean,
    ): Boolean = SettingsStore.getBoolean(key, default)

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) = SettingsStore.putBoolean(key, value)
}
