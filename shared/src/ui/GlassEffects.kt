package com.tutupai.newnana.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.settings.LocalAppSettings
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassBlend
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdge
import top.yukonga.miuix.kmp.material.GlassInner
import top.yukonga.miuix.kmp.material.GlassLight
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 模糊强度档位：轻柔 / 标准 / 强烈 / 极致。 */
val BlurStrengthLabels = listOf("轻柔", "标准", "强烈", "极致")

/** 玻璃不透明度档位：清透 / 通透 / 均衡 / 标准。 */
val GlassAlphaLabels = listOf("清透 70%", "通透 75%", "均衡 85%", "标准 100%")
val GlassAlphaValues = listOf(70, 75, 85, 100)

private val blurFactors = listOf(0.50f, 1.00f, 1.35f, 1.80f)
private val MinBlurRadius = 4.dp
private val MaxBlurRadius = 60.dp

private object GlassCalibration {
    const val MIN_ALPHA_PERCENT = 70
    const val MAX_ALPHA_PERCENT = 100
    const val CLARITY_MIN = 0f
    const val FULL_ALPHA = 1f
    const val CLEAR_BLUR_FACTOR = 0.40f
    const val STYLE_SMALL_BLUR_FLOOR = 4f
    const val STYLE_BIG_BLUR_FLOOR = 40f
    const val CLEAR_BLEND_SATURATION_DARK = 1.5f
    const val CLEAR_BLEND_BRIGHTNESS_DARK = 0.08f
    const val CLEAR_BLEND_DARKER_DARK = 0.12f
    const val CLEAR_INNER_TINT_STRENGTH_DARK = 0.18f
    const val CLEAR_INNER_COLOR_MIX_DARK = 0.38f
    const val CLEAR_INNER_COLOR_POW_DARK = 1.3f
    const val CLEAR_BLEND_SATURATION_LIGHT = 1.3f
    const val CLEAR_BLEND_BRIGHTNESS_LIGHT = 0.06f
    const val CLEAR_BLEND_DARKER_LIGHT = 0.04f
    const val CLEAR_INNER_TINT_STRENGTH_LIGHT = 0.30f
    const val CLEAR_INNER_COLOR_MIX_LIGHT = 0.35f
    const val CLEAR_INNER_COLOR_POW_LIGHT = 1.12f
    const val CLEAR_INNER_BOTTOM = 0.05f
    const val CLEAR_BACKGROUND_SATURATION = 0.6f
    const val GLASS_COLOR_CLEAR_FACTOR = 0.45f
    const val GLASS_COLOR_OPAQUE_THRESHOLD = 0.999f
    const val DARK_LUMINANCE_THRESHOLD = 0.5f
}

/** 0f = 清透 70%，1f = 标准 100%。 */
private fun glassClarity(percent: Int): Float {
    val clamped = percent.coerceIn(GlassCalibration.MIN_ALPHA_PERCENT, GlassCalibration.MAX_ALPHA_PERCENT)
    val span = (GlassCalibration.MAX_ALPHA_PERCENT - GlassCalibration.MIN_ALPHA_PERCENT).toFloat()
    return (clamped - GlassCalibration.MIN_ALPHA_PERCENT) / span
}

/** 不透明度插值曲线：让 85% 档位明显更接近清透，而不是只在 100% 与白色之间小幅变化。 */
private fun clarityCurve(clarity: Float): Float {
    val c = clarity.coerceIn(GlassCalibration.CLARITY_MIN, GlassCalibration.FULL_ALPHA)
    return c * c
}

private fun blurFactor(index: Int): Float = blurFactors[index.coerceIn(0, blurFactors.lastIndex)]

/** 清透档同时减轻模糊，让背景的明暗与色块可辨；标准档保持官方半径。 */
private fun clarityBlurFactor(clarity: Float): Float = lerp(GlassCalibration.CLEAR_BLUR_FACTOR, GlassCalibration.FULL_ALPHA, clarityCurve(clarity))

/**
 * 玻璃档位的唯一职责是控制模糊半径；Miuix 传入 material 时以 material.blurRadius 为准，
 * 因此同一档位必须同时作用到 style.blur（无 material 的兜底路径）与 material.blurRadius。
 */
