// Ported from compose-miuix-ui/miuix official example (component/effect/BgEffectModifier.kt).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.tutupai.newnana.feature.settings

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal fun Modifier.aboutBackgroundDraw(
    painter: AboutBackgroundPainter,
    preset: AboutBackgroundPreset,
    padLayout: Boolean,
    isDarkTheme: Boolean,
    surface: Color,
    isFullSize: Boolean,
    playing: Boolean,
    colorStage: () -> Float,
    alpha: () -> Float,
): Modifier =
    this then
        AboutBackgroundElement(
            painter = painter,
            preset = preset,
            padLayout = padLayout,
            isDarkTheme = isDarkTheme,
            surface = surface,
            isFullSize = isFullSize,
            playing = playing,
            colorStage = colorStage,
            alpha = alpha,
        )

private data class AboutBackgroundElement(
    val painter: AboutBackgroundPainter,
    val preset: AboutBackgroundPreset,
    val padLayout: Boolean,
    val isDarkTheme: Boolean,
    val surface: Color,
    val isFullSize: Boolean,
    val playing: Boolean,
    val colorStage: () -> Float,
    val alpha: () -> Float,
) : ModifierNodeElement<AboutBackgroundNode>() {
    override fun create(): AboutBackgroundNode =
        AboutBackgroundNode(
            painter = painter,
            preset = preset,
            padLayout = padLayout,
            isDarkTheme = isDarkTheme,
            surface = surface,
            isFullSize = isFullSize,
            playing = playing,
            colorStage = colorStage,
            alpha = alpha,
        )

    override fun update(node: AboutBackgroundNode) {
        node.update(
            painter = painter,
            preset = preset,
            padLayout = padLayout,
            isDarkTheme = isDarkTheme,
            surface = surface,
            isFullSize = isFullSize,
            playing = playing,
            colorStage = colorStage,
            alpha = alpha,
        )
    }
}

private class AboutBackgroundNode(
    private var painter: AboutBackgroundPainter,
    private var preset: AboutBackgroundPreset,
    private var padLayout: Boolean,
    private var isDarkTheme: Boolean,
    private var surface: Color,
    private var isFullSize: Boolean,
    private var playing: Boolean,
    private var colorStage: () -> Float,
    private var alpha: () -> Float,
) : Modifier.Node(),
    DrawModifierNode {
    private var animationJob: Job? = null
    private var animTime: Float = 0f
    private var startOffset: Float = 0f

    override fun onAttach() {
        if (playing) startAnimation()
    }

    override fun onDetach() {
        animationJob?.cancel()
        animationJob = null
    }

    fun update(
        painter: AboutBackgroundPainter,
        preset: AboutBackgroundPreset,
        padLayout: Boolean,
        isDarkTheme: Boolean,
        surface: Color,
        isFullSize: Boolean,
        playing: Boolean,
        colorStage: () -> Float,
        alpha: () -> Float,
    ) {
        this.painter = painter
        this.preset = preset
        this.padLayout = padLayout
        this.isDarkTheme = isDarkTheme
        this.surface = surface
        this.isFullSize = isFullSize
        this.colorStage = colorStage
        this.alpha = alpha

        if (this.playing != playing) {
            this.playing = playing
            if (playing) {
                startAnimation()
            } else {
                animationJob?.cancel()
                animationJob = null
            }
        }
        invalidateDraw()
    }

    private fun startAnimation() {
        animationJob?.cancel()
        startOffset = animTime
        animationJob =
            coroutineScope.launch {
                val minDeltaNanos = 1_000_000_000L / 60L
                val origin = withFrameNanos { it }
                var lastEmit = origin
                while (isActive) {
                    val now = withFrameNanos { it }
                    if (now - lastEmit < minDeltaNanos) continue
                    lastEmit = now
                    animTime = startOffset + (now - origin) / 1_000_000_000f
                    invalidateDraw()
                }
            }
    }

    override fun ContentDrawScope.draw() {
        drawRect(surface)
        val alphaValue = alpha()
        if (alphaValue <= 0f) {
            animationJob?.cancel()
            animationJob = null
        } else if (playing && animationJob == null) {
            startAnimation()
        }
        if (alphaValue > 0f) {
            val drawHeight = if (isFullSize) size.height * 0.8f else size.height * 0.5f

            painter.updateResolution(size.width, size.height)
            painter.updateBoundIfNeeded(drawHeight, size.height, size.width)
            painter.updatePresetIfNeeded(padLayout, isDarkTheme)
            painter.updateColors(preset, colorStage())
            painter.updateAnimTime(animTime)
            painter.updatePointsAnim(animTime, preset)

            drawRect(painter.brush, alpha = alphaValue)
        }
        drawContent()
    }
}
