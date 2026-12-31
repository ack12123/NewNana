package com.tutupai.newnana.platform

import com.tutupai.newnana.data.LinkTarget

/**
 * 打开外部链接（抖音 / 快手 主页与直播间）。
 *
 * 平台差异全部收敛在这里，UI 层只调 [open]：
 * - Android：优先用 `ACTION_VIEW` + 目标包名定向拉起 App，失败再退回系统浏览器；
 * - Web：`window.open(url, "_blank")` 新标签页打开，被拦截时退化为当前页跳转。
 *
 * @return 是否成功发起跳转；false 表示设备上没有可处理该链接的应用。
 */
expect object LinkLauncher {
    /**
     * @param url 目标链接（https，浏览器一定能处理）。
     * @param appPackages 依次尝试定向拉起的 App 包名（见
     *   [com.tutupai.newnana.data.SocialPlatform.androidPackages]）。Web 端忽略。
     */
    fun open(
        url: String,
        appPackages: List<String>,
    ): Boolean
}

/** 便捷入口：直接打开一个已解析的 [LinkTarget]。 */
fun LinkLauncher.open(target: LinkTarget): Boolean = open(target.url, target.platform.androidPackages)
