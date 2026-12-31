package com.tutupai.newnana.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** 通知按钮用的服务 PendingIntent：点击后回到 [PlaybackService.onStartCommand] 执行对应动作。 */
internal fun playbackServiceIntent(
    context: Context,
    action: String,
    requestCode: Int,
): PendingIntent =
    PendingIntent.getService(
        context,
        requestCode,
        Intent(context, PlaybackService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

/** 点击通知回到 App：用 launch intent，避免 shared 模块反向依赖 androidApp 的 MainActivity。 */
internal fun playbackLaunchIntent(context: Context): PendingIntent? =
    context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { intent ->
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
