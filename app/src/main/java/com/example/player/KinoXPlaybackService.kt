package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.utils.VideoThumbCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class KinoXPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null
    private var artworkLoadJob: Job? = null
    private var mediaSession: MediaSession? = null
    private var lastRenderedState: MediaNotificationState? = null
    private var lastArtworkUri: String = ""
    private var cachedArtwork: Bitmap? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var noisyReceiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            val state = lastRenderedState ?: PlaybackServiceBridge.state.value
            if (state.active && state.pauseOnUnplug) {
                PlaybackServiceBridge.callbacks?.onHeadsetUnplugged()
            }
        }
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                PlaybackServiceBridge.callbacks?.onAudioFocusLost(transient = false, canDuck = false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                PlaybackServiceBridge.callbacks?.onAudioFocusLost(transient = true, canDuck = false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                PlaybackServiceBridge.callbacks?.onAudioFocusLost(transient = true, canDuck = true)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                PlaybackServiceBridge.callbacks?.onAudioFocusGained()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
        }
        registerNoisyReceiver()
        ensureNotificationChannel()
        val session = MediaSession(this, "KinoXMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    PlaybackServiceBridge.callbacks?.onPlay()
                }

                override fun onPause() {
                    PlaybackServiceBridge.callbacks?.onPause()
                }

                override fun onSkipToNext() {
                    PlaybackServiceBridge.callbacks?.onNext()
                }

                override fun onSkipToPrevious() {
                    PlaybackServiceBridge.callbacks?.onPrevious()
                }

                override fun onSeekTo(pos: Long) {
                    PlaybackServiceBridge.callbacks?.onSeekTo(pos)
                }

                override fun onStop() {
                    PlaybackServiceBridge.callbacks?.onStopFromNotification()
                    stopPlaybackService()
                }
            })
            isActive = true
        }
        mediaSession = session

        collectJob = serviceScope.launch {
            PlaybackServiceBridge.state.collect { state ->
                if (!state.active) {
                    if (lastRenderedState?.active == true) {
                        stopPlaybackService()
                    }
                } else {
                    lastRenderedState = state
                    updateAudioFocus(state)
                    maybeLoadArtworkFor(state)
                    updateSessionAndNotification(state)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> PlaybackServiceBridge.callbacks?.onTogglePlayPause()
            ACTION_PREV -> PlaybackServiceBridge.callbacks?.onPrevious()
            ACTION_NEXT -> PlaybackServiceBridge.callbacks?.onNext()
            ACTION_STOP -> {
                PlaybackServiceBridge.callbacks?.onStopFromNotification()
                stopPlaybackService()
                return START_NOT_STICKY
            }
        }

        val current = PlaybackServiceBridge.state.value
        promoteToForeground(current)
        if (!current.active) {
            stopPlaybackService()
            return START_NOT_STICKY
        }
        if (lastRenderedState != current) {
            lastRenderedState = current
            updateAudioFocus(current)
            maybeLoadArtworkFor(current)
            updateSessionAndNotification(current)
        }
        return START_NOT_STICKY
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        ) {
            clearCachedArtwork()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        PlaybackServiceBridge.callbacks?.onStopFromNotification()
        stopPlaybackService()
    }

    override fun onDestroy() {
        isRunning = false
        collectJob?.cancel()
        artworkLoadJob?.cancel()
        abandonAudioFocus()
        unregisterNoisyReceiver()
        clearCachedArtwork()
        mediaSession?.let { session ->
            runCatching {
                session.isActive = false
                session.release()
            }.onFailure { t ->
                Log.w(TAG, "Failed to release MediaSession", t)
            }
        }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }.onFailure { t ->
            Log.w(TAG, "Failed to register ACTION_AUDIO_BECOMING_NOISY receiver", t)
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching {
            unregisterReceiver(noisyReceiver)
        }.onFailure { t ->
            Log.w(TAG, "Failed to unregister ACTION_AUDIO_BECOMING_NOISY receiver", t)
        }
        noisyReceiverRegistered = false
    }

    private fun updateAudioFocus(state: MediaNotificationState) {
        if (state.isPlaying && state.pauseOtherAudioApps) {
            if (!hasAudioFocus) requestAudioFocus()
        } else {
            abandonAudioFocus()
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                am.requestAudioFocus(audioFocusRequest!!)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
            hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.onFailure { t ->
            Log.w(TAG, "Failed to request audio focus in service", t)
        }
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                am.abandonAudioFocusRequest(audioFocusRequest!!)
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }.onFailure { t ->
            Log.w(TAG, "Failed to abandon audio focus in service", t)
        }
        hasAudioFocus = false
    }

    private fun clearCachedArtwork() {
        cachedArtwork = null
        lastArtworkUri = ""
    }

    private fun maybeLoadArtworkFor(state: MediaNotificationState) {
        if (state.isVaultVideo || state.videoUri.isBlank()) {
            if (cachedArtwork != null || lastArtworkUri.isNotEmpty()) {
                clearCachedArtwork()
            }
            return
        }
        if (state.videoUri == lastArtworkUri) return
        lastArtworkUri = state.videoUri
        cachedArtwork = null
        val targetUri = state.videoUri
        artworkLoadJob?.cancel()
        artworkLoadJob = serviceScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    VideoThumbCache.readCached(applicationContext, Uri.parse(targetUri))
                }.onFailure { t ->
                    Log.w(TAG, "Failed to load cached video thumbnail for notification", t)
                }.getOrNull()
            }
            if (lastArtworkUri == targetUri && bitmap != null && !bitmap.isRecycled) {
                cachedArtwork = bitmap
                lastRenderedState?.let { latest ->
                    if (latest.active && latest.videoUri == targetUri) {
                        updateSessionAndNotification(latest)
                    }
                }
            }
        }
    }

    private fun stopPlaybackService() {
        isRunning = false
        abandonAudioFocus()
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
            .onFailure { t -> Log.w(TAG, "Failed to stop foreground state", t) }
        stopSelf()
    }

    private fun promoteToForeground(state: MediaNotificationState) {
        val notification = buildMediaNotification(state)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        }.onFailure { t ->
            Log.w(TAG, "Typed startForeground failed, falling back", t)
            runCatching { startForeground(NOTIFICATION_ID, notification) }
                .onFailure { fallbackErr -> Log.w(TAG, "Fallback startForeground failed", fallbackErr) }
        }
    }

    private fun updateSessionAndNotification(state: MediaNotificationState) {
        val session = mediaSession
        val artwork = cachedArtwork?.takeIf { !it.isRecycled && !state.isVaultVideo }
        if (session != null) {
            val displayTitle = if (state.isVaultVideo) "Private Vault Audio" else state.title.ifBlank { "KinoX Playback" }
            val meta = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, displayTitle)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "KinoX")
                .apply {
                    if (state.durationMs > 0L) {
                        putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs)
                    }
                    if (artwork != null) {
                        putBitmap(MediaMetadata.METADATA_KEY_ART, artwork)
                        putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artwork)
                    }
                }
                .build()
            session.setMetadata(meta)

            var actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_STOP or
                PlaybackState.ACTION_SEEK_TO
            if (state.hasPrevious) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
            if (state.hasNext) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT

            val pbState = PlaybackState.Builder()
                .setActions(actions)
                .setState(
                    if (state.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    state.positionMs.coerceAtLeast(0L),
                    if (state.isPlaying) state.speed else 0f
                )
                .build()
            session.setPlaybackState(pbState)
            session.isActive = true
        }

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        runCatching {
            manager?.notify(NOTIFICATION_ID, buildMediaNotification(state))
        }.onFailure { t ->
            Log.w(TAG, "Failed to update playback notification", t)
        }
    }

    private fun buildMediaNotification(state: MediaNotificationState): Notification {
        val displayTitle = when {
            state.isVaultVideo -> "Private Vault Audio"
            state.title.isNotBlank() -> state.title
            else -> "Background Playback"
        }
        val statusText = if (state.isPlaying) "Playing in background" else "Paused"
        val artwork = cachedArtwork?.takeIf { !it.isRecycled && !state.isVaultVideo }

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = serviceActionPendingIntent(ACTION_PREV, 101)
        val playPausePending = serviceActionPendingIntent(ACTION_PLAY_PAUSE, 102)
        val nextPending = serviceActionPendingIntent(ACTION_NEXT, 103)
        val stopPending = serviceActionPendingIntent(ACTION_STOP, 104)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setSmallIcon(R.drawable.ic_notif_headset)
            .setContentTitle(displayTitle)
            .setContentText(statusText)
            .setContentIntent(contentIntent)
            .setDeleteIntent(stopPending)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(
                if (state.isVaultVideo) Notification.VISIBILITY_PRIVATE else Notification.VISIBILITY_PUBLIC
            )
            .apply {
                if (artwork != null) {
                    setLargeIcon(artwork)
                }
            }

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_prev),
            "Previous",
            prevPending
        ).build()
        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (state.isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
            ),
            if (state.isPlaying) "Pause" else "Play",
            playPausePending
        ).build()
        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_next),
            "Next",
            nextPending
        ).build()
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_close),
            "Stop",
            stopPending
        ).build()

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { mediaStyle.setMediaSession(it) }

        builder
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(stopAction)
            .setStyle(mediaStyle)

        return builder.build()
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, KinoXPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Background Playback",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Media controls for background playback"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        private const val TAG = "KinoXPlaybackService"
        private const val CHANNEL_ID = "kinox_playback"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_PLAY_PAUSE = "com.example.player.ACTION_PLAY_PAUSE"
        const val ACTION_PREV = "com.example.player.ACTION_PREV"
        const val ACTION_NEXT = "com.example.player.ACTION_NEXT"
        const val ACTION_STOP = "com.example.player.ACTION_STOP"

        @Volatile
        var isRunning: Boolean = false
            private set
    }
}
