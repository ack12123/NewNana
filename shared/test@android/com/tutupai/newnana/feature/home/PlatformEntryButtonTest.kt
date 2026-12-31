package com.tutupai.newnana.feature.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tutupai.newnana.platform.PlatformContext
import com.tutupai.newnana.settings.AppSettings
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.theme.AppTheme
import com.tutupai.newnana.ui.LocalBottomOverlayInset
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * PlatformEntryButton 组件测试：统一入口按钮的文案渲染与按压回调。
 * 纯展示 + 回调，不涉及导航/播放器状态，放在 AppTheme 内验证 Miuix Button 装配。
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class PlatformEntryButtonTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun injectPlatformContext() {
        PlatformContext.init(ApplicationProvider.getApplicationContext())
    }

    private fun setButton(
        text: String,
        compact: Boolean = false,
        onClick: () -> Unit = {},
    ) {
        val settings = AppSettings()
        compose.setContent {
            CompositionLocalProvider(
                LocalAppSettings provides settings,
                LocalBottomOverlayInset provides 0.dp,
            ) {
                AppTheme(settings) {
                    PlatformEntryButton(text = text, onClick = onClick, compact = compact)
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun displaysLabelAndFiresClickCallback() {
        var clicks = 0
        setButton("抖音主页") { clicks++ }
        compose.onNodeWithText("抖音主页").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun compactVariantStillRendersLabel() {
        setButton("快手直播", compact = true)
        compose.onNodeWithText("快手直播").assertIsDisplayed()
    }
}
