// Ported from compose-miuix-ui/miuix official example (webfont/WebFetch.kt, Apache-2.0).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(ExperimentalWasmJsInterop::class)

package com.tutupai.newnana.webfont

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

@JsFun(
    """
        function createAbortControllerJs() {
            return typeof AbortController === 'function' ? new AbortController() : null;
        }
    """,
)
private external fun createAbortController(): JsAny?

@JsFun(
    """
        function abortControllerJs(controller) {
            if (controller && typeof controller.abort === 'function') controller.abort();
        }
    """,
)
private external fun abortController(controller: JsAny?)

@JsFun(
    """
        function isConstrainedNetworkJs() {
            var conn = typeof navigator !== 'undefined' && navigator.connection;
            if (!conn) return false;
            if (conn.saveData) return true;
            var t = String(conn.effectiveType || '').toLowerCase();
            return t === 'slow-2g' || t === '2g';
        }
    """,
)
internal external fun isConstrainedNetwork(): Boolean

@JsFun(
    """
        function fetchTextJs(url, controller, onOk, onErr) {
            var timer = controller ? setTimeout(function () { controller.abort(); }, 6000) : null;
            fetch(url, { credentials: 'omit', signal: controller ? controller.signal : undefined })
                .then(function (r) {
                    if (!r.ok) { onErr('http ' + r.status); return null; }
                    return r.text();
                })
                .then(function (t) { if (t !== null) onOk(t); })
                .catch(function (e) { onErr(String(e)); })
                .finally(function () { if (timer !== null) clearTimeout(timer); });
        }
    """,
)
private external fun fetchTextJs(
    url: String,
    controller: JsAny?,
    onOk: (String) -> Unit,
    onErr: (String) -> Unit,
)

@JsFun(
    """
        function fetchUint8ArrayJs(url, controller, onOk, onErr) {
            var timer = controller ? setTimeout(function () { controller.abort(); }, 8000) : null;
            fetch(url, { credentials: 'omit', signal: controller ? controller.signal : undefined })
                .then(function (r) {
                    if (!r.ok) { onErr('http ' + r.status); return null; }
                    return r.arrayBuffer();
                })
                .then(function (buf) {
                    if (buf === null) return;
                    onOk(new Uint8Array(buf), buf.byteLength);
                })
                .catch(function (e) { onErr(String(e)); })
                .finally(function () { if (timer !== null) clearTimeout(timer); });
        }
    """,
)
private external fun fetchUint8ArrayJs(
    url: String,
    controller: JsAny?,
    onOk: (JsAny, Int) -> Unit,
    onErr: (String) -> Unit,
)

@JsFun("(bytes, offset) => (bytes[offset] | (bytes[offset + 1] << 8) | (bytes[offset + 2] << 16) | (bytes[offset + 3] << 24))")
private external fun readUint8Word(
    bytes: JsAny,
    offset: Int,
): Int

@JsFun("(bytes, index) => bytes[index]")
private external fun readUint8Byte(
    bytes: JsAny,
    index: Int,
): Int

@JsFun(
    """
        function consoleWarnJs(message) {
            if (typeof console !== 'undefined' && console.warn) console.warn(message);
        }
    """,
)
internal external fun consoleWarn(message: String)

/** 直接从 JS Uint8Array 按 4 字节整型块拷入 Kotlin ByteArray，跳过 String/Base64 编解码，降低移动端内存峰值与主线程停顿。 */
private fun copyUint8Array(
    bytes: JsAny,
    length: Int,
): ByteArray {
    val out = ByteArray(length)
    var i = 0
    val alignedEnd = length and 3.inv()
    while (i < alignedEnd) {
        val word = readUint8Word(bytes, i)
        out[i] = (word and 0xFF).toByte()
        out[i + 1] = ((word ushr 8) and 0xFF).toByte()
        out[i + 2] = ((word ushr 16) and 0xFF).toByte()
        out[i + 3] = ((word ushr 24) and 0xFF).toByte()
        i += 4
    }
    while (i < length) {
        out[i] = readUint8Byte(bytes, i).toByte()
        i++
    }
    return out
}

internal suspend fun fetchTextOrNull(url: String): String? =
    suspendCancellableCoroutine { cont ->
        val controller = createAbortController()
        cont.invokeOnCancellation { abortController(controller) }
        fetchTextJs(
            url,
            controller,
            { ok -> if (cont.isActive) cont.resume(ok) },
            { err ->
                if (cont.isActive) {
                    consoleWarn("[webfont] fetchText failed: $url -> $err")
                    cont.resume(null)
                }
            },
        )
    }

internal suspend fun fetchBytesOrNull(url: String): ByteArray? =
    suspendCancellableCoroutine { cont ->
        val controller = createAbortController()
        cont.invokeOnCancellation { abortController(controller) }
        fetchUint8ArrayJs(
            url,
            controller,
            { bytes, length ->
                if (cont.isActive) {
                    cont.resume(runCatching { copyUint8Array(bytes, length) }.getOrNull())
                }
            },
            { err ->
                if (cont.isActive) {
                    consoleWarn("[webfont] fetchBytes failed: $url -> $err")
                    cont.resume(null)
                }
            },
        )
    }
