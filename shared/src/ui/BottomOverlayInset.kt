package com.tutupai.newnana.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 页面壳读取的额外底部遮挡（底栏、mini 播放条等实测值），供列表留白与浮层避让使用。 */
val LocalBottomOverlayInset = compositionLocalOf<Dp> { UiSpacing.None }

/** 页面自有底栏（如音频库搜索框）把实测高度回报给顶层壳，由顶层统一推导底部几何。 */
internal val LocalBottomDockHeightReporter = compositionLocalOf<(Dp) -> Unit> { {} }

/** 根部壳的底部几何：侧栏让位宽度、悬浮底栏可见性、mini 播放条锚点与页面需避让的遮挡高度。 */
@Stable
internal class BottomChromeState(
    val railReserveStart: Dp,
    val navVisible: Boolean,
    val overlayInset: Dp,
    val miniBottomAnchor: Dp,
    val reportNavHeight: (Dp) -> Unit,
    val reportPageDockHeight: (Dp) -> Unit,
)

/**
 * 汇总根部壳底部各宿主回报的实测高度，统一推导 mini 播放条锚点与页面列表需避让的遮挡高度。
 *
 * @param useRail 是否启用左侧导航栏（大屏）
 * @param isShell 是否处于壳根（首页/设置翻页）而非二级页面
 * @param isPlayerPage 当前页面是否自带底部停靠栏（音频库搜索框）
 * @param hasPlayer 当前是否有曲目（mini 播放条是否可见）
 */
@Composable
internal fun rememberBottomChromeState(
    useRail: Boolean,
    isShell: Boolean,
    isPlayerPage: Boolean,
    hasPlayer: Boolean,
): BottomChromeState {
    val railReserveStart = if (useRail) AppLayoutSpec.RailReserveWidth else UiSpacing.None
    val navVisible = isShell && !useRail
    var navHeight by remember { mutableStateOf(0.dp) }
    var pageDockHeight by remember { mutableStateOf(0.dp) }
    LaunchedEffect(isPlayerPage) {
        if (!isPlayerPage) pageDockHeight = 0.dp
    }
    // 库页搜索停靠栏首次布局前用规格高度兜底，布局后以实测高度（含 IME/安全区）为准。
    val measuredPageDock =
        if (isPlayerPage) {
            pageDockHeight.takeIf { it > 0.dp }
                ?: (PlayerDockSpec.SearchHeight + UiSpacing.Xs + UiSpacing.Sm)
        } else {
            0.dp
        }
    val chrome =
        bottomChromeGeometry(
            hasPlayer = hasPlayer,
            navHeight = if (navVisible) navHeight else 0.dp,
            pageDockHeight = measuredPageDock,
        )
    val bottomOverlayInset by
        animateDpAsState(
            targetValue = chrome.overlayInset,
            animationSpec = tween(durationMillis = AppLayoutSpec.OVERLAY_INSET_ANIMATION_MILLIS),
            label = "bottomOverlayInset",
        )
    return BottomChromeState(
        railReserveStart = railReserveStart,
        navVisible = navVisible,
        overlayInset = bottomOverlayInset,
        miniBottomAnchor = chrome.miniBottomAnchor,
        reportNavHeight = { navHeight = it },
        reportPageDockHeight = { pageDockHeight = it },
    )
}
