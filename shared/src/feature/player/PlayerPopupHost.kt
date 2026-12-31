package com.tutupai.newnana.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.ui.PlayerDockSpec
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.rememberGlassMaterial
import com.tutupai.newnana.ui.rememberGlassStroke
import com.tutupai.newnana.ui.rememberGlassStyle
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.nav.gesture.PredictiveBackHandler
import top.yukonga.miuix.kmp.theme.MiuixTheme

private object PlayerPopupHostSpec {
    val DefaultBottomAnchor = 18.dp
    val MinAvailableWidth = 260.dp
    val WidthMargin = 24.dp
    val MinMiniWidth = 240.dp
    val MinExpandedHeight = 210.dp
    val StageTopGap = 72.dp
    val EnterOffset = 26.dp
    const val EXPAND_SPRING_DAMPING = 0.92f
    const val EXPAND_SPRING_RESPONSE = 0.36f

    // 页面切换导致底栏/停靠栏变化时，mini 条与展开面板共用同一套 Miuix folmeSpring 上下平移：
    // 阻尼略低于 1 带一点回弹惯性，响应时间与播放器展开弹簧保持同一节奏。
    const val ANCHOR_SPRING_DAMPING = 0.78f
    const val ANCHOR_SPRING_RESPONSE = 0.36f
    const val COLLAPSE_DURATION_MILLIS = 210
    const val POLL_PLAYING_MILLIS = 250L
    const val POLL_PAUSED_MILLIS = 700L
    const val EXPAND_VELOCITY_THRESHOLD = 0.6f
    const val COLLAPSE_VELOCITY_THRESHOLD = -0.3f
    const val EXPAND_PROGRESS_THRESHOLD = 0.35f
    const val VISIBILITY_CUTOFF = 0.001f
    const val EXPANDED_MIN_ASPECT_RATIO = 4f
}

/**
 * 共享玻璃播放器 Host：负责显隐过渡与退场缓存、进度轮询、拖拽事件通道、mini/展开尺寸计算，
 * 具体玻璃面板与控件绘制在 [PlayerPopupPanel]，几何插值在 [PlayerPopupMetrics]。
 */
