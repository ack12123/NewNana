package com.tutupai.newnana.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign

private const val WHEEL_SETTLE_IDLE_MS = 110L
private const val MOMENTUM_TAIL_THRESHOLD_DP = 1.6f
private const val MOMENTUM_DECAY_RATIO = 0.88f
private const val EDGE_HEIGHT_OFFSET_EPSILON = -0.5f
private const val MIN_ACTIVE_STRETCH_PX = 0.5f
private const val SPRING_DAMPING = 1.0f
private const val SPRING_RESPONSE = 0.34f
private val MinDampingRange = 180.dp
private val MaxDampingRange = 300.dp

/**
 * 与 Miuix 官方 `SpringMath.obtainDampingDistance` 相同的三次阻尼曲线：`f(x) = (x - x^2 + x^3/3) * range`。
 * 起手斜率为 1（跟手无死区），越拉阻力越柔和，最大偏移平滑收敛到 `range / 3`。
 */
internal fun cubicRubberBand(
    rawPx: Float,
    rangePx: Float,
): Float {
    if (rawPx == 0f || rangePx <= 0f) return 0f
    val x = min(abs(rawPx) / rangePx, 1f).toDouble()
    val factor = x - x.pow(2.0) + (x.pow(3.0) / 3.0)
    return (factor * rangePx).toFloat() * sign(rawPx)
}

/**
 * 滚轮 / 触控板边界橡皮筋回弹：
 * - 在 `Final` pass 观察滚动，不消费或打断 Compose 原生滚动与顶栏折叠；
 * - 复用 Miuix 三次阻尼曲线与临界阻尼弹簧，同步写入 `behavior.state.overscrollOffset` 让大标题跟随拉伸；
 * - 反向滑动时平滑退回而不是一帧跳零，并过滤触控板松手后的微小惯性拖尾，避免挂在边界或二次抖动。
 */
@Composable
internal fun Modifier.wheelEdgeBounce(
    list: LazyListState,
    behavior: ScrollBehavior,
): Modifier {
    val stretch = remember(list) { mutableFloatStateOf(0f) }
    return graphicsLayer { translationY = stretch.floatValue }
        .pointerInput(list, behavior.state) {
            val minRange = MinDampingRange.toPx()
            val maxRange = MaxDampingRange.toPx()
            val tailThresholdPx = MOMENTUM_TAIL_THRESHOLD_DP * density
            var rawAccumulation = 0f
            var lastAbsDeltaPx = 0f
            var peakReached = false

            fun applyOffset(value: Float) {
                stretch.floatValue = value
                behavior.state.overscrollOffset = value
            }

            try {
                coroutineScope {
                    var release: Job? = null

                    fun startSpringSettle(delayMillis: Long) {
                        release?.cancel()
                        release =
                            launch {
                                if (delayMillis > 0L) delay(delayMillis)
                                val start = stretch.floatValue
                                if (abs(start) <= MIN_ACTIVE_STRETCH_PX) {
                                    rawAccumulation = 0f
                                    peakReached = false
                                    applyOffset(0f)
                                    return@launch
                                }
                                animate(
                                    initialValue = start,
                                    targetValue = 0f,
                                    animationSpec = folmeSpring(damping = SPRING_DAMPING, response = SPRING_RESPONSE),
                                ) { value, _ ->
                                    applyOffset(value)
                                }
                                rawAccumulation = 0f
                                peakReached = false
                                applyOffset(0f)
                            }
                    }

                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            if (event.type == PointerEventType.Press || event.type == PointerEventType.PanEnd) {
                                if (abs(stretch.floatValue) > MIN_ACTIVE_STRETCH_PX) {
                                    startSpringSettle(delayMillis = 0L)
                                }
                                continue
                            }
                            if (event.type != PointerEventType.Scroll) continue

                            val delta = event.changes.firstOrNull()?.scrollDelta ?: continue
                            if (abs(delta.y) <= abs(delta.x)) continue

                            // Compose Web 传入 CSS px（负值代表向上滚/内容下移），乘以 density 换算物理 px。
                            val deltaPx = -delta.y * density
                            val absDeltaPx = abs(deltaPx)
                            val rangePx = (size.height * 0.42f).coerceIn(minRange, maxRange)
                            val current = stretch.floatValue

                            // 已拉伸状态下若用户输入反向，平滑退回拉伸量或立即启动回弹，绝不瞬移清零。
                            if (abs(current) > MIN_ACTIVE_STRETCH_PX && sign(deltaPx) != sign(current)) {
                                rawAccumulation += deltaPx
                                if (sign(rawAccumulation) != sign(current) || abs(rawAccumulation) <= MIN_ACTIVE_STRETCH_PX) {
                                    rawAccumulation = 0f
                                    peakReached = false
                                    startSpringSettle(delayMillis = 0L)
                                } else {
                                    release?.cancel()
                                    applyOffset(cubicRubberBand(rawAccumulation, rangePx))
                                    startSpringSettle(delayMillis = WHEEL_SETTLE_IDLE_MS)
                                }
                                lastAbsDeltaPx = absDeltaPx
                                continue
                            }

                            val atEdge =
                                if (deltaPx > 0f) {
                                    !list.canScrollBackward && behavior.state.heightOffset >= EDGE_HEIGHT_OFFSET_EPSILON
                                } else {
                                    !list.canScrollForward
                                }
                            if (!atEdge) {
                                if (abs(current) > MIN_ACTIVE_STRETCH_PX) {
                                    rawAccumulation = 0f
                                    peakReached = false
                                    startSpringSettle(delayMillis = 0L)
                                }
                                lastAbsDeltaPx = absDeltaPx
                                continue
                            }

                            // 识别触控板松手后的微小衰减惯性尾：已在拉伸态且增量持续衰减到阈值以下时，让弹簧自然收回不再反复打断。
                            val isDecayingTail =
                                abs(current) > MIN_ACTIVE_STRETCH_PX &&
                                    peakReached &&
                                    absDeltaPx < tailThresholdPx &&
                                    absDeltaPx <= lastAbsDeltaPx * MOMENTUM_DECAY_RATIO
                            if (isDecayingTail) {
                                lastAbsDeltaPx = absDeltaPx
                                if (release?.isActive != true) {
                                    startSpringSettle(delayMillis = 0L)
                                }
                                continue
                            }

                            if (absDeltaPx >= lastAbsDeltaPx) {
                                peakReached = false
                            } else if (abs(current) > MIN_ACTIVE_STRETCH_PX) {
                                peakReached = true
                            }
                            lastAbsDeltaPx = absDeltaPx

                            release?.cancel()
                            rawAccumulation = (rawAccumulation + deltaPx).coerceIn(-rangePx, rangePx)
                            applyOffset(cubicRubberBand(rawAccumulation, rangePx))
                            startSpringSettle(delayMillis = WHEEL_SETTLE_IDLE_MS)
                        }
                    }
                }
            } finally {
                applyOffset(0f)
            }
        }
}
