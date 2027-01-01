package com.tutupai.newnana.player

import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import kotlinx.browser.document
import org.w3c.dom.HTMLAudioElement
import org.w3c.dom.url.URL
import org.w3c.files.Blob

private const val MILLIS_PER_SECOND = 1000.0
private const val READY_STATE_METADATA = 1
private const val START_POSITION_SECONDS = 0.0

actual fun createAudioEngine(): AudioEngine = WasmAudioEngine()

@JsFun(
    "(blob, mime) => (blob.type && blob.type !== 'application/octet-stream') " +
        "? blob : new Blob([blob], { type: mime })",
)
private external fun ensureAudioBlob(
    blob: Blob,
    mime: String,
): Blob

@JsFun(
    "() => (typeof AbortController === 'function') ? new AbortController() : null",
)
private external fun createAbortController(): JsAny?

@JsFun(
    "(controller) => { if (controller && typeof controller.abort === 'function') controller.abort(); }",
)
private external fun abortRequest(controller: JsAny?)

@JsFun(
    "(url, controller, onOk, onErr) => { " +
        "const options = controller ? { signal: controller.signal } : undefined; " +
        "fetch(url, options)" +
        ".then(response => { if (!response.ok) throw new Error('HTTP ' + response.status); return response.blob(); })" +
        ".then(blob => onOk(blob))" +
        ".catch(error => onErr(error)); " +
        "}",
)
private external fun fetchAudioBlob(
    url: String,
    controller: JsAny?,
    onOk: (Blob) -> Unit,
    onErr: (JsAny?) -> Unit,
)

private fun audioMimeType(path: String): String =
    when (path.substringAfterLast('.', "").lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        "wav" -> "audio/wav"
        "ogg" -> "audio/ogg"
        "flac" -> "audio/flac"
        else -> "audio/mpeg"
    }

/** 随站点打包的 Compose 资源音频地址：相对当前页面目录拼接并保留中文路径分段编码。 */
private fun bundledAudioUrl(path: String): String {
    val base = document.baseURI.substringBefore('#').substringBefore('?')
    val dir = if (base.endsWith("/")) base else base.substringBeforeLast("/") + "/"
    return dir + BUNDLED_AUDIO_RESOURCE_DIR + "/" + encodeAudioPath(path.trimStart('/'))
}

private fun resolvedAudioUrl(path: String): String = if (builtInAudioUsesBundledResources) bundledAudioUrl(path) else audioUrl(path)

/**
 * 基于 HTMLAudioElement 的播放引擎。默认读取站点同源 Workers Static Assets 中的内置音频，
 * 若配置了远程 `AUDIO_BASE_URL` 则改走远程 HTTPS 加载。
 *
 * 部分静态托管对 Range 请求可能返回 200 全量而不是 206，浏览器无法原生 seek（拖动后总从头播放）。
 * 仅在用户首次拖动进度条时把当前音频整包取回成 Blob URL 并在 `loadedmetadata` 后跳转：
 * - 不在每次播放后预取整包 Blob，避免正常播放产生双倍流量；
 * - `playsinline` / `webkit-playsinline` 让 iOS WebKit 留在页面内播放；
 * - 切到 Blob 源后等待 `loadedmetadata` 再设置 `currentTime`，兼容 Safari；
 * - 服务端未返回正确音频 MIME（如 `octet-stream`）时补正 Blob 类型，避免 WebKit 拒播。
 */
class WasmAudioEngine : AudioEngine {
    private val audio: HTMLAudioElement =
        document.createElement("audio") as HTMLAudioElement
    private var generation = 0
    private var streamUrl = ""
    private var blobUrl: String? = null
    private var blobAttached = false
    private var blobRequestInFlight = false
    private var blobFetchController: JsAny? = null
    private var pendingSeekMs: Long? = null
    private var deferredSeekMs: Long? = null
    private var resumeAfterDeferredSeek = false

    override var onInterrupted: (() -> Unit)? = null
    override var onCompleted: (() -> Unit)? = null
    override var onError: ((String) -> Unit)? = null

