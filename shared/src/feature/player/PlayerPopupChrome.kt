package com.tutupai.newnana.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.tutupai.newnana.ui.UiSpacing
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.MusicNote
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private val HandleTouchWidth = 44.dp
private val HandleTouchHeight = 14.dp
private val HandleBarWidth = 28.dp
private val HandleBarHeight = 3.dp
private val HandleBarCorner = 2.dp
private val HandleTopMini = 4.dp
private val HandleTopExpanded = 6.dp
private const val HANDLE_BAR_ALPHA = 0.32f
private const val COVER_SCRIM_ALPHA = 0.12f
private val CoverIconSizeCollapsed = 24.dp
private val CoverIconSizeExpanded = 48.dp
private const val COVER_EXPAND_THRESHOLD = PLAYER_POPUP_EXPANDED_THRESHOLD

/** mini 态面板空白按压浅染，随圆角裁剪，展开态失效不拦截。 */
@Composable
internal fun PlayerPopupPressLayer(
    corner: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val pressInteraction = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .squircleClip(corner)
                .clickable(
                    interactionSource = pressInteraction,
                    indication = null,
                    enabled = enabled,
                    onClickLabel = "展开播放器",
                    role = Role.Button,
                ) { onClick() },
    )
}

/** 顶部小横条，点击在 mini 与展开之间切换。 */
@Composable
internal fun BoxScope.PlayerPopupHandle(
    p: Float,
    hasContent: Boolean,
    onToggle: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier =
            Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, lerp(HandleTopMini, HandleTopExpanded, p).roundToPx()) }
                .size(width = HandleTouchWidth, height = HandleTouchHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = hasContent,
                    onClickLabel = "展开或收起播放器",
                    role = Role.Button,
                ) { onToggle() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .width(HandleBarWidth)
                    .height(HandleBarHeight)
                    .squircleBackground(
                        color = colors.onSurfaceVariantSummary.copy(alpha = HANDLE_BAR_ALPHA),
                        cornerRadius = HandleBarCorner,
                    ),
        )
    }
}

/** 封面圆角卡，mini 态点击展开。 */
@Composable
internal fun PlayerPopupCover(
    coverLeft: Dp,
    coverTop: Dp,
    coverSize: Dp,
    coverCorner: Dp,
    p: Float,
    hasContent: Boolean,
    onExpand: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Card(
        onClick = if (p < COVER_EXPAND_THRESHOLD && hasContent) onExpand else null,
        modifier = Modifier.offset(x = coverLeft, y = coverTop).size(coverSize),
        cornerRadius = coverCorner,
        insideMargin = PaddingValues(UiSpacing.None),
        colors =
            CardDefaults.defaultColors(
                color = colors.primary.copy(alpha = COVER_SCRIM_ALPHA),
                contentColor = colors.primary,
            ),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
    ) {
        Box(Modifier.size(coverSize), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = MiuixIcons.Symbol.MusicNote.toImageVector(),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(lerp(CoverIconSizeCollapsed, CoverIconSizeExpanded, p)),
            )
        }
    }
}
