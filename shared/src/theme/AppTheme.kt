package com.tutupai.newnana.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.tutupai.newnana.platform.ApplySystemBarsAppearance
import com.tutupai.newnana.settings.AppSettings
import com.tutupai.newnana.settings.ThemeColorSpec
import com.tutupai.newnana.settings.ThemeMode
import com.tutupai.newnana.settings.ThemePaletteStyle
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.ThemeColorSpec as MiuixColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle as MiuixPaletteStyle

/**
 * Miuix 主题入口：把应用既有设置映射到 Miuix 的 ThemeController 与 TextStyles。
 *
 * - 颜色模式 / Monet / 主题色 / 配色风格 / 色彩规格 → ThemeController
 * - 平滑圆角 → LocalSquircleEnabled（Miuix 的连续曲率圆角）
 * - 应用字体 → Miuix TextStyles（Web 的 MiSans 按需子集，Noto Sans SC 回退）
 */
@Composable
fun AppTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val theme = settings.theme
    val mode =
        remember(theme.themeMode) {
            when (ThemeMode.fromValue(theme.themeMode)) {
                ThemeMode.SYSTEM -> ColorSchemeMode.System
                ThemeMode.LIGHT -> ColorSchemeMode.Light
                ThemeMode.DARK -> ColorSchemeMode.Dark
                ThemeMode.MONET_SYSTEM -> ColorSchemeMode.MonetSystem
                ThemeMode.MONET_LIGHT -> ColorSchemeMode.MonetLight
                ThemeMode.MONET_DARK -> ColorSchemeMode.MonetDark
            }
        }
    val paletteStyle =
        remember(theme.colorStyleIndex) {
            when (ThemePaletteStyle.entries.getOrElse(theme.colorStyleIndex) { ThemePaletteStyle.TonalSpot }) {
                ThemePaletteStyle.TonalSpot -> MiuixPaletteStyle.TonalSpot
                ThemePaletteStyle.Neutral -> MiuixPaletteStyle.Neutral
                ThemePaletteStyle.Vibrant -> MiuixPaletteStyle.Vibrant
                ThemePaletteStyle.Expressive -> MiuixPaletteStyle.Expressive
                ThemePaletteStyle.Rainbow -> MiuixPaletteStyle.Rainbow
                ThemePaletteStyle.FruitSalad -> MiuixPaletteStyle.FruitSalad
                ThemePaletteStyle.Monochrome -> MiuixPaletteStyle.Monochrome
                ThemePaletteStyle.Fidelity -> MiuixPaletteStyle.Fidelity
                ThemePaletteStyle.Content -> MiuixPaletteStyle.Content
            }
        }
    val colorSpec =
        remember(theme.colorSpecIndex) {
            if (ThemeColorSpec.entries.getOrElse(theme.colorSpecIndex) { ThemeColorSpec.Spec2021 } == ThemeColorSpec.Spec2025) {
                MiuixColorSpec.Spec2025
            } else {
                MiuixColorSpec.Spec2021
            }
        }
    val keyColor = remember(theme.keyColor) { if (theme.keyColor != 0) Color(theme.keyColor) else null }
    val controller =
        remember(mode, paletteStyle, colorSpec, keyColor) {
            ThemeController(
                colorSchemeMode = mode,
                keyColor = keyColor,
                colorSpec = colorSpec,
                paletteStyle = paletteStyle,
            )
        }
    val fontFamily = LocalAppFontFamily.current
    val textStyles = remember(fontFamily) { appTextStyles(fontFamily) }

    val glass = settings.glass
    LaunchedEffect(
        theme.themeMode,
        theme.keyColor,
        theme.colorStyleIndex,
        theme.colorSpecIndex,
        theme.enableContinuousCorners,
        glass.enableBlur,
        glass.enableProgressiveBlur,
        glass.enableFloatingBar,
        glass.enableFloatingBarBlur,
        glass.blurStrengthIndex,
        glass.glassAlphaPercent,
        glass.enableGlassStroke,
    ) {
        AppLog.i(AppLogTag.THEME) {
            "外观应用：themeMode=${ThemeMode.fromValue(theme.themeMode).name} palette=${ThemePaletteStyle.entries.getOrElse(theme.colorStyleIndex) { ThemePaletteStyle.TonalSpot }.name} " +
                "spec=${ThemeColorSpec.entries.getOrElse(theme.colorSpecIndex) { ThemeColorSpec.Spec2021 }.name} keyColor=${theme.keyColor} " +
                "squircle=${theme.enableContinuousCorners} | blur=${glass.enableBlur} progressive=${glass.enableProgressiveBlur} " +
                "floatingBar=${glass.enableFloatingBar} floatingBarBlur=${glass.enableFloatingBarBlur} " +
                "blurStrength=${glass.blurStrengthIndex} glassAlpha=${glass.glassAlphaPercent}% stroke=${glass.enableGlassStroke}"
        }
    }

    CompositionLocalProvider(LocalSquircleEnabled provides theme.enableContinuousCorners) {
        MiuixTheme(controller = controller, textStyles = textStyles) {
            val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
            ApplySystemBarsAppearance(dark)
            // 按压 / 悬停 / 焦点遮罩直接沿用 MiuixTheme 提供的官方 MiuixIndication，
            // 颜色取 onBackground，明暗透明度与按住延迟均与 0.9.5-rc07 官方实现一致。
            content()
        }
    }
}

/** 保留 Miuix 默认字号/字重与行高，仅统一叠加应用字体族（Web 的 MiSans 按需子集）。 */
private fun appTextStyles(fontFamily: FontFamily): TextStyles {
    val base = defaultTextStyles()

    fun TextStyle.withFont(): TextStyle = copy(fontFamily = fontFamily)
    return base.copy(
        main = base.main.withFont(),
        paragraph = base.paragraph.withFont(),
        body1 = base.body1.withFont(),
        body2 = base.body2.withFont(),
        button = base.button.withFont(),
        footnote1 = base.footnote1.withFont(),
        footnote2 = base.footnote2.withFont(),
        headline1 = base.headline1.withFont(),
        headline2 = base.headline2.withFont(),
        subtitle = base.subtitle.withFont(),
        title1 = base.title1.withFont(),
        title2 = base.title2.withFont(),
        title3 = base.title3.withFont(),
        title4 = base.title4.withFont(),
    )
}
