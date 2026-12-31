package com.tutupai.newnana.player

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.tutupai.newnana.data.importedStoredRef
import com.tutupai.newnana.platform.PlatformContext
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import com.tutupai.newnana.util.bestEffort
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

actual fun createAudioEngine(): AudioEngine = AndroidAudioEngine(PlatformContext.appContext)

/** 解析完成的内置/导入音频数据源；随包资源走 AssetFileDescriptor，导入曲目走本地路径，R2 配置走 URL。 */
private sealed interface ResolvedAudioSource {
    data class RemoteUrl(
        val url: String,
    ) : ResolvedAudioSource

    data class LocalFile(
        val path: String,
    ) : ResolvedAudioSource

    data class BundledAsset(
        val descriptor: AssetFileDescriptor,
    ) : ResolvedAudioSource
}

/**
 * 基于 MediaPlayer 的播放引擎：内置曲目从 Cloudflare R2 远程加载（[audioUrl]），
 * 导入曲目直接播放应用私有目录下的本地文件。
 *
 * - 数据源解析（URL 拼接 / 导入文件校验）在后台单线程完成，焦点由 [AudioFocusController] 管理；
 * - MediaPlayer 的创建、prepareAsync 与回调始终留在主线程；
 * - 通过播放意图（`wantPlaying`）与准备状态（`prepared`）处理准备期间暂停/恢复，避免用户已暂停却继续出声；
 * - 通过完成/错误监听上报异步结果，`release` 释放原生资源与前台服务。
 */
