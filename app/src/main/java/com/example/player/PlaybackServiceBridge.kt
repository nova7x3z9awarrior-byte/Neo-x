package com.example.player

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaNotificationState(
    val active: Boolean = false,
    val title: String = "",
    val isPlaying: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val isVaultVideo: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f
)

interface PlaybackServiceCallbacks {
    fun onTogglePlayPause()
    fun onPlay()
    fun onPause()
    fun onNext()
    fun onPrevious()
    fun onSeekTo(positionMs: Long)
    fun onStopFromNotification()
}

object PlaybackServiceBridge {

    private val _state = MutableStateFlow(MediaNotificationState())
    val state: StateFlow<MediaNotificationState> = _state.asStateFlow()

    @Volatile
    var callbacks: PlaybackServiceCallbacks? = null

    fun syncState(context: Context, newState: MediaNotificationState) {
        val appContext = context.applicationContext
        _state.value = newState
        val serviceIntent = Intent(appContext, KinoXPlaybackService::class.java)
        if (newState.active) {
            if (!KinoXPlaybackService.isRunning) {
                runCatching {
                    ContextCompat.startForegroundService(appContext, serviceIntent)
                }
            }
        } else if (KinoXPlaybackService.isRunning) {
            runCatching {
                appContext.stopService(serviceIntent)
            }
        }
    }

    fun updateProgress(newState: MediaNotificationState) {
        if (newState.active && KinoXPlaybackService.isRunning) {
            _state.value = newState
        }
    }

    fun stop(context: Context) {
        val appContext = context.applicationContext
        _state.value = MediaNotificationState()
        if (KinoXPlaybackService.isRunning) {
            runCatching {
                appContext.stopService(Intent(appContext, KinoXPlaybackService::class.java))
            }
        }
    }
}
