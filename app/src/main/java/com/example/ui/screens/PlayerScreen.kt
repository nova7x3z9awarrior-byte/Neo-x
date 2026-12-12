package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.KinoXMpvView
import com.example.player.PlaybackUiState
import com.example.player.ResumeMode
import com.example.ui.ActivePlaybackQueue
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import com.example.utils.formatDurationMs
import com.example.utils.formatDurationSeconds
import com.example.utils.formatResolutionTag
import com.example.utils.formatSignedDeltaSeconds
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureHudType { NONE, BRIGHTNESS, VOLUME, SEEK, DOUBLE_TAP_REW, DOUBLE_TAP_FWD, ZOOM, DECODER }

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
    val currentVideo = queue.currentVideo ?: return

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

    // UI states
    var osdVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableLongStateOf(0L) }
    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var isLandscapeForced by remember { mutableStateOf(false) }
    var hasManualOrientationOverride by remember(currentVideo.uri) { mutableStateOf(false) }

    // Resume ASK banner
    var showResumePrompt by remember(currentVideo.uri) {
        mutableStateOf(
            settings.resumeMode == ResumeMode.ASK && currentVideo.lastPositionMs > 5_000L
        )
    }

    // Pinch-to-Zoom & Pan
    var videoScale by remember { mutableFloatStateOf(1f) }
    var videoOffset by remember { mutableStateOf(Offset.Zero) }

    // Long-press 2x speed
    var isLongPress2xActive by remember { mutableStateOf(false) }
    var speedBeforeLongPress by remember { mutableFloatStateOf(1.0f) }

    // Gesture HUD feedback
    var hudType by remember { mutableStateOf(GestureHudType.NONE) }
    var hudFloatValue by remember { mutableFloatStateOf(0f) }
    var hudIntValue by remember { mutableIntStateOf(0) }
    var hudSeekTargetSec by remember { mutableStateOf(0.0) }
    var hudSeekDeltaSec by remember { mutableStateOf(0.0) }
    var hudTextBadge by remember { mutableStateOf("") }
    var hudEventTick by remember { mutableLongStateOf(0L) }

    // Seekbar drag state
    var isScrubbingBar by remember { mutableStateOf(false) }
    var scrubBarTargetSec by remember { mutableStateOf(0.0) }

    // Sleep timer & screenshot
    var sleepTimerMinutes by remember { mutableStateOf<Int?>(null) }
    var lastScreenshot by remember { mutableStateOf<Bitmap?>(null) }

    // Brightness state (0f..1f)
    var currentBrightness by remember {
        mutableFloatStateOf(
            if (settings.rememberBrightness && settings.savedBrightness in 0.01f..1.0f) {
                settings.savedBrightness
            } else {
                0.55f
            }
        )
    }

    // External Subtitle Picker (SAF OpenDocument)
    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            mpvView.addExternalSubtitle(uri)
        }
    }

    fun bumpInteraction() {
        interactionTick = System.currentTimeMillis()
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

    fun saveCurrentProgress() {
        val st = mpvView.playbackState.value
        val posMs = (st.positionSec * 1000.0).toLong()
        val durMs = (st.durationSec * 1000.0).toLong()
        if (posMs > 0L) {
            onSaveProgress(currentVideo.uri, posMs, durMs)
        }
    }

    fun exitSafely() {
        saveCurrentProgress()
        if (settings.rememberBrightness) {
            onSaveBrightness(currentBrightness)
        }
        onExitPlayer()
    }

    BackHandler {
        if (activeSheet != ActivePlayerSheet.NONE) {
            activeSheet = ActivePlayerSheet.NONE
        } else if (isLocked) {
            showUnlockButton = true
            bumpInteraction()
        } else {
            exitSafely()
        }
    }

    // Immersive Fullscreen + Screen On + Brightness Lifecycle
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        if (settings.rememberBrightness && settings.savedBrightness in 0.01f..1.0f) {
            applyWindowBrightness(settings.savedBrightness)
        }

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            saveCurrentProgress()
            mpvView.releaseEngine()
        }
    }

    // Keep Screen On flag
    LaunchedEffect(playbackState.isPaused, settings.keepScreenOn) {
        val window = activity?.window ?: return@LaunchedEffect
        if (settings.keepScreenOn && !playbackState.isPaused) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Load new video whenever queue item changes
    LaunchedEffect(currentVideo.uri) {
        val startAtSec = when (settings.resumeMode) {
            ResumeMode.ALWAYS -> {
                if (currentVideo.lastPositionMs > 5_000L &&
                    (currentVideo.durationMs == 0L || currentVideo.lastPositionMs < currentVideo.durationMs - 10_000L)
                ) {
                    currentVideo.lastPositionMs / 1000.0
                } else 0.0
            }
            ResumeMode.ASK, ResumeMode.NEVER -> 0.0
        }
        videoScale = 1f
        videoOffset = Offset.Zero
        mpvView.loadMedia(currentVideo.uri, startPositionSec = startAtSec)
        osdVisible = true
        bumpInteraction()
    }

    // Automatically match screen orientation to the video's natural orientation
    LaunchedEffect(
        currentVideo.uri,
        playbackState.stats.width,
        playbackState.stats.height,
        hasManualOrientationOverride
    ) {
        if (hasManualOrientationOverride || activity == null) return@LaunchedEffect
        val w = playbackState.stats.width.takeIf { it > 0 } ?: currentVideo.width
        val h = playbackState.stats.height.takeIf { it > 0 } ?: currentVideo.height
        if (w > 0 && h > 0) {
            val shouldBeLandscape = w > h
            isLandscapeForced = shouldBeLandscape
            activity.requestedOrientation = if (shouldBeLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
    }

    // Periodic progress saver every 2.5 seconds
    LaunchedEffect(currentVideo.uri, playbackState.isPaused) {
        while (!playbackState.isPaused) {
            delay(2500L)
            saveCurrentProgress()
        }
    }

    // Auto-play next on completion
    LaunchedEffect(playbackState.isCompleted) {
        if (playbackState.isCompleted && settings.autoPlayNextEnabled && queue.hasNext) {
            saveCurrentProgress()
            onNextVideo()
        }
    }

    // Auto-hide OSD controls
    LaunchedEffect(osdVisible, interactionTick, playbackState.isPaused, activeSheet, isLocked) {
        if (osdVisible && !playbackState.isPaused && activeSheet == ActivePlayerSheet.NONE && !isLocked) {
            delay(settings.autoHideControlsMs)
            osdVisible = false
        }
    }

    // Auto-hide Unlock pill
    LaunchedEffect(showUnlockButton, interactionTick, isLocked) {
        if (isLocked && showUnlockButton) {
            delay(2500L)
            showUnlockButton = false
        }
    }

    // Auto-hide temporary Gesture HUDs (Double-tap, Zoom, Decoder)
    LaunchedEffect(hudEventTick, hudType) {
        if (hudType == GestureHudType.DOUBLE_TAP_REW ||
            hudType == GestureHudType.DOUBLE_TAP_FWD ||
            hudType == GestureHudType.ZOOM ||
            hudType == GestureHudType.DECODER
        ) {
            delay(950L)
            hudType = GestureHudType.NONE
        }
    }

    // Sleep timer countdown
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Native libmpv SurfaceView with Pinch-to-Zoom & Pan
        AndroidView(
            factory = { mpvView },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = videoScale,
                    scaleY = videoScale,
                    translationX = videoOffset.x,
                    translationY = videoOffset.y
                )
        )

        // 2. MX-Style Fullscreen Gesture Layer (disabled in PiP)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Tap / Double-Tap / Long-Press 2x detector
                    .pointerInput(isLocked, settings.gestureDoubleTapEnabled, settings.gestureLongPress2xEnabled) {
                        detectTapGestures(
                            onTap = {
                                if (isLocked) {
                                    showUnlockButton = !showUnlockButton
                                    bumpInteraction()
                                } else {
                                    osdVisible = !osdVisible
                                    if (osdVisible) bumpInteraction()
                                }
                            },
                            onDoubleTap = { offset ->
                                if (isLocked || !settings.gestureDoubleTapEnabled) return@detectTapGestures
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val delta = settings.doubleTapSeekSeconds.toDouble()
                                when {
                                    offset.x < w * 0.35f -> {
                                        mpvView.seekBy(-delta)
                                        hudType = GestureHudType.DOUBLE_TAP_REW
                                        hudIntValue = settings.doubleTapSeekSeconds
                                        hudEventTick = System.currentTimeMillis()
                                    }
                                    offset.x > w * 0.65f -> {
                                        mpvView.seekBy(delta)
                                        hudType = GestureHudType.DOUBLE_TAP_FWD
                                        hudIntValue = settings.doubleTapSeekSeconds
                                        hudEventTick = System.currentTimeMillis()
                                    }
                                    else -> {
                                        mpvView.togglePlayPause()
                                        osdVisible = true
                                        bumpInteraction()
                                    }
                                }
                            },
                            onLongPress = {
                                if (isLocked || !settings.gestureLongPress2xEnabled) return@detectTapGestures
                                speedBeforeLongPress = playbackState.speed
                                isLongPress2xActive = true
                                mpvView.setSpeed(2.0f)
                            }
                        )
                    }
                    // Release watcher for Long-Press 2x speed
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                                if (isLongPress2xActive && event.changes.none { it.pressed }) {
                                    isLongPress2xActive = false
                                    mpvView.setSpeed(speedBeforeLongPress)
                                }
                            }
                        }
                    }
                    // Vertical Brightness/Volume + Horizontal Seek + 2-Finger Pinch Zoom
                    .pointerInput(
                        isLocked,
                        settings.gestureBrightnessEnabled,
                        settings.gestureVolumeEnabled,
                        settings.gestureSeekEnabled,
                        settings.gesturePinchZoomEnabled,
                        settings.volumeBoostEnabled
                    ) {
                        if (isLocked) return@pointerInput
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val startPos = firstDown.position
                            var dragMode: GestureHudType? = null
                            val startBrightness = currentBrightness
                            val startSysVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val startMpvVol = mpvView.playbackState.value.mpvVolume
                            // Combined volume 0..200 (0..100 is system volume, 100..200 is mpv software boost)
                            val startCombinedVol = if (startSysVol < maxSystemVolume || !settings.volumeBoostEnabled) {
                                (startSysVol.toFloat() / maxSystemVolume) * 100f
                            } else {
                                startMpvVol.toFloat().coerceIn(100f, 200f)
                            }
                            val startPosSec = mpvView.playbackState.value.positionSec
                            val totalDurationSec = mpvView.playbackState.value.durationSec
                            var pendingSeekTarget = startPosSec
                            var totalDragX = 0f
                            var totalDragY = 0f
                            var didPinch = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    if (dragMode == GestureHudType.SEEK && totalDurationSec > 0) {
                                        mpvView.seekTo(pendingSeekTarget)
                                    }
                                    if (dragMode == GestureHudType.BRIGHTNESS && settings.rememberBrightness) {
                                        onSaveBrightness(currentBrightness)
                                    }
                                    if (dragMode == GestureHudType.BRIGHTNESS ||
                                        dragMode == GestureHudType.VOLUME ||
                                        dragMode == GestureHudType.SEEK
                                    ) {
                                        hudType = GestureHudType.NONE
                                    }
                                    break
                                }

                                if (pressed.size >= 2 && settings.gesturePinchZoomEnabled) {
                                    didPinch = true
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    if (zoom != 1f || pan != Offset.Zero) {
                                        videoScale = (videoScale * zoom).coerceIn(0.5f, 4.0f)
                                        videoOffset = if (videoScale <= 1.02f) {
                                            Offset.Zero
                                        } else {
                                            Offset(
                                                x = (videoOffset.x + pan.x).coerceIn(-size.width * 0.7f, size.width * 0.7f),
                                                y = (videoOffset.y + pan.y).coerceIn(-size.height * 0.7f, size.height * 0.7f)
                                            )
                                        }
                                        hudType = GestureHudType.ZOOM
                                        hudIntValue = (videoScale * 100f).roundToInt()
                                        hudEventTick = System.currentTimeMillis()
                                        event.changes.forEach { it.consume() }
                                    }
                                } else if (!didPinch && !isLongPress2xActive && pressed.size == 1) {
                                    val change = pressed.first()
                                    val dx = change.position.x - change.previousPosition.x
                                    val dy = change.position.y - change.previousPosition.y
                                    totalDragX += dx
                                    totalDragY += dy

                                    if (dragMode == null) {
                                        val touchSlop = viewConfiguration.touchSlop * 1.4f
                                        if (abs(totalDragX) > touchSlop || abs(totalDragY) > touchSlop) {
                                            dragMode = when {
                                                abs(totalDragX) > abs(totalDragY) && settings.gestureSeekEnabled ->
                                                    GestureHudType.SEEK
                                                startPos.x < size.width * 0.5f && settings.gestureBrightnessEnabled ->
                                                    GestureHudType.BRIGHTNESS
                                                startPos.x >= size.width * 0.5f && settings.gestureVolumeEnabled ->
                                                    GestureHudType.VOLUME
                                                else -> null
                                            }
                                        }
                                    }

                                    when (dragMode) {
                                        GestureHudType.BRIGHTNESS -> {
                                            val delta = -totalDragY / (size.height * 0.65f)
                                            val next = (startBrightness + delta).coerceIn(0.01f, 1.0f)
                                            applyWindowBrightness(next)
                                            hudType = GestureHudType.BRIGHTNESS
                                            hudFloatValue = next
                                            hudIntValue = (next * 100f).roundToInt()
                                            change.consume()
                                        }
                                        GestureHudType.VOLUME -> {
                                            val maxVolPercent = if (settings.volumeBoostEnabled) 200f else 100f
                                            val delta = (-totalDragY / (size.height * 0.65f)) * maxVolPercent
                                            val targetPercent = (startCombinedVol + delta).coerceIn(0f, maxVolPercent)
                                            if (targetPercent <= 100f) {
                                                val sysVol = ((targetPercent / 100f) * maxSystemVolume).roundToInt()
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, sysVol, 0)
                                                mpvView.setMpvVolume(100)
                                            } else {
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxSystemVolume, 0)
                                                mpvView.setMpvVolume(targetPercent.roundToInt())
                                            }
                                            hudType = GestureHudType.VOLUME
                                            hudFloatValue = targetPercent / maxVolPercent
                                            hudIntValue = targetPercent.roundToInt()
                                            change.consume()
                                        }
                                        GestureHudType.SEEK -> {
                                            if (totalDurationSec > 0) {
                                                val seekSpanSec = minOf(totalDurationSec, 180.0)
                                                val deltaSec = (totalDragX / size.width.coerceAtLeast(1)) * seekSpanSec
                                                pendingSeekTarget = (startPosSec + deltaSec).coerceIn(0.0, totalDurationSec)
                                                hudType = GestureHudType.SEEK
                                                hudSeekTargetSec = pendingSeekTarget
                                                hudSeekDeltaSec = pendingSeekTarget - startPosSec
                                            }
                                            change.consume()
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                        }
                    }
            )
        }

        // 3. Buffering Spinner
        if (playbackState.isBuffering && !isInPipMode) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
            )
        }

        // 4. Long-Press 2.0x Dynamic-Island Top Pill (Image 1 aesthetic)
        AnimatedVisibility(
            visible = isLongPress2xActive && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(top = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceCarbon)
                    .border(1.5.dp, accentColor, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.FastForward, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "2.0x  SPEED BOOST",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                    color = accentColor
                )
            }
        }

        // 5. Center Gesture HUD Capsules (Brightness / Volume / Seek / Double-Tap / Zoom / Decoder)
        if (!isInPipMode && hudType != GestureHudType.NONE) {
            CenterGestureHud(
                hudType = hudType,
                floatValue = hudFloatValue,
                intValue = hudIntValue,
                seekTargetSec = hudSeekTargetSec,
                seekDeltaSec = hudSeekDeltaSec,
                badgeText = hudTextBadge,
                accentColor = accentColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 6. Locked State Unlock Pill
        AnimatedVisibility(
            visible = isLocked && showUnlockButton && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(start = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceCarbon)
                    .border(1.5.dp, accentColor, RoundedCornerShape(50))
                    .clickable {
                        isLocked = false
                        showUnlockButton = false
                        osdVisible = true
                        bumpInteraction()
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("unlock_screen_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock", tint = accentColor, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Unlock", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            }
        }

        // 7. Full MX-Style Top & Bottom OSD Controls (clean edge scrims, ZERO card boxes behind controls)
        AnimatedVisibility(
            visible = osdVisible && !isLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Edge Scrim + Cardless Top Controls
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { exitSafely() },
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                        }

                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = currentVideo.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val resTag = formatResolutionTag(playbackState.stats.width, playbackState.stats.height)
                            val subInfo = buildString {
                                if (resTag.isNotBlank()) append("$resTag · ")
                                if (playbackState.stats.videoCodec != "—") append(playbackState.stats.videoCodec.uppercase())
                                if (sleepTimerMinutes != null) append(" · ⏱ ${sleepTimerMinutes}m")
                            }
                            if (subInfo.isNotBlank()) {
                                Text(
                                    text = subInfo,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkPrimary.copy(alpha = 0.75f),
                                    maxLines = 1
                                )
                            }
                        }

                        // HW / HW+ / SW label button (no card)
                        Text(
                            text = playbackState.decoderMode.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accentColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val next = mpvView.cycleDecoderMode()
                                    hudType = GestureHudType.DECODER
                                    hudTextBadge = "${next.label} DECODER"
                                    hudEventTick = System.currentTimeMillis()
                                    bumpInteraction()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("decoder_pill_button")
                        )

                        // Speed label button (no card)
                        Text(
                            text = String.format(Locale.US, "%.2gx", playbackState.speed),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (abs(playbackState.speed - 1.0f) > 0.05f) accentColor else InkPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    activeSheet = ActivePlayerSheet.SPEED
                                    bumpInteraction()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("speed_pill_button")
                        )

                        IconButton(
                            onClick = {
                                activeSheet = ActivePlayerSheet.AUDIO
                                bumpInteraction()
                            },
                            modifier = Modifier.testTag("audio_track_button")
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = "Audio tracks", tint = InkPrimary)
                        }

                        IconButton(
                            onClick = {
                                activeSheet = ActivePlayerSheet.SUBTITLES
                                bumpInteraction()
                            },
                            modifier = Modifier.testTag("subtitle_track_button")
                        ) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitles", tint = InkPrimary)
                        }

                        IconButton(
                            onClick = {
                                activeSheet = ActivePlayerSheet.DECODER_TOOLS
                                bumpInteraction()
                            },
                            modifier = Modifier.testTag("more_tools_button")
                        ) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More tools", tint = InkPrimary)
                        }
                    }
                }

                // Reset Zoom Pill if zoomed
                if (abs(videoScale - 1f) > 0.05f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .padding(top = 64.dp, end = 16.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SignalCoral)
                            .clickable {
                                videoScale = 1f
                                videoOffset = Offset.Zero
                                bumpInteraction()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${(videoScale * 100f).roundToInt()}% · Reset",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                // Optional Resume Prompt Banner (ASK mode)
                if (showResumePrompt) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 126.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SurfaceCarbon)
                            .border(1.dp, accentColor, RoundedCornerShape(50))
                            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Resume ${formatDurationMs(currentVideo.lastPositionMs)}?",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(accentColor)
                                .clickable {
                                    mpvView.seekTo(currentVideo.lastPositionMs / 1000.0)
                                    showResumePrompt = false
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Resume", style = MaterialTheme.typography.labelMedium, color = InkOnAccent)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SurfaceElevated)
                                .clickable { showResumePrompt = false }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Dismiss", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                        }
                    }
                }

                // Bottom Edge Scrim + Cardless Controls + Circular DOT Seekbar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    val durationSec = playbackState.durationSec.coerceAtLeast(0.0)
                    val shownPosSec = if (isScrubbingBar) scrubBarTargetSec else playbackState.positionSec.coerceIn(0.0, maxOf(durationSec, 0.0))

                    // Dot Seekbar + Timestamps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDurationSeconds(shownPosSec),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = InkPrimary
                        )

                        KinoXDotSeekBar(
                            progress = if (durationSec > 0.0) (shownPosSec / durationSec).toFloat().coerceIn(0f, 1f) else 0f,
                            accentColor = accentColor,
                            onScrub = { fraction ->
                                isScrubbingBar = true
                                scrubBarTargetSec = fraction * durationSec
                                bumpInteraction()
                            },
                            onScrubFinished = { fraction ->
                                val target = fraction * durationSec
                                mpvView.seekTo(target)
                                isScrubbingBar = false
                                bumpInteraction()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                                .testTag("player_seek_bar")
                        )

                        Text(
                            text = if (showRemainingTime && durationSec > 0.0) {
                                "-${formatDurationSeconds((durationSec - shownPosSec).coerceAtLeast(0.0))}"
                            } else {
                                formatDurationSeconds(durationSec)
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = InkPrimary.copy(alpha = 0.8f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showRemainingTime = !showRemainingTime }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Bottom Transport & MX Actions Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Lock Screen
                        IconButton(
                            onClick = {
                                isLocked = true
                                showUnlockButton = true
                                osdVisible = false
                                bumpInteraction()
                            },
                            modifier = Modifier.testTag("lock_screen_button")
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Lock screen", tint = InkSecondary)
                        }

                        // Previous Video
                        IconButton(
                            onClick = {
                                saveCurrentProgress()
                                onPreviousVideo()
                                bumpInteraction()
                            },
                            enabled = queue.hasPrevious
                        ) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous video",
                                tint = if (queue.hasPrevious) InkPrimary else InkSecondary.copy(alpha = 0.35f)
                            )
                        }

                        // Rewind 10s
                        IconButton(
                            onClick = {
                                mpvView.seekBy(-settings.doubleTapSeekSeconds.toDouble())
                                bumpInteraction()
                            }
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind", tint = InkPrimary)
                        }

                        // Bold Play / Pause Volt Accent Circle
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                                .clickable {
                                    mpvView.togglePlayPause()
                                    bumpInteraction()
                                }
                                .testTag("play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (playbackState.isPaused) "Play" else "Pause",
                                tint = InkOnAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        // Forward 10s
                        IconButton(
                            onClick = {
                                mpvView.seekBy(settings.doubleTapSeekSeconds.toDouble())
                                bumpInteraction()
                            }
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward", tint = InkPrimary)
                        }

                        // Next Video
                        IconButton(
                            onClick = {
                                saveCurrentProgress()
                                onNextVideo()
                                bumpInteraction()
                            },
                            enabled = queue.hasNext
                        ) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Next video",
                                tint = if (queue.hasNext) InkPrimary else InkSecondary.copy(alpha = 0.35f)
                            )
                        }

                        // Aspect Mode Cycler + Rotation
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val nextMode = mpvView.cycleAspectMode()
                                    hudType = GestureHudType.DECODER
                                    hudTextBadge = "ASPECT · ${nextMode.label.uppercase()}"
                                    hudEventTick = System.currentTimeMillis()
                                    bumpInteraction()
                                },
                                modifier = Modifier.testTag("aspect_ratio_button")
                            ) {
                                Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect ratio", tint = InkPrimary)
                            }
                            IconButton(
                                onClick = {
                                    hasManualOrientationOverride = true
                                    isLandscapeForced = !isLandscapeForced
                                    activity?.requestedOrientation = if (isLandscapeForced) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                    }
                                    bumpInteraction()
                                },
                                modifier = Modifier.testTag("rotate_screen_button")
                            ) {
                                Icon(Icons.Rounded.ScreenRotation, contentDescription = "Rotate screen", tint = InkPrimary)
                            }
                        }
                    }
                }
            }
        }

        // 8. In-Player Bottom Sheets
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
            onAddExternalSubtitle = {
                subtitlePicker.launch(arrayOf("*/*"))
            },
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
                lastScreenshot = mpvView.captureFrame(1080)
            },
            onOpenMediaInfo = {
                activeSheet = ActivePlayerSheet.MEDIA_INFO
            }
        )
    }
}

