package com.tutupai.newnana.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.player.PlayerController
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.PauseFill
import top.yukonga.miuix.kmp.icon.symbol.PlayFill
import top.yukonga.miuix.kmp.icon.symbol.Stop
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.text.lerp as lerpTextStyle

private val TitleRowHeight = 26.dp
private val SubtitleRowHeight = 20.dp
private val ProgressTimeLabelWidth = 32.dp
private val ProgressTimeLabelSpacing = 7.dp
private val ProgressSliderMiniHeight = 4.dp
private val ProgressSliderExpandedHeight = 14.dp
private val CollapseIconSize = 20.dp
private const val COLLAPSE_ENABLED_ALPHA = 0.65f
private const val COLLAPSE_ICON_ROTATION_DEGREES = -90f
private const val PROGRESS_LABEL_FULL_ALPHA = 1f

/** 曲名：固定行框高，中心垂直对齐 titleCenterY，字号变化时基线不跳。 */
@Composable
internal fun PlayerPopupTitle(
    title: String,
    contentLeft: Dp,
    titleCenterY: Dp,
    contentWidth: Dp,
    p: Float,
    hasContent: Boolean,
    onExpand: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier =
            Modifier
                .offset(x = contentLeft, y = titleCenterY - TitleRowHeight / 2)
                .width(contentWidth)
                .height(TitleRowHeight)
                .clipToBounds(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = title,
            style = lerpTextStyle(MiuixTheme.textStyles.body1, MiuixTheme.textStyles.title4, p),
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = p < PLAYER_POPUP_EXPANDED_THRESHOLD && hasContent,
                        onClickLabel = "展开播放器",
                        role = Role.Button,
                    ) { onExpand() },
        )
    }
}

/** 进度条 + 左右当前/总时长，局部订阅播放进度并缓存退场帧，避免 250ms 轮询带动外层玻璃面板重组。 */
@Composable
internal fun PlayerPopupProgressRow(
    controller: PlayerController,
    contentLeft: Dp,
    progressCenterY: Dp,
    contentWidth: Dp,
    touchHeight: Dp,
    p: Float,
) {
    val cachedPositionMs = remember { mutableLongStateOf(controller.positionMs) }
    val cachedDurationMs = remember { mutableLongStateOf(controller.durationMs) }
    val liveTrack = controller.currentTrack
    val livePositionMs = controller.positionMs
    val liveDurationMs = controller.durationMs
    SideEffect {
        if (liveTrack != null && liveDurationMs > 0L) {
            cachedPositionMs.longValue = livePositionMs
            cachedDurationMs.longValue = liveDurationMs
        }
    }
    Box(
        modifier =
            Modifier
                .offset(x = contentLeft, y = progressCenterY - touchHeight / 2)
                .width(contentWidth)
                .height(touchHeight),
        contentAlignment = Alignment.Center,
    ) {
        PlaybackProgress(
            controller = controller,
            modifier = Modifier.fillMaxWidth().height(touchHeight),
            touchHeight = touchHeight,
            sliderHeight = lerp(ProgressSliderMiniHeight, ProgressSliderExpandedHeight, p),
            timeLabelWidth = ProgressTimeLabelWidth,
            timeLabelAlpha = PROGRESS_LABEL_FULL_ALPHA,
            timeLabelSpacing = ProgressTimeLabelSpacing,
            positionMs = if (liveTrack != null && liveDurationMs > 0L) livePositionMs else cachedPositionMs.longValue,
            durationMs = if (liveTrack != null && liveDurationMs > 0L) liveDurationMs else cachedDurationMs.longValue,
        )
    }
}

