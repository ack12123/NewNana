package com.tutupai.newnana.util

import android.content.pm.ApplicationInfo
import android.util.Log
import com.tutupai.newnana.platform.PlatformContext

actual object AppLogPlatform {
    private const val PREFIX = "NewNana"

    actual val platformName: String = "Android"

    private var cachedDebug: Boolean? = null

    actual val isDebugBuild: Boolean
        get() {
            cachedDebug?.let { return it }
            val app = PlatformContext.appContextOrNull ?: return false
            val debuggable = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            cachedDebug = debuggable
            return debuggable
        }

    actual fun write(
        level: AppLogLevel,
        tag: String,
        msg: String,
        t: Throwable?,
    ) {
        try {
            val priority =
                when (level) {
                    AppLogLevel.VERBOSE -> Log.VERBOSE
                    AppLogLevel.DEBUG -> Log.DEBUG
                    AppLogLevel.INFO -> Log.INFO
                    AppLogLevel.WARN -> Log.WARN
                    AppLogLevel.ERROR -> Log.ERROR
                }
            val text = if (t == null) msg else "$msg\n${Log.getStackTraceString(t)}"
            Log.println(priority, "$PREFIX/$tag", text)
        } catch (_: RuntimeException) {
            // 纯 JVM 单测没有 android.util.Log 实现（"not mocked"），日志失败不能影响业务与测试。
        }
    }
}
