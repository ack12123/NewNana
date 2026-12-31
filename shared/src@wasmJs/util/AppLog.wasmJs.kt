package com.tutupai.newnana.util

@JsFun(
    """function () {
        try {
            var host = window.location.hostname;
            var local = host === 'localhost' || host === '127.0.0.1' || host === '::1' || host === '[::1]' || host.slice(-10) === '.localhost';
            if (!local) return false;
            var params = new URLSearchParams(window.location.search);
            var log = (params.get('log') || '').toLowerCase();
            if (log === 'off' || log === 'release' || log === '0' || log === 'false') return false;
            return true;
        } catch (e) {
            return false;
        }
    }""",
)
private external fun detectDebugChannel(): Boolean

@JsFun(
    """function (channel) {
        window.__newnanaLogChannel = channel;
        if (!Array.isArray(window.__newnanaLogs)) window.__newnanaLogs = [];
        window.__newnanaLogsDump = function (limit) {
            var list = window.__newnanaLogs || [];
            var count = (typeof limit === 'number' && limit > 0) ? limit : list.length;
            return list.slice(Math.max(0, list.length - count)).join('\n');
        };
        window.__newnanaLogsClear = function () {
            if (Array.isArray(window.__newnanaLogs)) window.__newnanaLogs.length = 0;
        };
    }""",
)
private external fun installLogBridge(channel: String)

@JsFun(
    """function (level, tag, message) {
        try {
            var now = new Date();
            var pad = function (value, width) {
                var text = String(value);
                while (text.length < width) text = '0' + text;
                return text;
            };
            var stamp = pad(now.getHours(), 2) + ':' + pad(now.getMinutes(), 2) + ':' + pad(now.getSeconds(), 2) + '.' + pad(now.getMilliseconds(), 3);
            var entry = stamp + ' ' + level + '/' + tag + ' ' + message;
            if (Array.isArray(window.__newnanaLogs)) {
                window.__newnanaLogs.push(entry);
                if (window.__newnanaLogs.length > 2000) window.__newnanaLogs.splice(0, window.__newnanaLogs.length - 2000);
            }
            var line = '[NewNana] ' + entry;
            if (level === 'E') console.error(line);
            else if (level === 'W') console.warn(line);
            else if (level === 'I') console.info(line);
            else console.log(line);
        } catch (e) {
            // 日志写入失败不能影响应用主流程。
        }
    }""",
)
private external fun writeJs(
    level: String,
    tag: String,
    message: String,
)

actual object AppLogPlatform {
    private const val PREFIX = "NewNana"

    private val debugChannel: Boolean = detectDebugChannel()

    init {
        installLogBridge(if (debugChannel) "DEBUG(verbose)" else "RELEASE(errors-only)")
    }

    actual val isDebugBuild: Boolean
        get() = debugChannel

    actual val platformName: String = "Web(wasmJs)"

    actual fun write(
        level: AppLogLevel,
        tag: String,
        msg: String,
        t: Throwable?,
    ) {
        writeJs(level.label, "$PREFIX/$tag", messageWithCause(msg, t))
    }

    private fun messageWithCause(
        msg: String,
        t: Throwable?,
    ): String = if (t == null) msg else "$msg：${t.message ?: "未知错误"}"
}
