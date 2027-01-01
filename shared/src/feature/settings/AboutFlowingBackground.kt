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

/** UI 线程级缓存，避免每次进入关于页都重复编译 SkSL 着色器。 */
private object AboutBackgroundPainterCache {
    private var attempted = false
    private var cached: AboutBackgroundPainter? = null

    fun getOrNull(): AboutBackgroundPainter? {
        if (!attempted) {
            attempted = true
            cached = runCatching { AboutBackgroundPainter().also { it.brush } }.getOrNull()
        }
        return cached
    }
}

/** 在主界面空闲时提前编译关于页着色器，让首次进入“关于”时立即可见且不卡转场。 */
internal fun warmUpAboutBackgroundPainter() {
    if (!isAboutFlowingBackgroundHostAllowed() || !isRuntimeShaderSupported()) return
    AboutBackgroundPainterCache.getOrNull()
}

/**
 * 关于页 OS3 彩色流光背景（对齐 Miuix 官方示例 `BgEffectBackground`）：
 * 随页面首帧直接渲染，不延迟等待；着色器通过缓存复用并在滚动淡出后自动暂停循环。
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
            if (!shaderSupported) null else AboutBackgroundPainterCache.getOrNull()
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
