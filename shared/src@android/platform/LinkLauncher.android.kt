package com.tutupai.newnana.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.tutupai.newnana.util.AppLog

/**
 * Android 侧跳转实现。
 *
 * 抖音 / 快手都为自己的 https 域名注册了 App Links，因此**不需要私有 scheme**：
 * `ACTION_VIEW(https://…)` 再 `setPackage(抖音包名)`，系统会把链接交给该 App 的
 * 内部路由（未通过 App Links 校验时它也会落到 App 内置 WebView，仍是 App 内）。
 *
 * 为什么不先试 `snssdk1128://` / `kwai://`：私有 scheme 随版本变动、且无法携带
 * 「用户主页 / 直播间」这类标准路径，一旦失效就只能靠 catch 兜底，反而不如 https 稳。
 *
 * 包名定向失败（未安装 / 极速版包名不同）→ 退回**不带包名**的 ACTION_VIEW，
 * 由系统交给默认浏览器，保证「点了总会有反应」。
 */
actual object LinkLauncher {
    private const val TAG = "LinkLauncher"

    actual fun open(
        url: String,
        appPackages: List<String>,
    ): Boolean {
        val context: Context = PlatformContext.appContext
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        if (uri == null || uri.scheme.isNullOrEmpty()) {
            AppLog.w(TAG, "非法链接：$url", null)
            return false
        }
        // 从 Activity 外部启动必须 NEW_TASK，否则会抛 AndroidRuntimeException。
        val base = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        for (pkg in appPackages) {
            // 注意：不要先 resolveActivity 再 startActivity——Android 11+ 的包可见性
            // 会让未在 <queries> 声明的包解析为 null（即使已安装）。直接 startActivity
            // 并用异常判定，既不需要改清单，也不会误判「没装」。
            if (launch(context, Intent(base).setPackage(pkg))) {
                return true
            }
        }
        if (launch(context, base)) {
            return true
        }
        AppLog.w(TAG, "没有可处理该链接的应用：$url", null)
        return false
    }

    private fun launch(
        context: Context,
        intent: Intent,
    ): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            // 个别 ROM 会拦截跨应用启动；当作「该包不可用」继续尝试下一个。
            false
        }
}
