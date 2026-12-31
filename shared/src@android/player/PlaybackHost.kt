package com.tutupai.newnana.player

import android.content.Context
import android.content.Intent
import com.tutupai.newnana.util.AppLog

/**
 * 播放引擎 ⇄ 前台服务 的进程内桥。
 *
 * 通知栏 / 锁屏 / 蓝牙耳机发起的播放暂停必须作用在**同一个** MediaPlayer 上，
 * 而 MediaPlayer 由 PlayerController 持有。跨组件共享实例有两条路：
 * Binder（AIDL）或进程内单例。前台服务与 App 同进程，故选后者——直接读写本对象，
 * 省掉序列化状态带来的同步问题（通知上的状态永远等于引擎真实状态）。
 *
 * 状态字段全部 `@Volatile`：写来自主线程（UI 操作），读来自服务/Binder 线程（通知刷新）。
 */
object PlaybackHost {
    @Volatile private var engineRef: AudioEngine? = null

    @Volatile private var serviceRef: PlaybackService? = null

    @Volatile private var playing: Boolean = false

    @Volatile private var running: Boolean = false

    @Volatile private var trackTitle: String = ""

    @Volatile private var position: Long = 0L

    @Volatile private var duration: Long = 0L

    /**
     * 屏蔽回传标记：服务侧处理通知按钮时，会调用 engine.pause() 等方法，
     * 而 engine 又会回调本对象的 pausePlayback()。若不屏蔽就会「服务 → 引擎 → 服务」死循环。
     */
    @Volatile private var suppressDispatch: Boolean = false

    val engine: AudioEngine? get() = engineRef
    val isPlaying: Boolean get() = playing

    /** 服务是否处于前台运行态（决定是否需要刷新通知）。 */
    val isRunning: Boolean get() = running
    val title: String get() = trackTitle
    val positionMs: Long get() = position
    val durationMs: Long get() = duration

    fun attach(engine: AudioEngine) {
        engineRef = engine
    }

    fun detach(engine: AudioEngine) {
        if (engineRef === engine) engineRef = null
    }

    fun attachService(service: PlaybackService) {
        serviceRef = service
    }

    fun detachService(service: PlaybackService) {
        if (serviceRef === service) serviceRef = null
    }

    /** 引擎侧状态变更的统一入口：由 UI 触发的播放/暂停/停止都走这里。 */
    fun startPlayback(
        context: Context,
        title: String,
    ) {
        markPlaying(title)
        val service = serviceRef
        if (service != null) {
            service.syncFromHost(foreground = true)
        } else {
            startService(context, title)
        }
    }

    fun pausePlayback(context: Context) {
        if (!playing && running) return
        playing = false
        if (suppressDispatch) return
        serviceRef?.syncFromHost(foreground = false)
    }

    fun resumePlayback(context: Context) {
        if (playing) return
        playing = true
        if (suppressDispatch) return
        serviceRef?.syncFromHost(foreground = true)
    }

    fun stopPlayback(context: Context) {
        val wasRunning = running
        markStopped()
        if (suppressDispatch) return
        if (wasRunning) serviceRef?.stopFromHost()
    }

    /** 进度只更新内存快照，由服务按需读取——避免每次轮询都跨进程推通知（1s 一次的 binder 调用会明显耗电）。 */
    fun updateProgress(
        positionMs: Long,
        durationMs: Long,
    ) {
        position = positionMs
        duration = durationMs
    }

    fun markPlaying(title: String) {
        if (title.isNotBlank()) trackTitle = title
        playing = true
        running = true
    }

    fun markPaused() {
        playing = false
    }

    fun markStopped() {
        playing = false
        running = false
        position = 0L
        duration = 0L
    }

    /** 服务处理通知按钮时包裹引擎调用，避免引擎回推服务造成死循环。 */
    fun withoutDispatch(block: () -> Unit) {
        suppressDispatch = true
        try {
            block()
        } finally {
            suppressDispatch = false
        }
    }

    private fun startService(
        context: Context,
        title: String,
    ) {
        val intent =
            Intent(context, PlaybackService::class.java)
                .setAction(PlaybackService.ACTION_START)
                .putExtra(PlaybackService.EXTRA_TITLE, title)
        try {
            // minSdk 33，直接调用 API 26+ 的 startForegroundService，无需 ContextCompat。
            context.startForegroundService(intent)
        } catch (e: Exception) {
            // Android 12+ 在后台启动前台服务会被拒绝（用户点击播放时 App 一般在前台，
            // 但通知栏恢复播放等场景仍可能触发）。降级为普通服务，音频照常播放，
            // 只是失去「不被回收」的保障，不应中断播放。
            AppLog.w("PlaybackHost", "startForegroundService 失败，降级为 startService", e)
            try {
                context.startService(intent)
            } catch (e2: Exception) {
                AppLog.e("PlaybackHost", "startService 也失败，后台播放不可用", e2)
            }
        }
    }
}
