package com.tutupai.newnana.player

/**
 * 跨平台播放引擎抽象。各平台 actual 负责把 path 解析为可播放 URI 并播放：
 * - Android：Compose Resources 打包资源（assets 下的 composeResources）
 * - Wasm：指向同一份打包资源的 URL
 */
interface AudioEngine {
    fun play(
        path: String,
        title: String,
    )

    fun pause()

    fun resume()

    fun stop()

    fun seekTo(positionMs: Long)

    /** 释放底层播放资源（如 MediaPlayer），应在宿主离开组合时调用。 */
    fun release()

    /**
     * 当播放被系统强行打断（如音频焦点丢失）时回调，用于把上层状态同步为暂停。
     * 由 PlayerController 注入。
     */
    var onInterrupted: (() -> Unit)?

    /**
     * 自然播放结束回调。由引擎的 completion 事件触发，而不是靠轮询比较进度
     * （后者会在 seek 到末尾或 duration 抖动时误判）。
     */
    var onCompleted: (() -> Unit)?

    /**
     * 异步播放失败回调（文件缺失、解码失败、prepare 失败等）。
     * 没有它，UI 会停在「正在播放」但实际没有声音。
     */
    var onError: ((String) -> Unit)?

    /**
     * 系统侧传输控制回调（通知栏、锁屏、蓝牙耳机、车机）。
     *
     * 这些操作绕过 UI 直接改动引擎状态；若不同步，界面会显示「正在播放」而实际已暂停。
     * 参数为操作后的播放态：true=已播放，false=已暂停/已停止。
     * Web 端没有系统媒体控制，保持 null 即可。
     */
    var onTransportCommand: ((playing: Boolean) -> Unit)?
    val isPlaying: Boolean
    val positionMs: Long
    val durationMs: Long
}

/** 平台工厂：Android 用 MediaPlayer，Wasm 用 HTMLAudioElement。 */
expect fun createAudioEngine(): AudioEngine
