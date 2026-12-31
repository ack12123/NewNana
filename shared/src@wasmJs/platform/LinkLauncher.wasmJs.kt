package com.tutupai.newnana.platform

import com.tutupai.newnana.util.AppLog
import kotlinx.browser.window

/**
 * Web 侧跳转实现：**新标签页打开，不劫持当前页**。
 *
 * 理由：Wasm 应用的全部状态（播放进度、搜索词、滚动位置、导入列表）都在内存里，
 * 当前页跳走等于丢失这些状态；新标签页把「看抖音」和「听音频」彻底解耦，
 * 用户可以来回切。`noopener,noreferrer` 让新页拿不到 `window.opener`，避免反向操作原页面。
 *
 * 浏览器弹出拦截（`window.open` 返回 null）时退化为当前标签页跳转——总比点了没反应好。
 */
actual object LinkLauncher {
    private const val TAG = "LinkLauncher"

    @OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
    actual fun open(
        url: String,
        appPackages: List<String>,
    ): Boolean {
        // Web 端没有「定向拉起 App」的概念，appPackages 仅 Android 使用。
        // 按 HTML 规范，window.open 传入 "noopener" 即使成功打开新标签页也会恒返回 null，
        // 若据此判空回退 window.location.href 会导致同一链接连续打开两次。
        // 因此直接打开新标签页，成功时立刻断开 opener；仅当真正被弹窗拦截返回 null 时才回退当前页。
        return runCatching {
            val opened = window.open(url, "_blank")
            if (opened != null) {
                try {
                    opened.opener = null
                } catch (_: Throwable) {
                }
            } else {
                AppLog.w(TAG, "新标签页被拦截，改为当前页跳转：$url", null)
                window.location.href = url
            }
            true
        }.getOrElse { error ->
            AppLog.e(TAG, "跳转失败：$url", error)
            false
        }
    }
}
