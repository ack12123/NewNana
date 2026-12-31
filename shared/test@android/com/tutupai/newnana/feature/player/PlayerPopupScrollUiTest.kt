package com.tutupai.newnana.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.player.playerTestTrack
import com.tutupai.newnana.settings.AppSettings
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.testing.FakeAudioEngine
import com.tutupai.newnana.theme.AppTheme
import com.tutupai.newnana.ui.LocalBottomOverlayInset
import com.tutupai.newnana.ui.rememberGlassMaterial
import com.tutupai.newnana.ui.rememberGlassStroke
import com.tutupai.newnana.ui.rememberGlassStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w460dp-h320dp-xhdpi")
class PlayerPopupScrollUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun injectPlatformContext() {
        com.tutupai.newnana.platform.PlatformContext
            .init(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun constrainedExpandedPanelHasFullHeightAndScrollableContentWithScrollBar() {
        val settings = AppSettings().apply { glass.setBlur(false) }
        val controller = PlayerController(FakeAudioEngine()).apply { play(playerTestTrack()) }
        val state = PlayerPopupState(Animatable(1f), CoroutineScope(Dispatchers.Unconfined))
        state.isExpanded = true
        compose.setContent {
            CompositionLocalProvider(
                LocalAppSettings provides settings,
                LocalBottomOverlayInset provides 0.dp,
            ) {
                AppTheme(settings = settings) {
                    Box(Modifier.size(460.dp, 210.dp)) {
                        PlayerPopupPanel(
                            controller = controller,
                            state = state,
                            activeTrack = controller.currentTrack,
                            activeTitle = "测试曲目",
                            activeSource = "内置音频 · 离线可播",
                            cachedPositionMs = 0L,
                            cachedDurationMs = 1000L,
                            hasContent = true,
                            panelWidth = 460.dp,
                            panelHeight = 210.dp,
                            p = 1f,
                            vis = 1f,
                            enterOffsetPx = 0f,
                            dragRangePx = 180f,
                            dragChannel = remember { Channel(Channel.UNLIMITED) },
                            expandPanel = {},
                            collapsePanel = {},
                            backdrop = null,
                            style = rememberGlassStyle(),
                            material = rememberGlassMaterial(),
                            stroke = rememberGlassStroke(),
                            fallback = MiuixTheme.colorScheme.surfaceContainerHigh,
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("player-popup-scroll-content").assertHeightIsEqualTo(244.dp)
        compose.onNodeWithTag("player-popup-scrollbar").assertExists()
        val viewport = compose.onNodeWithTag("player-popup-scroll-viewport").fetchSemanticsNode()
        assertTrue(
            viewport.size.height <
                compose
                    .onNodeWithTag("player-popup-scroll-content")
                    .fetchSemanticsNode()
                    .size.height,
        )
        val beforeTop =
            compose
                .onNodeWithTag("player-popup-scroll-content")
                .fetchSemanticsNode()
                .positionInRoot.y
        compose.onNodeWithTag("player-popup-scroll-viewport").performTouchInput { swipeUp() }
        compose.waitForIdle()
        val afterTop =
            compose
                .onNodeWithTag("player-popup-scroll-content")
                .fetchSemanticsNode()
                .positionInRoot.y
        assertTrue(afterTop < beforeTop, "展开面板内容应能向上滚动：before=$beforeTop after=$afterTop")
    }
}
