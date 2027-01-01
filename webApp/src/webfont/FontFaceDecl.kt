// Ported from compose-miuix-ui/miuix official example (webfont/FontFaceDecl.kt, Apache-2.0).
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.tutupai.newnana.webfont

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

internal data class FontFaceDecl(
    val weight: FontWeight,
    val style: FontStyle,
    val url: String,
    val ranges: List<IntRange> = emptyList(),
) {
    fun covers(codePoint: Int): Boolean {
        if (ranges.isEmpty()) return false
        var low = 0
        var high = ranges.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val r = ranges[mid]
            if (codePoint < r.first) {
                high = mid - 1
            } else if (codePoint > r.last) {
                low = mid + 1
            } else {
                return true
            }
        }
        return false
    }
}

/**
 * 零正则扫描 MiSans 官方 CSS 的 `@font-face` 声明：
 * 190 块约 177 KB 的 CSS 在 Wasm 主线程下可于数毫秒内解析完成，避免循环编译上千次 Regex 造成 1 秒以上卡顿。
 */
internal fun parseCssFontFaces(
    css: String,
    baseUrl: String? = null,
): List<FontFaceDecl> {
    val out = ArrayList<FontFaceDecl>(200)
    var pos = 0
    val len = css.length
    while (pos < len) {
        val atIdx = css.indexOf("@font-face", pos, ignoreCase = true)
        if (atIdx < 0) break
        val openBrace = css.indexOf('{', atIdx + 10)
        if (openBrace < 0) break
        val closeBrace = css.indexOf('}', openBrace + 1)
        if (closeBrace < 0) break
        pos = closeBrace + 1

        var weightRaw: String? = null
        var styleRaw: String? = null
        var srcRaw: String? = null
        var rangeRaw: String? = null

        var declStart = openBrace + 1
        while (declStart < closeBrace) {
            val semi = css.indexOf(';', declStart).let { if (it in declStart until closeBrace) it else closeBrace }
            val colon = css.indexOf(':', declStart)
            if (colon in declStart until semi) {
                val key = css.substring(declStart, colon).trim()
                val value = css.substring(colon + 1, semi).trim()
                when {
                    key.equals("font-weight", ignoreCase = true) -> weightRaw = value
                    key.equals("font-style", ignoreCase = true) -> styleRaw = value
                    key.equals("src", ignoreCase = true) -> srcRaw = value
                    key.equals("unicode-range", ignoreCase = true) -> rangeRaw = value
                }
            }
            declStart = semi + 1
        }

        val url = pickFontUrl(srcRaw, baseUrl) ?: continue
        val weight = parseWeight(weightRaw)
        val style = parseStyle(styleRaw)
        val ranges = parseUnicodeRanges(rangeRaw)
        out += FontFaceDecl(weight, style, url, ranges)
    }
    return out
}

private fun parseWeight(raw: String?): FontWeight {
    if (raw.isNullOrBlank()) return FontWeight.Normal
    val trimmed = raw.trim()
    val firstEnd = trimmed.indexOfFirst { it.isWhitespace() }
    val first = if (firstEnd >= 0) trimmed.substring(0, firstEnd) else trimmed
    if (firstEnd >= 0) {
        val rest = trimmed.substring(firstEnd + 1).trimStart()
        val secondEnd = rest.indexOfFirst { it.isWhitespace() }
        val second = if (secondEnd >= 0) rest.substring(0, secondEnd) else rest
        if (first.toIntOrNull() != null && second.toIntOrNull() != null) {
            return FontWeight.Normal
        }
    }
    return when {
        first.equals("normal", ignoreCase = true) -> FontWeight.Normal
        first.equals("bold", ignoreCase = true) -> FontWeight.Bold
        else -> first.toIntOrNull()?.let { FontWeight(it.coerceIn(1, 1000)) } ?: FontWeight.Normal
    }
}

private fun parseStyle(raw: String?): FontStyle = if (raw?.trim().equals("italic", ignoreCase = true)) FontStyle.Italic else FontStyle.Normal

