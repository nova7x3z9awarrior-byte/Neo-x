package com.example.ui.screens.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.PlayerSettings
import com.example.player.KinoXMpvView
import com.example.player.ResumeMode
import com.example.player.VideoOrientationMode
import com.example.ui.ActivePlaybackQueue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Composable
fun PlayerScreen(
    queue: ActivePlaybackQueue,
    settings: PlayerSettings,
    accentColor: Color,
    isInPipMode: Boolean,
    onNextVideo: () -> Unit,
    onPreviousVideo: () -> Unit,
    onSaveProgress: (uri: String, positionMs: Long, durationMs: Long) -> Unit,
    onSaveBrightness: (Float) -> Unit,
    onPitchCorrectionChange: (Boolean) -> Unit,
    onSubStyleChange: (Int, Int, String, Boolean) -> Unit,
    onExitPlayer: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val currentVideo = queue.currentVideo ?: return
    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestOnSaveBrightness by rememberUpdatedState(onSaveBrightness)
    val latestRememberBrightness by rememberUpdatedState(settings.rememberBrightness)
    val latestIsInPipMode by rememberUpdatedState(isInPipMode)
    val latestVideo by rememberUpdatedState(currentVideo)

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxSystemVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val mpvView = remember {
        KinoXMpvView(context).apply {
            setupAndInitialize(
                decoder = settings.defaultDecoder,
                speed = settings.defaultSpeed,
                pitchCorrection = settings.audioPitchCorrection,
                subSize = settings.subtitleFontSize,
                subPos = settings.subtitlePosition,
                subColorHex = settings.subtitleColorHex,
                subBold = settings.subtitleBold
            )
            setAspectMode(settings.defaultAspectMode)
        }
    }
    val playbackState by mpvView.playbackState.collectAsStateWithLifecycle()

    var osdVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableLongStateOf(0L) }
    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var isLandscapeForced by remember { mutableStateOf(false) }
    var hasManualOrientationOverride by remember(currentVideo.uri) { mutableStateOf(false) }

    var showResumePrompt by remember(currentVideo.uri) {
        mutableStateOf(
            settings.resumeMode == ResumeMode.ASK && currentVideo.lastPositionMs > 5_000L
        )
    }

    var videoScale by remember { mutableFloatStateOf(1f) }
    var videoOffset by remember { mutableStateOf(Offset.Zero) }

    var isLongPress2xActive by remember { mutableStateOf(false) }
    var speedBeforeLongPress by remember { mutableFloatStateOf(1.0f) }

    // Isolated state holder: brightness/volume/seek drags never recompose PlayerScreen or AndroidView
    val hudState = remember { GestureHudState() }

    var sleepTimerMinutes by remember { mutableStateOf<Int?>(null) }
    var lastScreenshot by remember { mutableStateOf<Bitmap?>(null) }

    var lastSavedPosMs by remember(currentVideo.uri) { mutableLongStateOf(-1L) }
    var lastAppliedLandscape by remember(currentVideo.uri) { mutableStateOf<Boolean?>(null) }

    var currentBrightness by remember {
        mutableFloatStateOf(
            if (settings.rememberBrightness && settings.savedBrightness in 0.01f..1.0f) {
                settings.savedBrightness
            } else {
                0.55f
            }
        )
    }
    val latestBrightness by rememberUpdatedState(currentBrightness)

    val audioFocusListener = remember {
        AudioManager.OnAudioFocusChangeListener { focusChange ->
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    mpvView.setPaused(true)
                }
            }
        }
    }

    val audioFocusRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
        } else null
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) mpvView.addExternalSubtitle(uri)
    }

    fun bumpInteraction() {
        interactionTick = SystemClock.elapsedRealtime()
    }

    fun applyWindowBrightness(level: Float) {
        val clamped = level.coerceIn(0.01f, 1.0f)
        currentBrightness = clamped
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = clamped
            win.attributes = lp
        }
    }

    fun saveCurrentProgress(force: Boolean = false) {
        val posMs = (mpvView.positionSec.value * 1000.0).toLong()
        val durMs = (mpvView.playbackState.value.durationSec * 1000.0).toLong()
        if (posMs <= 0L) return
        if (!force && lastSavedPosMs >= 0L && abs(posMs - lastSavedPosMs) < 1_000L) return
        lastSavedPosMs = posMs
        latestOnSaveProgress(latestVideo.uri, posMs, durMs)
    }

    fun requestAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                audioManager.requestAudioFocus(audioFocusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }
    }

    fun abandonAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                audioManager.abandonAudioFocusRequest(audioFocusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(audioFocusListener)
            }
        }
    }

    fun exitSafely() {
        saveCurrentProgress(force = true)
        if (settings.rememberBrightness) onSaveBrightness(currentBrightness)
        onExitPlayer()
    }

    BackHandler {
        when {
            activeSheet != ActivePlayerSheet.NONE -> activeSheet = ActivePlayerSheet.NONE
            isLocked -> {
                showUnlockButton = true
                bumpInteraction()
            }
            else -> exitSafely()
        }
    }

    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        if (settings.rememberBrightness && settings.savedBrightness in 0.01f..1.0f) {
            applyWindowBrightness(settings.savedBrightness)
        }

        onDispose {
            abandonAudioFocus()
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (latestRememberBrightness) latestOnSaveBrightness(latestBrightness)
            saveCurrentProgress(force = true)
            mpvView.releaseEngine()
        }
    }

    // Pause playback and persist progress when app moves to background (unless in PiP mode)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !latestIsInPipMode) {
                mpvView.setPaused(true)
                saveCurrentProgress(force = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep AudioFocus synced with actual playback state
    LaunchedEffect(playbackState.isPaused, playbackState.isCompleted) {
        if (!playbackState.isPaused && !playbackState.isCompleted) {
            requestAudioFocus()
        } else {
            abandonAudioFocus()
        }
    }

    // Show system navigation buttons & status bar together whenever player controls or sheets are visible
    LaunchedEffect(osdVisible, isLocked, activeSheet, isInPipMode) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        val shouldShowSystemBars = !isInPipMode &&
            ((osdVisible && !isLocked) || activeSheet != ActivePlayerSheet.NONE)
        if (shouldShowSystemBars) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(playbackState.isPaused, settings.keepScreenOn) {
        val window = activity?.window ?: return@LaunchedEffect
        if (settings.keepScreenOn && !playbackState.isPaused) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(currentVideo.uri) {
        val startAtSec = when (settings.resumeMode) {
            ResumeMode.ALWAYS -> {
                if (currentVideo.lastPositionMs > 5_000L &&
                    (currentVideo.durationMs == 0L || currentVideo.lastPositionMs < currentVideo.durationMs - 10_000L)
                ) currentVideo.lastPositionMs / 1000.0 else 0.0
            }
            ResumeMode.ASK, ResumeMode.NEVER -> 0.0
        }
        videoScale = 1f
        videoOffset = Offset.Zero
        mpvView.loadMedia(currentVideo.uri, startPositionSec = startAtSec)
        osdVisible = true
        bumpInteraction()
    }

    // Apply orientation based on user setting (default: match video's natural orientation)
    LaunchedEffect(
        currentVideo.uri,
        settings.orientationMode,
        playbackState.stats.width,
        playbackState.stats.height,
        hasManualOrientationOverride
    ) {
        if (hasManualOrientationOverride || activity == null) return@LaunchedEffect
        when (settings.orientationMode) {
            VideoOrientationMode.VIDEO_AUTO -> {
                val w = playbackState.stats.width.takeIf { it > 0 } ?: currentVideo.width
                val h = playbackState.stats.height.takeIf { it > 0 } ?: currentVideo.height
                if (w > 0 && h > 0) {
                    val shouldBeLandscape = w > h
                    if (lastAppliedLandscape != shouldBeLandscape) {
                        lastAppliedLandscape = shouldBeLandscape
                        isLandscapeForced = shouldBeLandscape
                        activity.requestedOrientation = if (shouldBeLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        }
                    }
                }
            }
            VideoOrientationMode.LANDSCAPE -> {
                if (lastAppliedLandscape != true) {
                    lastAppliedLandscape = true
                    isLandscapeForced = true
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
            }
            VideoOrientationMode.PORTRAIT -> {
                if (lastAppliedLandscape != false) {
                    lastAppliedLandscape = false
                    isLandscapeForced = false
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                }
            }
            VideoOrientationMode.SENSOR -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            }
        }
    }

    LaunchedEffect(
        currentVideo.uri,
        playbackState.isPaused,
        playbackState.isBuffering,
        playbackState.isCompleted
    ) {
        while (!playbackState.isPaused && !playbackState.isBuffering && !playbackState.isCompleted) {
            delay(2500L)
            saveCurrentProgress()
        }
    }

    LaunchedEffect(playbackState.isCompleted) {
        if (playbackState.isCompleted && settings.autoPlayNextEnabled && queue.hasNext) {
            saveCurrentProgress(force = true)
            onNextVideo()
        }
    }

    LaunchedEffect(osdVisible, interactionTick, playbackState.isPaused, activeSheet, isLocked) {
        if (osdVisible && !playbackState.isPaused && activeSheet == ActivePlayerSheet.NONE && !isLocked) {
            delay(settings.autoHideControlsMs)
            osdVisible = false
        }
    }

    LaunchedEffect(showUnlockButton, interactionTick, isLocked) {
        if (isLocked && showUnlockButton) {
            delay(2500L)
            showUnlockButton = false
        }
    }

    LaunchedEffect(sleepTimerMinutes) {
        val mins = sleepTimerMinutes ?: return@LaunchedEffect
        if (mins <= 0) {
            mpvView.setPaused(true)
            sleepTimerMinutes = null
        } else {
            delay(60_000L)
            sleepTimerMinutes = mins - 1
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { mpvView },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = videoScale
                    scaleY = videoScale
                    translationX = videoOffset.x
                    translationY = videoOffset.y
                }
        )

        if (!isInPipMode) {
            PlayerGestureLayer(
                mpvView = mpvView,
                audioManager = audioManager,
                maxSystemVolume = maxSystemVolume,
                settings = settings,
                isLocked = isLocked,
                isLongPress2xActive = isLongPress2xActive,
                currentBrightness = currentBrightness,
                videoScale = videoScale,
                videoOffset = videoOffset,
                hudState = hudState,
                onToggleTap = {
                    if (isLocked) {
                        showUnlockButton = !showUnlockButton
                        bumpInteraction()
                    } else {
                        osdVisible = !osdVisible
                        if (osdVisible) bumpInteraction()
                    }
                },
                onBumpInteraction = {
                    osdVisible = true
                    bumpInteraction()
                },
                onBrightnessChange = ::applyWindowBrightness,
                onSaveBrightness = onSaveBrightness,
                onScaleOffsetChange = { scale, offset ->
                    videoScale = scale
                    videoOffset = offset
                },
                onLongPress2xStart = {
                    speedBeforeLongPress = mpvView.playbackState.value.speed
                    isLongPress2xActive = true
                    mpvView.setSpeed(2.0f)
                },
                onLongPress2xEnd = {
                    isLongPress2xActive = false
                    mpvView.setSpeed(speedBeforeLongPress)
                }
            )
        }

        if (playbackState.isBuffering && !isInPipMode) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(44.dp)
            )
        }

        LongPress2xPill(
            visible = isLongPress2xActive && !isInPipMode,
            accentColor = accentColor,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(top = 18.dp)
        )

        if (!isInPipMode) {
            GestureOverlayHost(
                hudState = hudState,
                accentColor = accentColor
            )
        }

        // Keep unlock pill right at the bottom-left Lock button position inside the player
        UnlockScreenPill(
            visible = isLocked && showUnlockButton && !isInPipMode,
            accentColor = accentColor,
            onUnlock = {
                isLocked = false
                showUnlockButton = false
                osdVisible = true
                bumpInteraction()
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(start = 12.dp, bottom = 14.dp)
        )

        PlayerOsdOverlay(
            visible = osdVisible && !isLocked && !isInPipMode && activeSheet == ActivePlayerSheet.NONE,
            video = currentVideo,
            playbackState = playbackState,
            positionSecFlow = mpvView.positionSec,
            accentColor = accentColor,
            sleepTimerMinutes = sleepTimerMinutes,
            videoScale = videoScale,
            showResumePrompt = showResumePrompt,
            showRemainingTime = showRemainingTime,
            hasPrevious = queue.hasPrevious,
            hasNext = queue.hasNext,
            onBack = ::exitSafely,
            onCycleDecoder = {
                val next = mpvView.cycleDecoderMode()
                hudState.showBadge("${next.label} DECODER")
                bumpInteraction()
            },
            onOpenSheet = { sheet ->
                activeSheet = sheet
                bumpInteraction()
            },
            onResetZoom = {
                videoScale = 1f
                videoOffset = Offset.Zero
                bumpInteraction()
            },
            onResumeFromSaved = {
                mpvView.seekTo(currentVideo.lastPositionMs / 1000.0)
                showResumePrompt = false
            },
            onDismissResume = { showResumePrompt = false },
            onToggleRemainingTime = { showRemainingTime = !showRemainingTime },
            onSeekPreview = { targetSec ->
                mpvView.seekPreview(targetSec)
                bumpInteraction()
            },
            onSeekCommit = { targetSec ->
                mpvView.seekTo(targetSec)
                bumpInteraction()
            },
            onLockScreen = {
                isLocked = true
                showUnlockButton = true
                osdVisible = false
                bumpInteraction()
            },
            onPrevious = {
                saveCurrentProgress()
                onPreviousVideo()
                bumpInteraction()
            },
            onTogglePlayPause = {
                mpvView.togglePlayPause()
                bumpInteraction()
            },
            onNext = {
                saveCurrentProgress()
                onNextVideo()
                bumpInteraction()
            },
            onCycleAspect = {
                val nextMode = mpvView.cycleAspectMode()
                hudState.showBadge("ASPECT · ${nextMode.label.uppercase()}")
                bumpInteraction()
            },
            onRotate = {
                hasManualOrientationOverride = true
                isLandscapeForced = !isLandscapeForced
                activity?.requestedOrientation = if (isLandscapeForced) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                }
                bumpInteraction()
            }
        )

        PlayerSheetHost(
            activeSheet = activeSheet,
            playbackState = playbackState,
            settings = settings,
            accentColor = accentColor,
            sleepTimerMinutesRemaining = sleepTimerMinutes,
            lastScreenshot = lastScreenshot,
            onDismiss = {
                activeSheet = ActivePlayerSheet.NONE
                bumpInteraction()
            },
            onSpeedChange = { mpvView.setSpeed(it) },
            onPitchCorrectionToggle = {
                mpvView.setPitchCorrection(it)
                onPitchCorrectionChange(it)
            },
            onSelectAudioTrack = { mpvView.selectAudioTrack(it) },
            onAudioDelayChange = { mpvView.setAudioDelay(it) },
            onMpvVolumeChange = { mpvView.setMpvVolume(it) },
            onSelectSubtitleTrack = { mpvView.selectSubtitleTrack(it) },
            onAddExternalSubtitle = { subtitlePicker.launch(arrayOf("*/*")) },
            onSubDelayChange = { mpvView.setSubtitleDelay(it) },
            onSubStyleChange = { size, pos, color, bold ->
                mpvView.setSubtitleStyling(size, pos, color, bold)
                onSubStyleChange(size, pos, color, bold)
            },
            onDecoderChange = { mpvView.setDecoderMode(it) },
            onAspectChange = { mpvView.setAspectMode(it) },
            onLoopModeChange = { mpvView.setLoopMode(it) },
            onToggleABRepeat = { mpvView.toggleABRepeatPoint() },
            onClearABRepeat = { mpvView.clearABRepeat() },
            onSelectSleepTimer = { sleepTimerMinutes = it },
            onEnterPip = {
                activeSheet = ActivePlayerSheet.NONE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                    val w = playbackState.stats.width.takeIf { it > 0 } ?: 16
                    val h = playbackState.stats.height.takeIf { it > 0 } ?: 9
                    val params = PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(w, h))
                        .build()
                    runCatching { activity.enterPictureInPictureMode(params) }
                }
            },
            onCaptureFrame = {
                coroutineScope.launch {
                    val captured = withContext(Dispatchers.IO) {
                        mpvView.captureFrame(1080)
                    }
                    if (captured != null) lastScreenshot = captured
                }
            },
            onOpenMediaInfo = {
                mpvView.refreshTelemetry()
                activeSheet = ActivePlayerSheet.MEDIA_INFO
            }
        )
    }
}

