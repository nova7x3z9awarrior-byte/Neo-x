package com.example.player

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.annotation.RequiresApi
import com.example.R

object PipHelper {
    const val ACTION_PIP_PLAY_PAUSE = "com.example.kinox.PIP_PLAY_PAUSE"
    const val ACTION_PIP_PREV = "com.example.kinox.PIP_PREV"
    const val ACTION_PIP_NEXT = "com.example.kinox.PIP_NEXT"
    const val ACTION_PIP_REWIND = "com.example.kinox.PIP_REWIND"
    const val ACTION_PIP_FORWARD = "com.example.kinox.PIP_FORWARD"

    private const val REQ_PLAY_PAUSE = 401
    private const val REQ_PREV = 402
    private const val REQ_NEXT = 403
    private const val REQ_REWIND = 404
    private const val REQ_FORWARD = 405

    @RequiresApi(Build.VERSION_CODES.O)
    fun buildPipParams(
        context: Context,
        width: Int,
        height: Int,
        isPlaying: Boolean,
        hasPrevious: Boolean,
        hasNext: Boolean,
        autoEnterEnabled: Boolean
    ): PictureInPictureParams {
        val w = width.takeIf { it > 0 } ?: 16
        val h = height.takeIf { it > 0 } ?: 9
        val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.42f, 2.38f)
        val safeRatio = Rational((ratio * 1000).toInt(), 1000)

        val actions = buildList {
            if (hasPrevious || hasNext) {
                add(
                    createAction(
                        context = context,
                        iconRes = R.drawable.ic_notif_prev,
                        title = "Previous",
                        description = "Previous video",
                        action = ACTION_PIP_PREV,
                        requestCode = REQ_PREV,
                        enabled = hasPrevious
                    )
                )
                add(
                    createAction(
                        context = context,
                        iconRes = if (isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play,
                        title = if (isPlaying) "Pause" else "Play",
                        description = if (isPlaying) "Pause video" else "Play video",
                        action = ACTION_PIP_PLAY_PAUSE,
                        requestCode = REQ_PLAY_PAUSE,
                        enabled = true
                    )
                )
                add(
                    createAction(
                        context = context,
                        iconRes = R.drawable.ic_notif_next,
                        title = "Next",
                        description = "Next video",
                        action = ACTION_PIP_NEXT,
                        requestCode = REQ_NEXT,
                        enabled = hasNext
                    )
                )
            } else {
                add(
                    createAction(
                        context = context,
                        iconRes = R.drawable.ic_pip_rewind_10,
                        title = "Rewind 10s",
                        description = "Rewind 10 seconds",
                        action = ACTION_PIP_REWIND,
                        requestCode = REQ_REWIND,
                        enabled = true
                    )
                )
                add(
                    createAction(
                        context = context,
                        iconRes = if (isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play,
                        title = if (isPlaying) "Pause" else "Play",
                        description = if (isPlaying) "Pause video" else "Play video",
                        action = ACTION_PIP_PLAY_PAUSE,
                        requestCode = REQ_PLAY_PAUSE,
                        enabled = true
                    )
                )
                add(
                    createAction(
                        context = context,
                        iconRes = R.drawable.ic_pip_forward_10,
                        title = "Forward 10s",
                        description = "Forward 10 seconds",
                        action = ACTION_PIP_FORWARD,
                        requestCode = REQ_FORWARD,
                        enabled = true
                    )
                )
            }
        }

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(safeRatio)
            .setActions(actions)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnterEnabled)
        }
        return builder.build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createAction(
        context: Context,
        iconRes: Int,
        title: String,
        description: String,
        action: String,
        requestCode: Int,
        enabled: Boolean
    ): RemoteAction {
        val intent = Intent(action).setPackage(context.packageName)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(
            Icon.createWithResource(context, iconRes),
            title,
            description,
            pendingIntent
        ).apply {
            isEnabled = enabled
        }
    }

    fun disableAutoPipIfSupported(activity: Activity?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAutoEnterEnabled(false)
                    .setActions(emptyList())
                    .build()
                activity.setPictureInPictureParams(params)
            }
        }
    }
}
