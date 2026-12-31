package com.tutupai.newnana.player

/**
 * 内置音频的两种来源：
 * 1. 默认随应用打包的 Compose 资源（`shared/composeResources/files/audio`，由本地音频目录同步）；
 * 2. 配置真实 Cloudflare R2 公共访问基地址后，改走远程 HTTPS 流式加载。
 *
 * 当前 [AUDIO_BASE_URL] 仍为占位地址时，两端自动播放随包资源，避免请求无效域名导致全部无声。
 */
internal const val AUDIO_BASE_URL = "https://pub-00000000000000000000000000000000.r2.dev"

/** Compose 资源中内置音频目录（相对 Web 站点根 / Android assets 根）。 */
internal const val BUNDLED_AUDIO_RESOURCE_DIR =
    "composeResources/com.tutupai.newnana.resources/files/audio"

/** [AUDIO_BASE_URL] 还是占位地址时，内置音频改读随应用打包的 Compose 资源。 */
internal val builtInAudioUsesBundledResources: Boolean =
    AUDIO_BASE_URL.contains("pub-00000000000000000000000000000000")

/** 把曲库逻辑路径（相对音频桶根目录）拼成可请求的 HTTPS URL。 */
internal fun audioUrl(
    path: String,
    baseUrl: String = AUDIO_BASE_URL,
): String = "${baseUrl.trimEnd('/')}/${encodeAudioPath(path.trimStart('/'))}"

/** 按 `/` 分段做 UTF-8 百分号编码，保留路径分隔符，避免中文、空格等字符导致请求失败。 */
internal fun encodeAudioPath(path: String): String = path.split('/').joinToString("/", transform = ::encodeAudioSegment)

private fun encodeAudioSegment(segment: String): String {
    val out = StringBuilder()
    for (byte in segment.encodeToByteArray()) {
        val value = byte.toInt() and 0xFF
        val char = value.toChar()
        if (char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' || char in "-._~") {
            out.append(char)
        } else {
            out.append('%')
            out.append(HEX[value shr 4])
            out.append(HEX[value and 0x0F])
        }
    }
    return out.toString()
}

private const val HEX = "0123456789ABCDEF"
