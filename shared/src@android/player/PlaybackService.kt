package com.tutupai.newnana.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import com.tutupai.newnana.util.AppLog

/**
 * 媒体播放前台服务：让播放脱离 Activity 生命周期存活（切后台、锁屏、划掉任务都不中断）。
 *
 * 只用 Framework API（`android.media.session.MediaSession` + `Notification.MediaStyle`），
 * 不额外引入 media3 / androidx.media —— 依赖越少，Kotlin Toolchain 下的解析风险越低。
 *
 * 三方控制链路：
 * - 通知按钮 → PendingIntent → 本服务 onStartCommand
 * - 锁屏 / 蓝牙 / 耳机线控 → MediaSession.Callback
 * 两者都统一落到 [controlPlay] / [controlPause] / [controlStop]，再通过 [PlaybackHost] 回到引擎。
 */
class PlaybackService : Service() {
    private lateinit var session: MediaSession

    override fun onCreate() {
        super.onCreate()
        createChannel()
        session =
            MediaSession(this, SESSION_TAG).apply {
                setCallback(
                    object : MediaSession.Callback() {
                        override fun onPlay() = controlPlay()

                        override fun onPause() = controlPause()

                        override fun onStop() = controlStop()

                        override fun onSeekTo(pos: Long) {
                            PlaybackHost.engine?.seekTo(pos)
                        }
                    },
                )
                isActive = true
            }
        PlaybackHost.attachService(this)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_START -> {
                PlaybackHost.markPlaying(intent.getStringExtra(EXTRA_TITLE).orEmpty())
                startForegroundCompat()
                refreshNotification()
            }

            ACTION_PLAY -> {
                controlPlay()
            }

            ACTION_PAUSE -> {
                controlPause()
            }

            ACTION_STOP -> {
                controlStop()
            }

            else -> {
                // 服务被系统重启或收到空 Intent：按宿主状态决定去留，避免留下幽灵通知。
                if (PlaybackHost.isRunning) {
                    startForegroundCompat()
                    refreshNotification()
                } else {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    /** 宿主（引擎）侧状态变化后回调：提升为前台并刷新通知内容。 */
    fun syncFromHost(foreground: Boolean) {
        if (!PlaybackHost.isRunning) {
            stopFromHost()
            return
        }
        if (foreground) startForegroundCompat()
        refreshNotification()
    }

    fun stopFromHost() {
        stopForegroundCompat()
        refreshNotification()
        stopSelf()
    }

    private fun controlPlay() {
        // 进程被回收后重启的服务没有引擎：此时不能伪造一个「正在播放」的通知。
        if (PlaybackHost.engine == null) {
            stopFromHost()
            return
        }
        PlaybackHost.withoutDispatch {
            PlaybackHost.markPlaying(PlaybackHost.title)
            PlaybackHost.engine?.resume()
            PlaybackHost.engine?.onTransportCommand?.invoke(true)
        }
        startForegroundCompat()
        refreshNotification()
    }

    private fun controlPause() {
        PlaybackHost.withoutDispatch {
            PlaybackHost.markPaused()
            PlaybackHost.engine?.pause()
            PlaybackHost.engine?.onTransportCommand?.invoke(false)
        }
        refreshNotification()
    }

    private fun controlStop() {
        PlaybackHost.withoutDispatch {
            PlaybackHost.markStopped()
            PlaybackHost.engine?.stop()
            PlaybackHost.engine?.onTransportCommand?.invoke(false)
        }
        stopForegroundCompat()
        refreshNotification()
        stopSelf()
    }

    override fun onDestroy() {
        try {
            session.isActive = false
            session.release()
        } catch (e: Exception) {
            AppLog.w("PlaybackService", "session release 失败", e)
        }
        PlaybackHost.detachService(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    "播放控制",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "后台播放的常驻控制条"
                    setShowBadge(false)
                    enableVibration(false)
                }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val playing = PlaybackHost.isPlaying
        val toggle = if (playing) ACTION_PAUSE else ACTION_PLAY
        val toggleLabel = if (playing) "暂停" else "播放"
        val toggleIcon = if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play

        val builder =
            Notification
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(applicationInfo.icon)
                .setContentTitle(PlaybackHost.title.ifBlank { "NewNana" })
                .setContentText(if (playing) "正在播放" else "已暂停")
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .addAction(
                    Notification.Action
                        .Builder(
                            Icon.createWithResource(this, toggleIcon),
                            toggleLabel,
                            playbackServiceIntent(this, toggle, REQUEST_TOGGLE),
                        ).build(),
                ).addAction(
                    Notification.Action
                        .Builder(
                            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                            "停止",
                            playbackServiceIntent(this, ACTION_STOP, REQUEST_STOP),
                        ).build(),
                ).setStyle(
                    Notification
                        .MediaStyle()
                        .setMediaSession(session.sessionToken)
                        .setShowActionsInCompactView(0, 1),
                )

        playbackLaunchIntent(this)?.let { builder.setContentIntent(it) }
        return builder.build()
    }

    private fun refreshNotification() {
        val playing = PlaybackHost.isPlaying
        // 锁屏/蓝牙/车机的控制面板读的是 PlaybackState，不刷新它会导致按钮灰掉或状态错乱。
        session.setPlaybackState(
            PlaybackState
                .Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_STOP or
                        PlaybackState.ACTION_SEEK_TO,
                ).setState(
                    if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    PlaybackHost.positionMs,
                    if (playing) 1f else 0f,
                ).build(),
        )
        if (!PlaybackHost.isRunning) return
        try {
            getSystemService(NotificationManager::class.java)
                ?.notify(NOTIFICATION_ID, buildNotification())
        } catch (e: Exception) {
            AppLog.w("PlaybackService", "通知刷新失败", e)
        }
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            // 缺少 FOREGROUND_SERVICE_MEDIA_PLAYBACK 权限或系统限制时不应崩溃，
            // 播放本身仍可继续（只是没有前台保障）。
            AppLog.e("PlaybackService", "startForeground 失败", e)
        }
    }

    private fun stopForegroundCompat() {
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
            AppLog.w("PlaybackService", "stopForeground 失败", e)
        }
    }

    companion object {
        const val CHANNEL_ID = "newnana_playback"
        const val NOTIFICATION_ID = 1001
        const val SESSION_TAG = "NewNana"

        const val ACTION_START = "com.tutupai.newnana.action.PLAYBACK_START"
        const val ACTION_PLAY = "com.tutupai.newnana.action.PLAYBACK_PLAY"
        const val ACTION_PAUSE = "com.tutupai.newnana.action.PLAYBACK_PAUSE"
        const val ACTION_STOP = "com.tutupai.newnana.action.PLAYBACK_STOP"
        const val EXTRA_TITLE = "extra_title"

        private const val REQUEST_TOGGLE = 11
        private const val REQUEST_STOP = 12
    }
}
