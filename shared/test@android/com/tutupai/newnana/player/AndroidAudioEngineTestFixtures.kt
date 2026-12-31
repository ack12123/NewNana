package com.tutupai.newnana.player

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.util.concurrent.Executor

/** AudioEngine 测试替身：手动推进的后台执行器与只覆盖用到方法的 MediaPlayer 子类。 */
internal class ManualExecutor : Executor {
    private val queue = ArrayDeque<Runnable>()
    val pending: Int get() = queue.size

    override fun execute(command: Runnable) {
        queue.addLast(command)
    }

    fun runAll() {
        while (queue.isNotEmpty()) queue.removeFirst().run()
    }
}

/** 只覆盖 AudioEngine 用到的方法；super 的真实 MediaPlayer 仅由 Robolectric shadow 托管。 */
internal class FakeMediaPlayer : MediaPlayer() {
    var loadedPath: String? = null
    var prepareAsyncCalls = 0
    var startCalls = 0
    var pauseCalls = 0
    var stopCalls = 0
    var releaseCalls = 0
    private var playing = false
    private var preparedListener: OnPreparedListener? = null
    private var errorListener: OnErrorListener? = null

    override fun setAudioAttributes(attributes: AudioAttributes?) = Unit

    override fun reset() {
        loadedPath = null
        playing = false
        preparedListener = null
        errorListener = null
    }

    override fun setDataSource(path: String?) {
        loadedPath = path
    }

    override fun setOnPreparedListener(listener: OnPreparedListener?) {
        preparedListener = listener
    }

    override fun setOnCompletionListener(listener: OnCompletionListener?) = Unit

    override fun setOnErrorListener(listener: OnErrorListener?) {
        errorListener = listener
    }

    override fun prepareAsync() {
        prepareAsyncCalls++
    }

    override fun start() {
        check(prepareAsyncCalls > 0) { "start before prepareAsync" }
        startCalls++
        playing = true
    }

    override fun pause() {
        pauseCalls++
        playing = false
    }

    override fun stop() {
        stopCalls++
        playing = false
    }

    override fun isPlaying(): Boolean = playing

    override fun getCurrentPosition(): Int = 0

    override fun getDuration(): Int = 0

    override fun seekTo(msec: Int) = Unit

    override fun release() {
        releaseCalls++
        playing = false
    }

    fun completePrepare() {
        preparedListener?.onPrepared(this)
    }

    fun triggerError(
        what: Int,
        extra: Int,
    ) {
        errorListener?.onError(this, what, extra)
    }
}
