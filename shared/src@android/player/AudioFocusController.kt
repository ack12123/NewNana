package com.tutupai.newnana.player

import android.content.Context
import android.media.AudioManager

/**
 * 音频焦点持有与回调：播放前请求焦点，永久/暂时丢失时暂停并通知上层；
 * 手动暂停或停止时主动让出焦点，避免后台残留“已持有音频焦点”状态。
 */
internal class AudioFocusController(
    context: Context,
    private val isActive: () -> Boolean,
    private val pause: () -> Unit,
    private val onInterrupted: () -> Unit,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** 当前是否持有音频焦点，避免重复 abandon 或漏 abandon。 */
    @Volatile private var hasFocus: Boolean = false

    private val listener =
        AudioManager.OnAudioFocusChangeListener { focusChange ->
            val active = isActive()
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    if (active) {
                        pause()
                        onInterrupted()
                    }
                    abandon()
                }

                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                -> {
                    if (active) {
                        pause()
                        onInterrupted()
                    }
                }

                AudioManager.AUDIOFOCUS_GAIN -> {
                    // 不自动恢复播放，避免用户无预期地重新开始，交由用户手动 resume。
                }
            }
        }

    fun request(): Boolean {
        if (hasFocus) return true
        @Suppress("DEPRECATION")
        val result =
            audioManager.requestAudioFocus(
                listener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    fun abandon() {
        if (!hasFocus) return
        hasFocus = false
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(listener)
    }
}