@Composable
fun PlayerPopupHost(
    controller: PlayerController,
    state: PlayerPopupState,
    bottomAnchor: Dp = PlayerPopupHostSpec.DefaultBottomAnchor,
    startPadding: Dp = UiSpacing.None,
    backdrop: Backdrop? = null,
    style: GlassStyle = rememberGlassStyle(),
    material: GlassMaterial = rememberGlassMaterial(),
    stroke: EdgeStroke? = rememberGlassStroke(),
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val fallback = MiuixTheme.colorScheme.surfaceContainerHigh
    val stageBottom by
        animateDpAsState(
            targetValue = bottomAnchor,
            animationSpec =
                folmeSpring(
                    damping = PlayerPopupHostSpec.ANCHOR_SPRING_DAMPING,
                    response = PlayerPopupHostSpec.ANCHOR_SPRING_RESPONSE,
                    visibilityThreshold = 0.01.dp,
                ),
            label = "playerStageBottom",
        )

    val hasContent = controller.currentTrack != null || controller.error != null
    val cachedTrack = remember { mutableStateOf<Track?>(controller.currentTrack) }
    val cachedError = remember { mutableStateOf(controller.error) }
    val cachedPositionMs = remember { mutableLongStateOf(controller.positionMs) }
    val cachedDurationMs = remember { mutableLongStateOf(controller.durationMs) }
    // 组合期只读控制器状态，退场缓存写入延后到 SideEffect，避免在组合过程中反向写状态。
    val liveTrack = controller.currentTrack
    val liveError = controller.error
    val livePositionMs = controller.positionMs
    val liveDurationMs = controller.durationMs
    SideEffect {
        if (liveTrack != null) cachedTrack.value = liveTrack
        if (liveError != null) cachedError.value = liveError
        if (liveTrack != null && liveDurationMs > 0L) {
            cachedPositionMs.longValue = livePositionMs
            cachedDurationMs.longValue = liveDurationMs
        }
    }

    val visibility = remember { Animatable(if (hasContent) 1f else 0f) }
    LaunchedEffect(hasContent) {
        if (hasContent) {
            AppLog.i(AppLogTag.PLAYER) { "播放器浮层显现：${controller.currentTrack?.name.orEmpty()}" }
            visibility.animateTo(
                1f,
                folmeSpring(
                    damping = PlayerPopupHostSpec.EXPAND_SPRING_DAMPING,
                    response = PlayerPopupHostSpec.EXPAND_SPRING_RESPONSE,
                ),
            )
        } else {
            AppLog.i(AppLogTag.PLAYER) { "播放器浮层隐藏" }
            state.collapse()
            visibility.animateTo(
                0f,
                tween(
                    durationMillis = PlayerPopupHostSpec.COLLAPSE_DURATION_MILLIS,
                    easing = LinearOutSlowInEasing,
                ),
            )
            state.expansion.snapTo(0f)
        }
    }

    LaunchedEffect(controller, hasContent) {
        if (!hasContent) return@LaunchedEffect
        while (true) {
            controller.refreshProgress()
            delay(if (controller.isPlaying) PlayerPopupHostSpec.POLL_PLAYING_MILLIS else PlayerPopupHostSpec.POLL_PAUSED_MILLIS)
        }
    }

    val expandPanel: () -> Unit = {
        AppLog.i(AppLogTag.PLAYER) { "请求展开播放器面板" }
        state.expand()
    }
    val collapsePanel: () -> Unit = {
        AppLog.i(AppLogTag.PLAYER) { "请求收起播放器面板" }
        state.collapse()
    }

    // 与 Miuix NavDisplay 共用同一套预测性返回调度：展开面板时优先 consume system back，
    // 手势过程中面板随 NavBackEvent.progress 连续收缩，松手后再落定展开或收起，
    // 不会在面板仍展开时直接退掉当前页面或退出应用。
    PredictiveBackHandler(
        enabled = hasContent && state.isExpanded,
        onProgress = { events ->
            events.collect { event -> state.previewCollapse(event.progress) }
        },
        onCommit = { state.collapse() },
        onCancel = { state.expand() },
    )

    // 手势事件通过无界 Channel 顺序传给普通协程消费：snapTo 不丢末帧，回弹 Job 可被下一次触摸立即取消。
    val dragChannel = remember { Channel<Pair<Float, Float?>>(Channel.UNLIMITED) }
    LaunchedEffect(state, dragChannel) {
        var animJob: Job? = null
        for ((progress, velocity) in dragChannel) {
            animJob?.cancel()
            state.expansion.snapTo(progress)
            if (velocity != null) {
                val releaseProgress = progress > PlayerPopupHostSpec.EXPAND_PROGRESS_THRESHOLD
                val target =
                    if (velocity > PlayerPopupHostSpec.EXPAND_VELOCITY_THRESHOLD ||
                        (velocity > PlayerPopupHostSpec.COLLAPSE_VELOCITY_THRESHOLD && releaseProgress)
                    ) {
                        1f
                    } else {
                        0f
                    }
                AppLog.i(AppLogTag.SCROLL) {
                    "播放器面板拖拽松手：progress=${(progress * 1000).toInt() / 1000f} velocity=${(velocity * 1000).toInt() / 1000f} → ${if (target == 1f) "展开" else "收起"}"
                }
                state.isExpanded = target == 1f
                val spring = if (target == 1f) ExpandSpring else CollapseSpring
                animJob =
                    launch {
                        state.expansion.animateTo(target, spring, initialVelocity = velocity)
                    }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val vis = visibility.value
        if (vis <= PlayerPopupHostSpec.VISIBILITY_CUTOFF) return@BoxWithConstraints

        val availableWidth = (maxWidth - startPadding).coerceAtLeast(PlayerPopupHostSpec.MinAvailableWidth)
        val miniWidth =
            (minOf(availableWidth, PlayerDockSpec.MaxWidth) - PlayerPopupHostSpec.WidthMargin)
                .coerceAtLeast(PlayerPopupHostSpec.MinMiniWidth)
        val miniHeight = PlayerDockSpec.Height
        val expandedWidth =
            minOf(availableWidth - PlayerPopupHostSpec.WidthMargin, PlayerDockSpec.ExpandedMaxWidth)
                .coerceAtLeast(miniHeight * PlayerPopupHostSpec.EXPANDED_MIN_ASPECT_RATIO)
        val expandedHeight =
            minOf(
                PlayerDockSpec.ExpandedHeight,
                maxHeight - stageBottom - PlayerPopupHostSpec.StageTopGap,
            ).coerceAtLeast(PlayerPopupHostSpec.MinExpandedHeight)

        // bottomAnchor 已由顶层壳按底栏 / 页面停靠栏的实测高度（含安全区）推导，这里不再叠加导航栏 inset；
        // 使用 folmeSpring 平滑后的 stageBottom，页面切换时 mini 条与展开面板一起做带惯性的上下平移。
        val enterOffsetPx = (1f - vis) * with(density) { PlayerPopupHostSpec.EnterOffset.toPx() }

        // 弹簧轻微过冲截断在 0..1，尺寸与坐标永不超出端点产生跳变。
        val p = state.expandedFraction.coerceIn(0f, 1f)
        val panelWidth = lerp(miniWidth, expandedWidth, p)
        val panelHeight = lerp(miniHeight, expandedHeight, p)
        val dragRangePx = with(density) { (expandedHeight - miniHeight).toPx() }.coerceAtLeast(1f)

        val activeTrack = controller.currentTrack ?: cachedTrack.value
        val activeTitle = activeTrack?.name ?: ""
        val activeSource = trackLibraryLabel(activeTrack, controller.error)

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(start = startPadding, bottom = stageBottom),
            contentAlignment = Alignment.BottomCenter,
        ) {
            PlayerPopupPanel(
                controller = controller,
                state = state,
                activeTrack = activeTrack,
                activeTitle = activeTitle,
                activeSource = activeSource,
                cachedPositionMs = cachedPositionMs.longValue,
                cachedDurationMs = cachedDurationMs.longValue,
                hasContent = hasContent,
                panelWidth = panelWidth,
                panelHeight = panelHeight,
                p = p,
                vis = vis,
                enterOffsetPx = enterOffsetPx,
                dragRangePx = dragRangePx,
                dragChannel = dragChannel,
                expandPanel = expandPanel,
                collapsePanel = collapsePanel,
                backdrop = backdrop,
                style = style,
                material = material,
                stroke = stroke,
                fallback = fallback,
            )
        }
    }
}
