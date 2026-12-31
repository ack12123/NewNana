// Ported from compose-miuix-ui/miuix official example (webfont/WebFontPreload.kt, Apache-2.0).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.tutupai.newnana.webfont

import androidx.compose.runtime.InternalComposeApi
import androidx.compose.ui.text.UnresolvedSymbolsRegistry
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.platform.WebUnresolvedSymbolsRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.time.TimeSource

/** 小米官方 MiSans 可变字体 Web 子集 CSS（与 Miuix 官方示例一致）。 */
const val MISANS_CSS_URL: String = "https://i02.appmifile.com/i18n/fonts/MiSans/vf/index.css"

/**
 * 按需加载 MiSans：解析官方 CSS 的 unicode-range 子集，先加载覆盖 ASCII 的基础子集作为应用字体族，
 * 其余中文/符号子集由 Compose 未解析字符回调按需拉取，不本地改动或子集化 MiSans 字体文件。
 */
@OptIn(InternalComposeApi::class)
class MiSansWebFontManager(
    val cssUrl: String,
    private val resolver: FontFamily.Resolver,
    private val scope: CoroutineScope,
) : UnresolvedSymbolsRegistry.Listener,
    AutoCloseable {
    private var decls: List<FontFaceDecl>? = null
    private val pendingCodepoints = mutableSetOf<Int>()
    private val downloadedUrls = mutableSetOf<String>()
    private val inFlightUrls = mutableSetOf<String>()
    private val failedUrls = mutableSetOf<String>()
    private val semaphore = Semaphore(permits = 4)
    private var inFlightRequests = 0

    /** 拉取官方 CSS 与基础拉丁子集，成功返回可直接挂到 TextStyles 的 MiSans 字体族。 */
    suspend fun loadBaseFamily(): FontFamily? {
        val css = fetchTextOrNull(cssUrl) ?: return null
        val parsed = parseCssFontFaces(css, baseUrl = cssUrl)
        decls = parsed
        val baseDecl =
            parsed.firstOrNull { it.covers('A'.code) }
                ?: parsed.firstOrNull { it.covers('0'.code) }
                ?: return null
        val bytes = fetchBytesOrNull(baseDecl.url) ?: return null
        downloadedUrls.add(baseDecl.url)
        val family = createVariableFontFamily(baseDecl.url, bytes, baseDecl.style) ?: return null
        preloadFont(family, baseDecl.url)
        if (pendingCodepoints.isNotEmpty()) {
            val batch = pendingCodepoints.toSet()
            pendingCodepoints.clear()
            handleUnresolved(batch)
        }
        WebUnresolvedSymbolsRegistry.onNewFontInstalled()
        return family
    }

    override fun onUnresolvedCodepoints(codepoints: Set<Int>) {
        val currentDecls = decls
        if (currentDecls == null) {
            pendingCodepoints.addAll(codepoints)
            return
        }
        handleUnresolved(codepoints)
    }

    private fun handleUnresolved(codepoints: Set<Int>) {
        val currentDecls = decls ?: return
        val needed = mutableListOf<FontFaceDecl>()
        for (decl in currentDecls) {
            if (decl.url in downloadedUrls || decl.url in inFlightUrls || decl.url in failedUrls) continue
            for (cp in codepoints) {
                if (decl.covers(cp)) {
                    needed.add(decl)
                    break
                }
            }
        }
        if (needed.isEmpty()) return

        for (decl in needed) {
            inFlightUrls.add(decl.url)
            inFlightRequests++
            scope.launch {
                try {
                    semaphore.withPermit {
                        val bytes = fetchBytesOrNull(decl.url)
                        inFlightUrls.remove(decl.url)
                        if (bytes != null) {
                            downloadedUrls.add(decl.url)
                            val family = createVariableFontFamily(decl.url, bytes, decl.style)
                            if (family != null) {
                                preloadFont(family, decl.url)
                                WebUnresolvedSymbolsRegistry.onNewFontInstalled()
                            } else {
                                failedUrls.add(decl.url)
                                consoleWarn("[webfont] Skia rejected font bytes for ${decl.url}")
                            }
                        } else {
                            failedUrls.add(decl.url)
                        }
                    }
                } finally {
                    inFlightRequests--
                }
            }
        }
    }

    /**
     * 等首屏字符触发的按需子集全部下载/安装完成（带静默窗口，避免刚装完一批又触发下一批时提前放行）。
     * 只用于启动阶段隐藏 HTML 启动页前的等待，超时后照常放行，不阻塞应用可用。
     */
    suspend fun awaitSettled(
        quietMillis: Long = 220L,
        timeoutMillis: Long = 5000L,
    ) {
        val started = TimeSource.Monotonic.markNow()
        var quietMark: TimeSource.Monotonic.ValueTimeMark? = null
        while (true) {
            val hasWork = inFlightRequests > 0 || pendingCodepoints.isNotEmpty()
            if (hasWork) {
                quietMark = null
            } else if (quietMark == null) {
                quietMark = TimeSource.Monotonic.markNow()
            } else if (quietMark.elapsedNow().inWholeMilliseconds >= quietMillis) {
                return
            }
            if (started.elapsedNow().inWholeMilliseconds >= timeoutMillis) return
            delay(20)
        }
    }

    private suspend fun preloadFont(
        family: FontFamily,
        source: String,
    ) {
        try {
            resolver.preload(family)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: IllegalStateException) {
            consoleWarn("[webfont] Failed to preload $source: ${exception.message}")
        }
    }

    override fun close() {
        WebUnresolvedSymbolsRegistry.removeListener(this)
    }
}

@OptIn(InternalComposeApi::class)
fun installMiSansWebFonts(
    cssUrl: String,
    resolver: FontFamily.Resolver,
    scope: CoroutineScope,
): MiSansWebFontManager {
    val manager = MiSansWebFontManager(cssUrl, resolver, scope)
    WebUnresolvedSymbolsRegistry.addListener(manager)
    return manager
}

private val miSansFullWeights =
    listOf(
        FontWeight.W400 to 330, // MiSans Regular (default regular weight)
        FontWeight.W500 to 430, // MiSans Medium
        FontWeight.W600 to 570, // MiSans Semibold
        FontWeight.W700 to 660, // MiSans Bold
        FontWeight.W800 to 700, // MiSans Heavy
        FontWeight.W900 to 700, // MiSans Heavy
        FontWeight.W300 to 250, // MiSans Light
        FontWeight.W200 to 200, // MiSans ExtraLight
        FontWeight.W100 to 150, // MiSans Thin
    )

private fun createVariableFontFamily(
    url: String,
    bytes: ByteArray,
    style: FontStyle,
): FontFamily? =
    runCatching {
        val fonts =
            miSansFullWeights.map { (fw, wght) ->
                Font(
                    identity = "$url-$wght",
                    getData = { bytes },
                    weight = fw,
                    style = style,
                    variationSettings = FontVariation.Settings(FontVariation.weight(wght)),
                )
            }
        FontFamily(fonts)
    }.getOrNull()
