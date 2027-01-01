package com.tutupai.newnana.navigation

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tutupai.newnana.ui.AppLayoutSpec
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle

/**
 * 大屏常驻侧栏宿主；窄屏底栏已下沉到 `Route.Shell` 内挂载，
 * 以免二级页面滑动切换时底栏浮在过渡动画上方。
 */
@Composable
internal fun ShellGlassNavigationHost(
    current: Route,
    useRail: Boolean,
    selection: ShellSelectionCoordinator,
    routes: RouteActions,
    backdrop: Backdrop?,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    railModifier: Modifier,
) {
    if (!useRail) return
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
