package com.tutupai.newnana.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring

/** 打开播放器面板（从任意页面把 mini 条展开为完整面板）的跨页面入口。 */
val LocalOpenPlayerSheet = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * 播放器面板展开进度状态机：只持有 0..1 的连续进度与官方弹簧参数，
 * 不依赖具体 UI；手势事件由 Host 通过 Channel 顺序驱动，避免 snapTo 丢帧。
 */
@Stable
class PlayerPopupState internal constructor(
    val expansion: Animatable<Float, AnimationVector1D>,
    private val scope: CoroutineScope,
) {
    val expandedFraction: Float get() = expansion.value

    /** 面板当前是否处于展开态；拖拽与预测性返回手势期间保持起始状态，松手后再落定。 */
    var isExpanded by mutableStateOf(false)
        internal set

    fun expand(velocity: Float = 0f) {
        isExpanded = true
        scope.launch { expansion.animateTo(1f, ExpandSpring, initialVelocity = velocity) }
    }

    fun collapse(velocity: Float = 0f) {
        isExpanded = false
        scope.launch { expansion.animateTo(0f, CollapseSpring, initialVelocity = velocity) }
    }

    fun toggle() {
        if (isExpanded) collapse() else expand()
    }

    /** 预测性返回拖动中把面板收缩进度映射到 system back 的 0..1 progress。 */
    fun previewCollapse(progress: Float) {
        scope.launch { expansion.snapTo((1f - progress).coerceIn(0f, 1f)) }
    }
}

internal val ExpandSpring = folmeSpring<Float>(damping = 0.95f, response = 0.34f)
internal val CollapseSpring = folmeSpring<Float>(damping = 0.96f, response = 0.32f)

@Composable
fun rememberPlayerPopupState(): PlayerPopupState {
    val scope = rememberCoroutineScope()
    val expansion = remember { Animatable(0f) }
    return remember(scope) { PlayerPopupState(expansion, scope) }
}
