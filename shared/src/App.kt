package com.tutupai.newnana

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.settings.rememberAppSettings
import com.tutupai.newnana.theme.AppTheme
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag

/** 应用入口：创建设置 → 提供 LocalAppSettings → 包裹主题 → MainScreen。 */
@Composable
fun App() {
    val settings = rememberAppSettings()
    LaunchedEffect(Unit) {
        AppLog.i(AppLogTag.APP) {
            "应用启动 channel=${AppLog.channelLabel} platform=${AppLog.platformName} " +
                "blur=${settings.glass.enableBlur} progressiveBlur=${settings.glass.enableProgressiveBlur} " +
                "floatingBar=${settings.glass.enableFloatingBar} squircle=${settings.theme.enableContinuousCorners}"
        }
    }
    CompositionLocalProvider(LocalAppSettings provides settings) {
        AppTheme(settings) {
            MainScreen()
        }
    }
}
