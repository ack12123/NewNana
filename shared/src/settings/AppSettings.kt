package com.tutupai.newnana.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 应用设置聚合入口：按主题 / 玻璃 / 行为拆分为独立设置组。
 *
 * 存储通过 [SettingsStorage] 注入，测试可替换实现；默认构造使用跨平台 [SettingsStore]。
 */
class AppSettings internal constructor(
    storage: SettingsStorage,
) {
    constructor() : this(PlatformSettingsStorage)

    val theme: ThemeSettings = ThemeSettings(storage)
    val glass: GlassSettings = GlassSettings(storage)
    val behavior: BehaviorSettings = BehaviorSettings(storage)
}

val LocalAppSettings = staticCompositionLocalOf<AppSettings> { error("No AppSettings provided") }

@Composable
fun rememberAppSettings(): AppSettings = remember { AppSettings() }