@Composable
private fun CenterGestureHud(
    hudType: GestureHudType,
    floatValue: Float,
    intValue: Int,
    seekTargetSec: Double,
    seekDeltaSec: Double,
    badgeText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(SurfaceCarbon)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        when (hudType) {
            GestureHudType.BRIGHTNESS -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SurfaceElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(floatValue.coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(50))
                                .background(accentColor)
                        )
                    }
                    Text(
                        text = "$intValue%",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                }
            }
            GestureHudType.VOLUME -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        imageVector = if (intValue == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = if (intValue > 100) SignalCoral else accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(SurfaceElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(floatValue.coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(50))
                                .background(if (intValue > 100) SignalCoral else accentColor)
                        )
                    }
                    Text(
                        text = "$intValue%",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                        color = if (intValue > 100) SignalCoral else InkPrimary
                    )
                }
            }
            GestureHudType.SEEK -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatDurationSeconds(seekTargetSec),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatSignedDeltaSeconds(seekDeltaSec),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                }
            }
            GestureHudType.DOUBLE_TAP_REW -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.FastRewind, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
                    Text(
                        text = "-${intValue}s",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                }
            }
            GestureHudType.DOUBLE_TAP_FWD -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "+${intValue}s",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                    Icon(Icons.Rounded.FastForward, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
                }
            }
            GestureHudType.ZOOM -> {
                Text(
                    text = "ZOOM $intValue%",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }
            GestureHudType.DECODER -> {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }
            GestureHudType.NONE -> Unit
        }
    }
}

/**
 * Custom MX-style circular dot progress seekbar (replaces M3's tall vertical handle thumb).
 */
@Composable
private fun KinoXDotSeekBar(
    progress: Float,
    accentColor: Color,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }

    val displayedProgress = if (isDragging) dragFraction else progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(34.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                    onScrub(frac)
                    onScrubFinished(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        onScrub(dragFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        onScrub(dragFraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        onScrubFinished(dragFraction)
                    },
                    onDragCancel = {
                        isDragging = false
                        onScrubFinished(dragFraction)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Track background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.5.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.28f))
        )
        // Active progress fill
        Box(
            modifier = Modifier
                .fillMaxWidth(displayedProgress)
                .height(3.5.dp)
                .clip(RoundedCornerShape(50))
                .background(accentColor)
        )
        // Circular DOT thumb
        val dotSize = if (isDragging) 18.dp else 13.dp
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(dotSize)
        ) {
            val radius = (dotSize.toPx() / 2f)
            val usableWidth = (size.width - radius * 2f).coerceAtLeast(0f)
            val cx = radius + usableWidth * displayedProgress
            drawCircle(
                color = accentColor,
                radius = radius,
                center = Offset(cx, size.height / 2f)
            )
        }
    }
}