internal fun GlassStyle.withBlurStrength(factor: Float): GlassStyle =
    copy(
        blur =
            blur.copy(
                small = (blur.small * factor).coerceAtLeast(GlassCalibration.STYLE_SMALL_BLUR_FLOOR),
                big = (blur.big * factor).coerceAtLeast(GlassCalibration.STYLE_BIG_BLUR_FLOOR),
            ),
    )

internal fun GlassMaterial.withBlurStrength(factor: Float): GlassMaterial = copy(blurRadius = (blurRadius * factor).coerceIn(MinBlurRadius, MaxBlurRadius))

/**
 * 清透档：从官方 Regular 派生，压低匀色与高光雾化（tintStrength / colorMix / brightness），
 * 让背景的明暗与色块透过玻璃；折射、边缘高光、描边与投影保持官方默认。
 */
internal fun clearGlassStyle(isDark: Boolean): GlassStyle {
    val regular = regularGlassStyle(isDark)
    return if (isDark) {
        regular.copy(
            blend =
                regular.blend.copy(
                    saturation = GlassCalibration.CLEAR_BLEND_SATURATION_DARK,
                    brightness = GlassCalibration.CLEAR_BLEND_BRIGHTNESS_DARK,
                    darker = GlassCalibration.CLEAR_BLEND_DARKER_DARK,
                ),
            inner =
                regular.inner.copy(
                    tintStrength = GlassCalibration.CLEAR_INNER_TINT_STRENGTH_DARK,
                    colorMix = GlassCalibration.CLEAR_INNER_COLOR_MIX_DARK,
                    colorPow = GlassCalibration.CLEAR_INNER_COLOR_POW_DARK,
                    bottom = GlassCalibration.CLEAR_INNER_BOTTOM,
                ),
            background = regular.background.copy(saturation = GlassCalibration.CLEAR_BACKGROUND_SATURATION),
        )
    } else {
        regular.copy(
            blend =
                regular.blend.copy(
                    saturation = GlassCalibration.CLEAR_BLEND_SATURATION_LIGHT,
                    brightness = GlassCalibration.CLEAR_BLEND_BRIGHTNESS_LIGHT,
                    darker = GlassCalibration.CLEAR_BLEND_DARKER_LIGHT,
                ),
            inner =
                regular.inner.copy(
                    tintStrength = GlassCalibration.CLEAR_INNER_TINT_STRENGTH_LIGHT,
                    colorMix = GlassCalibration.CLEAR_INNER_COLOR_MIX_LIGHT,
                    colorPow = GlassCalibration.CLEAR_INNER_COLOR_POW_LIGHT,
                    bottom = GlassCalibration.CLEAR_INNER_BOTTOM,
                ),
            background = regular.background.copy(saturation = GlassCalibration.CLEAR_BACKGROUND_SATURATION),
        )
    }
}

/** 标准档对应的官方 Regular 玻璃样式。 */
internal fun regularGlassStyle(isDark: Boolean): GlassStyle = GlassDefaults.style(isDark = isDark)

private fun lerp(
    a: Float,
    b: Float,
    t: Float,
): Float = a + (b - a) * t

/**
 * 在清透档与官方 Regular 标准档之间按不透明度插值：
 * 0 = 清透（更多背景透出），1 = Regular（官方默认标准玻璃）。
 */
