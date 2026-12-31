package com.tutupai.newnana.testing

import com.tutupai.newnana.player.AudioEngine

/** 内存假引擎：记录调用、可编排抛错、可手动触发四个回调。 */
class FakeAudioEngine : AudioEngine {
    data class PlayCall(
        val path: String,
        val title: String,
    )

    val playCalls = mutableListOf<PlayCall>()
    var pauseCalls = 0
    var resumeCalls = 0
    var stopCalls = 0
    var releaseCalls = 0
    val seekCalls = mutableListOf<Long>()

    /** 非空时 play() 抛出，用于驱动同步失败分支。 */
    var throwOnPlay: Exception? = null

    /** 非空时 release() 抛出，用于验证 release 吞掉引擎异常。 */
    var throwOnRelease: Exception? = null

    override var onInterrupted: (() -> Unit)? = null
    override var onCompleted: (() -> Unit)? = null
    override var onError: ((String) -> Unit)? = null
    override var onTransportCommand: ((Boolean) -> Unit)? = null

    override var isPlaying = false
    override var positionMs = 0L
    override var durationMs = 0L

    override fun play(
        path: String,
        title: String,
    ) {
        throwOnPlay?.let { throw it }
        playCalls += PlayCall(path, title)
        isPlaying = true
    }

    override fun pause() {
        pauseCalls++
        isPlaying = false
    }

    override fun resume() {
        resumeCalls++
        isPlaying = true
    }

    override fun stop() {
        stopCalls++
        isPlaying = false
    }

    override fun seekTo(positionMs: Long) {
        seekCalls += positionMs
    }

    override fun release() {
        throwOnRelease?.let { throw it }
        releaseCalls++
        isPlaying = false
    }

    fun emitInterrupted() {
        onInterrupted?.invoke()
    }

    fun emitCompleted() {
        onCompleted?.invoke()
    }

    fun emitError(message: String) {
        onError?.invoke(message)
    }

    fun emitTransportCommand(playing: Boolean) {
        onTransportCommand?.invoke(playing)
    }
}