/** 来源副标题：常驻组合，随进度行下移平滑淡入，无阈值卸载跳变。 */
@Composable
internal fun PlayerPopupSubtitle(
    source: String,
    contentLeft: Dp,
    subtitleCenterY: Dp,
    contentWidth: Dp,
    subtitleAlpha: Float,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier =
            Modifier
                .offset(x = contentLeft, y = subtitleCenterY - SubtitleRowHeight / 2)
                .width(contentWidth)
                .height(SubtitleRowHeight)
                .graphicsLayer { alpha = subtitleAlpha }
                .clipToBounds(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = source,
            style = MiuixTheme.textStyles.footnote1,
            color = colors.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 展开态左侧收起圆钮，与主播放/停止同尺寸。 */
@Composable
internal fun PlayerPopupCollapseButton(
    collapseCenterX: Dp,
    btnCenterY: Dp,
    collapseSize: Dp,
    collapseAlpha: Float,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    IconButton(
        onClick = onClick,
        enabled = collapseAlpha > COLLAPSE_ENABLED_ALPHA,
        modifier =
            Modifier
                .offset {
                    IntOffset(
                        (collapseCenterX - collapseSize / 2).roundToPx(),
                        (btnCenterY - collapseSize / 2).roundToPx(),
                    )
                }.size(collapseSize)
                .graphicsLayer { alpha = collapseAlpha },
        backgroundColor = colors.secondaryVariant,
        cornerRadius = collapseSize / 2,
        minWidth = collapseSize,
        minHeight = collapseSize,
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
            contentDescription = "收起播放器",
            tint = colors.onSecondaryVariant,
            modifier =
                Modifier
                    .size(CollapseIconSize)
                    .graphicsLayer { rotationZ = COLLAPSE_ICON_ROTATION_DEGREES },
        )
    }
}

/** 主播放/暂停圆钮，容器与停止钮同为 actionButtonSize。 */
@Composable
internal fun PlayerPopupPlayButton(
    activeTrack: Track?,
    controller: PlayerController,
    playCenterX: Dp,
    btnCenterY: Dp,
    actionButtonSize: Dp,
    playIconSize: Dp,
) {
    val colors = MiuixTheme.colorScheme
    IconButton(
        onClick = {
            if (activeTrack != null) controller.toggle(activeTrack)
        },
        modifier =
            Modifier
                .offset {
                    IntOffset(
                        (playCenterX - actionButtonSize / 2).roundToPx(),
                        (btnCenterY - actionButtonSize / 2).roundToPx(),
                    )
                }.size(actionButtonSize),
        backgroundColor = colors.primary,
        cornerRadius = actionButtonSize / 2,
        minWidth = actionButtonSize,
        minHeight = actionButtonSize,
    ) {
        Icon(
            imageVector =
                if (controller.isPlaying) {
                    MiuixIcons.Symbol.PauseFill.toImageVector()
                } else {
                    MiuixIcons.Symbol.PlayFill.toImageVector()
                },
            contentDescription = if (controller.isPlaying) "暂停" else "播放",
            tint = colors.onPrimary,
            modifier = Modifier.size(playIconSize),
        )
    }
}

/** 停止圆钮：容器尺寸与主播放/暂停完全一致，Stop 图标尺寸补偿内留白后视觉等宽。 */
@Composable
internal fun PlayerPopupStopButton(
    stopCenterX: Dp,
    btnCenterY: Dp,
    actionButtonSize: Dp,
    stopIconSize: Dp,
    onStop: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    IconButton(
        onClick = onStop,
        modifier =
            Modifier
                .offset {
                    IntOffset(
                        (stopCenterX - actionButtonSize / 2).roundToPx(),
                        (btnCenterY - actionButtonSize / 2).roundToPx(),
                    )
                }.size(actionButtonSize),
        backgroundColor = colors.secondaryVariant,
        cornerRadius = actionButtonSize / 2,
        minWidth = actionButtonSize,
        minHeight = actionButtonSize,
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Stop.toImageVector(),
            contentDescription = "停止播放",
            tint = colors.onSecondaryVariant,
            modifier = Modifier.size(stopIconSize),
        )
    }
}
