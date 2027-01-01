package com.tutupai.newnana.feature.player

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.tutupai.newnana.ui.PlayerDockSpec

internal const val PLAYER_POPUP_EXPANDED_THRESHOLD = 0.5f
private const val STOP_ICON_SCALE = 1.07f
private const val MILLIS_PER_SECOND = 1000f

/** 播放弹窗 mini / expanded 两端的几何校准值。 */
private object PopupGeometry {
    val CoverInsetMini = (PlayerDockSpec.Height - PlayerDockSpec.MiniCoverSize) / 2
    val CoverInsetExpanded = 18.dp
    val ContentGapMini = 12.dp
    val ContentGapExpanded = 16.dp
    const val MOVE_X_START = 0.34f
    const val MOVE_X_SPAN = 0.66f
    const val SUBTITLE_START = 0.62f
    const val SUBTITLE_SPAN = 0.32f
    val RightReserveMini = 114.dp
    val RightReserveExpanded = 18.dp
    const val RIGHT_RESERVE_START = 0.36f
    const val RIGHT_RESERVE_SPAN = 0.56f
    val MinContentWidth = 40.dp
    val TitleBottomMini = 41.dp
    val TitleBottomExpanded = 198.dp
    val TouchHeightMini = 24.dp
    val TouchHeightExpanded = 26.dp
    val ProgressBottomMini = 18.dp
    val ProgressBottomExpanded = 156.dp
    val SubtitleGapMini = 22.dp
    val SubtitleGapExpanded = 30.dp
    val ActionButtonSizeMini = 40.dp
    val ActionButtonSizeExpanded = 56.dp
    val ButtonBottomMini = 32.dp
    val ButtonBottomExpanded = 42.dp
    val PlayRightInsetMini = 78.dp
    val ButtonSpacingMini = 48.dp
    val ButtonSpacingExpanded = 86.dp
    val PlayIconSizeMini = 19.dp
    val PlayIconSizeExpanded = 26.dp
}

/** 面板展开进度 p（0 = mini，1 = 展开）对应各元素的几何尺寸。 */
internal data class PlayerPopupMetrics(
    val panelWidth: Dp,
    val panelHeight: Dp,
    val corner: Dp,
    val coverSize: Dp,
    val coverLeft: Dp,
    val coverTop: Dp,
    val coverCorner: Dp,
    val contentLeft: Dp,
    val contentWidth: Dp,
    val titleCenterY: Dp,
    val touchHeight: Dp,
    val progressCenterY: Dp,
    val subtitleCenterY: Dp,
    val subtitleAlpha: Float,
    val actionButtonSize: Dp,
    val btnCenterY: Dp,
    val playCenterX: Dp,
    val stopCenterX: Dp,
    val collapseCenterX: Dp,
    val collapseAlpha: Float,
    val collapseSize: Dp,
    val playIconSize: Dp,
    val stopIconSize: Dp,
)

/**
 * 面板几何连续插值：垂直位置以固定底边为锚点（fromBottom），mini 的播放/停止钮几乎原地不动，
 * 面板向上生长；分阶段曲线让面板与进度行先升降，越过按钮上方后按钮再水平归位。
 */
