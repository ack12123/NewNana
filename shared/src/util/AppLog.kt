package com.tutupai.newnana.util

/** 日志级别：Debug/测试通道全量输出，Release 仅保留 WARN / ERROR。 */
enum class AppLogLevel(
    val label: String,
) {
    VERBOSE("V"),
    DEBUG("D"),
    INFO("I"),
    WARN("W"),
    ERROR("E"),
}

/**
 * 平台日志落地：Android → logcat，Web → console + `window.__newnanaLogs`，并负责判定构建通道。
 */
expect object AppLogPlatform {
    /**
     * 是否处于 Debug/测试通道（全量日志开启）：
     * - Android：Debug 包（ApplicationInfo.FLAG_DEBUGGABLE）。
     * - Web：本地测试服务（localhost / 127.0.0.1）；本地可用 `?log=off` 模拟 Release 静默。
     *   部署到远端域名的 Release 构建恒为 false。
     */
    val isDebugBuild: Boolean

    val platformName: String

    fun write(
        level: AppLogLevel,
        tag: String,
        msg: String,
        t: Throwable?,
    )
}

/** 统一日志标签，便于在 logcat / 浏览器控制台按模块过滤。 */
object AppLogTag {
    const val APP = "App"
    const val NAV = "Nav"
    const val SEARCH = "Search"
    const val SCROLL = "Scroll"
    const val PLAYER = "Player"
    const val AUDIO = "AudioEngine"
    const val THEME = "Theme"
    const val GLASS = "Glass"
    const val BEHAVIOR = "Behavior"
    const val IMPORT = "Import"
}

/**
 * 轻量日志门面。
 *
 * - Debug/测试通道开启 V/D/I 与既有 W/E；Release 只保留 W/E，V/D/I 在调用点直接返回。
 * - 高频或带字符串拼接的日志统一用 lambda 形式（`AppLog.d(tag) { "..." }`）：
 *   内联后在关闭时不会拼接字符串，也不分配 lambda。
 */
object AppLog {
    val isDebugBuild: Boolean get() = AppLogPlatform.isDebugBuild

    val platformName: String get() = AppLogPlatform.platformName

    /** 启动日志与调试面板使用的通道描述。 */
    val channelLabel: String get() = if (isDebugBuild) "DEBUG(verbose)" else "RELEASE(errors-only)"

    fun isEnabled(level: AppLogLevel): Boolean = isDebugBuild || level == AppLogLevel.WARN || level == AppLogLevel.ERROR

    inline fun v(
        tag: String,
        message: () -> String,
    ) {
        if (!AppLogPlatform.isDebugBuild) return
        AppLogPlatform.write(AppLogLevel.VERBOSE, tag, message(), null)
    }

    inline fun d(
        tag: String,
        message: () -> String,
    ) {
        if (!AppLogPlatform.isDebugBuild) return
        AppLogPlatform.write(AppLogLevel.DEBUG, tag, message(), null)
    }

    inline fun i(
        tag: String,
        message: () -> String,
    ) {
        if (!AppLogPlatform.isDebugBuild) return
        AppLogPlatform.write(AppLogLevel.INFO, tag, message(), null)
    }

    fun d(
        tag: String,
        msg: String,
    ) {
        if (!isDebugBuild) return
        AppLogPlatform.write(AppLogLevel.DEBUG, tag, msg, null)
    }

    fun i(
        tag: String,
        msg: String,
    ) {
        if (!isDebugBuild) return
        AppLogPlatform.write(AppLogLevel.INFO, tag, msg, null)
    }

    fun w(
        tag: String,
        msg: String,
        t: Throwable? = null,
    ) {
        AppLogPlatform.write(AppLogLevel.WARN, tag, msg, t)
    }

    fun e(
        tag: String,
        msg: String,
        t: Throwable? = null,
    ) {
        AppLogPlatform.write(AppLogLevel.ERROR, tag, msg, t)
    }
}
