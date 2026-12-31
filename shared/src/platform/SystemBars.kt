package com.tutupai.newnana.platform

import androidx.compose.runtime.Composable

/**
 * 把系统栏（状态栏 / 导航栏）的前景色调到与**应用当前主题**匹配，保证任意主题下都可见。
 *
 * 为什么需要它：`Activity.enableEdgeToEdge(SystemBarStyle.auto(...))` 的 `auto` 是按
 * **系统**深浅色（Configuration.uiMode）选前景色的。应用自己支持「跟随系统 / 浅色 / 深色 +
 * Monet」六档，当用户在应用里选了深色、而系统仍是浅色时，`auto` 会给状态栏配深色前景
 * （黑字），叠在本应用的深色背景上就是「时间/图标看不见」。
 *
 * 因此前景色只能由应用主题决定：[isDark] 为 true → 浅色前景（白字）；false → 深色前景（黑字）。
 *
 * @param isDark 应用当前是否处于深色主题（由 `theme/AppTheme` 算好后传入）。
 */
@Composable
expect fun ApplySystemBarsAppearance(isDark: Boolean)
