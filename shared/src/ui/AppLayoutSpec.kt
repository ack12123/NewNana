package com.tutupai.newnana.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 应用级布局尺寸与动效 token：底部遮挡统一由实测高度推导，不再按页面写死锚点。 */
internal object AppLayoutSpec {
    val RailReserveWidth = 224.dp
    val RailBreakpoint = 1040.dp

    /** 没有底栏/页面停靠栏时，mini 播放条与屏幕底部的安全间距（宽屏侧栏模式或二级页）。 */
    val MiniWideBottomInset = 18.dp

    /** mini 播放条与悬浮底栏 / 页面搜索停靠栏之间的统一间距。 */
    val BottomChromeGap = 8.dp

    /** 列表最后一项与底部遮挡物之间的呼吸间距。 */
    val ContentBottomGap = 16.dp

    const val OVERLAY_INSET_ANIMATION_MILLIS = 240
    const val NAVIGATION_Z_INDEX = 10f
    const val PLAYER_Z_INDEX = 20f
}

/** 由底部实测高度推导出的两个只读结果：mini 播放条底边锚点、页面列表需额外避让的高度。 */
internal data class BottomChromeGeometry(
    val miniBottomAnchor: Dp,
    val overlayInset: Dp,
)

/**
 * @param hasPlayer 当前是否有曲目（mini 播放条是否可见）
 * @param navHeight 悬浮底栏实测高度；隐藏或宽屏侧栏时为 0
 * @param pageDockHeight 页面自有底栏（如音频库搜索框）实测高度；无底栏时为 0
 */
internal fun bottomChromeGeometry(
    hasPlayer: Boolean,
    navHeight: Dp,
    pageDockHeight: Dp,
): BottomChromeGeometry {
    val base =
        when {
            pageDockHeight > 0.dp -> pageDockHeight
            navHeight > 0.dp -> navHeight
            else -> 0.dp
        }
    val hasBar = base > 0.dp
    val miniAnchor = if (hasBar) base + AppLayoutSpec.BottomChromeGap else AppLayoutSpec.MiniWideBottomInset
    val obstructionTop = if (hasPlayer) miniAnchor + PlayerDockSpec.Height else base
    val overlayInset =
        if (pageDockHeight > 0.dp) {
            (obstructionTop - pageDockHeight).coerceAtLeast(0.dp)
        } else {
            obstructionTop
        }
    return BottomChromeGeometry(miniBottomAnchor = miniAnchor, overlayInset = overlayInset)
}