    /** Web 端没有系统媒体控制链路（不接 MediaSession API），保持为空。 */
    override var onTransportCommand: ((playing: Boolean) -> Unit)? = null

    init {
        audio.setAttribute("playsinline", "")
        audio.setAttribute("webkit-playsinline", "")
        audio.addEventListener(
            "ended",
            {
                AppLog.i(AppLogTag.AUDIO) { "WebAudio 事件 ended" }
                onCompleted?.invoke()
            },
        )
        audio.addEventListener(
            "error",
            {
                AppLog.e(AppLogTag.AUDIO, "WebAudio 事件 error（解码或加载失败）")
                deferredSeekMs = null
                resumeAfterDeferredSeek = false
                onError?.invoke("播放失败（解码或加载失败）")
            },
        )
        audio.addEventListener(
            "loadedmetadata",
            {
                AppLog.d(AppLogTag.AUDIO) { "WebAudio 事件 loadedmetadata duration=${audio.duration}s" }
                applyDeferredSeekIfReady()
            },
        )
        audio.addEventListener(
            "canplay",
            {
                AppLog.d(AppLogTag.AUDIO) { "WebAudio 事件 canplay readyState=${audio.readyState}" }
                applyDeferredSeekIfReady()
            },
        )
    }

    override fun release() {
        generation++
        cancelBlobFetch()
        pendingSeekMs = null
        deferredSeekMs = null
        resumeAfterDeferredSeek = false
        revokeBlobUrl()
        audio.pause()
    }

    override fun play(
        path: String,
        title: String,
    ) {
        generation++
        cancelBlobFetch()
        pendingSeekMs = null
        deferredSeekMs = null
        resumeAfterDeferredSeek = false
        revokeBlobUrl()
        streamUrl = resolvedAudioUrl(path)
        audio.src = streamUrl
        audio.load()
        AppLog.i(AppLogTag.AUDIO) { "WebAudio.play title=$title path=$path url=$streamUrl" }
        // HTMLAudioElement.play() 返回 Promise；浏览器自动播放策略会拒绝，
        // 必须 catch 才能把失败暴露给 UI（否则用户只看到按钮状态变了但没有声音）。
        val playGeneration = generation
        audio
            .play()
            .catch<JsAny?> { error ->
                AppLog.e(AppLogTag.AUDIO, "WebAudio.play 被浏览器拒绝：$title（$error）")
                if (playGeneration == generation) onError?.invoke("播放失败：$title")
                null
            }.let { }
    }

    override fun pause() {
        AppLog.i(AppLogTag.AUDIO) { "WebAudio.pause currentTime=${(audio.currentTime * MILLIS_PER_SECOND).toLong()}ms" }
        audio.pause()
    }

    override fun resume() {
        AppLog.i(AppLogTag.AUDIO) { "WebAudio.resume currentTime=${(audio.currentTime * MILLIS_PER_SECOND).toLong()}ms" }
        audio
            .play()
            .catch<JsAny?> { error ->
                AppLog.e(AppLogTag.AUDIO, "WebAudio.resume 被浏览器拒绝：$error")
                onError?.invoke("恢复播放失败")
                null
            }.let { }
    }

    override fun stop() {
        AppLog.i(AppLogTag.AUDIO) { "WebAudio.stop" }
        generation++
        cancelBlobFetch()
        pendingSeekMs = null
        deferredSeekMs = null
        resumeAfterDeferredSeek = false
        audio.pause()
        audio.currentTime = START_POSITION_SECONDS
        revokeBlobUrl()
    }

    private fun cancelBlobFetch() {
        blobFetchController?.let(::abortRequest)
        blobFetchController = null
        blobRequestInFlight = false
    }

    override fun seekTo(positionMs: Long) {
        val targetMs = positionMs.coerceAtLeast(0L)
        val cachedUrl = blobUrl
        AppLog.i(AppLogTag.AUDIO) { "WebAudio.seekTo target=${targetMs}ms blob已缓存=${cachedUrl != null}" }
        if (cachedUrl != null) {
            applyBlobSeek(cachedUrl, targetMs)
            return
        }
        pendingSeekMs = targetMs
        if (!blobRequestInFlight) startBlobFetch()
    }

