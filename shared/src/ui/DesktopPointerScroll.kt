package com.tutupai.newnana.ui

import androidx.compose.foundation.gestures.awaitDragOrCancellation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 桌面鼠标按压拖拽滚动。Compose 1.13 的 scrollable 明确忽略 [PointerType.Mouse] 拖拽，
 * 这里只把指针位移换算成嵌套滚动链上的滚动量，并复用页面自身的 [NestedScrollDispatcher]
 * 派发给 Miuix 标题折叠与 overScrollVertical；视觉、阻尼与松手回弹都由官方组件完成。
 */
internal fun Modifier.mouseDragScroll(
    listState: LazyListState,
    dispatcher: NestedScrollDispatcher,
    scope: CoroutineScope,
): Modifier =
    pointerInput(listState, dispatcher, scope) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // 滚动条 / 字母索引条已在 Initial pass 消费的按下不接管，避免两套滚动同时写同一个 LazyListState。
            if (down.type != PointerType.Mouse || down.isConsumed) return@awaitEachGesture
            val slopChange =
                awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    ?: return@awaitEachGesture
            var dragged = false
            try {
                var change: PointerInputChange? = slopChange
                while (change != null && change.pressed) {
                    val pointerDeltaY = change.position.y - change.previousPosition.y
                    if (pointerDeltaY != 0f) {
                        dispatchPointerScroll(pointerDeltaY, listState, dispatcher)
                        dragged = true
                    }
                    change.consume()
                    change = awaitDragOrCancellation(down.id)
                }
            } finally {
                if (dragged) {
                    scope.launch {
                        val preConsumed = dispatcher.dispatchPreFling(Velocity.Zero)
                        dispatcher.dispatchPostFling(Velocity.Zero, Velocity.Zero - preConsumed)
                    }
                }
            }
        }
    }

/** 指针向下位移为正，对应 nestedScroll 的正向（内容下移）；列表原始增量方向相反。 */
private fun dispatchPointerScroll(
    pointerDeltaY: Float,
    listState: LazyListState,
    dispatcher: NestedScrollDispatcher,
) {
    dispatchNestedScrollDelta(pointerDeltaY, listState, dispatcher)
}

/** 按 Scrollable.performScroll 的顺序派发一次纵向嵌套滚动（标题折叠/展开 + 列表滚动）。 */
internal fun dispatchNestedScrollDelta(
    deltaY: Float,
    listState: LazyListState,
    dispatcher: NestedScrollDispatcher,
): Offset {
    val delta = Offset(0f, deltaY)
    val preConsumed = dispatcher.dispatchPreScroll(delta, NestedScrollSource.UserInput)
    val afterPre = delta - preConsumed
    val rawConsumed = listState.dispatchRawDelta(-afterPre.y)
    val selfConsumed = Offset(0f, -rawConsumed)
    val postConsumed =
        dispatcher.dispatchPostScroll(
            consumed = selfConsumed,
            available = afterPre - selfConsumed,
            source = NestedScrollSource.UserInput,
        )
    return preConsumed + selfConsumed + postConsumed
}
