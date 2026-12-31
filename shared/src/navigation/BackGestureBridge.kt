package com.tutupai.newnana.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 把系统返回事件转接到页面内部的 Miuix 预测性返回处理器。
 *
 * 正常情况下原样转发原始事件，由 Miuix 官方的 NavPredictiveBackDriver 按 progress 1:1 驱动；
 * 当检测到 OEM 冻结 progress/touchX/touchY 时，改由 [PredictiveBackPreview] 合成连续的
 * 线性预览进度。页面根栈底且播放器未展开时禁用外层处理器，首页仍交给系统返回桌面。
 */
@Composable
internal fun BackGestureBridge(
    enabled: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val outerOwner = LocalNavigationEventDispatcherOwner.current
    if (outerOwner == null) {
        content()
        return
    }
    val outerDispatcher = outerOwner.navigationEventDispatcher
    val childDispatcher = remember(outerDispatcher) { NavigationEventDispatcher() }
    val input = remember(childDispatcher) { DirectNavigationEventInput() }
    val scope = rememberCoroutineScope()
    val state = remember(input, scope) { BackGestureBridgeState(input, scope) }
    val handler = remember(state) { BackGestureForwardingHandler(state) }

    DisposableEffect(outerDispatcher, childDispatcher, input, handler) {
        outerDispatcher.addHandler(handler)
        childDispatcher.addInput(input)
        onDispose {
            handler.remove()
            childDispatcher.removeInput(input)
            childDispatcher.dispose()
        }
    }

    val childOwner = remember(childDispatcher) { ChildNavigationEventDispatcherOwner(childDispatcher) }
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides childOwner) {
        content()
        BackGestureEnabledBinding(enabled, handler, state)
    }
}

@Composable
private fun BackGestureEnabledBinding(
    enabled: () -> Boolean,
    handler: BackGestureForwardingHandler,
    state: BackGestureBridgeState,
) {
    val isEnabled = enabled()
    SideEffect {
        if (!isEnabled) state.reset()
        if (handler.isBackEnabled != isEnabled) handler.isBackEnabled = isEnabled
    }
}

private class ChildNavigationEventDispatcherOwner(
    override val navigationEventDispatcher: NavigationEventDispatcher,
) : NavigationEventDispatcherOwner

private class BackGestureForwardingHandler(
    private val state: BackGestureBridgeState,
) : NavigationEventHandler<NavigationEventInfo>(
        initialInfo = NavigationEventInfo.None,
        isBackEnabled = false,
        isForwardEnabled = false,
    ) {
    override fun onBackStarted(event: NavigationEvent) = state.onStarted(event)

    override fun onBackProgressed(event: NavigationEvent) = state.onProgressed(event)

    override fun onBackCompleted() = state.onCompleted()

    override fun onBackCancelled() = state.onCancelled()
}

private class BackGestureBridgeState(
    private val input: DirectNavigationEventInput,
    private val scope: CoroutineScope,
) {
    private val preview = PredictiveBackPreview(input, scope)
    private var session = 0
    private var activeStart: NavigationEvent? = null
    private var pendingJob: Job? = null
    private var frozenProgressCount = 0
    private var hadRealProgress = false
    private var lastProgress = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    fun onStarted(event: NavigationEvent) {
        clearGesture()
        val currentSession = session
        activeStart = event
        rememberSystemEvent(event)
        input.backStarted(event)
        pendingJob =
            scope.launch {
                delay(FALLBACK_DELAY_MILLIS)
                if (session == currentSession && activeStart != null && !preview.isActive) {
                    preview.start(
                        startEvent = event,
                        baseProgress = lastProgress,
                        initialElapsedMillis = FALLBACK_DELAY_MILLIS.toFloat(),
                    )
                }
            }
    }

    fun onProgressed(event: NavigationEvent) {
        val start = activeStart ?: return
        val realMotion = hasRealMotion(event)
        if (preview.isActive) {
            if (realMotion) {
                preview.cancel()
                frozenProgressCount = 0
                forwardRealEvent(event)
            }
            return
        }
        if (realMotion) {
            cancelPending()
            frozenProgressCount = 0
            forwardRealEvent(event)
            return
        }
        frozenProgressCount++
        if (frozenProgressCount >= FROZEN_PROGRESS_THRESHOLD) {
            cancelPending()
            val initialElapsed =
                if (hadRealProgress) 0f else frameElapsedMillis(start, event)
            preview.start(
                startEvent = start,
                baseProgress = lastProgress,
                initialElapsedMillis = initialElapsed,
            )
        }
    }

    fun onCompleted() {
        clearGesture()
        input.backCompleted()
    }

    fun onCancelled() {
        val hadGesture = activeStart != null
        clearGesture()
        if (hadGesture) input.backCancelled()
    }

    fun reset() {
        val hadGesture = activeStart != null
        clearGesture()
        if (hadGesture) input.backCancelled()
    }

    private fun forwardRealEvent(event: NavigationEvent) {
        rememberSystemEvent(event)
        hadRealProgress = true
        input.backProgressed(event)
    }

    private fun clearGesture() {
        session++
        activeStart = null
        frozenProgressCount = 0
        hadRealProgress = false
        lastProgress = 0f
        lastTouchX = 0f
        lastTouchY = 0f
        cancelPending()
        preview.cancel()
    }

    private fun cancelPending() {
        pendingJob?.cancel()
        pendingJob = null
    }

    private fun rememberSystemEvent(event: NavigationEvent) {
        lastProgress = event.progress
        lastTouchX = event.touchX
        lastTouchY = event.touchY
    }

    private fun hasRealMotion(event: NavigationEvent): Boolean =
        abs(event.progress - lastProgress) > PROGRESS_EPSILON ||
            abs(event.touchX - lastTouchX) > TOUCH_EPSILON ||
            abs(event.touchY - lastTouchY) > TOUCH_EPSILON

    private fun frameElapsedMillis(
        start: NavigationEvent,
        event: NavigationEvent,
    ): Float {
        val startMillis = start.frameTimeMillis
        val eventMillis = event.frameTimeMillis
        if (startMillis <= 0L || eventMillis <= startMillis) return 0f
        return (eventMillis - startMillis).toFloat().coerceAtMost(MAX_CATCH_UP_MILLIS)
    }

    private companion object {
        const val FALLBACK_DELAY_MILLIS = 64L
        const val FROZEN_PROGRESS_THRESHOLD = 2
        const val PROGRESS_EPSILON = 0.0005f
        const val TOUCH_EPSILON = 0.5f
        const val MAX_CATCH_UP_MILLIS = 96f
    }
}