internal fun playerPopupMetrics(
    panelWidth: Dp,
    panelHeight: Dp,
    p: Float,
): PlayerPopupMetrics {
    val corner = lerp(PlayerDockSpec.Corner, PlayerDockSpec.ExpandedCorner, p)
    val coverSize = lerp(PlayerDockSpec.MiniCoverSize, PlayerDockSpec.ExpandedCoverSize, p)
    val coverLeft = lerp(PopupGeometry.CoverInsetMini, PopupGeometry.CoverInsetExpanded, p)
    val coverTop = coverLeft
    // 严格满足同心圆角公式 R_inner = R_outer - inset：收起 22-10=12dp、展开 32-18=14dp，动画全程零偏差。
    val coverCorner = (corner - coverLeft).coerceAtLeast(0.dp)
    val contentLeft =
        coverLeft + coverSize + lerp(PopupGeometry.ContentGapMini, PopupGeometry.ContentGapExpanded, p)

    val tMoveX = smoothCurve((p - PopupGeometry.MOVE_X_START) / PopupGeometry.MOVE_X_SPAN)
    val tSub = smoothCurve((p - PopupGeometry.SUBTITLE_START) / PopupGeometry.SUBTITLE_SPAN)
    val subtitleAlpha = tSub

    val rightReserveProgress =
        smoothCurve((p - PopupGeometry.RIGHT_RESERVE_START) / PopupGeometry.RIGHT_RESERVE_SPAN)
    val rightReserve =
        lerp(PopupGeometry.RightReserveMini, PopupGeometry.RightReserveExpanded, rightReserveProgress)
    val contentWidth = (panelWidth - contentLeft - rightReserve).coerceAtLeast(PopupGeometry.MinContentWidth)

    val titleCenterY = panelHeight - lerp(PopupGeometry.TitleBottomMini, PopupGeometry.TitleBottomExpanded, p)
    val touchHeight = lerp(PopupGeometry.TouchHeightMini, PopupGeometry.TouchHeightExpanded, p)
    val progressCenterY = panelHeight - lerp(PopupGeometry.ProgressBottomMini, PopupGeometry.ProgressBottomExpanded, p)
    val subtitleCenterY = progressCenterY + lerp(PopupGeometry.SubtitleGapMini, PopupGeometry.SubtitleGapExpanded, tSub)

    // 主播放/暂停与停止圆钮尺寸严格统一，展开收起三钮同直径同排对称分布。
    val actionButtonSize = lerp(PopupGeometry.ActionButtonSizeMini, PopupGeometry.ActionButtonSizeExpanded, p)
    val btnCenterY = panelHeight - lerp(PopupGeometry.ButtonBottomMini, PopupGeometry.ButtonBottomExpanded, p)
    val playCenterX = lerp(panelWidth - PopupGeometry.PlayRightInsetMini, panelWidth / 2, tMoveX)
    val buttonSpacing = lerp(PopupGeometry.ButtonSpacingMini, PopupGeometry.ButtonSpacingExpanded, tMoveX)
    val stopCenterX = playCenterX + buttonSpacing
    val collapseCenterX = playCenterX - buttonSpacing
    val collapseAlpha = tSub
    val collapseSize = actionButtonSize

    // 图标视觉尺寸实测校准：PauseFill 竖条高 ≈ 0.684×IconBox，Stop 方块边长 ≈ 0.641×IconBox，
    // 故 stopIconSize = playIconSize × (0.684/0.641) ≈ 1.067，使方块边长与竖条高度逐帧相等。
    val playIconSize = lerp(PopupGeometry.PlayIconSizeMini, PopupGeometry.PlayIconSizeExpanded, p)
    val stopIconSize = playIconSize * STOP_ICON_SCALE

    return PlayerPopupMetrics(
        panelWidth = panelWidth,
        panelHeight = panelHeight,
        corner = corner,
        coverSize = coverSize,
        coverLeft = coverLeft,
        coverTop = coverTop,
        coverCorner = coverCorner,
        contentLeft = contentLeft,
        contentWidth = contentWidth,
        titleCenterY = titleCenterY,
        touchHeight = touchHeight,
        progressCenterY = progressCenterY,
        subtitleCenterY = subtitleCenterY,
        subtitleAlpha = subtitleAlpha,
        actionButtonSize = actionButtonSize,
        btnCenterY = btnCenterY,
        playCenterX = playCenterX,
        stopCenterX = stopCenterX,
        collapseCenterX = collapseCenterX,
        collapseAlpha = collapseAlpha,
        collapseSize = collapseSize,
        playIconSize = playIconSize,
        stopIconSize = stopIconSize,
    )
}

internal fun smoothCurve(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

internal fun computeVelocity(samples: List<Pair<Long, Float>>): Float {
    if (samples.size < 2) return 0f
    val first = samples.first()
    val last = samples.last()
    val dtMs = last.first - first.first
    if (dtMs <= 0L) return 0f
    return (last.second - first.second) / (dtMs.toFloat() / MILLIS_PER_SECOND)
}