class AndroidAudioEngine internal constructor(
    private val context: Context,
    private val createPlayer: () -> MediaPlayer,
    private val prepareExecutor: Executor,
    private val mainHandler: Handler,
) : AudioEngine {
    constructor(context: Context) : this(
        context = context,
        createPlayer = { MediaPlayer() },
        prepareExecutor =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "NewNana-AudioPrepare").apply { isDaemon = true }
            },
        mainHandler = Handler(Looper.getMainLooper()),
    )

    @Volatile private var player: MediaPlayer? = null
    private var activeAssetFd: AssetFileDescriptor? = null

    override var onInterrupted: (() -> Unit)? = null
    override var onCompleted: (() -> Unit)? = null
    override var onError: ((String) -> Unit)? = null
    override var onTransportCommand: ((Boolean) -> Unit)? = null

    init {
        // 把自身挂到进程内桥上，前台服务（通知/锁屏/蓝牙）才能作用到同一个 MediaPlayer。
        PlaybackHost.attach(this)
    }

    /** 用户对当前曲目的播放意图；暂停/停止会将其置为 false。 */
    @Volatile private var wantPlaying: Boolean = false

    /** 当前数据源是否已进入 Prepared 及之后的状态（此时才允许 start/pause/seek）。 */
    @Volatile private var prepared: Boolean = false

    @Volatile private var currentTitle: String = ""

    /** 每次 play/stop/release 递增；后台解析数据源完成后据此丢弃过期请求。 */
    @Volatile private var generation: Long = 0L

    private val focus =
        AudioFocusController(
            context = context,
            isActive = { player?.isPlaying == true || (wantPlaying && !prepared) },
            pause = { pause() },
            onInterrupted = { onInterrupted?.invoke() },
        )

    private fun ensurePlayer(): MediaPlayer {
        var p = player
        if (p == null) {
            p =
                createPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes
                            .Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                }
            player = p
        }
        return p
    }

    override fun play(
        path: String,
        title: String,
    ) {
        val p = ensurePlayer()
        val requestGeneration = ++generation
        currentTitle = title
        wantPlaying = true
        prepared = false
        AppLog.i(AppLogTag.AUDIO) { "AndroidAudio.play title=$title path=$path generation=$requestGeneration" }
        runCatching { p.reset() }.onFailure { error ->
            AppLog.w("AudioEngine", "切歌前重置失败", error)
        }
        closeActiveAsset()
        try {
            prepareExecutor.execute {
                val dataSource =
                    try {
                        resolveDataSource(path)
                    } catch (e: Exception) {
                        mainHandler.post {
                            if (requestGeneration == generation) {
                                failPlayback(p, title, path, e)
                            }
                        }
                        return@execute
                    }
                mainHandler.post {
                    if (requestGeneration != generation) {
                        closeSource(dataSource)
                        return@post
                    }
                    startPreparing(p, dataSource, title, path, requestGeneration)
                }
            }
        } catch (e: Exception) {
            failPlayback(p, title, path, e)
        }
    }

    /** 导入曲目使用 filesDir 下的本地文件；内置曲目优先读随包资源，未打包时回退到远程 URL。 */
    private fun resolveDataSource(path: String): ResolvedAudioSource {
        val storedRef = importedStoredRef(path)
        if (storedRef.isNotEmpty()) {
            val file = File(storedRef)
            require(file.isFile) { "导入音频文件已丢失：${file.name}" }
            return ResolvedAudioSource.LocalFile(file.absolutePath)
        }
        if (builtInAudioUsesBundledResources) {
            val assetPath = "$BUNDLED_AUDIO_RESOURCE_DIR/${path.trimStart('/')}"
            val descriptor = runCatching { context.assets.openFd(assetPath) }.getOrNull()
            if (descriptor != null) return ResolvedAudioSource.BundledAsset(descriptor)
            AppLog.w("AudioEngine", "随包音频资源不存在，回退远程地址：$assetPath", null)
        }
        return ResolvedAudioSource.RemoteUrl(audioUrl(path))
    }

    private fun closeSource(source: ResolvedAudioSource) {
        if (source is ResolvedAudioSource.BundledAsset) {
            try {
                source.descriptor.close()
            } catch (_: Exception) {
                // 释放旧请求的音频描述符失败不影响后续播放。
            }
        }
    }

    private fun closeActiveAsset() {
        val descriptor = activeAssetFd ?: return
        activeAssetFd = null
        try {
            descriptor.close()
        } catch (_: Exception) {
            // 关闭已失效的描述符可忽略。
        }
    }

    private fun startPreparing(
        p: MediaPlayer,
        dataSource: ResolvedAudioSource,
        title: String,
        path: String,
        requestGeneration: Long,
    ) {
        try {
            p.reset()
            when (dataSource) {
                is ResolvedAudioSource.RemoteUrl -> {
                    p.setDataSource(dataSource.url)
                }

                is ResolvedAudioSource.LocalFile -> {
                    p.setDataSource(dataSource.path)
                }

                is ResolvedAudioSource.BundledAsset -> {
                    closeActiveAsset()
                    activeAssetFd = dataSource.descriptor
                    p.setDataSource(
                        dataSource.descriptor.fileDescriptor,
                        dataSource.descriptor.startOffset,
                        dataSource.descriptor.length,
                    )
                }
            }
            p.setOnPreparedListener { mp ->
                if (mp != player || requestGeneration != generation) return@setOnPreparedListener
                prepared = true
                AppLog.i(AppLogTag.AUDIO) {
                    "AndroidAudio 准备完成 title=$title duration=${mp.duration}ms wantPlaying=$wantPlaying"
                }
                // 准备期间用户可能已暂停/停止/切歌，此时保持 Prepared 状态等待 resume。
                if (!wantPlaying) return@setOnPreparedListener
                if (!focus.request()) {
                    // 焦点申请失败或在准备期间被永久夺走：不启动播放，把状态回退给上层。
                    AppLog.w(AppLogTag.AUDIO, "AndroidAudio 音频焦点申请失败，回退播放意图：$title")
                    wantPlaying = false
                    PlaybackHost.pausePlayback(context)
                    onInterrupted?.invoke()
                    return@setOnPreparedListener
                }
                try {
                    mp.start()
                    AppLog.i(AppLogTag.AUDIO) { "AndroidAudio 开始输出：$title" }
                } catch (e: Exception) {
                    wantPlaying = false
                    prepared = false
                    AppLog.e("AudioEngine", "启动播放失败", e)
                    PlaybackHost.stopPlayback(context)
                    onError?.invoke(e.message ?: "播放失败")
                }
            }
            p.setOnCompletionListener {
                if (it == player && requestGeneration == generation) onCompleted?.invoke()
            }
            p.setOnErrorListener { mp, what, extra ->
                if (mp != player || requestGeneration != generation) return@setOnErrorListener true
                AppLog.e("AudioEngine", "MediaPlayer error what=$what extra=$extra", null)
                prepared = false
                wantPlaying = false
                // 异步失败时上层会把状态回滚为 Idle，服务若不跟着收掉，会留下幽灵通知。
                PlaybackHost.stopPlayback(context)
                onError?.invoke("播放失败（$what/$extra）：$title")
                true
            }
            // 准备期间若用户已暂停，就先不抢焦点；恢复播放时 resume() 会重新申请。
            if (wantPlaying) focus.request()
            p.prepareAsync()
            // 数据源解析成功且已发起 prepareAsync 后才提升前台服务：解析失败不会留下幽灵通知。
            if (wantPlaying) PlaybackHost.startPlayback(context, title)
        } catch (e: Exception) {
            failPlayback(p, title, path, e)
        }
    }

    private fun failPlayback(
        p: MediaPlayer,
        title: String,
        path: String,
        error: Exception,
    ) {
        if (p == player) {
            prepared = false
            wantPlaying = false
            bestEffort(AppLogTag.AUDIO, "失败后重置 MediaPlayer") { p.reset() }
            closeActiveAsset()
        }
        AppLog.e("AudioEngine", "播放失败：$path", error)
        PlaybackHost.stopPlayback(context)
        onError?.invoke(error.message ?: "播放失败：$title")
    }

    override fun pause() {
        AppLog.i(AppLogTag.AUDIO) { "AndroidAudio.pause title=$currentTitle" }
        wantPlaying = false
        bestEffort(AppLogTag.AUDIO, "暂停 MediaPlayer") { player?.let { if (it.isPlaying) it.pause() } }
        // 手动暂停即主动让出焦点；否则后台会残留「已持有音频焦点」状态。
        focus.abandon()
        // 同步通知/锁屏状态（suppressDispatch 时由服务自己收回，不会递归）。
        PlaybackHost.pausePlayback(context)
    }

    override fun resume() {
        val p = player ?: return
        AppLog.i(AppLogTag.AUDIO) { "AndroidAudio.resume title=$currentTitle prepared=$prepared" }
        try {
            wantPlaying = true
            if (!focus.request()) {
                wantPlaying = false
                onInterrupted?.invoke()
                return
            }
            // 仍在后台解析数据源或异步准备中时不调用 start()，由 onPrepared 根据 wantPlaying 启动。
            if (prepared) p.start()
            if (PlaybackHost.isRunning) {
                PlaybackHost.resumePlayback(context)
            } else {
                // 例如用户在解析数据源期间就点了暂停，此时前台服务尚未启动。
                PlaybackHost.startPlayback(context, currentTitle)
            }
        } catch (e: Exception) {
            wantPlaying = false
            AppLog.e("AudioEngine", "恢复播放失败", e)
            PlaybackHost.pausePlayback(context)
            onError?.invoke(e.message ?: "恢复播放失败")
        }
    }

    override fun stop() {
        AppLog.i(AppLogTag.AUDIO) { "AndroidAudio.stop title=$currentTitle" }
        generation++
        wantPlaying = false
        prepared = false
        bestEffort(AppLogTag.AUDIO, "停止 MediaPlayer") { player?.stop() }
        bestEffort(AppLogTag.AUDIO, "停止后重置 MediaPlayer") { player?.reset() }
        closeActiveAsset()
        focus.abandon()
        PlaybackHost.stopPlayback(context)
    }

    override fun seekTo(positionMs: Long) {
        if (!prepared) return
        AppLog.i(AppLogTag.AUDIO) { "AndroidAudio.seekTo target=${positionMs}ms" }
        bestEffort(AppLogTag.AUDIO, "跳转进度") {
            player?.seekTo(positionMs.toInt())
            PlaybackHost.updateProgress(positionMs, durationMs)
        }
    }

    override val isPlaying: Boolean
        get() =
            try {
                player?.isPlaying == true
            } catch (_: Exception) {
                false
            }

    override val positionMs: Long
        get() =
            try {
                player?.currentPosition?.toLong() ?: 0L
            } catch (_: Exception) {
                0L
            }

    override val durationMs: Long
        get() =
            try {
                player?.duration?.toLong() ?: 0L
            } catch (_: Exception) {
                0L
            }

    override fun release() {
        generation++
        wantPlaying = false
        prepared = false
        (prepareExecutor as? ExecutorService)?.shutdownNow()
        // 先停服务再放引擎：服务里若还有 ACTION_* 待处理，会拿到已释放的 MediaPlayer。
        bestEffort(AppLogTag.AUDIO, "停止前台服务") { PlaybackHost.stopPlayback(context) }
        bestEffort(AppLogTag.AUDIO, "释放音频焦点") { focus.abandon() }
        bestEffort(AppLogTag.AUDIO, "释放 MediaPlayer") { player?.release() }
        player = null
        closeActiveAsset()
        PlaybackHost.detach(this)
    }
}
