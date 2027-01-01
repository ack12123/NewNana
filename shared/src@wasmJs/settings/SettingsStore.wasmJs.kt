package com.tutupai.newnana.settings

import com.tutupai.newnana.util.AppLog
import kotlinx.browser.document
import kotlinx.browser.window

/**
 * Web 端设置存储：localStorage 为主，第一方 Cookie 作为镜像与降级通道。
 *
 * WebKit 的隐私模式、Safari“阻止所有 Cookie”或存储配额不足时 localStorage 可能抛出
 * SecurityError / QuotaExceededError；设置项都很小（布尔与整数），同步写入
 * `newnana_*` 函数性 Cookie 可以保证主题、模糊与搜索偏好仍能跨刷新保留。
 * 不使用跟踪 Cookie，Cookie 默认 `SameSite=Lax; Path=/`，HTTPS 下附加 `Secure`。
 */
actual object SettingsStore {
    private const val COOKIE_PREFIX = "newnana_"
    private const val COOKIE_MAX_AGE_SECONDS = 60 * 60 * 24 * 365
    private const val TAG = "SettingsStore"

    private val storage get() = window.localStorage

    actual fun getInt(
        key: String,
        default: Int,
    ): Int = readValue(key)?.toIntOrNull() ?: default

    actual fun putInt(
        key: String,
        value: Int,
    ) {
        writeValue(key, value.toString())
    }

    actual fun getBoolean(
        key: String,
        default: Boolean,
    ): Boolean = readValue(key)?.toBooleanStrictOrNull() ?: default

    actual fun putBoolean(
        key: String,
        value: Boolean,
    ) {
        writeValue(key, value.toString())
    }

    private fun readValue(key: String): String? =
        runCatching { storage.getItem(key) }.getOrNull()?.takeIf { it.isNotEmpty() }
            ?: readCookie(key)

    private fun writeValue(
        key: String,
        value: String,
    ) {
        val localStored = runCatching { storage.setItem(key, value) }.isSuccess
        if (localStored) return
        // localStorage 不可用时再退回第一方功能性 Cookie，避免正常请求头持续携带多余设置 Cookie。
        val cookieStored = writeCookie(key, value)
        if (!cookieStored) {
            AppLog.w(TAG, "写入设置失败（localStorage 与 Cookie 均不可用）：$key", null)
        }
    }

    private fun readCookie(key: String): String? {
        val raw =
            runCatching { document.cookie }.getOrNull()?.takeIf { it.isNotEmpty() }
                ?: return null
        val name = COOKIE_PREFIX + key
        return raw
            .split(';')
            .firstNotNullOfOrNull { part ->
                val trimmed = part.trim()
                if (trimmed.startsWith("$name=")) trimmed.substring(name.length + 1) else null
            }?.takeIf { it.isNotEmpty() }
    }

    private fun writeCookie(
        key: String,
        value: String,
    ): Boolean =
        runCatching {
            val secure = if (window.location.protocol == "https:") "; Secure" else ""
            document.cookie =
                "$COOKIE_PREFIX$key=$value; Max-Age=$COOKIE_MAX_AGE_SECONDS; Path=/; SameSite=Lax$secure"
            // Cookie 被浏览器策略拒绝时赋值不会抛错，回读确认是否真正生效。
            readCookie(key) == value
        }.getOrDefault(false)
}
