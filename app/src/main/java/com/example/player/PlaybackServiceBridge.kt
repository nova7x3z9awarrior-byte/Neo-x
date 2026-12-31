package com.example.player

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaNotificationState(
    val active: Boolean = false,
    val title: String = "",
    val videoUri: String = "",
    val isPlaying: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val isVaultVideo: Boolean = false,
    val pauseOnUnplug: Boolean = true,
    val pauseOtherAudioApps: Boolean = true,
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
    fun onHeadsetUnplugged() = onPause()
    fun onAudioFocusLost(transient: Boolean, canDuck: Boolean) = onPause()
    fun onAudioFocusGained() {}
}

object PlaybackServiceBridge {
    private const val TAG = "PlaybackServiceBridge"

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
                }.onFailure { t ->
                    Log.w(TAG, "Failed to start KinoXPlaybackService", t)
                }
            }
        } else if (KinoXPlaybackService.isRunning) {
            runCatching {
                appContext.stopService(serviceIntent)
            }.onFailure { t ->
                Log.w(TAG, "Failed to stop KinoXPlaybackService", t)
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
            }.onFailure { t ->
                Log.w(TAG, "Failed to stop KinoXPlaybackService in stop()", t)
            }
        }
    }
}
