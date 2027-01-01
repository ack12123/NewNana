package com.tutupai.newnana.navigation

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.tutupai.newnana.ui.AppLayoutSpec
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle

/**
 * 壳层玻璃导航宿主：按宽度形态挂载侧栏或底栏，并把选中态与路由跳转接到同一协调器。
 * 调用方传入带 BoxScope 对齐的 modifier（[railModifier] / [barModifier]），避免额外包一层布局节点。
 */
@Composable
internal fun ShellGlassNavigationHost(
    current: Route,
    useRail: Boolean,
    navVisible: Boolean,
    selection: ShellSelectionCoordinator,
    routes: RouteActions,
    backdrop: Backdrop?,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    startPadding: Dp,
    onNavHeightChanged: (Dp) -> Unit,
    railModifier: Modifier,
    barModifier: Modifier,
) {
    if (useRail) {
        GlassNavigationRailHost(
            current = current,
            selectedPage = selection.selectedIndex,
            backdrop = backdrop,
            style = style,
            material = material,
            stroke = stroke,
            onSelectHome = {
                routes.popToShell()
                selection.select(ShellDestination.Home.ordinal)
            },
            onSelectSettings = {
                routes.popToShell()
                selection.select(ShellDestination.Settings.ordinal)
            },
            onSelectLibrary = { personId ->
                val route = Route.AudioLibrary(personId)
                if (current != route) {
                    routes.popToShell()
                    routes.push(route)
                }
            },
            modifier = railModifier.width(AppLayoutSpec.RailReserveWidth).handCursor(),
        )
    }

    GlassNavigationBarHost(
        visible = navVisible,
        selectedIndex = selection.selectedIndex,
        onSelect = selection::select,
        backdrop = backdrop,
        style = style,
        material = material,
        stroke = stroke,
        startPadding = startPadding,
        onHeightChanged = onNavHeightChanged,
        modifier = barModifier.zIndex(AppLayoutSpec.NAVIGATION_Z_INDEX),
    )
}
