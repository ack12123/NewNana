package com.tutupai.newnana.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.navigation.Route
import com.tutupai.newnana.ui.components.AudioCategoryTabs
import com.tutupai.newnana.ui.components.SearchDock
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

private val WarmupWidth = 320.dp
private val WarmupHeight = 240.dp
private val WarmupTitle = "俄罗斯娜娜"
private val WarmupTabs = listOf("失去", "恢复", "更多")
private const val WARMUP_TRANSITION_FRAMES = 4

/**
 * 首帧在首页下方预热音频库页的玻璃组件与转场着色器变体：
 * 在隐藏的小尺寸 NavDisplay 里让两侧都是玻璃页面并推入一个页面，
 * 让 Miuix 官方转场把玻璃边缘/阴影的 coverage 着色器变体也在启动阶段编译完成。
 * 完成后立即移除；位于不透明首页之后并清空语义树，不影响布局、交互与无障碍。
 */
@Composable
internal fun GlassWarmup(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stack = remember { navBackStackOf(Route.Shell) }

    LaunchedEffect(stack) {
        withFrameNanos { }
        withFrameNanos { }
        stack.add(Route.About)
        repeat(WARMUP_TRANSITION_FRAMES) { withFrameNanos { } }
        onFinished()
    }

    Box(modifier.size(width = WarmupWidth, height = WarmupHeight).clearAndSetSemantics {}) {
        NavDisplay(stack, modifier = Modifier.fillMaxSize()) {
            entry<Route.Shell>(swipeDismiss = NavSwipeDirection.None) {
                WarmupGlassPage()
            }
            entry<Route.About>(swipeDismiss = NavSwipeDirection.None) {
                WarmupGlassPage()
            }
        }
    }
}

@Composable
private fun WarmupGlassPage() {
    val query = rememberTextFieldState()
    val glassStyle = rememberGlassStyle()
    val stroke = rememberGlassStroke()
    GlassPageScaffold(
        title = WarmupTitle,
        modifier = Modifier.fillMaxSize(),
        onBack = {},
        topBarBottom = { backdrop ->
            AudioCategoryTabs(
                tabs = WarmupTabs,
                selectedIndex = 0,
                onSelect = {},
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        bottomBar = { backdrop ->
            Box(Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Md)) {
                SearchDock(
                    state = query,
                    expanded = false,
                    onExpandedChange = {},
                    resultCount = 0,
                    totalCount = 0,
                    modifier = Modifier.fillMaxWidth(),
                    backdrop = backdrop,
                    style = glassStyle,
                    stroke = stroke,
                )
            }
        },
    ) {}
}