/**
 * Isolated gesture overlay reader:
 * - Brightness gesture (left drag) displays cardless vertical strip on RIGHT side (CenterEnd).
 * - Volume gesture (right drag) displays cardless vertical strip on LEFT side (CenterStart).
 * - Seek, zoom, double-tap and decoder badges appear cleanly centered.
 */
@Composable
private fun BoxScope.GestureOverlayHost(
    hudState: GestureHudState,
    accentColor: Color
) {
    val type = hudState.type
    val tick = hudState.eventTick

    LaunchedEffect(tick, type) {
        if (type == GestureHudType.DOUBLE_TAP_REW ||
            type == GestureHudType.DOUBLE_TAP_FWD ||
            type == GestureHudType.ZOOM ||
            type == GestureHudType.DECODER
        ) {
            delay(900L)
            hudState.clear()
        }
    }

    when (type) {
        GestureHudType.NONE -> Unit
        GestureHudType.BRIGHTNESS -> {
            VerticalGestureStrip(
                isBrightness = true,
                fraction = hudState.floatValue,
                percentValue = hudState.intValue,
                accentColor = accentColor,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.End)
                    )
                    .padding(end = 22.dp)
            )
        }
        GestureHudType.VOLUME -> {
            VerticalGestureStrip(
                isBrightness = false,
                fraction = hudState.floatValue,
                percentValue = hudState.intValue,
                accentColor = accentColor,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                            .only(WindowInsetsSides.Start)
                    )
                    .padding(start = 22.dp)
            )
        }
        else -> {
            CenterGestureHud(
                hudType = type,
                intValue = hudState.intValue,
                seekTargetSec = hudState.seekTargetSec,
                seekDeltaSec = hudState.seekDeltaSec,
                badgeText = hudState.badgeText,
                accentColor = accentColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
