package com.tutupai.newnana.feature.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.tutupai.newnana.platform.PlatformContext
import com.tutupai.newnana.settings.AppSettings
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * AboutScreen 组件测试：关于页身份信息、版本与开源入口渲染。
 * 只断言语义文案与回调，不点击外链（外链由 LocalUriHandler 在真实宿主处理）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class AboutScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun injectPlatformContext() {
        PlatformContext.init(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun rendersIdentityAndLicenseLinks() {
        val settings = AppSettings()
        compose.setContent {
            CompositionLocalProvider(LocalAppSettings provides settings) {
                AppTheme(settings) {
                    AboutScreen(onBack = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("NewNana").assertIsDisplayed()
        compose.onNodeWithText("v1.0.0 (1)").assertIsDisplayed()
        compose.onNodeWithText("开源许可证").assertIsDisplayed()
        compose.onNodeWithText("源码仓库").assertIsDisplayed()
        compose.onNodeWithText("Miuix 项目主页").assertIsDisplayed()
    }

    @Test
    fun opensLicensesAndCredits() {
        val settings = AppSettings()
        var openedLicenses = false
        var openedCredits = false
        compose.setContent {
            CompositionLocalProvider(LocalAppSettings provides settings) {
                AppTheme(settings) {
                    AboutScreen(
                        onBack = {},
                        onOpenLicenses = { openedLicenses = true },
                        onOpenCredits = { openedCredits = true },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("开源许可证").performClick()
        compose.onNodeWithText("致谢").performClick()
        compose.waitForIdle()
        assertTrue(openedLicenses)
        assertTrue(openedCredits)
    }
}
