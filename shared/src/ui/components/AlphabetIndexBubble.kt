package com.tutupai.newnana.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.tutupai.newnana.ui.rememberGlassPanel
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val BubbleShape = GlassShape(IndexBarBubbleSize / 2, extension = 1f)

/** 字母索引左侧正圆气泡：Miuix 全局主题玻璃（primary 颜色层）+ onPrimary 字母，垂直跟随按下字母。 */
@Composable
internal fun AlphabetIndexBubble(
    letter: Char,
    centerY: Float,
    containerHeightPx: Float,
    backdrop: Backdrop?,
    style: GlassStyle,
    material: GlassMaterial,
    glassStroke: EdgeStroke?,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val titleStyle = MiuixTheme.textStyles.title1
    val bubblePx = with(density) { IndexBarBubbleSize.toPx() }
    val marginPx = with(density) { IndexBarVerticalMargin.toPx() }
    val maxTopPx = (containerHeightPx - bubblePx - marginPx).coerceAtLeast(marginPx)
    val topPx = (centerY - bubblePx / 2f).coerceIn(marginPx, maxTopPx)

    CompositionLocalProvider(LocalSquircleEnabled provides false) {
        // 保留折射与边缘高光：主题色只作颜色层，不能关掉玻璃效果。
        val bubbleBackground =
            rememberGlassPanel(
                backdrop = backdrop,
                shape = BubbleShape,
                style = style,
                material = material,
                stroke = glassStroke,
                shadow = GlassShadows.Regular,
                fallbackColor = colors.surfaceContainerHigh,
                fallbackCornerRadius = IndexBarBubbleSize / 2,
            )
        Box(
            modifier =
                modifier
                    .padding(end = IndexBarBubbleEndPadding)
                    .offset { IntOffset(0, topPx.roundToInt()) }
                    .size(IndexBarBubbleSize),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.matchParentSize().then(bubbleBackground))
            // 内容尺寸 Text 交给父 Box 居中，再用字形墨迹边界做光学补偿。
            OpticallyCenteredLetter(
                text = letter.toString(),
                style = titleStyle,
                color = colors.primary,
            )
        }
    }
}
