package com.tutupai.newnana.platform

import androidx.compose.runtime.Composable

/** Web 端没有系统栏（页面跑在浏览器视口里），无需处理前景色。 */
@Composable
actual fun ApplySystemBarsAppearance(isDark: Boolean) = Unit
