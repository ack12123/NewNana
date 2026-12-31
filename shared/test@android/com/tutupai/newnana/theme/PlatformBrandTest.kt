package com.tutupai.newnana.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.tutupai.newnana.data.SocialPlatform
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PlatformBrandTest {
    @Test
    fun lightAndDarkSchemesDeriveDistinctContentColors() {
        for (platform in SocialPlatform.entries) {
            val light = platformContentColor(platform, dark = false)
            val dark = platformContentColor(platform, dark = true)
            assertNotEquals(light, dark)
        }
        assertNotEquals(platformContentColor(SocialPlatform.Douyin, false), platformContentColor(SocialPlatform.Kuaishou, false))
    }

    @Test
    fun contentColorsHaveReadableContrastOnButtonSurface() {
        // Button 静息底色用 secondaryVariant（浅色近白、深色中灰），校验品牌文字对比度不低于 3:1。
        val surfaces = listOf(Color(0xFFF0F0F0), Color(0xFF434343))
        for (dark in listOf(false, true)) {
            val bg = surfaces[if (dark) 1 else 0].luminance()
            for (platform in SocialPlatform.entries) {
                val fg = platformContentColor(platform, dark).luminance()
                val ratio = (maxOf(fg, bg) + 0.05f) / (minOf(fg, bg) + 0.05f)
                assertTrue(ratio >= 3f, "$platform dark=$dark contrast=$ratio")
            }
        }
    }
}
