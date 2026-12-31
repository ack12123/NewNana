package com.tutupai.newnana.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import top.yukonga.miuix.kmp.basic.Text

private const val INK_ALPHA_THRESHOLD = 0.04f
private const val MAX_GLYPH_CORRECTION_ENTRIES = 64

private data class GlyphCorrectionKey(
    val text: String,
    val style: TextStyle,
    val density: Density,
    val layoutDirection: LayoutDirection,
)

/**
 * 单字形光学居中：用与 Text 相同样式离屏栅格化一次，扫描真实字形墨迹包围盒，
 * 再把绘制位置平移“布局框中心 - 墨迹中心”，使字形相对父 Box 圆心真正居中。
 * 不依赖布局框或基线近似，覆盖侧边距、上下行高度量差异（如 J/W/M/I）。
 * 同一实例内按（文字、样式、密度、排版方向）有界缓存补偿量，拖动切换字母时不重复测量。
 */
@Composable
internal fun OpticallyCenteredLetter(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val cache = remember(measurer) { LinkedHashMap<GlyphCorrectionKey, Offset>() }
    val key = GlyphCorrectionKey(text, style, density, layoutDirection)
    val correction =
        remember(key) {
            cache[key]
                ?: measureGlyphCorrection(text, style, density, layoutDirection, measurer).also { measured ->
                    if (cache.size >= MAX_GLYPH_CORRECTION_ENTRIES) cache.clear()
                    cache[key] = measured
                }
        }
    Text(
        text = text,
        modifier =
            modifier.graphicsLayer {
                translationX = correction.x
                translationY = correction.y
            },
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
    )
}

/** 离屏栅格化单行文字并扫描 alpha 超过阈值的像素，返回“布局框中心 - 墨迹中心”的平移量。 */
private fun measureGlyphCorrection(
    text: String,
    style: TextStyle,
    density: Density,
    layoutDirection: LayoutDirection,
    measurer: TextMeasurer,
): Offset {
    val layout =
        measurer.measure(
            text = AnnotatedString(text),
            style = style,
            maxLines = 1,
            softWrap = false,
        )
    val width = layout.size.width.coerceAtLeast(1)
    val height = layout.size.height.coerceAtLeast(1)
    val bitmap = ImageBitmap(width, height)
    CanvasDrawScope().draw(
        density = density,
        layoutDirection = layoutDirection,
        canvas = Canvas(bitmap),
        size = Size(width.toFloat(), height.toFloat()),
    ) {
        drawText(layout, color = Color.Black)
    }
    val pixels = bitmap.toPixelMap()
    var minX = width
    var minY = height
    var maxX = -1
    var maxY = -1
    for (y in 0 until height) {
        for (x in 0 until width) {
            if (pixels[x, y].alpha > INK_ALPHA_THRESHOLD) {
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
        }
    }
    return if (maxX < minX || maxY < minY) {
        Offset.Zero
    } else {
        val inkCenterX = (minX + maxX + 1) / 2f
        val inkCenterY = (minY + maxY + 1) / 2f
        Offset(width / 2f - inkCenterX, height / 2f - inkCenterY)
    }
}