internal fun glassStyleFor(
    isDark: Boolean,
    clarity: Float,
): GlassStyle {
    val t = clarityCurve(clarity)
    val clear = clearGlassStyle(isDark)
    val regular = regularGlassStyle(isDark)
    if (t >= 1f) return regular
    val source = clear
    return source.copy(
        blend =
            GlassBlend(
                curveA = source.blend.curveA,
                curveB = lerp(source.blend.curveB, regular.blend.curveB, t),
                curveC = source.blend.curveC,
                curveD = lerp(source.blend.curveD, regular.blend.curveD, t),
                amount = lerp(source.blend.amount, regular.blend.amount, t),
                saturation = lerp(source.blend.saturation, regular.blend.saturation, t),
                brightness = lerp(source.blend.brightness, regular.blend.brightness, t),
                darker = lerp(source.blend.darker, regular.blend.darker, t),
                darkerStart = source.blend.darkerStart,
                darkerEnd = source.blend.darkerEnd,
            ),
        inner =
            GlassInner(
                bottom = lerp(source.inner.bottom, regular.inner.bottom, t),
                tint = lerp(source.inner.tint, regular.inner.tint, t),
                tintStrength = lerp(source.inner.tintStrength, regular.inner.tintStrength, t),
                colorWhite = lerp(source.inner.colorWhite, regular.inner.colorWhite, t),
                colorMix = lerp(source.inner.colorMix, regular.inner.colorMix, t),
                colorPow = lerp(source.inner.colorPow, regular.inner.colorPow, t),
                alpha = GlassCalibration.FULL_ALPHA,
            ),
        edge =
            GlassEdge(
                width = source.edge.width,
                pow = source.edge.pow,
                thickness = lerp(source.edge.thickness, regular.edge.thickness, t),
                reflectOffset = lerp(source.edge.reflectOffset, regular.edge.reflectOffset, t),
            ),
        reflect =
            source.reflect.copy(
                strength = lerp(source.reflect.strength, regular.reflect.strength, t),
            ),
        light =
            GlassLight(
                directionX = source.light.directionX,
                directionY = source.light.directionY,
                directionZ = source.light.directionZ,
                intensity = lerp(source.light.intensity, regular.light.intensity, t),
                oppositeIntensity = lerp(source.light.oppositeIntensity, regular.light.oppositeIntensity, t),
                angleRange = source.light.angleRange,
            ),
        refract = source.refract.copy(ior = lerp(source.refract.ior, regular.refract.ior, t)),
        background =
            source.background.copy(
                saturation = lerp(source.background.saturation, regular.background.saturation, t),
                brightness = lerp(source.background.brightness, regular.background.brightness, t),
                burn = lerp(source.background.burn, regular.background.burn, t),
                unShade = lerp(source.background.unShade, regular.background.unShade, t),
            ),
        blur = source.blur,
    )
}

/**
 * 不透明度只改变材质颜色层（匀色/柔光）的浓度，不压低 shader 输出 alpha，
 * 以免玻璃与未模糊的原始画布混合后塌成半透明贴图。
 * 100% 保持官方材质；越清透颜色层越淡，更多经折射/模糊处理的背景直接透出。
 */
internal fun GlassMaterial.withGlassClarity(clarity: Float): GlassMaterial {
    val factor = lerp(GlassCalibration.GLASS_COLOR_CLEAR_FACTOR, GlassCalibration.FULL_ALPHA, clarityCurve(clarity))
    if (factor >= GlassCalibration.GLASS_COLOR_OPAQUE_THRESHOLD) return this

    fun GlassColorLayer.scaled(): GlassColorLayer = copy(color = color.copy(alpha = color.alpha * factor))
    return copy(
        first = first.scaled(),
        second = second?.scaled(),
        third = third?.scaled(),
    )
}

@Composable
fun rememberGlassStyle(): GlassStyle {
    val glass = LocalAppSettings.current.glass
    val dark = MiuixTheme.colorScheme.surface.luminance() < GlassCalibration.DARK_LUMINANCE_THRESHOLD
    val clarity = glassClarity(glass.glassAlphaPercent)
    val blur = blurFactor(glass.blurStrengthIndex) * clarityBlurFactor(clarity)
    return remember(dark, glass.enableBlur, glass.blurStrengthIndex, clarity) {
        if (!glass.enableBlur) {
            regularGlassStyle(dark)
        } else {
            glassStyleFor(dark, clarity).withBlurStrength(blur)
        }
    }
}

@Composable
fun rememberGlassMaterial(): GlassMaterial {
    val glass = LocalAppSettings.current.glass
    val clarity = glassClarity(glass.glassAlphaPercent)
    val blur = blurFactor(glass.blurStrengthIndex) * clarityBlurFactor(clarity)
    val base = GlassNavigationBarDefaults.material()
    return remember(base, glass.enableBlur, glass.blurStrengthIndex, clarity) {
        if (!glass.enableBlur) {
            base
        } else {
            base.withBlurStrength(blur).withGlassClarity(clarity)
        }
    }
}

@Composable
fun rememberGlassStroke(): EdgeStroke? {
    val enabled = LocalAppSettings.current.glass.enableGlassStroke
    val default = GlassNavigationBarDefaults.stroke()
    return remember(enabled, default) { if (enabled) default else null }
}
