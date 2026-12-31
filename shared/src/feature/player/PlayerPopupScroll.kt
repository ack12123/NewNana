package com.tutupai.newnana.feature.player

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.ui.PlayerDockSpec
import top.yukonga.miuix.kmp.basic.ScrollBarColors
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 展开进度达到该值后才启用内容滚动，避免 mini/展开过渡动画中途出现滚动偏移。 */
internal const val PLAYER_POPUP_SCROLL_READY_THRESHOLD = 0.999f

/** 顶部留给“上拉/下拉收起”手势的条带高度；展开后从这里以外开始的拖动交给内容滚动。 */
internal val PlayerPopupDragZoneHeight = 32.dp

/** 右侧 Miuix 滚动条触摸热区宽度，用于面板拖拽手势让出滚动条拖柄。 */
internal val PlayerPopupScrollBarTouchWidth = 24.dp

internal val PlayerPopupScrollBarThumbWidth = 6.dp
internal val PlayerPopupScrollBarCornerRadius = 3.dp
internal val PlayerPopupScrollBarMinLength = 48.dp
internal val PlayerPopupScrollBarEndPadding = 4.dp
private val PlayerPopupScrollBarTrackPadding = 12.dp
private const val PLAYER_SCROLL_BAR_THUMB_ALPHA = 0.55f
private const val PLAYER_SCROLL_BAR_TRACK_ALPHA = 0.10f

/**
 * 展开面板的内容高度：默认取面板实际高度；面板因窗口过矮被压到低于设计展开高度时，
 * 仍按完整展开高度排版内容，再把多余部分交给 verticalScroll，保证顶部封面等不被裁掉。
 */
internal fun playerPopupContentHeight(
    panelHeight: Dp,
    progress: Float,
): Dp =
    if (progress >= PLAYER_POPUP_SCROLL_READY_THRESHOLD) {
        maxOf(panelHeight, PlayerDockSpec.ExpandedHeight)
    } else {
        panelHeight
    }

internal fun playerPopupScrollEnabled(progress: Float): Boolean = progress >= PLAYER_POPUP_SCROLL_READY_THRESHOLD

/**
 * 展开播放器内容容器：与页面一致的纵向滚动（触摸/滚轮/触控板由 Compose 原生处理），
 * 滚动条作为同级浮层固定在面板右侧，不随内容滚走。
 */
@Composable
internal fun PlayerPopupScrollableContent(
    scrollState: ScrollState,
    panelHeight: Dp,
    progress: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val contentHeight = playerPopupContentHeight(panelHeight, progress)
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds()
                .testTag("player-popup-scroll-viewport")
                .verticalScroll(scrollState, enabled = playerPopupScrollEnabled(progress)),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(contentHeight)
                    .testTag("player-popup-scroll-content"),
            content = content,
        )
    }
}

/** 与页面 `GlassPageScaffold` 同款的 Miuix 纵向滚动条：常驻可见、支持点击与拖拽。 */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun PlayerPopupScrollBar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    VerticalScrollBar(
        adapter = rememberScrollBarAdapter(scrollState),
        modifier = modifier.fillMaxHeight().testTag("player-popup-scrollbar"),
        trackPadding = PaddingValues(vertical = PlayerPopupScrollBarTrackPadding),
        colors =
            ScrollBarColors(
                thumbColor = colors.onSurfaceVariantSummary.copy(alpha = PLAYER_SCROLL_BAR_THUMB_ALPHA),
                trackColor = colors.onSurface.copy(alpha = PLAYER_SCROLL_BAR_TRACK_ALPHA),
            ),
        thumbWidth = PlayerPopupScrollBarThumbWidth,
        cornerRadius = PlayerPopupScrollBarCornerRadius,
        thumbMinLength = PlayerPopupScrollBarMinLength,
        endPadding = PlayerPopupScrollBarEndPadding,
        isFadeEnabled = false,
        interactive = true,
    )
}
