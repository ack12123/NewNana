package com.tutupai.newnana.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.ui.UiRadius
import com.tutupai.newnana.ui.UiSpacing
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private val GridWideBreakpoint = 680.dp
private val GridNarrowBreakpoint = 300.dp
private const val GRID_MAX_COLUMNS = 3
private const val GRID_DEFAULT_COLUMNS = 2
private const val GRID_SINGLE_COLUMN = 1
private val TrackCardInsideMargin = PaddingValues(horizontal = UiSpacing.MdPlus, vertical = UiSpacing.MdPlus)

/**
 * 曲目栅格：按可用宽度 3 / 2 / 1 列排布，行内等宽、尾行补空位保持列对齐；
 * 曲目列表与搜索结果共用同一套断点与列数规则。
 */
@Composable
internal fun TrackGrid(
    tracks: List<Track>,
    modifier: Modifier = Modifier,
    item: @Composable (track: Track, modifier: Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns =
            when {
                maxWidth >= GridWideBreakpoint -> GRID_MAX_COLUMNS
                maxWidth < GridNarrowBreakpoint -> GRID_SINGLE_COLUMN
                else -> GRID_DEFAULT_COLUMNS
            }
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(UiSpacing.Sm)) {
            tracks.chunked(columns).forEach { rowTracks ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiSpacing.Sm)) {
                    rowTracks.forEach { track ->
                        item(track, Modifier.weight(1f))
                    }
                    repeat(columns - rowTracks.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * 曲目卡片：每首音频一张独立的 Miuix Card；当前曲目用主题色高亮并在右侧显示播放/暂停波纹，
 * 其余保持中性底色、不放重复音符图标。
 */
@Composable
internal fun TrackTileCard(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = UiRadius.Large,
) {
    val colors = MiuixTheme.colorScheme
    val cardColors =
        if (isCurrent) {
            CardDefaults.defaultColors(color = colors.tertiaryContainer, contentColor = colors.primary)
        } else {
            CardDefaults.defaultColors()
        }
    Card(
        onClick = onClick,
        modifier = modifier.handCursor(),
        cornerRadius = cornerRadius,
        insideMargin = TrackCardInsideMargin,
        colors = cardColors,
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = track.name,
                style = if (isCurrent) MiuixTheme.textStyles.subtitle else MiuixTheme.textStyles.body2,
                color = if (isCurrent) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isCurrent) {
                Spacer(Modifier.width(UiSpacing.Sm))
                PlayingWaveIndicator(isPlaying = isPlaying)
            }
        }
    }
}
