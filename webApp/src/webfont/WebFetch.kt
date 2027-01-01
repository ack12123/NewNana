// Ported from compose-miuix-ui/miuix official example (webfont/WebFetch.kt, Apache-2.0).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(ExperimentalWasmJsInterop::class)

package com.tutupai.newnana.webfont

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.io.encoding.Base64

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
        function fetchTextJs(url, controller, onOk, onErr) {
            var timer = controller ? setTimeout(function () { controller.abort(); }, 10000) : null;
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
        function fetchBytesAsBase64Js(url, controller, onOk, onErr) {
            var timer = controller ? setTimeout(function () { controller.abort(); }, 15000) : null;
            fetch(url, { credentials: 'omit', signal: controller ? controller.signal : undefined })
                .then(function (r) {
                    if (!r.ok) { onErr('http ' + r.status); return null; }
                    return r.arrayBuffer();
                })
                .then(function (buf) {
                    if (buf === null) return;
                    var bytes = new Uint8Array(buf);
                    var chunks = [];
                    var step = 0x8000;
                    for (var i = 0; i < bytes.length; i += step) {
                        chunks.push(String.fromCharCode.apply(null, bytes.subarray(i, i + step)));
                    }
                    onOk(btoa(chunks.join('')));
                })
                .catch(function (e) { onErr(String(e)); })
                .finally(function () { if (timer !== null) clearTimeout(timer); });
        }
    """,
)
private external fun fetchBytesAsBase64Js(
    url: String,
    controller: JsAny?,
    onOk: (String) -> Unit,
    onErr: (String) -> Unit,
)

@JsFun(
    """
        function consoleWarnJs(message) {
            if (typeof console !== 'undefined' && console.warn) console.warn(message);
        }
    """,
)
internal external fun consoleWarn(message: String)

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
        fetchBytesAsBase64Js(
            url,
            controller,
            { b64 ->
                if (cont.isActive) {
                    cont.resume(runCatching { Base64.decode(b64) }.getOrNull())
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
