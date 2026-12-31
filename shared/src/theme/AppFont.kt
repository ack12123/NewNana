package com.tutupai.newnana.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily

/**
 * 平台入口注入的应用字体族：Web 在加载完 Noto Sans SC 字体子集后提供，
 * Android 不提供时使用系统默认字体（已包含完整中文字形）。
 * AppTheme 把它写入 Miuix 的 TextStyles，所有 Miuix 组件自动继承。
 */
val LocalAppFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Default }
