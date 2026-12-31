package com.tutupai.newnana.platform

import android.content.Context

/**
 * Android 平台级 Application Context 持有者。
 *
 * 由宿主在创建界面之前调用一次 [init] 注入；播放器、设置存储、导入存储与外链跳转统一从此处
 * 获取 applicationContext，避免把全应用基础设施藏在某个业务包或让各模块各自持有 Context。
 */
object PlatformContext {
    @Volatile private var application: Context? = null

    /** 幂等注入；始终保存 applicationContext，避免泄漏 Activity。 */
    fun init(context: Context) {
        application = context.applicationContext
    }

    /** 未初始化时返回 null，供日志等基础设施在极早期安全读取。 */
    internal val appContextOrNull: Context?
        get() = application

    internal val appContext: Context
        get() =
            checkNotNull(application) {
                "PlatformContext 未初始化：请先在 Android 宿主调用 PlatformContext.init(applicationContext)"
            }
}
