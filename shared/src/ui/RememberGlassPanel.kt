package com.tutupai.newnana.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.squircle.squircleBackground

/**
 * 记住带实色回退的 Miuix 液态玻璃 Modifier。
 *
 * `Modifier.squircleBackground(...)` 是 @Composable 且每次组合都返回新实例，不能直接放进 `remember`
 * 的 key（否则每次重组都会重建玻璃）；这里改用颜色、圆角与 squircle 开关这些稳定标量作 key。
 */
@Composable
internal fun rememberGlassPanel(
    backdrop: Backdrop?,
    shape: GlassShape,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    shadow: GlassShadow? = GlassShadows.Regular,
    shading: Boolean = true,
    fallbackColor: Color,
    fallbackCornerRadius: Dp,
    alpha: Float = 1f,
): Modifier {
    val squircleEnabled = LocalSquircleEnabled.current
    val fallback = Modifier.squircleBackground(color = fallbackColor, cornerRadius = fallbackCornerRadius)
    return remember(
        backdrop,
        shape,
        style,
        material,
        stroke,
        shadow,
        shading,
        alpha,
        fallbackColor,
        fallbackCornerRadius,
        squircleEnabled,
    ) {
        Modifier.glassPanel(
            backdrop = backdrop,
            shape = shape,
            style = style,
            alpha = alpha,
            material = material,
            stroke = stroke,
            shadow = shadow,
            shading = shading,
            fallback = fallback,
        )
    }
}
