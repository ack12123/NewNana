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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 开源许可证页与离线全文页的 UI 测试。 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class LicensesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun injectPlatformContext() {
        PlatformContext.init(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun listsLicenseKindsAndOpensSelectedKind() {
        var openedId: String? = null
        val settings = AppSettings()
        compose.setContent {
            CompositionLocalProvider(LocalAppSettings provides settings) {
                AppTheme(settings) {
                    LicensesScreen(onBack = {}, onOpenLicense = { openedId = it })
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Apache License 2.0").assertIsDisplayed()
        compose.onNodeWithText("MIT License").assertIsDisplayed()
        compose.onNodeWithText("Apache License 2.0").performClick()
        compose.waitForIdle()
        assertEquals("apache-2.0", openedId)
    }

    @Test
    fun detailScreenShowsApplicableComponentAndFullText() {
        val settings = AppSettings()
        compose.setContent {
            CompositionLocalProvider(LocalAppSettings provides settings) {
                AppTheme(settings) {
                    LicenseDetailScreen(licenseId = "mit", onBack = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("MaterialKolor").assertIsDisplayed()
        compose.onNodeWithText("Permission is hereby granted", substring = true).assertIsDisplayed()
    }

    @Test
    fun detailScreenShowsFallbackForUnknownLicense() {
        val settings = AppSettings()
        compose.setContent {
            CompositionLocalProvider(LocalAppSettings provides settings) {
                AppTheme(settings) {
                    LicenseDetailScreen(licenseId = "unknown", onBack = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("未找到对应的许可证。").assertIsDisplayed()
    }
}
