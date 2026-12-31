package com.tutupai.newnana.navigation

import androidx.compose.runtime.Stable
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import top.yukonga.miuix.kmp.nav.core.NavBackStack

/** 顶层壳的路由栈操作：统一重复入栈保护与导航日志，供 MainScreen 的各导航宿主调用。 */
@Stable
internal class RouteActions(
    private val stack: NavBackStack,
) {
    fun push(route: Route) {
        if (stack.lastOrNull() != route) {
            AppLog.i(AppLogTag.NAV) { "push ${routeLabel(route)}（深度 ${stack.size} → ${stack.size + 1}）" }
            stack.add(route)
        } else {
            AppLog.d(AppLogTag.NAV) { "忽略重复 push ${routeLabel(route)}" }
        }
    }

    fun pop(route: Route) {
        if (stack.lastOrNull() == route) {
            AppLog.i(AppLogTag.NAV) { "pop ${routeLabel(route)}（深度 ${stack.size} → ${stack.size - 1}）" }
            stack.removeLastOrNull()
        }
    }

    fun popToShell() {
        if (stack.size > 1) {
            AppLog.i(AppLogTag.NAV) { "popToShell：${stack.size - 1} 个页面出栈" }
        }
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
}

internal fun routeLabel(route: Route): String =
    when (route) {
        Route.Shell -> "Shell"
        is Route.AudioLibrary -> "AudioLibrary(${route.personId})"
        Route.Theme -> "Theme"
        Route.About -> "About"
        Route.Credits -> "Credits"
        Route.Licenses -> "Licenses"
        is Route.LicenseDetail -> "LicenseDetail(${route.licenseId})"
    }
