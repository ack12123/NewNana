package com.tutupai.newnana.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.MiuixOverscrollEffect
import kotlin.math.abs

/** 滚轮/触控板静默多久后起弹（ms）。需大于网页惯性尾的事件间隔，保证一次滑动只弹一次。 */
private const val WHEEL_SETTLE_DELAY_MILLIS = 140L

/**
 * 滚轮/触控板越界回弹：复用官方 [MiuixOverscrollEffect] 的阻尼曲线与弹簧，只负责把页面已到边界时的
 * 滚轮增量喂给它，并在输入静默后触发一次官方弹簧收回（官方说明它自身不接收滚轮，没有松手信号）。
 *
 * 两个关键约束：
 * - 反向输入不喂给 [MiuixOverscrollEffect.applyToScroll]（它会逐像素抵扣 raw 造成“弹上去下不来”），
 *   而是立即起官方弹簧并把增量直接交给列表滚动；
 * - 起弹由静默计时触发，同时用 [springLaunched] 保证一次越界只起一次弹簧，避免触控板惯性尾反复弹跳。
 */
internal class WheelOverscrollState(
    val listState: LazyListState,
    private val dispatcher: NestedScrollDispatcher,
    private val scope: CoroutineScope,
) {
    val effect: MiuixOverscrollEffect = MiuixOverscrollEffect()

    /** 当前越界方向（嵌套滚动空间：正 = 内容下移/顶端拉伸，负 = 底端拉伸），0 表示尚未拉伸。 */
    private var stretchDirection = 0
    private var springLaunched = false
    private var settleJob: Job? = null

    /** 列表已到边界，或越界（拉伸/回弹）尚未结束：该方向的滚轮事件由越界逻辑接管。 */
    fun shouldIntercept(pointerDeltaY: Float): Boolean {
        if (effect.isInProgress) return true
        return if (pointerDeltaY > 0f) !listState.canScrollBackward else !listState.canScrollForward
    }

    fun onWheel(pointerDeltaY: Float) {
        if (!effect.isInProgress) {
            stretchDirection = 0
            springLaunched = false
        }
        val direction = if (pointerDeltaY > 0f) 1 else -1
        if (effect.isInProgress && stretchDirection != 0 && direction != stretchDirection) {
            collapseAndScroll(pointerDeltaY)
        } else {
            stretch(pointerDeltaY)
        }
        scheduleSettle()
    }

    /** 同方向：交给官方效果拉伸，滚动余量按官方 performScroll 顺序派发给标题与列表。 */
    private fun stretch(pointerDeltaY: Float) {
        effect.applyToScroll(Offset(0f, pointerDeltaY), NestedScrollSource.UserInput) { delta ->
            dispatchNestedScrollDelta(delta.y, listState, dispatcher)
        }
        stretchDirection =
            when {
                !effect.isInProgress -> 0
                pointerDeltaY > 0f -> 1
                else -> -1
            }
        springLaunched = false
    }

    /** 反向：立刻起官方弹簧收回越界，同时把增量直接交给列表滚动。 */
    private fun collapseAndScroll(pointerDeltaY: Float) {
        if (!springLaunched) {
            springLaunched = true
            requestSpring()
        }
        dispatchNestedScrollDelta(pointerDeltaY, listState, dispatcher)
    }

    private fun scheduleSettle() {
        settleJob?.cancel()
        settleJob =
            scope.launch {
                delay(WHEEL_SETTLE_DELAY_MILLIS)
                if (effect.isInProgress && !springLaunched) {
                    springLaunched = true
                    requestSpring()
                }
            }
    }

    private fun requestSpring() {
        // UNDISPATCHED：让 applyToFling 当场取消进行中的动画并启动弹簧，避免与紧随其后的事件乱序。
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            effect.applyToFling(Velocity.Zero) { Velocity.Zero }
        }
    }
}

/**
 * 让页面列表（[WheelOverscrollState.listState]）在边界响应滚轮/触控板越界：
 * - Initial pass 且已处于越界：滚动容器会用 `isScrolling` 吞掉边界事件，这里最先接管继续拉伸或反向收回；
 * - Main pass 且未越界：子级（嵌套列表等）和列表自身先消费，没人处理说明已到边界，再接管起拉。
 */
internal fun Modifier.wheelOverscroll(state: WheelOverscrollState): Modifier =
    pointerInput(state) {
        wheelOverscrollEvents(state, PointerEventPass.Initial) { _, pointerDeltaY ->
            state.effect.isInProgress && pointerDeltaY != 0f
        }
    }.pointerInput(state) {
        wheelOverscrollEvents(state, PointerEventPass.Main) { _, pointerDeltaY ->
            pointerDeltaY != 0f && state.shouldIntercept(pointerDeltaY)
        }
    }

private suspend fun PointerInputScope.wheelOverscrollEvents(
    state: WheelOverscrollState,
    pass: PointerEventPass,
    shouldHandle: (PointerInputChange, Float) -> Boolean,
) {
    val wheelUnit = 1.dp.toPx()
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(pass)
            val change = event.verticalWheelChange() ?: continue
            // 与 Compose Web 的 JsConfig.calculateMouseWheelScroll 一致：滚轮像素增量乘一 dp 得到嵌套滚动空间的
            // 指针位移，负值表示向列表尾部滚动（内容上移）。
            val pointerDeltaY = -change.scrollDelta.y * wheelUnit
            if (!shouldHandle(change, pointerDeltaY)) continue
            change.consume()
            state.onWheel(pointerDeltaY)
        }
    }
}

/** 只挑未被处理、纵向主导的滚轮事件（横向或斜向由 pager/横向滚动容器负责）。 */
private fun PointerEvent.verticalWheelChange(): PointerInputChange? {
    if (type != PointerEventType.Scroll) return null
    val change = changes.firstOrNull() ?: return null
    if (change.isConsumed) return null
    val scrollDelta = change.scrollDelta
    if (scrollDelta.y == 0f || abs(scrollDelta.x) > abs(scrollDelta.y)) return null
    return change
}