    private fun startBlobFetch() {
        blobRequestInFlight = true
        loadBlobForSeek()
    }

    private fun loadBlobForSeek() {
        val expectedGeneration = generation
        val sourceUrl = streamUrl
        val controller = createAbortController()
        blobFetchController = controller
        fetchAudioBlob(
            url = sourceUrl,
            controller = controller,
            onOk = { blob ->
                if (expectedGeneration == generation) {
                    blobFetchController = null
                    val playable = ensureAudioBlob(blob, audioMimeType(sourceUrl))
                    val objectUrl = URL.createObjectURL(playable)
                    blobUrl = objectUrl
                    blobRequestInFlight = false
                    AppLog.i(AppLogTag.AUDIO) { "WebAudio 整包 Blob 缓存完成（seek 内存随机访问可用）" }
                    val targetMs = pendingSeekMs
                    pendingSeekMs = null
                    if (targetMs != null) applyBlobSeek(objectUrl, targetMs)
                }
            },
            onErr = { error ->
                blobLoadFailed(expectedGeneration, error)
            },
        )
    }

    private fun blobLoadFailed(
        expectedGeneration: Int,
        error: JsAny?,
    ) {
        if (expectedGeneration != generation) return
        blobFetchController = null
        blobRequestInFlight = false
        pendingSeekMs = null
        deferredSeekMs = null
        AppLog.w("AudioEngine", "音频整包缓存失败，保留流式播放：$error", null)
    }

    private fun applyBlobSeek(
        url: String,
        targetMs: Long,
    ) {
        val shouldResume = !audio.paused
        if (blobAttached) {
            // 同一 Blob 源内的后续拖动：元数据已就绪，直接跳转。
            AppLog.d(AppLogTag.AUDIO) { "WebAudio 在已挂载的 Blob 源内跳转 → ${targetMs}ms" }
            trySetCurrentTime(targetMs)
            return
        }
        AppLog.i(AppLogTag.AUDIO) { "WebAudio 切换到 Blob 源并等待元数据后跳转：target=${targetMs}ms shouldResume=$shouldResume" }
        blobAttached = true
        deferredSeekMs = targetMs
        resumeAfterDeferredSeek = shouldResume
        audio.src = url
        audio.load()
        applyDeferredSeekIfReady()
    }

    private fun applyDeferredSeekIfReady() {
        val targetMs = deferredSeekMs ?: return
        if (!blobAttached || audio.readyState < READY_STATE_METADATA) return
        val shouldResume = resumeAfterDeferredSeek
        if (!trySetCurrentTime(targetMs)) {
            deferredSeekMs = null
            resumeAfterDeferredSeek = false
            return
        }
        deferredSeekMs = null
        resumeAfterDeferredSeek = false
        if (shouldResume) {
            audio
                .play()
                .catch<JsAny?> { error ->
                    AppLog.w("AudioEngine", "切到内存副本后恢复播放被浏览器拦截：$error", null)
                    null
                }.let { }
        }
    }

    private fun trySetCurrentTime(targetMs: Long): Boolean =
        try {
            audio.currentTime = targetMs / MILLIS_PER_SECOND
            true
        } catch (error: Throwable) {
            AppLog.w("AudioEngine", "设置音频播放位置失败：$error", null)
            false
        }

    private fun revokeBlobUrl() {
        blobUrl?.let { URL.revokeObjectURL(it) }
        blobUrl = null
        blobAttached = false
    }

    override val isPlaying: Boolean
        get() = !audio.paused

    override val positionMs: Long
        get() = pendingSeekMs ?: deferredSeekMs ?: (audio.currentTime * MILLIS_PER_SECOND).toLong()

    override val durationMs: Long
        get() =
            if (audio.duration.isNaN() || audio.duration.isInfinite()) {
                0L
            } else {
                (audio.duration * MILLIS_PER_SECOND).toLong()
            }
}
