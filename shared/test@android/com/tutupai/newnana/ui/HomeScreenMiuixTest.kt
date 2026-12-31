package com.tutupai.newnana.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tutupai.newnana.data.EntryKind
import com.tutupai.newnana.data.LinkTarget
import com.tutupai.newnana.data.PeopleCatalog
import com.tutupai.newnana.data.SocialPlatform
import com.tutupai.newnana.feature.home.HomeScreen
import com.tutupai.newnana.platform.PlatformContext
import com.tutupai.newnana.settings.AppSettings
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.theme.AppTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 首页 Compose UI 测试（官方 androidx.compose.ui.test + Robolectric 本地运行）。
 *
 * Compose Multiplatform 官方文档说明 commonTest 的 runComposeUiTest 暂不支持 Android local
 * 单测；Robolectric 路径使用官方 JUnit4 createComposeRule（v2 API）。这样交互/语义/布局
 * 断言可在数秒内完成，最终像素与真实浏览器行为再交给 tools/web_smoke_test.py。
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class HomeScreenMiuixTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun injectPlatformContext() {
        PlatformContext.init(ApplicationProvider.getApplicationContext())
    }

    private fun setHome(
        onOpenAudioLibrary: (String) -> Unit = {},
        openLink: (LinkTarget) -> Boolean = { true },
    ) {
        val settings = AppSettings().apply { glass.setBlur(false) }
        compose.setContent {
            CompositionLocalProvider(
                LocalAppSettings provides settings,
                LocalBottomOverlayInset provides 0.dp,
            ) {
                AppTheme(settings = settings) {
                    HomeScreen(onOpenAudioLibrary = onOpenAudioLibrary, openLink = openLink)
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun homeShowsMiuixGroupsAndPeople() {
        setHome()
        compose.onAllNodesWithText("首页").onFirst().assertIsDisplayed()
        compose.onNodeWithText("人物").assertIsDisplayed()
        compose.onNodeWithText("三梦").assertIsDisplayed()
        compose.onAllNodesWithText("直播间").onFirst().assertIsDisplayed()
    }

    @Test
    fun personRowOpensAudioLibrary() {
        var openedId: String? = null
        setHome(onOpenAudioLibrary = { openedId = it })
        val first = PeopleCatalog.anchors.first()
        compose.onNodeWithTag("person-card-${first.id}").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(first.id, openedId)
    }

    @Test
    fun platformButtonsOpenDouyinHomepage() {
        val opened = mutableListOf<LinkTarget>()
        setHome(openLink = {
            opened += it
            true
        })
        compose
            .onAllNodesWithText("抖音主页")
            .onFirst()
            .assertIsDisplayed()
            .performClick()
        compose.waitForIdle()
        val target = opened.singleOrNull()
        assertNotNull(target)
        assertEquals(SocialPlatform.Douyin, target.platform)
        assertEquals(EntryKind.Homepage, target.kind)
        assertEquals(PeopleCatalog.anchors.first().id, target.personId)
    }

    @Test
    fun narrowPlatformPillsAreVisibleAndNonOverlapping() {
        setHome()
        val tags =
            listOf(
                "platform-action-nana-homepage-kuaishou",
                "platform-action-nana-homepage-douyin",
                "platform-action-nana-liveroom-kuaishou",
                "platform-action-nana-liveroom-douyin",
            )
        val bounds =
            tags.map {
                compose
                    .onNodeWithTag(it)
                    .assertIsDisplayed()
                    .fetchSemanticsNode()
                    .boundsInRoot
            }
        bounds.forEach { rect -> assertTrue(rect.width > 0f && rect.height > 0f) }
        for (i in bounds.indices) {
            for (j in i + 1 until bounds.size) {
                val overlap = bounds[i].intersect(bounds[j])
                assertTrue(overlap.isEmpty, "buttons $i and $j overlap: $overlap")
            }
        }
    }
}
