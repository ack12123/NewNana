// Header layout follows compose-miuix-ui/miuix official AboutPage (Apache-2.0).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.MusicNote
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.graphics.BlendMode as ComposeBlendMode

private val LogoSize = 88.dp
private val LogoCornerRadius = 24.dp
private val AppIconGlyphSize = 44.dp
private val LogoPaddingTop = 40.dp
private val LogoContentTop = 52.dp

/**
 * 关于页首屏的悬浮应用标识：主色方圆图标、35sp 粗体名称与版本号。
 * 图标、名称、版本号随滚动进度分段淡出并轻微缩小，名称在模糊开启时叠加纹理玻璃。
 */
@Composable
internal fun AboutHeader(
    topPadding: Dp,
    scrollProgressProvider: () -> Float,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val isInDark = colors.background.luminance() < 0.5f
    val logoBlend =
        remember(isInDark) {
            if (isInDark) {
                listOf(
                    BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                    BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                    BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
                )
            } else {
                listOf(
                    BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                    BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                    BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
                )
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = topPadding + LogoPaddingTop + LogoContentTop),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(LogoSize)
                    .graphicsLayer {
                        val iconProgress = ((scrollProgressProvider() - 0.35f) / 0.15f).coerceIn(0f, 1f)
                        alpha = 1f - iconProgress
                        scaleX = 1f - (iconProgress * 0.05f)
                        scaleY = 1f - (iconProgress * 0.05f)
                    }.squircleSurface(colors.primary, cornerRadius = LogoCornerRadius),
        ) {
            Icon(
                MiuixIcons.Symbol.MusicNote.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(AppIconGlyphSize),
                tint = colors.onPrimary,
            )
        }
        Text(
            modifier =
                Modifier
                    .padding(top = 12.dp, bottom = 5.dp)
                    .graphicsLayer {
                        val projectNameProgress = ((scrollProgressProvider() - 0.20f) / 0.15f).coerceIn(0f, 1f)
                        alpha = 1f - projectNameProgress
                        scaleX = 1f - (projectNameProgress * 0.05f)
                        scaleY = 1f - (projectNameProgress * 0.05f)
                    }.then(
                        if (backdrop != null) {
                            Modifier.textureBlur(
                                backdrop = backdrop,
                                shape = RoundedCornerShape(16.dp),
                                blurRadius = 100f,
                                noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                colors = BlurDefaults.blurColors(blendColors = logoBlend),
                                contentBlendMode = ComposeBlendMode.DstIn,
                            )
                        } else {
                            Modifier
                        },
                    ),
            text = AppAboutInfo.NAME,
            color = colors.onBackground,
            fontWeight = FontWeight.Bold,
            fontSize = 35.sp,
        )
        Text(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val versionProgress = ((scrollProgressProvider() - 0.05f) / 0.15f).coerceIn(0f, 1f)
                        alpha = 1f - versionProgress
                        scaleX = 1f - (versionProgress * 0.05f)
                        scaleY = 1f - (versionProgress * 0.05f)
                    },
            color = colors.onSurfaceVariantSummary,
            text = "v${AppAboutInfo.VERSION} (${AppAboutInfo.VERSION_CODE})",
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}
