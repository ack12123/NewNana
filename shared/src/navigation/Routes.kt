package com.tutupai.newnana.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

/**
 * 应用路由：根路由 [Shell] 内部用 HorizontalPager 承载「首页 / 设置」两个对等目的地；
 * 音频库、主题设置、关于、致谢作为二级页面入栈，由 Miuix NavDisplay 负责转场与滑动返回。
 */
@Serializable
sealed interface Route : NavKey {
    @Serializable data object Shell : Route

    @Serializable data class AudioLibrary(
        val personId: String,
    ) : Route

    @Serializable data object Theme : Route

    @Serializable data object About : Route

    @Serializable data object Credits : Route

    @Serializable data object Licenses : Route

    @Serializable data class LicenseDetail(
        val licenseId: String,
    ) : Route
}
