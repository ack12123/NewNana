package com.tutupai.newnana.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.player.PlayerController
import kotlinx.coroutines.channels.Channel
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.squircle.squircleBackground
import kotlin.math.abs
import kotlin.math.roundToInt

private val DragSlop = 10.dp
private const val VELOCITY_PROGRESS_CLAMP = 8f
private const val VERTICAL_DRAG_DOMINANCE = 1.15f
private const val VELOCITY_WINDOW_MILLIS = 120L

/**
 * 统一共享玻璃播放器面板：mini 与展开态是同一块面板、同一层 Miuix 液态玻璃模糊背景，
 * 全部控件位置来自 [playerPopupMetrics] 的连续插值。面板底、拖拽手势在本文件；
 * mini 外框元素在 PlayerPopupChrome.kt，文字/进度/操作按钮在 PlayerPopupControls.kt。
 */
@Composable
internal fun PlayerPopupPanel(
    controller: PlayerController,
    state: PlayerPopupState,
    activeTrack: Track?,
    activeTitle: String,
    activeSource: String,
    cachedPositionMs: Long,
    cachedDurationMs: Long,
    hasContent: Boolean,
    panelWidth: Dp,
    panelHeight: Dp,
    p: Float,
    vis: Float,
    enterOffsetPx: Float,
    dragRangePx: Float,
    dragChannel: Channel<Pair<Float, Float?>>,
    expandPanel: () -> Unit,
    collapsePanel: () -> Unit,
    backdrop: Backdrop?,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    fallback: Color,
) {
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val expandedScrollReady = playerPopupScrollEnabled(p)
    val contentHeight = playerPopupContentHeight(panelHeight, p)
    val m = playerPopupMetrics(panelWidth, contentHeight, p)
    var panelCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentProgress by rememberUpdatedState(p)
    val currentExpanded by rememberUpdatedState(state.isExpanded)
    val currentPanelWidthPx by rememberUpdatedState(with(density) { panelWidth.toPx() })
    val dragZonePx = with(density) { PlayerPopupDragZoneHeight.toPx() }
    val scrollBarStripPx = with(density) { PlayerPopupScrollBarTouchWidth.toPx() }

    LaunchedEffect(state.isExpanded) {
        if (!state.isExpanded) scrollState.scrollTo(0)
    }

    Box(
        modifier =
            Modifier
                .onGloballyPositioned { panelCoords = it }
                .layout { measurable, constraints ->
                    val w = panelWidth.roundToPx()
                    val h = panelHeight.roundToPx()
                    val c = constraints.copy(minWidth = w, maxWidth = w, minHeight = h, maxHeight = h)
                    val placeable = measurable.measure(c)
                    // 用布局位移而不是外层 graphicsLayer 的 translationY/alpha 做入场动画：
                    // graphicsLayer 会把面板层的绘制裁到矩形边界，把玻璃阴影的圆角裁成直角。
                    layout(w, h) { placeable.place(0, enterOffsetPx.roundToInt()) }
                }.then(
                    if (hasContent) {
                        Modifier.pointerInput(dragRangePx) {
                            val slop = DragSlop.toPx()
                            val samples = ArrayList<Pair<Long, Float>>()
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitPointerEvent(PointerEventPass.Initial)
                                    val first = down.changes.firstOrNull() ?: continue
                                    // 只从真实按下开始，忽略 hover/move 残留事件，避免把中段 move 当成手势起点。
                                    if (first.previousPressed || !first.pressed) continue
                                    val expanded = currentExpanded && currentProgress >= PLAYER_POPUP_SCROLL_READY_THRESHOLD
                                    val contentScrollable =
                                        scrollState.canScrollForward || scrollState.canScrollBackward
                                    // 展开且内容可滚动时：右侧滚动条热区、内容区拖动都让给滚动条/verticalScroll；
                                    // 只有顶部条带（下拉收起）或在列表顶部继续向下拉时才由面板接管。
                                    val inScrollBarStrip =
                                        expanded && contentScrollable &&
                                            first.position.x >= currentPanelWidthPx - scrollBarStripPx
                                    val inTopDragZone = expanded && first.position.y <= dragZonePx
                                    var ignored = inScrollBarStrip
                                    val startWindowPos = panelCoords?.localToWindow(first.position) ?: first.position
                                    val startProgress = state.expandedFraction
                                    var dragging = false
                                    var currentProgressValue = startProgress
                                    samples.clear()
                                    samples.add(first.uptimeMillis to startWindowPos.y)

                                    var event = down
                                    while (true) {
                                        val change = event.changes.firstOrNull { it.id == first.id } ?: break
                                        if (!change.pressed) {
                                            if (dragging) {
                                                val velocityPxPerSec = computeVelocity(samples)
                                                val velocityProgress = (-velocityPxPerSec / dragRangePx).coerceIn(-VELOCITY_PROGRESS_CLAMP, VELOCITY_PROGRESS_CLAMP)
                                                dragChannel.trySend(currentProgressValue to velocityProgress)
                                            }
                                            break
                                        }

                                        val coords = panelCoords
                                        if (!ignored && coords != null && coords.isAttached) {
                                            val winPos = coords.localToWindow(change.position)
                                            val totalDy = winPos.y - startWindowPos.y
                                            val totalDx = abs(winPos.x - startWindowPos.x)
                                            if (!dragging && abs(totalDy) > slop && abs(totalDy) > totalDx * VERTICAL_DRAG_DOMINANCE) {
                                                val allowPanelDrag =
                                                    when {
                                                        !expanded -> true
                                                        !contentScrollable -> true
                                                        inTopDragZone -> true
                                                        scrollState.value == 0 && totalDy > 0f -> true
                                                        else -> false
                                                    }
                                                if (allowPanelDrag) {
                                                    dragging = true
                                                } else {
                                                    ignored = true
                                                }
                                            }
                                            if (dragging) {
                                                change.consume()
                                                samples.add(change.uptimeMillis to winPos.y)
                                                val cutoff = change.uptimeMillis - VELOCITY_WINDOW_MILLIS
                                                samples.removeAll { it.first < cutoff }
                                                currentProgressValue = (startProgress - totalDy / dragRangePx).coerceIn(0f, 1f)
                                                dragChannel.trySend(currentProgressValue to null)
                                            }
                                        }
                                        event = awaitPointerEvent(PointerEventPass.Initial)
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .glassPanel(
                        backdrop = backdrop,
                        shape = GlassShape(m.corner),
                        style = style,
                        alpha = vis,
                        material = material,
                        stroke = stroke,
                        shadow = GlassShadows.Regular,
                        fallback = Modifier.squircleBackground(fallback, m.corner),
                    ),
        )

        PlayerPopupScrollableContent(
            scrollState = scrollState,
            panelHeight = panelHeight,
            progress = p,
            modifier = Modifier.matchParentSize().graphicsLayer { alpha = vis },
        ) {
            PlayerPopupPressLayer(
                corner = m.corner,
                enabled = p < PLAYER_POPUP_EXPANDED_THRESHOLD && hasContent,
                onClick = expandPanel,
            )

            PlayerPopupHandle(
                p = p,
                hasContent = hasContent,
                onToggle = state::toggle,
            )

            PlayerPopupCover(
                coverLeft = m.coverLeft,
                coverTop = m.coverTop,
                coverSize = m.coverSize,
                coverCorner = m.coverCorner,
                p = p,
                hasContent = hasContent,
                onExpand = expandPanel,
            )

            PlayerPopupTitle(
                title = activeTitle,
                contentLeft = m.contentLeft,
                titleCenterY = m.titleCenterY,
                contentWidth = m.contentWidth,
                p = p,
                hasContent = hasContent,
                onExpand = expandPanel,
            )

            PlayerPopupProgressRow(
                controller = controller,
                contentLeft = m.contentLeft,
                progressCenterY = m.progressCenterY,
                contentWidth = m.contentWidth,
                touchHeight = m.touchHeight,
                p = p,
                cachedPositionMs = cachedPositionMs,
                cachedDurationMs = cachedDurationMs,
            )

            PlayerPopupSubtitle(
                source = activeSource,
                contentLeft = m.contentLeft,
                subtitleCenterY = m.subtitleCenterY,
                contentWidth = m.contentWidth,
                subtitleAlpha = m.subtitleAlpha,
            )

            PlayerPopupCollapseButton(
                collapseCenterX = m.collapseCenterX,
                btnCenterY = m.btnCenterY,
                collapseSize = m.collapseSize,
                collapseAlpha = m.collapseAlpha,
                onClick = collapsePanel,
            )

            PlayerPopupPlayButton(
                activeTrack = activeTrack,
                controller = controller,
                playCenterX = m.playCenterX,
                btnCenterY = m.btnCenterY,
                actionButtonSize = m.actionButtonSize,
                playIconSize = m.playIconSize,
            )

            PlayerPopupStopButton(
                stopCenterX = m.stopCenterX,
                btnCenterY = m.btnCenterY,
                actionButtonSize = m.actionButtonSize,
                stopIconSize = m.stopIconSize,
                onStop = controller::stop,
            )
        }

        if (expandedScrollReady) {
            PlayerPopupScrollBar(
                scrollState = scrollState,
                modifier = Modifier.align(Alignment.CenterEnd).graphicsLayer { alpha = vis },
            )
        }
    }
}
