// Ported from compose-miuix-ui/miuix official example (component/effect/BgEffectBackground.kt).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.tutupai.newnana.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.floor

/**
 * 官方示例 AboutPage 的全屏 OS3 彩色流光背景：
 * 背景层持续流动并随滚动进度淡出，内容直接叠放在背景之上。
 * 绘制参数与官方 BgEffectBackground 保持一致（整屏分辨率、60fps、全尺寸绑定）。
 */
@Composable
internal fun AboutFlowingBackground(
    padLayout: Boolean,
    modifier: Modifier = Modifier,
    bgModifier: Modifier = Modifier,
    alpha: () -> Float = { 1f },
    content: @Composable BoxScope.() -> Unit,
) {
    val shaderSupported = remember { isAboutFlowingBackgroundHostAllowed() && isRuntimeShaderSupported() }
    val painter =
        remember(shaderSupported) {
            if (!shaderSupported) {
                null
            } else {
                // 部分测试/异常环境会声明支持运行时着色器却无法创建 SkSL，降级为纯色底而不是崩溃。
                runCatching { AboutBackgroundPainter().also { it.brush } }.getOrNull()
            }
        }
    if (painter == null) {
        Box(modifier = modifier, content = content)
        return
    }

    val surface = MiuixTheme.colorScheme.surface
    val isDarkTheme = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val preset = remember(padLayout, isDarkTheme) { AboutBackgroundPresets.get(padLayout, isDarkTheme) }
    val colorStage = remember { Animatable(0f) }
    val backgroundVisible by remember(alpha) { derivedStateOf { alpha() > 0f } }

    LaunchedEffect(preset, backgroundVisible) {
        if (!backgroundVisible) return@LaunchedEffect
        val animatesColors = preset.colors1 !== preset.colors2 || preset.colors2 !== preset.colors3
        if (!animatesColors) return@LaunchedEffect

        var targetStage = floor(colorStage.value) + 1f
        while (isActive) {
            delay((preset.colorInterpPeriod * 500).toLong())
            colorStage.animateTo(
                targetValue = targetStage,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 35f),
            )
            targetStage += 1f
        }
    }

    Box(modifier = modifier) {
        Spacer(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(bgModifier)
                    .aboutBackgroundDraw(
                        painter = painter,
                        preset = preset,
                        padLayout = padLayout,
                        isDarkTheme = isDarkTheme,
                        surface = surface,
                        isFullSize = true,
                        playing = true,
                        colorStage = { colorStage.value },
                        alpha = alpha,
                    ),
        )
        content()
    }
}
