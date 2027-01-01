package com.tutupai.newnana.player

import com.tutupai.newnana.data.urlEncode

/**
 * 内置音频的两种来源：
 * 1. 默认读取随包资源（Web 为 Workers Static Assets 同源路径，Android 为本地随包资源）；
 * 2. 配置真实远程基地址（如 Cloudflare R2）后，改走远程 HTTPS 流式加载。
 *
 * [AUDIO_BASE_URL] 为占位地址时使用随包资源。
 */
internal const val AUDIO_BASE_URL = "https://pub-00000000000000000000000000000000.r2.dev"

/** Compose 资源中的内置音频目录（相对 Web 站点根 / Android assets 根）。 */
internal const val BUNDLED_AUDIO_RESOURCE_DIR =
    "composeResources/com.tutupai.newnana.resources/files/audio"

/** [AUDIO_BASE_URL] 仍为占位地址时，内置音频改读随包 Compose 资源。 */
internal val builtInAudioUsesBundledResources: Boolean =
    AUDIO_BASE_URL.contains("pub-00000000000000000000000000000000")

/** 把曲库逻辑路径（相对音频根目录）拼成可请求的 HTTPS URL。 */
internal fun audioUrl(
    path: String,
    baseUrl: String = AUDIO_BASE_URL,
): String = "${baseUrl.trimEnd('/')}/${encodeAudioPath(path.trimStart('/'))}"

/** 按 `/` 分段做 UTF-8 百分号编码，保留路径分隔符。 */
internal fun encodeAudioPath(path: String): String = path.split('/').joinToString("/", transform = ::urlEncode)
