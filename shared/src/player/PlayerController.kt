package com.tutupai.newnana.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import com.tutupai.newnana.util.bestEffort

/** 播放状态机。 */
enum class PlaybackStatus { Idle, Playing, Paused }

/**
 * 播放状态宿主：严格的状态流转 + 进度/seek + 错误处理。
 * 与引擎解耦——注入假 AudioEngine 即可对状态机做单元测试。
 */
class PlayerController(
    private val engine: AudioEngine = createAudioEngine(),
) {
    init {
        // 系统打断（如音频焦点丢失）时把状态同步为暂停，避免 UI 与引擎状态错位。
        engine.onInterrupted = {
            AppLog.i(AppLogTag.PLAYER) { "音频焦点被系统打断 → 状态同步为暂停（当前 status=$status）" }
            if (status == PlaybackStatus.Playing) status = PlaybackStatus.Paused
        }
        // 引擎事件驱动状态：自然播完 / 异步失败都必须在 UI 上立刻反映，
        // 否则会停留在「正在播放」或「已暂停」的假状态。
        engine.onCompleted = {
            AppLog.i(AppLogTag.PLAYER) { "自然播完：${currentTrack?.name.orEmpty()}" }
            onPlaybackCompleted()
        }
        // 通知栏 / 锁屏 / 蓝牙耳机发起的播放暂停会直接改引擎状态，
        // 这里把它映射回状态机，否则界面会与现实不一致（最典型：通知栏暂停后 App 仍显示「播放中」）。
        engine.onTransportCommand = { playing ->
            AppLog.i(AppLogTag.PLAYER) { "外部媒体控制（通知栏/锁屏/耳机）→ playing=$playing" }
            when {
                playing && currentTrack != null -> status = PlaybackStatus.Playing
                !playing && status == PlaybackStatus.Playing -> status = PlaybackStatus.Paused
            }
        }
        engine.onError = { message ->
            AppLog.e(AppLogTag.PLAYER, "播放出错：$message")
            error = message
            status = PlaybackStatus.Idle
            currentTrack = null
            positionMs = 0L
            durationMs = 0L
        }
    }

    var currentTrack by mutableStateOf<Track?>(null)
        private set

    var status by mutableStateOf(PlaybackStatus.Idle)
        private set

    var positionMs by mutableStateOf(0L)
        private set

    var durationMs by mutableStateOf(0L)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    val isPlaying: Boolean get() = status == PlaybackStatus.Playing

    fun isCurrent(track: Track): Boolean = currentTrack?.path == track.path

    /** 同一首：播放中→暂停，暂停中→继续；不同→切换播放。 */
    fun toggle(track: Track) {
        when {
            isCurrent(track) && status == PlaybackStatus.Playing -> pause()
            isCurrent(track) && status == PlaybackStatus.Paused -> resume()
            else -> play(track)
        }
    }

    fun play(track: Track) {
        if (isCurrent(track) && status == PlaybackStatus.Paused) {
            resume()
            return
        }
        AppLog.i(AppLogTag.PLAYER) { "请求播放：${track.name}（path=${track.path}）" }
        error = null
        positionMs = 0L
        durationMs = 0L
        try {
            engine.play(track.path, track.name)
            currentTrack = track
            status = PlaybackStatus.Playing
            AppLog.i(AppLogTag.PLAYER) { "开始播放：${track.name} status=Playing" }
        } catch (e: Exception) {
            currentTrack = null
            status = PlaybackStatus.Idle
            positionMs = 0L
            durationMs = 0L
            error = e.message ?: "播放失败：${track.name}"
            AppLog.e(AppLogTag.PLAYER, "播放失败：${track.name}", e)
        }
    }

    fun pause() {
        if (status != PlaybackStatus.Playing) return
        AppLog.i(AppLogTag.PLAYER) { "暂停：${currentTrack?.name.orEmpty()} position=${positionMs}ms" }
        engine.pause()
        status = PlaybackStatus.Paused
    }

    fun resume() {
        if (status != PlaybackStatus.Paused) return
        AppLog.i(AppLogTag.PLAYER) { "恢复播放：${currentTrack?.name.orEmpty()} position=${positionMs}ms" }
        engine.resume()
        status = PlaybackStatus.Playing
    }

    fun stop() {
        AppLog.i(AppLogTag.PLAYER) { "停止播放：${currentTrack?.name.orEmpty()}" }
        engine.stop()
        currentTrack = null
        status = PlaybackStatus.Idle
        positionMs = 0L
        durationMs = 0L
        error = null
    }

    /** 删除导入音频后，仅停止正引用该路径的曲目。 */
    fun stopIfCurrent(path: String): Boolean {
        if (currentTrack?.path != path) return false
        AppLog.i(AppLogTag.PLAYER) { "当前曲目被删除，停止播放：$path" }
        stop()
        return true
    }

    /** 释放底层引擎资源（MediaPlayer 等），应在宿主离开组合时调用。 */
    fun release() {
        AppLog.i(AppLogTag.PLAYER) { "释放播放器引擎" }
        bestEffort(AppLogTag.PLAYER, "释放播放器引擎") { engine.release() }
        currentTrack = null
        status = PlaybackStatus.Idle
        positionMs = 0L
        durationMs = 0L
        error = null
    }

    fun seekTo(ms: Long) {
        if (status == PlaybackStatus.Idle) return
        val upper = if (durationMs > 0) durationMs else ms
        val target = ms.coerceIn(0L, upper)
        AppLog.i(AppLogTag.PLAYER) { "进度跳转：${currentTrack?.name.orEmpty()} → ${target}ms（请求 ${ms}ms，时长 ${durationMs}ms）" }
        engine.seekTo(target)
        positionMs = target
    }

    /** 由 UI 轮询调用：从引擎拉取进度，并检测自然播放结束。 */
    fun refreshProgress() {
        val d = engine.durationMs.coerceAtLeast(0L)
        durationMs = d
        val p = engine.positionMs.coerceAtLeast(0L)
        positionMs = if (d > 0) p.coerceIn(0L, d) else p
    }

    private fun onPlaybackCompleted() {
        // 自然播完同样要让出音频焦点，否则焦点会一直挂在本应用上。
        AppLog.i(AppLogTag.PLAYER) { "播放完成 → 释放音频焦点并回到 Idle：${currentTrack?.name.orEmpty()}" }
        engine.stop()
        status = PlaybackStatus.Idle
        currentTrack = null
        positionMs = 0L
    }
}

/**
 * 进程级播放控制器持有者。
 *
 * 播放器必须跨 Activity 重建存活：横竖屏旋转、深色模式切换都会重建 Activity 并销毁组合。
 * 若把控制器放在 `remember` 里并在 `onDispose` 释放，旋转一次就会 `release()` →
 * 音乐中断、通知消失，后台播放形同虚设。
 *
 * 因此改为进程内单例：MediaPlayer 与前台服务的生命周期都跟随进程，
 * 由进程退出统一回收（这也是音乐类 App 的常规做法）。
 */
private object PlayerHolder {
    val controller: PlayerController by lazy { PlayerController() }
}

/**
 * 取得全局唯一的播放控制器。
 *
 * 注意：**不要在这里 release**。需要主动停止请调 `controller.stop()`；
 * 仅当确定要放弃播放能力时（如退出登录、切换账号）才调 `controller.release()`。
 */
@Composable
fun rememberPlayerController(): PlayerController = remember { PlayerHolder.controller }
