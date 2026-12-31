package com.tutupai.newnana.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.AudioLibraryCatalog
import com.tutupai.newnana.data.IMPORTED_PATH_PREFIX
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.data.TrackSource
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.util.formatTime
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToLong

private const val MIN_DURATION_MILLIS = 1000L
private const val FALLBACK_LIBRARY_LABEL = "内置音频 · 离线可播"
private const val FULL_ALPHA = 1f
private val DefaultTouchHeight = 26.dp
private val ExpandedSliderHeight = 14.dp
private val TimeLabelWidth = 32.dp
private val TimeLabelSpacing = UiSpacing.Sm

/** 曲库来源文案：按音轨真实归属取已注册音频库（娜娜 / 开心姐 / 三梦等）的标题，本机导入单独标注。 */
internal fun trackLibraryLabel(
    track: Track?,
    errorText: String? = null,
): String =
    when {
        errorText != null -> "请返回列表重新选择"
        track == null -> FALLBACK_LIBRARY_LABEL
        track.source == TrackSource.Imported || track.path.startsWith(IMPORTED_PATH_PREFIX) -> "本机导入音频"
        else -> AudioLibraryCatalog.sourceLabelOf(track) ?: FALLBACK_LIBRARY_LABEL
    }

/**
 * 统一的 Miuix 线性 Slider + 左右时间标签（前后各留相同间距，mini 与大播放器共用）。
 * positionMs / durationMs 支持外部传入缓存值，保证播放器退场淡出时进度与时间不提前清空闪烁。
 */
@Composable
internal fun PlaybackProgress(
    controller: PlayerController,
    modifier: Modifier = Modifier,
    touchHeight: Dp = DefaultTouchHeight,
    sliderHeight: Dp = ExpandedSliderHeight,
    timeLabelWidth: Dp = TimeLabelWidth,
    timeLabelAlpha: Float = FULL_ALPHA,
    timeLabelSpacing: Dp = TimeLabelSpacing,
    positionMs: Long = controller.positionMs,
    durationMs: Long = controller.durationMs,
) {
    val maxPos = durationMs.coerceAtLeast(MIN_DURATION_MILLIS)
    // 拖动期间只更新本地位置、松手才 seek，避免每帧拖动都触发一次播放器定位。
    var dragPos by remember(controller.currentTrack?.path) { mutableStateOf<Float?>(null) }

    val target = positionMs.coerceIn(0L, maxPos)
    val position = (dragPos ?: target.toFloat()).coerceIn(0f, maxPos.toFloat())

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.width(timeLabelWidth).clipToBounds(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = formatTime(position.roundToLong()),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = timeLabelAlpha),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
        if (timeLabelSpacing > UiSpacing.None) Spacer(Modifier.width(timeLabelSpacing))

        Box(
            modifier = Modifier.weight(1f).fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Slider(
                value = position / maxPos.toFloat(),
                onValueChange = { fraction ->
                    dragPos = (fraction * maxPos).roundToLong().toFloat()
                },
                onValueChangeFinished = {
                    dragPos?.let { dragged -> controller.seekTo(dragged.roundToLong()) }
                    dragPos = null
                },
                modifier = Modifier.fillMaxWidth().height(touchHeight),
                height = sliderHeight,
            )
        }

        if (timeLabelSpacing > UiSpacing.None) Spacer(Modifier.width(timeLabelSpacing))
        Box(
            modifier = Modifier.width(timeLabelWidth).clipToBounds(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = formatTime(maxPos),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = timeLabelAlpha),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}
