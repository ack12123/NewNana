package com.tutupai.newnana.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.tutupai.newnana.util.AppLog

/**
 * Android 实现：用 `WindowInsetsControllerCompat` 直接指定系统栏前景色。
 *
 * `isAppearanceLightStatusBars = true` 的语义是「状态栏外观为浅色」→ 前景（时间/图标）画成
 * 深色，用于浅色背景；深色主题下必须传 false，前景才是白色。
 *
 * 用 `DisposableEffect(view, isDark)` 而不是在 Activity.onCreate 里一次性设置：主题模式可以在
 * 运行时改（主题设置页），必须跟着重设，否则切到深色后状态栏仍是黑字。
 */
@Composable
actual fun ApplySystemBarsAppearance(isDark: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isDark) {
        val window = view.context.findActivity()?.window
        // 预览 / 非 Activity 宿主（如某些测试夹具）下没有 Window，跳过即可。
        // runCatching：Robolectric 的 Window 没有真实 insetsController，失败也只是
        // 「系统栏前景色不生效」，不影响界面本身。
        if (window != null) {
            val result =
                runCatching {
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !isDark
                        isAppearanceLightNavigationBars = !isDark
                    }
                }
            result.exceptionOrNull()?.let { AppLog.w("SystemBars", "设置系统栏外观失败", it) }
        }
        onDispose {}
    }
}

/** 从任意 Context 向上找到宿主 Activity（ComposeView 的 context 通常是它）。 */
private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