private fun parseUnicodeRanges(raw: String?): List<IntRange> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<IntRange>(32)
    var pos = 0
    val len = raw.length
    while (pos < len) {
        val comma = raw.indexOf(',', pos).let { if (it >= 0) it else len }
        var start = pos
        var end = comma
        while (start < end && raw[start].isWhitespace()) start++
        while (end > start && raw[end - 1].isWhitespace()) end--
        if (end - start >= 2 && (raw[start] == 'U' || raw[start] == 'u') && raw[start + 1] == '+') {
            start += 2
        }
        if (start < end) {
            val dash = raw.indexOf('-', start)
            if (dash in start until end) {
                val a = parseHexInt(raw, start, dash)
                val b = parseHexInt(raw, dash + 1, end)
                if (a >= 0 && b >= 0) out.add(a..b)
            } else {
                val point = parseHexInt(raw, start, end)
                if (point >= 0) out.add(point..point)
            }
        }
        pos = comma + 1
    }
    if (out.size > 1) out.sortBy { it.first }
    return out
}

private fun parseHexInt(
    source: String,
    start: Int,
    end: Int,
): Int {
    var s = start
    var e = end
    while (s < e && source[s].isWhitespace()) s++
    while (e > s && source[e - 1].isWhitespace()) e--
    if (s >= e) return -1
    var value = 0
    for (i in s until e) {
        val digit =
            when (val ch = source[i]) {
                in '0'..'9' -> ch - '0'
                in 'a'..'f' -> ch - 'a' + 10
                in 'A'..'F' -> ch - 'A' + 10
                else -> return -1
            }
        value = (value shl 4) or digit
    }
    return value
}

private fun pickFontUrl(
    srcRaw: String?,
    baseUrl: String?,
): String? {
    if (srcRaw.isNullOrBlank()) return null
    var pos = 0
    val len = srcRaw.length
    while (pos < len) {
        val urlIdx = srcRaw.indexOf("url(", pos, ignoreCase = true)
        if (urlIdx < 0) break
        val closeParen = srcRaw.indexOf(')', urlIdx + 4)
        if (closeParen < 0) break
        val rawUrl = srcRaw.substring(urlIdx + 4, closeParen).trim().trim('\'', '"')
        pos = closeParen + 1

        var format = ""
        var after = pos
        while (after < len && srcRaw[after].isWhitespace()) after++
        if (srcRaw.regionMatches(after, "format(", 0, 7, ignoreCase = true)) {
            val fmtClose = srcRaw.indexOf(')', after + 7)
            if (fmtClose > after + 7) {
                format =
                    srcRaw
                        .substring(after + 7, fmtClose)
                        .trim()
                        .trim('\'', '"')
                        .lowercase()
                pos = fmtClose + 1
            }
        }

        val url = resolveUrl(rawUrl, baseUrl)
        val ext = url.substringBefore('?').substringAfterLast('.', "").lowercase()
        val isSupportedFont =
            format == "woff2" || format == "woff" || format == "truetype" || format == "opentype" ||
                ext == "woff2" || ext == "woff" || ext == "ttf" || ext == "otf"
        if (isSupportedFont) return url
    }
    return null
}

private fun resolveUrl(
    href: String,
    baseUrl: String?,
): String {
    if (baseUrl.isNullOrEmpty()) return href
    if (href.startsWith("http://") || href.startsWith("https://") || href.startsWith("//") || href.startsWith("data:")) {
        return href
    }
    val protoEnd = baseUrl.indexOf("://").let { if (it >= 0) it + 3 else 0 }
    val pathStart = baseUrl.indexOf('/', protoEnd).let { if (it >= 0) it else baseUrl.length }
    val schemeHost = baseUrl.substring(0, pathStart)
    return if (href.startsWith('/')) {
        schemeHost + href
    } else {
        val basePath = baseUrl.substringBeforeLast('/', schemeHost)
        "$basePath/$href"
    }
}
