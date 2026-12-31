package com.tutupai.newnana.navigation

import androidx.compose.runtime.withFrameNanos
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val NANOS_PER_MILLI = 1_000_000f
private const val RAMP_MILLIS = 360f
private const val MAX_PROGRESS = 0.92f
private const val MAX_FRAME_STEP_MILLIS = 48f
private const val TOUCH_TRAVEL_UNITS = 160f
private const val PROGRESS_EPSILON = 0.0005f

/**
 * 部分 OEM 把系统返回手势的 progress 与触摸坐标冻结在起点，并且只在起手时回调几次冻结的
 * progressed 事件，之后直到 completed/cancelled 都不再更新。Miuix 官方驱动是 progress
 * 1:1 线性跟手，这里在冻结时按手势时间合成同样线性的进度，一路推进到贴近
 * Miuix `MAX_FINGER_PROGRESS` 的位置，不再使用会卡在半程的固定上限。
 */
internal class PredictiveBackPreview(
    private val input: DirectNavigationEventInput,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null
    var isActive: Boolean = false
        private set

    fun start(
        startEvent: NavigationEvent,
        baseProgress: Float,
        initialElapsedMillis: Float,
    ) {
        if (isActive) return
        isActive = true
        val progressClock = FrozenBackProgress().apply { seed(initialElapsedMillis) }
        val edge = startEvent.swipeEdge
        val baseTouchX = startEvent.touchX
        val touchY = startEvent.touchY
        val initialProgress = baseProgress.coerceIn(0f, MAX_PROGRESS)
        job =
            scope.launch {
                var publishedProgress = initialProgress
                while (true) {
                    val frameNanos = withFrameNanos { it }
                    val deltaProgress = progressClock.advance(frameNanos)
                    val progress = (initialProgress + deltaProgress).coerceAtMost(MAX_PROGRESS)
                    if (progress > publishedProgress + PROGRESS_EPSILON) {
                        publishedProgress = progress
                        input.backProgressed(
                            NavigationEvent(
                                edge,
                                progress,
                                baseTouchX + progress * TOUCH_TRAVEL_UNITS,
                                touchY,
                                frameNanos / NANOS_PER_MILLI.toLong(),
                            ),
                        )
                    }
                    if (progress >= MAX_PROGRESS - PROGRESS_EPSILON) break
                }
            }
    }

    fun cancel() {
        isActive = false
        job?.cancel()
        job = null
    }
}

/** 合成进度的纯帧时间状态机；只依赖 Compose 帧时间，可跨平台单测。 */
internal class FrozenBackProgress {
    private var activeMillis: Float = 0f
    private var lastFrameNanos: Long = -1L

    fun seed(initialMillis: Float) {
        activeMillis = initialMillis.coerceIn(0f, RAMP_MILLIS)
    }

    fun advance(frameNanos: Long): Float {
        if (lastFrameNanos >= 0L) {
            val frameDeltaMillis =
                ((frameNanos - lastFrameNanos) / NANOS_PER_MILLI)
                    .coerceIn(0f, MAX_FRAME_STEP_MILLIS)
            activeMillis = (activeMillis + frameDeltaMillis).coerceAtMost(RAMP_MILLIS)
        }
        lastFrameNanos = frameNanos
        return MAX_PROGRESS * (activeMillis / RAMP_MILLIS)
    }
}
