package com.tutupai.newnana

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import com.tutupai.newnana.platform.PlatformContext
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag

private object SplashExitSpec {
    const val EXIT_DURATION_MILLIS = 180L
    const val EXIT_SCALE = 1.04f
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { provider -> animateSplashExit(provider) }
        super.onCreate(savedInstanceState)
        PlatformContext.init(applicationContext)
        AppLog.i(AppLogTag.APP) {
            "Android MainActivity.onCreate channel=${AppLog.channelLabel} platform=${AppLog.platformName}"
        }
        requestNotificationPermissionIfNeeded()
        setContent {
            // 系统栏全透明、布局铺满屏幕，安全区（状态栏 / 导航栏 / 刘海）统一由 Compose 侧 Miuix 页面壳处理。
            //
            // enableEdgeToEdge() 只负责「背景透明 + 布局铺满」，它顺带按**系统**深浅色设的
            // 前景色会被 AppTheme 里的 `ApplySystemBarsAppearance(isDark)` 覆盖成按
            // **应用**主题的值：应用深色 + 系统浅色时，系统栏时间才不会变成黑字看不见。
            DisposableEffect(Unit) {
                enableEdgeToEdge()
                // 不强制系统导航栏的对比度底色，避免遮挡真实采样的播放条。
                window.isNavigationBarContrastEnforced = false
                onDispose {}
            }
            App()
        }
    }

    /**
     * 首帧就绪就立即接一段 Miuix 风格的短促淡出/放大，不在退出前等待 AVD：
     * ColorOS 的启动画面渲染器会在窗口真正可见前就推进图标动画，且会把视图转移后重新计时，
     * 按 iconAnimationDuration 等待只会让首页已就绪却还被启动图多盖住数百毫秒。
     */
    private fun animateSplashExit(provider: SplashScreenViewProvider) {
        if (isFinishing || isDestroyed) {
            provider.remove()
        } else {
            runSplashExitAnimation(provider)
        }
    }

    private fun runSplashExitAnimation(provider: SplashScreenViewProvider) {
        val splashView = provider.view
        val iconView = provider.iconView
        val fade = ObjectAnimator.ofFloat(splashView, View.ALPHA, splashView.alpha, 0f)
        val scaleX = ObjectAnimator.ofFloat(iconView, View.SCALE_X, iconView.scaleX, iconView.scaleX * SplashExitSpec.EXIT_SCALE)
        val scaleY = ObjectAnimator.ofFloat(iconView, View.SCALE_Y, iconView.scaleY, iconView.scaleY * SplashExitSpec.EXIT_SCALE)
        listOf(fade, scaleX, scaleY).forEach {
            it.duration = SplashExitSpec.EXIT_DURATION_MILLIS
            it.interpolator = DecelerateInterpolator()
        }
        AnimatorSet().apply {
            playTogether(fade, scaleX, scaleY)
            addListener(
                object : AnimatorListenerAdapter() {
                    private var removed = false

                    private fun removeOnce() {
                        if (!removed) {
                            removed = true
                            provider.remove()
                        }
                    }

                    override fun onAnimationEnd(animation: Animator) = removeOnce()

                    override fun onAnimationCancel(animation: Animator) = removeOnce()
                },
            )
            start()
        }
    }

    /**
     * Android 13+ 没有 POST_NOTIFICATIONS 就发不出播放通知（前台服务仍能跑，但用户看不到控制条）。
     * 首次进入时询问一次；被拒绝也不影响播放，只是通知不可见。
     */
    private fun requestNotificationPermissionIfNeeded() {
        val granted =
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        if (!granted) {
            AppLog.i(AppLogTag.APP) { "尚未授予通知权限，请求 POST_NOTIFICATIONS" }
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATION)
        }
    }

    private companion object {
        const val REQUEST_NOTIFICATION = 1001
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
