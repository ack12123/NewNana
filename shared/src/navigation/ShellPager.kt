package com.tutupai.newnana.navigation

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import kotlin.math.abs

private val MouseDragPageThreshold = 56.dp
private const val MOUSE_DRAG_PAGE_FRACTION = 0.28f

/**
 * 对等目的地容器：首页 / 设置由同一 Pager 承载，滑动与底栏点按共用选择协调器。
 * Pager 本身不启用触摸滚动，由 Miuix CrossAxis 手势覆盖层与桌面鼠标拖拽驱动。
 */
@Composable
internal fun ShellPager(
    pagerState: PagerState,
    selection: ShellSelectionCoordinator,
    modifier: Modifier = Modifier,
    page: @Composable (ShellDestination) -> Unit,
) {
    val flingBehavior =
        PagerDefaults.flingBehavior(
            state = pagerState,
            snapAnimationSpec = PagerNavigationSpringSpec,
        )
    HorizontalPager(
        state = pagerState,
        modifier =
            modifier
                .pagerGestureOverride(
                    pagerState = pagerState,
                    flingBehavior = flingBehavior,
                    mode = PagerInterceptionMode.CrossAxis,
                    onTriggered = {
                        AppLog.i(AppLogTag.NAV) { "Pager 手势接管（触摸或横向滚轮）" }
                        selection.onUserSwipeTakeover()
                    },
                ),
        userScrollEnabled = false,
        flingBehavior = flingBehavior,
        pageNestedScrollConnection = PagerGestureNestedScrollConnection,
        overscrollEffect = null,
        key = { index -> ShellDestination.entries[index].name },
    ) { index ->
        page(ShellDestination.entries[index])
    }
}

/**
 * 桌面端鼠标拖拽切页：Miuix CrossAxis 的 pagerGestureOverride 只接管触摸与横向滚轮，
 * 显式排除 PointerType.Mouse；这里补上鼠标左键按住横向拖拽并复用同一 Pager 弹簧与选择协调器。
 */
internal fun Modifier.mouseDragPager(
    pagerState: PagerState,
    selection: ShellSelectionCoordinator,
    scope: CoroutineScope,
): Modifier =
    pointerInput(pagerState, selection) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed } ?: continue
                if (down.type != PointerType.Mouse) continue
                val startPage = pagerState.currentPage
                var totalX = 0f
                var totalY = 0f
                var dragging = false
                var lastX = down.position.x
                var lastY = down.position.y
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val dx = change.position.x - lastX
                    val dy = change.position.y - lastY
                    lastX = change.position.x
                    lastY = change.position.y
                    totalX += dx
                    totalY += dy
                    if (!dragging && abs(totalX) > viewConfiguration.touchSlop && abs(totalX) > abs(totalY)) {
                        dragging = true
                        AppLog.d(AppLogTag.NAV) { "鼠标拖拽切页开始：startPage=$startPage" }
                        selection.onUserSwipeTakeover()
                    }
                    if (dragging) {
                        change.consume()
                        if (dx != 0f) pagerState.dispatchRawDelta(-dx)
                    }
                    if (!change.pressed) break
                }
                if (dragging) {
                    val threshold = MouseDragPageThreshold.toPx()
                    val fraction = pagerState.currentPageOffsetFraction
                    val target =
                        when {
                            totalX < -threshold -> (startPage + 1).coerceAtMost(pagerState.pageCount - 1)
                            totalX > threshold -> (startPage - 1).coerceAtLeast(0)
                            fraction > MOUSE_DRAG_PAGE_FRACTION -> (pagerState.currentPage + 1).coerceAtMost(pagerState.pageCount - 1)
                            fraction < -MOUSE_DRAG_PAGE_FRACTION -> (pagerState.currentPage - 1).coerceAtLeast(0)
                            else -> pagerState.currentPage
                        }
                    AppLog.i(AppLogTag.NAV) {
                        "鼠标拖拽切页松手：startPage=$startPage totalX=${totalX.toInt()}px fraction=$fraction target=$target"
                    }
                    scope.launch { pagerState.springAnimateToPage(target) }
                }
            }
        }
    }
