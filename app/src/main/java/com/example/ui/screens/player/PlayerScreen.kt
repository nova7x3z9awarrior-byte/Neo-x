package com.example.ui.screens.player

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import android.annotation.SuppressLint
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.R
import com.example.utils.ShareUriHelper
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BookmarkEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.preferences.PlayerSettings
import com.example.data.vault.VaultContentProvider
import com.example.player.AspectMode
import com.example.player.KinoXMpvView
import com.example.player.KinoXPlaybackService
import com.example.player.LoopMode
import com.example.player.MediaNotificationState
import androidx.compose.ui.draw.clip
import com.example.player.PipHelper
import com.example.player.PlaybackErrorKind
import com.example.player.PlaybackServiceBridge
import com.example.player.PlaybackServiceCallbacks
import com.example.player.ResumeMode
import com.example.player.SleepTimerAction
import com.example.player.SubtitleFont
import com.example.player.VideoOrientationMode
import com.example.ui.ActivePlaybackQueue
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    queue: ActivePlaybackQueue,
    settings: PlayerSettings,
    accentColor: Color,
    isInPipMode: Boolean,
    pausedByAppLock: Boolean = false,
    bookmarks: List<BookmarkEntity>,
    playlists: List<PlaylistWithCount>,
    onNextVideo: () -> Unit,
    onPreviousVideo: () -> Unit,
    onSaveProgress: (uri: String, positionMs: Long, durationMs: Long) -> Unit,
    onSaveBrightness: (Float) -> Unit,
    onPitchCorrectionChange: (Boolean) -> Unit,
    onResumeModeChange: (ResumeMode) -> Unit,
    onAspectModeChange: (AspectMode) -> Unit = {},
    onToggleFavorite: () -> Unit,
    onAddVideoToPlaylist: (Long, String) -> Unit,
    onCreatePlaylistWithVideo: (String, String) -> Unit,
    onAddBookmark: (positionMs: Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSubFontChange: (SubtitleFont) -> Unit,
    onSubSizeChange: (Int) -> Unit,
    onSubColorChange: (String) -> Unit,
    onSubBoxOpacityChange: (Float) -> Unit,
    onSubOutlineChange: (Float) -> Unit,
    onSubMarginChange: (Int) -> Unit,
    onSubLiftGapChange: (Int) -> Unit,
    onSubBoldChange: (Boolean) -> Unit,
    onSubShadowChange: (Boolean) -> Unit,
    onSubOffsetChange: (Float, Float) -> Unit,
    onResetSubPosition: () -> Unit,
    onLogWatchMinutes: (Int) -> Unit = {},
    onLogWatchSeconds: (Int) -> Unit = {},
    onSaveEqSettings: (Boolean, Float, List<Float>) -> Unit = { _, _, _ -> },
    onSaveLoudnessNormalization: (Boolean) -> Unit = {},
    onSaveNightMode: (Boolean) -> Unit = {},
    onSaveDeinterlaceMode: (String) -> Unit = {},
    onSavePictureFilters: (Int, Int, Int, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onSaveAudioTrackId: (String, Int) -> Unit = { _, _ -> },
    onGetSavedAudioTrackId: suspend (String) -> Int? = { null },
    onSaveSubtitleTrackId: (String, Int) -> Unit = { _, _ -> },
    onGetSavedSubtitleTrackId: suspend (String) -> Int? = { null },
    onSaveSoftwareFallback: (Boolean) -> Unit = {},
    onSaveFastLavcDecode: (Boolean) -> Unit = {},
    isMinimized: Boolean = false,
    onSaveHudLayout: (com.example.player.PlayerHudLayout) -> Unit = {},
    onPipPermissionChoice: (Boolean) -> Unit = {},
    onPlaybackStatusChange: (isPlaying: Boolean, isAudioOnly: Boolean, width: Int, height: Int, errorMessage: String?) -> Unit = { _, _, _, _, _ -> },
    onSuppressNextAutoLock: () -> Unit = {},
    onRegisterVolumeKeyHandler: (((isUp: Boolean) -> Unit)?) -> Unit = {},
    onOpenSettings: () -> Unit,
    onExitPlayer: () -> Unit,
    onMinimizeToBackground: () -> Unit = onExitPlayer
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val currentVideo = queue.currentVideo ?: return
    val isVaultItem = remember(currentVideo.uri) { isVaultPlaybackUri(context, currentVideo.uri) }

    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestOnSaveBrightness by rememberUpdatedState(onSaveBrightness)
    val latestOnLogWatchSeconds by rememberUpdatedState(onLogWatchSeconds)
    val latestRememberBrightness by rememberUpdatedState(settings.rememberBrightness)
    val latestPauseOnUnplug by rememberUpdatedState(settings.pauseOnUnplug)
    val latestBackgroundAudio by rememberUpdatedState(settings.backgroundAudio)
    val latestIsInPipMode by rememberUpdatedState(isInPipMode)
    val latestIsMinimized by rememberUpdatedState(isMinimized)
    val latestIsVaultItem by rememberUpdatedState(isVaultItem)
    val latestVideo by rememberUpdatedState(currentVideo)
    val latestOnNextVideo by rememberUpdatedState(onNextVideo)
    val latestOnPreviousVideo by rememberUpdatedState(onPreviousVideo)
    val latestOnExitPlayer by rememberUpdatedState(onExitPlayer)
    val latestOnPlaybackStatusChange by rememberUpdatedState(onPlaybackStatusChange)

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxSystemVolume = remember { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15 }

    val mpvView = remember {
        KinoXMpvView(context).apply {
            setupAndInitialize(
                decoder = settings.defaultDecoder,
                speed = settings.defaultSpeed,
                pitchCorrection = settings.audioPitchCorrection,
                subSize = settings.subtitleFontSize,
                subPos = settings.subtitlePosition,
                subColorHex = settings.subtitleColorHex,
                subBold = settings.subtitleBold,
                autoLoadSubtitles = settings.autoLoadSubtitles,
                preferredSubLang = settings.preferredSubLang,
                subtitleEncoding = settings.subtitleEncoding,
                showSubtitles = settings.showSubtitlesEnabled,
                softwareFallback = settings.softwareFallback,
                fastLavcDecode = settings.fastLavcDecode,
                initialFiltersActive = settings.picBrightness != 0 ||
                    settings.picContrast != 0 ||
                    settings.picSaturation != 0 ||
                    settings.picGamma != 0 ||
                    settings.picSharpness != 0,
                initialLoudnessNorm = settings.loudnessNormalization,
                initialExactSeek = settings.exactSeek
            )
            setAspectMode(if (settings.rememberAspectRatio) settings.defaultAspectMode else AspectMode.FIT)
        }
    }
    val playbackState by mpvView.playbackState.collectAsStateWithLifecycle()

    var osdVisible by remember { mutableStateOf(false) }
    var keepOsdOnNextVideoChange by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var isKidsLock by remember { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableLongStateOf(0L) }
    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var draftHudLayout by remember(settings.hudLayout) { mutableStateOf(settings.hudLayout) }
    var showRemainingTime by remember { mutableStateOf(settings.showRemainingTime) }
    var activeWatchSeconds by remember { mutableIntStateOf(0) }
    var manualTrackOverrideForUri by remember(currentVideo.uri) { mutableStateOf(false) }
    var manualSubEnabledOverride by remember(currentVideo.uri) { mutableStateOf<Boolean?>(null) }
    var appliedSavedTracksForUri by remember(currentVideo.uri) { mutableStateOf(false) }
    var isLandscapeForced by remember { mutableStateOf(false) }
    var hasManualOrientationOverride by remember(currentVideo.uri) { mutableStateOf(false) }
    var bottomControlsHeightPx by remember { mutableIntStateOf(0) }

    var nightMode by remember { mutableStateOf(settings.nightMode) }
    var mirrorFlip by remember { mutableStateOf(false) }
    var videoRotationDeg by remember { mutableIntStateOf(0) }
    var audioOnly by remember { mutableStateOf(queue.startAudioOnly && !isVaultItem) }
    val latestAudioOnly by rememberUpdatedState(audioOnly)

    var softwareFallback by remember { mutableStateOf(settings.softwareFallback) }
    var fastLavcDecode by remember { mutableStateOf(settings.fastLavcDecode) }
    var eqEnabled by remember { mutableStateOf(settings.eqEnabled) }
    var eqPreampDb by remember { mutableFloatStateOf(settings.eqPreampDb) }
    var eqBandsDb by remember {
        mutableStateOf(
            if (settings.eqBandsDb.size == 10) settings.eqBandsDb else List(10) { 0f }
        )
    }
    var loudnessNorm by remember { mutableStateOf(settings.loudnessNormalization) }
    var picBrightness by remember { mutableIntStateOf(settings.picBrightness) }
    var picContrast by remember { mutableIntStateOf(settings.picContrast) }
    var picSaturation by remember { mutableIntStateOf(settings.picSaturation) }
    var picGamma by remember { mutableIntStateOf(settings.picGamma) }
    var picSharpness by remember { mutableIntStateOf(settings.picSharpness) }
    var deinterlaceMode by remember { mutableStateOf(settings.deinterlaceMode) }

    var showStartOverPill by remember(currentVideo.uri) {
        mutableStateOf(
            settings.resumeMode != ResumeMode.NEVER &&
                shouldResumeFromPosition(currentVideo.lastPositionMs, currentVideo.durationMs)
        )
    }

    var videoScale by remember { mutableFloatStateOf(1f) }
    var videoOffset by remember { mutableStateOf(Offset.Zero) }

    var isLongPress2xActive by remember { mutableStateOf(false) }
    var speedBeforeLongPress by remember { mutableFloatStateOf(1.0f) }
    var longPressActiveSpeed by remember { mutableFloatStateOf(settings.longPressFastSpeed.coerceIn(1.25f, 4.0f)) }

    // Isolated state holder: brightness/volume/seek drags never recompose PlayerScreen or AndroidView
    val hudState = remember { GestureHudState() }

    var sleepTimerMinutes by remember { mutableStateOf<Int?>(null) }
    var sleepAtEndOfVideo by remember { mutableStateOf(false) }
    var sleepAction by remember { mutableStateOf(settings.sleepTimerDefault) }

    var lastSavedPosMs by remember(currentVideo.uri) { mutableLongStateOf(-1L) }
    var lastAppliedLandscape by remember { mutableStateOf<Boolean?>(null) }
    var isOrientationSwitching by remember { mutableStateOf(false) }
    var isAppInBackground by remember { mutableStateOf(false) }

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

    var pausedByAudioFocus by remember { mutableStateOf(false) }
    var volumeBeforeDuck by remember { mutableStateOf<Int?>(null) }

    val audioFocusListener = remember {
        AudioManager.OnAudioFocusChangeListener { focusChange ->
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    pausedByAudioFocus = false
                    volumeBeforeDuck = null
                    mpvView.setPaused(true)
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    if (!mpvView.playbackState.value.isPaused && !mpvView.playbackState.value.isCompleted) {
                        pausedByAudioFocus = true
                        mpvView.setPaused(true)
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    if (volumeBeforeDuck == null) {
                        val currentVol = mpvView.playbackState.value.mpvVolume
                        volumeBeforeDuck = currentVol
                        mpvView.setMpvVolume((currentVol * 0.25f).toInt().coerceAtLeast(10))
                    }
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    volumeBeforeDuck?.let { orig ->
                        mpvView.setMpvVolume(orig)
                        volumeBeforeDuck = null
                    }
                    if (pausedByAudioFocus) {
                        pausedByAudioFocus = false
                        mpvView.setPaused(false)
                    }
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
        if (uri != null) {
            val added = mpvView.addExternalSubtitle(uri)
            if (added) {
                manualTrackOverrideForUri = true
                manualSubEnabledOverride = true
            }
            hudState.showBadge(if (added) "Subtitle loaded" else "Unable to load subtitle file")
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val added = mpvView.addExternalAudio(uri)
            hudState.showBadge(if (added) "Audio track loaded" else "Failed to load audio")
        }
    }

    var showPipPermissionDialog by remember { mutableStateOf(false) }
    var notificationPrompted by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            hudState.showBadge("Notifications disabled · Allow in Settings for background controls")
        }
    }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                if (!notificationPrompted) {
                    notificationPrompted = true
                    runCatching {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    hudState.showBadge("Notifications disabled · Allow in Settings for background controls")
                }
            }
        }
    }

    fun bumpInteraction() {
        interactionTick = SystemClock.elapsedRealtime()
    }

    fun toggleAudioOnlyMode(closeSheet: Boolean = false) {
        if (isVaultItem) {
            hudState.showBadge("Background play blocked for Vault videos")
            if (closeSheet) activeSheet = ActivePlayerSheet.NONE
            return
        }
        val next = !audioOnly
        audioOnly = next
        if (next) {
            ensureNotificationPermissionIfNeeded()
        }
        if (closeSheet) {
            activeSheet = ActivePlayerSheet.NONE
        }
        hudState.showBadge(if (next) "Background Play: ON" else "Background Play: OFF")
        bumpInteraction()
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
        if (!mpvView.playbackState.value.isFileLoaded) return
        val posMs = (mpvView.positionSec.value * 1000.0).toLong().coerceAtLeast(0L)
        val durMs = (mpvView.playbackState.value.durationSec * 1000.0).toLong()
        if (!force && lastSavedPosMs >= 0L && abs(posMs - lastSavedPosMs) < 1_000L) return
        lastSavedPosMs = posMs
        latestOnSaveProgress(latestVideo.uri, posMs, durMs)
    }

    fun requestAudioFocus() {
        if (KinoXPlaybackService.isRunning) return
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                am.requestAudioFocus(audioFocusRequest)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }.onFailure { err ->
            Log.w("PlayerScreen", "Failed to request audio focus", err)
        }
    }

    fun abandonAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                am.abandonAudioFocusRequest(audioFocusRequest)
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }.onFailure { err ->
            Log.w("PlayerScreen", "Failed to abandon audio focus", err)
        }
    }

    fun exitSafely() {
        saveCurrentProgress(force = true)
        if (settings.rememberBrightness) onSaveBrightness(currentBrightness)
        if (audioOnly) {
            onMinimizeToBackground()
        } else {
            videoScale = 1f
            videoOffset = Offset.Zero
            mpvView.setVideoZoomAndPan(1f, 0f, 0f)
            if (!settings.rememberAspectRatio) {
                mpvView.setAspectMode(AspectMode.FIT)
            }
            onExitPlayer()
        }
    }

    fun closeFromSleepTimer() {
        saveCurrentProgress(force = true)
        if (settings.rememberBrightness) onSaveBrightness(currentBrightness)
        videoScale = 1f
        videoOffset = Offset.Zero
        mpvView.setVideoZoomAndPan(1f, 0f, 0f)
        if (!settings.rememberAspectRatio) {
            mpvView.setAspectMode(AspectMode.FIT)
        }
        onExitPlayer()
    }

    fun launchOsPipNow() {
        activeSheet = ActivePlayerSheet.NONE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            val rawW = playbackState.stats.width.takeIf { it > 0 } ?: currentVideo.width.takeIf { it > 0 } ?: 16
            val rawH = playbackState.stats.height.takeIf { it > 0 } ?: currentVideo.height.takeIf { it > 0 } ?: 9
            runCatching {
                val params = PipHelper.buildPipParams(
                    context = context,
                    width = rawW,
                    height = rawH,
                    isPlaying = !playbackState.isPaused && !playbackState.isCompleted,
                    hasPrevious = queue.hasPrevious,
                    hasNext = queue.hasNext,
                    autoEnterEnabled = settings.pipPermissionPromptHandled &&
                        settings.pipAutoEnabled &&
                        !isVaultItem &&
                        !isMinimized
                )
                activity.enterPictureInPictureMode(params)
            }.onFailure { err ->
                Log.w("PlayerScreen", "Failed to enter Picture-in-Picture", err)
                hudState.showBadge("Picture-in-Picture unavailable")
            }
        }
    }

    fun enterPipMode() {
        if (isVaultItem) {
            hudState.showBadge("PiP blocked for Vault videos")
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            hudState.showBadge("Picture-in-Picture requires Android 8+")
            return
        }
        if (!settings.pipPermissionPromptHandled) {
            activeSheet = ActivePlayerSheet.NONE
            showPipPermissionDialog = true
            return
        }
        if (!settings.pipAutoEnabled) {
            hudState.showBadge("Picture-in-Picture is off · Enable in Settings")
            return
        }
        if (!hasOsPipPermission(context)) {
            hudState.showBadge("Picture-in-Picture disabled in device Settings")
            return
        }
        if (audioOnly) {
            audioOnly = false
        }
        launchOsPipNow()
    }

    fun saveScreenshotToGallery() {
        if (isVaultItem) {
            hudState.showBadge("Blocked in Vault")
            return
        }
        coroutineScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val bmp = mpvView.captureFrame(1080) ?: return@withContext false
                saveBitmapToMediaStore(context, bmp, latestVideo.title)
            }
            hudState.showBadge(if (saved) "Saved to Pictures/KinoX" else "Screenshot failed")
        }
        bumpInteraction()
    }

    fun shareCurrentVideo() {
        if (isVaultItem) {
            hudState.showBadge("Vault videos are private")
            return
        }
        val shareUri = resolveSafeShareUri(context, latestVideo.uri)
        if (shareUri == null) {
            hudState.showBadge("Cannot share file")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = latestVideo.mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share video"))
        }.onFailure { err ->
            Log.w("PlayerScreen", "Failed to share video", err)
            hudState.showBadge("Share unavailable")
        }
    }

    BackHandler(enabled = !isMinimized) {
        when {
            showPipPermissionDialog -> showPipPermissionDialog = false
            activeSheet != ActivePlayerSheet.NONE -> {
                if (activeSheet == ActivePlayerSheet.PICTURE_ROTATE) {
                    picBrightness = settings.picBrightness
                    picContrast = settings.picContrast
                    picSaturation = settings.picSaturation
                    picGamma = settings.picGamma
                    picSharpness = settings.picSharpness
                    mpvView.setPictureFilters(
                        settings.picBrightness,
                        settings.picContrast,
                        settings.picSaturation,
                        settings.picGamma,
                        settings.picSharpness
                    )
                }
                activeSheet = ActivePlayerSheet.NONE
            }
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
        val prevRotationAnim = window?.attributes?.rotationAnimation
        window?.let { win ->
            val lp = win.attributes
            lp.rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_CROSSFADE
            win.attributes = lp
        }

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
                if (prevRotationAnim != null) lp.rotationAnimation = prevRotationAnim
                win.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            PipHelper.disableAutoPipIfSupported(activity)
            if (latestRememberBrightness) latestOnSaveBrightness(latestBrightness)
            if (!isVaultItem && activeWatchSeconds > 0) {
                latestOnLogWatchSeconds(activeWatchSeconds)
                activeWatchSeconds = 0
            }
            saveCurrentProgress(force = true)
            PlaybackServiceBridge.stop(context)
            mpvView.releaseEngine()
        }
    }

    DisposableEffect(mpvView, queue.playbackSessionId) {
        val bridgeCallbacks = object : PlaybackServiceCallbacks {
            override fun onTogglePlayPause() {
                mpvView.togglePlayPause()
            }

            override fun onPlay() {
                mpvView.setPaused(false)
            }

            override fun onPause() {
                mpvView.setPaused(true)
            }

            override fun onNext() {
                saveCurrentProgress(force = true)
                latestOnNextVideo()
            }

            override fun onPrevious() {
                saveCurrentProgress(force = true)
                latestOnPreviousVideo()
            }

            override fun onSeekTo(positionMs: Long) {
                mpvView.seekTo((positionMs / 1000.0).coerceAtLeast(0.0))
            }

            override fun onStopFromNotification() {
                saveCurrentProgress(force = true)
                latestOnExitPlayer()
            }

            override fun onHeadsetUnplugged() {
                mpvView.setPaused(true)
                hudState.showBadge(context.getString(R.string.player_paused_unplugged))
            }

            override fun onAudioFocusLost(transient: Boolean, canDuck: Boolean) {
                when {
                    canDuck -> {
                        if (volumeBeforeDuck == null) {
                            val currentVol = mpvView.playbackState.value.mpvVolume
                            volumeBeforeDuck = currentVol
                            mpvView.setMpvVolume((currentVol * 0.25f).toInt().coerceAtLeast(10))
                        }
                    }
                    transient -> {
                        if (!mpvView.playbackState.value.isPaused && !mpvView.playbackState.value.isCompleted) {
                            pausedByAudioFocus = true
                            mpvView.setPaused(true)
                        }
                    }
                    else -> {
                        pausedByAudioFocus = false
                        volumeBeforeDuck = null
                        mpvView.setPaused(true)
                    }
                }
            }

            override fun onAudioFocusGained() {
                volumeBeforeDuck?.let { orig ->
                    mpvView.setMpvVolume(orig)
                    volumeBeforeDuck = null
                }
                if (pausedByAudioFocus) {
                    pausedByAudioFocus = false
                    mpvView.setPaused(false)
                }
            }
        }
        PlaybackServiceBridge.callbacks = bridgeCallbacks

        val pipReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    PipHelper.ACTION_PIP_PLAY_PAUSE -> mpvView.togglePlayPause()
                    PipHelper.ACTION_PIP_PREV -> {
                        saveCurrentProgress(force = true)
                        latestOnPreviousVideo()
                    }
                    PipHelper.ACTION_PIP_NEXT -> {
                        saveCurrentProgress(force = true)
                        latestOnNextVideo()
                    }
                    PipHelper.ACTION_PIP_REWIND -> mpvView.seekBy(-10.0)
                    PipHelper.ACTION_PIP_FORWARD -> mpvView.seekBy(10.0)
                }
            }
        }
        val pipFilter = IntentFilter().apply {
            addAction(PipHelper.ACTION_PIP_PLAY_PAUSE)
            addAction(PipHelper.ACTION_PIP_PREV)
            addAction(PipHelper.ACTION_PIP_NEXT)
            addAction(PipHelper.ACTION_PIP_REWIND)
            addAction(PipHelper.ACTION_PIP_FORWARD)
        }
        ContextCompat.registerReceiver(context, pipReceiver, pipFilter, ContextCompat.RECEIVER_NOT_EXPORTED)

        onDispose {
            runCatching { context.unregisterReceiver(pipReceiver) }
                .onFailure { err -> Log.w("PlayerScreen", "Failed to unregister PiP receiver", err) }
            if (PlaybackServiceBridge.callbacks === bridgeCallbacks) {
                PlaybackServiceBridge.callbacks = null
            }
            PlaybackServiceBridge.stop(context)
        }
    }

    DisposableEffect(isVaultItem, activity) {
        val win = activity?.window
        if (isVaultItem) {
            win?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            win?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            win?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LaunchedEffect(pausedByAppLock) {
        if (pausedByAppLock) {
            mpvView.setPaused(true)
        }
    }

    // Pause playback and persist progress when app moves to background (unless in PiP, Background Audio ON, or Background Play / minimized)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isAppInBackground = false
                }
                Lifecycle.Event.ON_STOP -> {
                    isAppInBackground = true
                    if (!latestIsInPipMode) {
                        val allowBackground = !latestIsVaultItem &&
                            (latestAudioOnly || latestIsMinimized || latestBackgroundAudio)
                        if (!allowBackground) {
                            mpvView.setPaused(true)
                        }
                        saveCurrentProgress(force = true)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pause when wired/Bluetooth headphones unplug in foreground (service handles this when active)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY &&
                    !KinoXPlaybackService.isRunning &&
                    latestPauseOnUnplug
                ) {
                    mpvView.setPaused(true)
                    hudState.showBadge(context.getString(R.string.player_paused_unplugged))
                }
            }
        }
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
                .onFailure { err -> Log.w("PlayerScreen", "Failed to unregister noisy receiver", err) }
        }
    }

    LaunchedEffect(queue.playbackSessionId, isVaultItem) {
        val allowAudioOnly = queue.startAudioOnly && !isVaultItem
        audioOnly = allowAudioOnly
        if (allowAudioOnly) {
            ensureNotificationPermissionIfNeeded()
        }
    }

    // Sync persisted loudness normalization whenever Settings updates
    LaunchedEffect(settings.loudnessNormalization) {
        if (loudnessNorm != settings.loudnessNormalization) {
            loudnessNorm = settings.loudnessNormalization
        }
    }

    // Sync persisted Fast/Exact seek preference live into libmpv
    LaunchedEffect(mpvView, settings.exactSeek) {
        mpvView.setExactSeek(settings.exactSeek)
    }

    // Apply persisted audio/video filters, rotation, mirror, and native subtitle styling
    LaunchedEffect(mpvView, playbackState.isFileLoaded, loudnessNorm) {
        mpvView.setAudioFilters(eqEnabled, eqPreampDb, eqBandsDb, loudnessNorm)
        mpvView.setDeinterlace(deinterlaceMode)
        mpvView.setPictureFilters(picBrightness, picContrast, picSaturation, picGamma, picSharpness)
    }

    val latestSettings by rememberUpdatedState(settings)
    val latestOnRegisterVolumeKeyHandler by rememberUpdatedState(onRegisterVolumeKeyHandler)
    DisposableEffect(isMinimized, isInPipMode, audioManager, maxSystemVolume) {
        if (!isMinimized && !isInPipMode && audioManager != null) {
            val handler: (Boolean) -> Unit = { isUp ->
                val s = latestSettings
                val boostAllowed = s.volumeBoostEnabled && s.maxVolumeLimit > 100
                val maxVolLimit = if (boostAllowed) s.maxVolumeLimit.coerceIn(100, 200) else 100
                val curSys = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                val curMpv = mpvView.playbackState.value.mpvVolume
                val inBoost = boostAllowed && curSys >= maxSystemVolume && curMpv > 100
                if (isUp && mpvView.playbackState.value.isMuted) {
                    mpvView.setMuted(false)
                }
                val nextPct: Int = if (isUp) {
                    when {
                        curSys < maxSystemVolume -> {
                            val nextSys = (curSys + 1).coerceAtMost(maxSystemVolume)
                            runCatching {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextSys, 0)
                            }
                            if (curMpv != 100) mpvView.setMpvVolume(100)
                            ((nextSys.toFloat() / maxSystemVolume) * 100f).roundToInt()
                        }
                        boostAllowed -> {
                            val nextBoost = (curMpv.coerceAtLeast(100) + 10).coerceAtMost(maxVolLimit)
                            mpvView.setMpvVolume(nextBoost)
                            nextBoost
                        }
                        else -> 100
                    }
                } else {
                    when {
                        inBoost -> {
                            val nextBoost = (curMpv - 10).coerceAtLeast(100)
                            mpvView.setMpvVolume(nextBoost)
                            nextBoost
                        }
                        else -> {
                            val nextSys = (curSys - 1).coerceAtLeast(0)
                            runCatching {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextSys, 0)
                            }
                            if (curMpv != 100) mpvView.setMpvVolume(100)
                            ((nextSys.toFloat() / maxSystemVolume) * 100f).roundToInt()
                        }
                    }
                }
                hudState.update(
                    type = GestureHudType.VOLUME,
                    floatVal = (nextPct.toFloat() / maxVolLimit.toFloat()).coerceIn(0f, 1f),
                    intVal = nextPct,
                    timedAutoHide = true
                )
            }
            latestOnRegisterVolumeKeyHandler(handler)
            onDispose {
                latestOnRegisterVolumeKeyHandler(null)
            }
        } else {
            latestOnRegisterVolumeKeyHandler(null)
            onDispose {}
        }
    }

    LaunchedEffect(videoRotationDeg, mirrorFlip) {
        mpvView.setVideoRotate(videoRotationDeg)
        mpvView.setHorizontalFlip(mirrorFlip)
    }

    LaunchedEffect(isMinimized) {
        mpvView.setVideoOutputEnabled(!isMinimized)
    }

    LaunchedEffect(settings.showSubtitlesEnabled, settings.preferredSubLang) {
        mpvView.setSubtitlesGlobalEnabled(
            settings.showSubtitlesEnabled && !settings.preferredSubLang.equals("Off", ignoreCase = true)
        )
    }

    val isCurrentMediaStatsReady = playbackState.isFileLoaded && playbackState.activeMediaUri == currentVideo.uri
    val activeVideoWidth = (if (isCurrentMediaStatsReady) playbackState.stats.width else 0)
        .takeIf { it > 0 } ?: currentVideo.width
    val activeVideoHeight = (if (isCurrentMediaStatsReady) playbackState.stats.height else 0)
        .takeIf { it > 0 } ?: currentVideo.height

    LaunchedEffect(
        playbackState.isFileLoaded,
        playbackState.isPaused,
        playbackState.isCompleted,
        playbackState.errorMessage,
        audioOnly,
        activeVideoWidth,
        activeVideoHeight
    ) {
        latestOnPlaybackStatusChange(
            playbackState.isFileLoaded && !playbackState.isPaused && !playbackState.isCompleted,
            audioOnly,
            activeVideoWidth,
            activeVideoHeight,
            playbackState.errorMessage
        )
    }

    val shouldRunPlaybackService = !isVaultItem && !isInPipMode && (
        isMinimized ||
            ((audioOnly || settings.backgroundAudio) && isAppInBackground && !playbackState.isCompleted)
        )

    LaunchedEffect(
        shouldRunPlaybackService,
        currentVideo.uri,
        currentVideo.title,
        playbackState.isPaused,
        playbackState.isCompleted,
        playbackState.durationSec,
        playbackState.speed,
        queue.hasPrevious,
        queue.hasNext,
        isVaultItem,
        settings.pauseOnUnplug,
        settings.pauseOtherAudioApps,
        settings.musicPlayOverOtherMedia
    ) {
        if (shouldRunPlaybackService) {
            fun buildNotificationState(): MediaNotificationState {
                val posMs = (mpvView.positionSec.value * 1000.0).toLong().coerceAtLeast(0L)
                val durMs = (playbackState.durationSec * 1000.0).toLong()
                    .takeIf { it > 0L } ?: currentVideo.durationMs.coerceAtLeast(0L)
                return MediaNotificationState(
                    active = true,
                    title = currentVideo.title,
                    isPlaying = !playbackState.isPaused && !playbackState.isCompleted,
                    hasPrevious = queue.hasPrevious,
                    hasNext = queue.hasNext,
                    isVaultVideo = isVaultItem,
                    positionMs = posMs,
                    durationMs = durMs,
                    speed = playbackState.speed,
                    videoUri = currentVideo.uri,
                    pauseOnUnplug = settings.pauseOnUnplug,
                    pauseOtherAudioApps = settings.pauseOtherAudioApps && !settings.musicPlayOverOtherMedia
                )
            }
            PlaybackServiceBridge.syncState(context = context, newState = buildNotificationState())
            while (!playbackState.isPaused && !playbackState.isCompleted) {
                delay(1500L)
                PlaybackServiceBridge.updateProgress(buildNotificationState())
            }
        } else if (KinoXPlaybackService.isRunning || PlaybackServiceBridge.state.value.active) {
            PlaybackServiceBridge.stop(context)
        }
    }

    val shouldAutoPip = !isVaultItem &&
        !isMinimized &&
        !audioOnly &&
        playbackState.isFileLoaded &&
        !playbackState.isPaused &&
        !playbackState.isCompleted &&
        settings.pipPermissionPromptHandled &&
        settings.pipAutoEnabled &&
        hasOsPipPermission(context)

    LaunchedEffect(
        shouldAutoPip,
        activeVideoWidth,
        activeVideoHeight,
        playbackState.isPaused,
        playbackState.isCompleted,
        queue.hasPrevious,
        queue.hasNext,
        isMinimized,
        isVaultItem,
        activity
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            if (isVaultItem || isMinimized) {
                PipHelper.disableAutoPipIfSupported(activity)
            } else {
                runCatching {
                    val params = PipHelper.buildPipParams(
                        context = context,
                        width = activeVideoWidth,
                        height = activeVideoHeight,
                        isPlaying = !playbackState.isPaused && !playbackState.isCompleted,
                        hasPrevious = queue.hasPrevious,
                        hasNext = queue.hasNext,
                        autoEnterEnabled = shouldAutoPip
                    )
                    activity.setPictureInPictureParams(params)
                }
            }
        }
    }

    LaunchedEffect(settings.sleepTimerDefault) {
        sleepAction = settings.sleepTimerDefault
    }

    // Keep AudioFocus synced with actual playback state (service owns focus when running)
    LaunchedEffect(
        shouldRunPlaybackService,
        playbackState.isPaused,
        playbackState.isCompleted,
        settings.pauseOtherAudioApps,
        settings.musicPlayOverOtherMedia
    ) {
        if (shouldRunPlaybackService || KinoXPlaybackService.isRunning) {
            abandonAudioFocus()
        } else if (!playbackState.isPaused &&
            !playbackState.isCompleted &&
            settings.pauseOtherAudioApps &&
            !settings.musicPlayOverOtherMedia
        ) {
            pausedByAudioFocus = false
            requestAudioFocus()
        } else if (!pausedByAudioFocus) {
            abandonAudioFocus()
        }
    }

    // Keep system bars 100% transparent (no grey/glassy contrast scrim behind 3-button nav bar)
    LaunchedEffect(osdVisible, isLocked, activeSheet, isInPipMode, isMinimized) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (isMinimized) {
            controller.show(WindowInsetsCompat.Type.systemBars())
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val lp = window.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            return@LaunchedEffect
        }
        if (settings.rememberBrightness &&
            settings.savedBrightness in 0.01f..1.0f &&
            window.attributes.screenBrightness < 0f
        ) {
            applyWindowBrightness(currentBrightness)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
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

    LaunchedEffect(playbackState.isPaused, settings.keepScreenOn, isMinimized) {
        val window = activity?.window ?: return@LaunchedEffect
        if (!isMinimized && settings.keepScreenOn && !playbackState.isPaused) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(currentVideo.uri) {
        mpvView.prepareMediaSwitch(currentVideo.uri)
        if (!settings.rememberAspectRatio) {
            mpvView.setAspectMode(AspectMode.FIT)
        }
        val startAtSec = when (settings.resumeMode) {
            ResumeMode.ALWAYS -> {
                if (shouldResumeFromPosition(currentVideo.lastPositionMs, currentVideo.durationMs)) {
                    currentVideo.lastPositionMs / 1000.0
                } else {
                    0.0
                }
            }
            ResumeMode.ASK, ResumeMode.NEVER -> 0.0
        }
        // Apply known orientation before loading media so switching Landscape <-> Portrait rotates directly once
        if (!isMinimized && !hasManualOrientationOverride && activity != null) {
            val targetLandscape: Boolean? = when (settings.orientationMode) {
                VideoOrientationMode.LANDSCAPE -> true
                VideoOrientationMode.PORTRAIT -> false
                VideoOrientationMode.VIDEO_AUTO -> {
                    if (currentVideo.width > 0 && currentVideo.height > 0) {
                        currentVideo.width > currentVideo.height
                    } else null
                }
                else -> null
            }
            if (targetLandscape != null && lastAppliedLandscape != targetLandscape) {
                isOrientationSwitching = true
                mpvView.setPaused(true)
                lastAppliedLandscape = targetLandscape
                isLandscapeForced = targetLandscape
                runCatching {
                    activity.requestedOrientation = if (targetLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    }
                }
                delay(130L)
            }
        }
        videoScale = 1f
        videoOffset = Offset.Zero
        mpvView.loadMedia(
            currentVideo.uri,
            startPositionSec = startAtSec,
            startDetachedAudio = isMinimized || audioOnly
        )
        if (keepOsdOnNextVideoChange) {
            keepOsdOnNextVideoChange = false
            osdVisible = true
            bumpInteraction()
        } else {
            osdVisible = false
        }
    }

    // Save a crisp playback frame into the persistent fallback thumbnail cache if missing
    LaunchedEffect(
        currentVideo.uri,
        playbackState.isFileLoaded,
        playbackState.activeMediaUri,
        playbackState.isPaused,
        isVaultItem,
        isMinimized,
        audioOnly,
        isInPipMode
    ) {
        if (isVaultItem || isMinimized || audioOnly || isInPipMode) return@LaunchedEffect
        if (!playbackState.isFileLoaded || playbackState.activeMediaUri != currentVideo.uri) return@LaunchedEffect
        if (playbackState.isPaused) return@LaunchedEffect
        val parsed = runCatching { Uri.parse(currentVideo.uri) }.getOrNull() ?: return@LaunchedEffect
        val scheme = parsed.scheme.orEmpty().lowercase()
        if (scheme != "content" && scheme != "file") return@LaunchedEffect
        val alreadyCached = withContext(Dispatchers.IO) {
            com.example.utils.VideoThumbCache.hasCached(context, parsed)
        }
        if (alreadyCached) return@LaunchedEffect
        delay(1800L)
        withContext(Dispatchers.IO) {
            val bmp = mpvView.captureFrame(360) ?: return@withContext
            try {
                if (!com.example.utils.VideoThumbCache.isMostlyDarkFrame(bmp)) {
                    com.example.utils.VideoThumbCache.saveCached(context, parsed, bmp, notifyUi = true)
                }
            } finally {
                runCatching { bmp.recycle() }
            }
        }
    }

    LaunchedEffect(
        isOrientationSwitching,
        playbackState.isFileLoaded,
        playbackState.activeMediaUri,
        playbackState.errorMessage,
        currentVideo.uri
    ) {
        if (!isOrientationSwitching) return@LaunchedEffect
        if ((playbackState.isFileLoaded && playbackState.activeMediaUri == currentVideo.uri) ||
            !playbackState.errorMessage.isNullOrBlank()
        ) {
            delay(60L)
            isOrientationSwitching = false
        } else {
            delay(420L)
            isOrientationSwitching = false
        }
    }

    LaunchedEffect(settings.resumeMode) {
        if (settings.resumeMode == ResumeMode.NEVER) {
            showStartOverPill = false
        }
    }

    // Auto-hide the 3-part Start Over floating pill (5s on Always Resume, 8s on Ask Every Time)
    LaunchedEffect(showStartOverPill, currentVideo.uri, settings.resumeMode) {
        if (showStartOverPill) {
            val timeoutMs = if (settings.resumeMode == ResumeMode.ASK) 8_000L else 5_000L
            delay(timeoutMs)
            showStartOverPill = false
        }
    }

    // Apply orientation based on user setting (default: match video's natural orientation)
    LaunchedEffect(
        currentVideo.uri,
        settings.orientationMode,
        playbackState.isFileLoaded,
        playbackState.activeMediaUri,
        playbackState.stats.width,
        playbackState.stats.height,
        hasManualOrientationOverride,
        isLandscapeForced,
        isMinimized
    ) {
        if (activity == null) return@LaunchedEffect
        if (isMinimized) {
            lastAppliedLandscape = null
            isOrientationSwitching = false
            return@LaunchedEffect
        }
        if (hasManualOrientationOverride) {
            if (lastAppliedLandscape != isLandscapeForced) {
                lastAppliedLandscape = isLandscapeForced
                runCatching {
                    activity.requestedOrientation = if (isLandscapeForced) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    }
                }
            }
            return@LaunchedEffect
        }
        when (settings.orientationMode) {
            VideoOrientationMode.AUTO -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            VideoOrientationMode.VIDEO_AUTO -> {
                val statsReady = playbackState.isFileLoaded && playbackState.activeMediaUri == currentVideo.uri
                val statsW = if (statsReady) playbackState.stats.width else 0
                val statsH = if (statsReady) playbackState.stats.height else 0
                val w = statsW.takeIf { it > 0 } ?: currentVideo.width
                val h = statsH.takeIf { it > 0 } ?: currentVideo.height
                if (w > 0 && h > 0) {
                    val shouldBeLandscape = w > h
                    if (lastAppliedLandscape != shouldBeLandscape) {
                        isOrientationSwitching = true
                        lastAppliedLandscape = shouldBeLandscape
                        isLandscapeForced = shouldBeLandscape
                        runCatching {
                            activity.requestedOrientation = if (shouldBeLandscape) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            }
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
        playbackState.isFileLoaded,
        playbackState.tracks.size
    ) {
        if (isVaultItem || !playbackState.isFileLoaded || playbackState.tracks.isEmpty()) return@LaunchedEffect
        if (appliedSavedTracksForUri || manualTrackOverrideForUri) return@LaunchedEffect
        val savedAudioId = onGetSavedAudioTrackId(currentVideo.uri)
        val audioReady = savedAudioId == null ||
            savedAudioId == -1 ||
            playbackState.tracks.any { it.type == "audio" && it.id == savedAudioId }
        if (savedAudioId != null && audioReady) {
            mpvView.selectAudioTrack(savedAudioId)
        }
        if (settings.showSubtitlesEnabled && !settings.preferredSubLang.equals("Off", ignoreCase = true)) {
            val savedSubId = onGetSavedSubtitleTrackId(currentVideo.uri)
            val subReady = savedSubId == null ||
                savedSubId == -1 ||
                playbackState.tracks.any { it.type == "sub" && it.id == savedSubId }
            if (savedSubId != null && subReady) {
                mpvView.selectSubtitleTrack(savedSubId)
            }
            if (audioReady && subReady) {
                appliedSavedTracksForUri = true
            }
        } else if (audioReady) {
            appliedSavedTracksForUri = true
        }
    }

    var autoLoadedSubForUri by remember(currentVideo.uri) { mutableStateOf(false) }
    LaunchedEffect(
        currentVideo.uri,
        playbackState.isFileLoaded,
        settings.showSubtitlesEnabled,
        settings.autoLoadSubtitles,
        settings.preferredSubLang
    ) {
        if (isVaultItem ||
            !settings.showSubtitlesEnabled ||
            settings.preferredSubLang.equals("Off", ignoreCase = true) ||
            !settings.autoLoadSubtitles ||
            !playbackState.isFileLoaded ||
            autoLoadedSubForUri
        ) {
            return@LaunchedEffect
        }
        if (manualTrackOverrideForUri || onGetSavedSubtitleTrackId(currentVideo.uri) == -1) {
            autoLoadedSubForUri = true
            return@LaunchedEffect
        }
        autoLoadedSubForUri = true
        if (mpvView.playbackState.value.tracks.any { it.type == "sub" && it.isExternal }) {
            return@LaunchedEffect
        }
        val videoUri = runCatching { Uri.parse(currentVideo.uri) }.getOrNull() ?: return@LaunchedEffect
        val subExtensions = setOf("srt", "ass", "ssa", "vtt", "sub")
        val langHints = when (settings.preferredSubLang.lowercase()) {
            "english" -> listOf(".en.", ".eng.", "english")
            "urdu" -> listOf(".ur.", ".urd.", "urdu")
            "hindi" -> listOf(".hi.", ".hin.", "hindi")
            "arabic" -> listOf(".ar.", ".ara.", "arabic")
            "spanish" -> listOf(".es.", ".spa.", "spanish")
            "french" -> listOf(".fr.", ".fre.", ".fra.", "french")
            else -> emptyList()
        }
        val bestSubUri = withContext(Dispatchers.IO) {
            val found = mutableListOf<Pair<String, Uri>>()
            when {
                videoUri.scheme.equals("file", ignoreCase = true) -> {
                    val videoFile = videoUri.path?.let(::File)
                    val parent = videoFile?.parentFile
                    if (videoFile != null && parent != null && parent.isDirectory) {
                        val baseName = videoFile.nameWithoutExtension
                        parent.listFiles()
                            ?.filter { file ->
                                file.isFile &&
                                    file.extension.lowercase() in subExtensions &&
                                    (file.nameWithoutExtension.equals(baseName, ignoreCase = true) ||
                                        file.nameWithoutExtension.startsWith("$baseName.", ignoreCase = true))
                            }
                            ?.forEach { found.add(it.name to Uri.fromFile(it)) }
                    }
                }
                currentVideo.folderUri?.startsWith("mediastore://") == true ||
                    videoUri.authority.equals(MediaStore.AUTHORITY, ignoreCase = true) -> {
                    val diskPath = runCatching {
                        context.contentResolver.query(
                            videoUri,
                            arrayOf(MediaStore.Video.Media.DATA),
                            null,
                            null,
                            null
                        )?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        }
                    }.getOrNull()
                    val videoFile = diskPath?.takeIf { it.isNotBlank() }?.let(::File)
                    val parent = videoFile?.parentFile
                    if (videoFile != null && parent != null && parent.isDirectory && parent.canRead()) {
                        val baseName = videoFile.nameWithoutExtension
                        parent.listFiles()
                            ?.filter { file ->
                                file.isFile &&
                                    file.extension.lowercase() in subExtensions &&
                                    (file.nameWithoutExtension.equals(baseName, ignoreCase = true) ||
                                        file.nameWithoutExtension.startsWith("$baseName.", ignoreCase = true))
                            }
                            ?.forEach { found.add(it.name to Uri.fromFile(it)) }
                    }
                }
                currentVideo.folderUri?.startsWith("content://") == true -> {
                    val folderDoc = runCatching {
                        DocumentFile.fromTreeUri(context, Uri.parse(currentVideo.folderUri))
                    }.getOrNull()
                    if (folderDoc != null && folderDoc.isDirectory) {
                        val docName = runCatching {
                            DocumentFile.fromSingleUri(context, videoUri)?.name
                        }.getOrNull()
                        val baseName = (docName ?: currentVideo.title).substringBeforeLast('.')
                        folderDoc.listFiles()
                            .filter { doc ->
                                val name = doc.name.orEmpty()
                                val ext = name.substringAfterLast('.', "").lowercase()
                                val stem = name.substringBeforeLast('.')
                                doc.isFile &&
                                    ext in subExtensions &&
                                    (stem.equals(baseName, ignoreCase = true) ||
                                        stem.startsWith("$baseName.", ignoreCase = true))
                            }
                            .forEach { found.add(it.name.orEmpty() to it.uri) }
                    }
                }
            }
            if (found.isEmpty()) null
            else {
                found.sortedWith(
                    compareByDescending<Pair<String, Uri>> { (name, _) ->
                        val lower = name.lowercase()
                        langHints.any { hint -> lower.contains(hint) }
                    }.thenBy { (name, _) -> name.length }
                ).first().second
            }
        }
        if (bestSubUri != null) {
            mpvView.addExternalSubtitle(bestSubUri)
        }
    }

    LaunchedEffect(settings.volumeBoostEnabled, settings.maxVolumeLimit, playbackState.mpvVolume) {
        val allowedMax = if (settings.volumeBoostEnabled) settings.maxVolumeLimit.coerceIn(100, 200) else 100
        if (playbackState.mpvVolume > allowedMax) {
            mpvView.setMpvVolume(allowedMax)
        }
    }

    LaunchedEffect(
        currentVideo.uri,
        playbackState.isPaused,
        playbackState.isBuffering,
        playbackState.isCompleted
    ) {
        var elapsedSinceProgress = 0L
        while (!playbackState.isPaused && !playbackState.isBuffering && !playbackState.isCompleted) {
            delay(2500L)
            saveCurrentProgress()
            elapsedSinceProgress += 2500L
            if (elapsedSinceProgress >= 5000L) {
                elapsedSinceProgress -= 5000L
                activeWatchSeconds += 5
                if (activeWatchSeconds >= 15) {
                    val secs = activeWatchSeconds
                    activeWatchSeconds = 0
                    if (!isVaultItem) latestOnLogWatchSeconds(secs)
                }
            }
        }
    }

    LaunchedEffect(playbackState.isCompleted) {
        if (!playbackState.isCompleted) return@LaunchedEffect
        if (sleepAtEndOfVideo) {
            sleepAtEndOfVideo = false
            mpvView.setPaused(true)
            if (sleepAction == SleepTimerAction.PAUSE_AND_CLOSE) closeFromSleepTimer()
            return@LaunchedEffect
        }
        if ((playbackState.loopMode == LoopMode.ALL || settings.autoPlayNextEnabled) && queue.hasNext) {
            keepOsdOnNextVideoChange = false
            osdVisible = false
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
            sleepTimerMinutes = null
            mpvView.setPaused(true)
            if (sleepAction == SleepTimerAction.PAUSE_AND_CLOSE) closeFromSleepTimer()
        } else {
            delay(60_000L)
            sleepTimerMinutes = mins - 1
        }
    }

    val isCustomizingHud = activeSheet == ActivePlayerSheet.CONTROLS_LAYOUT
    val isOsdShowing = !isLocked && !isInPipMode && !isLongPress2xActive && (
        isCustomizingHud || (osdVisible && activeSheet == ActivePlayerSheet.NONE)
    )
    val effectiveBottomLiftDp = if (isOsdShowing && bottomControlsHeightPx > 0) {
        with(density) { bottomControlsHeightPx.toDp() } + 10.dp
    } else {
        22.dp
    }

    BoxWithConstraints(
        modifier = if (isMinimized) {
            Modifier
                .size(1.dp)
                .graphicsLayer { alpha = 0f }
        } else {
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clipToBounds()
        }
    ) {
        val isLandscapeScreen = maxWidth >= maxHeight
        LaunchedEffect(mpvView, videoScale, videoOffset, isMinimized, isInPipMode) {
            if (isMinimized || isInPipMode) {
                mpvView.setVideoZoomAndPan(1f, 0f, 0f)
            } else {
                mpvView.setVideoZoomAndPan(videoScale, videoOffset.x, videoOffset.y)
            }
        }

        AndroidView(
            factory = { mpvView },
            modifier = Modifier.fillMaxSize()
        )

        if (!isMinimized) {
            val orientationVeilAlpha by animateFloatAsState(
                targetValue = if (isOrientationSwitching && !isInPipMode) 1f else 0f,
                animationSpec = tween(durationMillis = 110),
                label = "orient_transition_veil"
            )
            if (orientationVeilAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = orientationVeilAlpha))
                )
            }

        // Night mode warm amber tint overlay
        if (nightMode && !isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66190700))
            )
        }

        if (!isInPipMode && audioManager != null) {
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
                onBrightnessChange = ::applyWindowBrightness,
                onSaveBrightness = onSaveBrightness,
                onScaleOffsetChange = { scale, offset ->
                    videoScale = scale
                    videoOffset = offset
                },
                onHideControlsForDrag = {
                    osdVisible = false
                },
                onLongPress2xStart = {
                    val baseSpeed = settings.longPressFastSpeed.coerceIn(1.25f, 4.0f)
                    speedBeforeLongPress = mpvView.playbackState.value.speed
                    longPressActiveSpeed = baseSpeed
                    isLongPress2xActive = true
                    osdVisible = false
                    mpvView.setSpeed(baseSpeed)
                },
                onLongPressSpeedChange = { newSpeed ->
                    longPressActiveSpeed = newSpeed
                    mpvView.setSpeed(newSpeed)
                },
                onLongPress2xEnd = {
                    isLongPress2xActive = false
                    mpvView.setSpeed(speedBeforeLongPress)
                }
            )
        }

        // Custom SubtitleOverlay with Roboto + 0 stroke default, direct drag & pinch gestures,
        // and smart HUD lift clearance that returns cleanly to resting position when HUD hides.
        val hasAnySubTrack = playbackState.tracks.any { it.type == "sub" }
        val hasSelectedSubTrack = playbackState.tracks.any { it.type == "sub" && it.isSelected }
        val allowSubtitlesDisplay = manualSubEnabledOverride ?: (
            settings.showSubtitlesEnabled &&
                !settings.preferredSubLang.equals("Off", ignoreCase = true)
        )
        SubtitleOverlay(
            subtitleTextFlow = mpvView.subtitleText,
            settings = settings,
            hudVisible = isOsdShowing,
            bottomControlsHeightPx = bottomControlsHeightPx,
            isLocked = isLocked || isInPipMode,
            isInPipMode = isInPipMode,
            previewText = if (activeSheet == ActivePlayerSheet.SUBTITLE_STYLE) {
                "Sample subtitle preview"
            } else null,
            onSaveOffset = onSubOffsetChange,
            onSaveFontSize = onSubSizeChange,
            nativeRenderingActive = false,
            subtitlesEnabled = allowSubtitlesDisplay && (!hasAnySubTrack || hasSelectedSubTrack),
            modifier = Modifier.fillMaxSize()
        )

        if (playbackState.isBuffering && !isInPipMode) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(44.dp)
            )
        } else if (!playbackState.errorMessage.isNullOrBlank() && !isInPipMode) {
            val errorTitle = when (playbackState.errorKind) {
                PlaybackErrorKind.FILE_NOT_FOUND -> "Video Not Found"
                PlaybackErrorKind.CORRUPT_OR_UNSUPPORTED -> "Cannot Play Video"
                PlaybackErrorKind.PERMISSION_DENIED -> "Storage Access Denied"
                PlaybackErrorKind.VAULT_LOCKED -> "Private Vault Locked"
                PlaybackErrorKind.ENGINE_ERROR, PlaybackErrorKind.NONE -> "Playback Error"
            }
            val warningTint = when (playbackState.errorKind) {
                PlaybackErrorKind.CORRUPT_OR_UNSUPPORTED, PlaybackErrorKind.ENGINE_ERROR -> SignalCoral
                else -> Color(0xFFFFB020)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceCarbon.copy(alpha = 0.96f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 22.dp, vertical = 24.dp)
                        .testTag("player_error_panel"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(warningTint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Playback warning",
                            tint = warningTint,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = errorTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = InkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = playbackState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        ),
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (queue.hasNext) {
                        Button(
                            onClick = {
                                saveCurrentProgress(force = true)
                                onNextVideo()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = onAccentColor(accentColor)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("player_error_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.player_next_play),
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    val retryPlayback = {
                        mpvView.loadMedia(
                            currentVideo.uri,
                            startPositionSec = mpvView.positionSec.value.coerceAtLeast(0.0),
                            startDetachedAudio = isMinimized || audioOnly
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (queue.hasNext) {
                            OutlinedButton(
                                onClick = retryPlayback,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("player_error_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = InkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.player_retry), color = InkPrimary)
                            }
                        } else {
                            Button(
                                onClick = retryPlayback,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentColor,
                                    contentColor = onAccentColor(accentColor)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("player_error_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.player_retry), fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(
                            onClick = ::exitSafely,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("player_error_close_button")
                        ) {
                            Text(stringResource(R.string.dialog_close), color = InkSecondary)
                        }
                    }
                }
            }
        }

        val activeTransportOffsetX = if (isCustomizingHud) {
            draftHudLayout.transport.offsetXDp
        } else {
            settings.hudLayout.transport.offsetXDp
        }

        LongPress2xPill(
            visible = isLongPress2xActive && !isInPipMode,
            accentColor = accentColor,
            speed = longPressActiveSpeed,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(
                    WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Horizontal)
                )
                .windowInsetsPadding(
                    WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top)
                )
                .padding(top = 42.dp)
                .graphicsLayer {
                    translationX = with(density) { activeTransportOffsetX.dp.toPx() }
                }
        )

        if (!isInPipMode) {
            AbLoopTopBadge(
                abA = playbackState.abRepeatA,
                abB = playbackState.abRepeatB,
                accentColor = accentColor,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                    .padding(top = 92.dp)
            )

            GestureOverlayHost(
                hudState = hudState,
                durationSec = playbackState.durationSec,
                accentColor = accentColor,
                transportOffsetXDp = activeTransportOffsetX
            )
        }

        PlayerOsdOverlay(
            visible = isOsdShowing,
            isLocked = isLocked && !isInPipMode && activeSheet == ActivePlayerSheet.NONE,
            isKidsLock = isKidsLock,
            showUnlockButton = showUnlockButton,
            video = currentVideo,
            playbackState = playbackState,
            positionSecFlow = mpvView.positionSec,
            accentColor = accentColor,
            audioOnly = audioOnly,
            sleepTimerMinutes = sleepTimerMinutes,
            showRemainingTime = showRemainingTime,
            hasPrevious = queue.hasPrevious,
            hasNext = queue.hasNext,
            hudLayout = if (isCustomizingHud) draftHudLayout else settings.hudLayout,
            onBottomHeightChanged = { bottomControlsHeightPx = it },
            onBack = ::exitSafely,
            onOpenSheet = { sheet ->
                if (sheet == ActivePlayerSheet.MEDIA_INFO) mpvView.refreshTelemetry()
                activeSheet = sheet
                bumpInteraction()
            },
            onScreenshot = ::saveScreenshotToGallery,
            onToggleMute = {
                val muted = mpvView.toggleMute()
                hudState.showBadge(if (muted) "Muted" else "Unmuted")
                bumpInteraction()
            },
            onRotate = {
                val nextLandscape = if (hasManualOrientationOverride) !isLandscapeForced else !isLandscapeScreen
                hasManualOrientationOverride = true
                isLandscapeForced = nextLandscape
                lastAppliedLandscape = nextLandscape
                activity?.requestedOrientation = if (nextLandscape) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                }
                bumpInteraction()
            },
            onToggleAudioOnly = {
                toggleAudioOnlyMode(closeSheet = false)
            },
            onEnterPip = ::enterPipMode,
            onToggleRemainingTime = { showRemainingTime = !showRemainingTime },
            onSeekPreview = { targetSec ->
                mpvView.seekPreview(targetSec)
                bumpInteraction()
            },
            onSeekCommit = { targetSec ->
                mpvView.seekTo(targetSec)
                bumpInteraction()
            },
            onLockScreen = { kids ->
                isLocked = true
                isKidsLock = kids
                showUnlockButton = true
                osdVisible = false
                if (kids) hudState.showBadge("Kids Lock · Hold to unlock")
                bumpInteraction()
            },
            onUnlockScreen = {
                isLocked = false
                isKidsLock = false
                showUnlockButton = false
                osdVisible = true
                bumpInteraction()
            },
            onKidsLockHint = {
                hudState.showBadge("Hold to unlock")
                bumpInteraction()
            },
            onPrevious = {
                keepOsdOnNextVideoChange = true
                saveCurrentProgress(force = true)
                onPreviousVideo()
                bumpInteraction()
            },
            onTogglePlayPause = {
                mpvView.togglePlayPause()
                bumpInteraction()
            },
            onNext = {
                keepOsdOnNextVideoChange = true
                saveCurrentProgress(force = true)
                onNextVideo()
                bumpInteraction()
            },
            onCycleAspect = {
                val nextMode = mpvView.cycleAspectMode()
                if (settings.rememberAspectRatio) {
                    onAspectModeChange(nextMode)
                }
                videoScale = 1f
                videoOffset = Offset.Zero
                hudState.showBadge("Aspect: ${nextMode.label}")
                bumpInteraction()
            }
        )

        // Floating 3-part Start Over / Resume pill (lifts automatically above bottom controls & supports live HUD customization)
        val activeHudLayout = if (isCustomizingHud) draftHudLayout else settings.hudLayout
        val startOverT = activeHudLayout.startOver
        val isResumePrompt = settings.resumeMode == ResumeMode.ASK
        val effectiveStartOverTranslationXDp = if (isLandscapeScreen) {
            startOverT.offsetXDp
        } else {
            startOverT.offsetXDp.coerceIn(-2f, 6f)
        }
        val portraitToolShiftDp = (activeHudLayout.toolRow.offsetYDp * 0.72f).coerceIn(-24f, 26f)
        val effectiveStartOverTranslationYDp = when {
            !isOsdShowing -> minOf(startOverT.offsetYDp, 6f)
            isLandscapeScreen -> startOverT.offsetYDp
            else -> (portraitToolShiftDp - 6f).coerceIn(-16f, 22f)
        }
        val showStartOverNow = !isLocked && !isInPipMode && (
            (showStartOverPill && activeSheet == ActivePlayerSheet.NONE) || isCustomizingHud
        )
        StartOverFloatingPill(
            visible = showStartOverNow,
            savedTimeLabel = formatDurationMs(
                if (currentVideo.lastPositionMs >= 2_000L) currentVideo.lastPositionMs else 83_000L
            ),
            accentColor = accentColor,
            isResumePrompt = isResumePrompt,
            onStartOver = {
                if (isCustomizingHud) return@StartOverFloatingPill
                if (isResumePrompt) {
                    mpvView.seekTo((currentVideo.lastPositionMs / 1000.0).coerceAtLeast(0.0))
                } else {
                    mpvView.seekTo(0.0)
                }
                showStartOverPill = false
                bumpInteraction()
            },
            onOpenResumeSettings = {
                if (isCustomizingHud) return@StartOverFloatingPill
                showStartOverPill = false
                activeSheet = ActivePlayerSheet.RESUME_MODE
                bumpInteraction()
            },
            onDismiss = {
                if (!isCustomizingHud) showStartOverPill = false
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(
                    WindowInsets.displayCutout.union(WindowInsets.navigationBarsIgnoringVisibility)
                        .only(
                            if (isOsdShowing) WindowInsetsSides.Start
                            else WindowInsetsSides.Start + WindowInsetsSides.Bottom
                        )
                )
                .padding(start = 14.dp, bottom = effectiveBottomLiftDp)
                .graphicsLayer {
                    scaleX = startOverT.scale
                    scaleY = startOverT.scale
                    translationX = with(density) { effectiveStartOverTranslationXDp.dp.toPx() }
                    translationY = with(density) { effectiveStartOverTranslationYDp.dp.toPx() }
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
                }
        )

        PlayerSheetHost(
            activeSheet = activeSheet,
            video = currentVideo,
            playbackState = playbackState,
            positionSecFlow = mpvView.positionSec,
            currentPosMs = (mpvView.positionSec.value * 1000.0).toLong(),
            settings = settings,
            accentColor = accentColor,
            isVaultItem = isVaultItem,
            nightMode = nightMode,
            mirrorFlip = mirrorFlip,
            videoRotationDeg = videoRotationDeg,
            audioOnly = audioOnly,
            videoScale = videoScale,
            softwareFallback = softwareFallback,
            fastLavcDecode = fastLavcDecode,
            eqEnabled = eqEnabled,
            eqPreampDb = eqPreampDb,
            eqBandsDb = eqBandsDb,
            loudnessNorm = loudnessNorm,
            picBrightness = picBrightness,
            picContrast = picContrast,
            picSaturation = picSaturation,
            picGamma = picGamma,
            picSharpness = picSharpness,
            deinterlaceMode = deinterlaceMode,
            sleepTimerMinutesRemaining = sleepTimerMinutes,
            sleepAtEndOfVideo = sleepAtEndOfVideo,
            sleepAction = sleepAction,
            bookmarks = bookmarks,
            playlists = playlists,
            onDismiss = {
                if (activeSheet == ActivePlayerSheet.PICTURE_ROTATE) {
                    picBrightness = settings.picBrightness
                    picContrast = settings.picContrast
                    picSaturation = settings.picSaturation
                    picGamma = settings.picGamma
                    picSharpness = settings.picSharpness
                    mpvView.setPictureFilters(
                        settings.picBrightness,
                        settings.picContrast,
                        settings.picSaturation,
                        settings.picGamma,
                        settings.picSharpness
                    )
                }
                activeSheet = ActivePlayerSheet.NONE
                bumpInteraction()
            },
            onOpenSheet = { sheet ->
                if (sheet == ActivePlayerSheet.MEDIA_INFO) mpvView.refreshTelemetry()
                if (sheet == ActivePlayerSheet.CONTROLS_LAYOUT) draftHudLayout = settings.hudLayout
                activeSheet = sheet
                bumpInteraction()
            },
            onDecoderChange = { mode ->
                mpvView.setDecoderMode(mode)
                hudState.showBadge("Decoder: ${mode.label}")
            },
            onSoftwareFallbackChange = {
                softwareFallback = it
                mpvView.setSoftwareFallback(it)
                onSaveSoftwareFallback(it)
            },
            onFastLavcChange = {
                fastLavcDecode = it
                mpvView.setFastLavcDecode(it)
                onSaveFastLavcDecode(it)
            },
            onSpeedChange = { mpvView.setSpeed(it) },
            onPitchCorrectionToggle = {
                mpvView.setPitchCorrection(it)
                onPitchCorrectionChange(it)
            },
            onSelectAudioTrack = { id ->
                manualTrackOverrideForUri = true
                mpvView.selectAudioTrack(id)
                if (!isVaultItem) onSaveAudioTrackId(currentVideo.uri, id)
            },
            onAddExternalAudio = {
                onSuppressNextAutoLock()
                runCatching { audioPicker.launch(arrayOf("audio/*")) }
                    .onFailure { hudState.showBadge("File picker unavailable") }
            },
            onAudioDelayChange = { mpvView.setAudioDelay(it) },
            onMpvVolumeChange = { mpvView.setMpvVolume(it) },
            onEqEnabledChange = {
                eqEnabled = it
                mpvView.setAudioFilters(it, eqPreampDb, eqBandsDb, loudnessNorm)
                onSaveEqSettings(it, eqPreampDb, eqBandsDb)
            },
            onLoudnessNormChange = {
                loudnessNorm = it
                mpvView.setAudioFilters(eqEnabled, eqPreampDb, eqBandsDb, it)
                onSaveLoudnessNormalization(it)
            },
            onEqPreampChange = {
                eqPreampDb = it
                mpvView.setAudioFilters(eqEnabled, it, eqBandsDb, loudnessNorm)
                onSaveEqSettings(eqEnabled, it, eqBandsDb)
            },
            onEqBandChange = { idx, gain ->
                val updated = eqBandsDb.toMutableList().also { list ->
                    if (idx in list.indices) list[idx] = gain
                }
                eqBandsDb = updated
                mpvView.setAudioFilters(eqEnabled, eqPreampDb, updated, loudnessNorm)
                onSaveEqSettings(eqEnabled, eqPreampDb, updated)
            },
            onEqPresetApply = { preamp, bands, isReset ->
                eqPreampDb = preamp
                eqBandsDb = bands
                if (isReset) {
                    eqEnabled = false
                    mpvView.setMpvVolume(100)
                } else if (preamp != 0f || bands.any { abs(it) >= 0.1f }) {
                    eqEnabled = true
                }
                mpvView.setAudioFilters(eqEnabled, preamp, bands, loudnessNorm)
                onSaveEqSettings(eqEnabled, preamp, bands)
            },
            onSelectSubtitleTrack = { id ->
                manualTrackOverrideForUri = true
                manualSubEnabledOverride = id != -1
                mpvView.selectSubtitleTrack(id)
                if (!isVaultItem) onSaveSubtitleTrackId(currentVideo.uri, id)
            },
            onAddExternalSubtitle = {
                onSuppressNextAutoLock()
                runCatching { subtitlePicker.launch(arrayOf("*/*")) }
                    .onFailure { hudState.showBadge("File picker unavailable") }
            },
            onSubDelayChange = { mpvView.setSubtitleDelay(it) },
            onSubSpeedChange = { mpvView.setSubtitleSpeedPercent(it) },
            onSubFontChange = onSubFontChange,
            onSubSizeChange = onSubSizeChange,
            onSubColorChange = onSubColorChange,
            onSubBoxOpacityChange = onSubBoxOpacityChange,
            onSubOutlineChange = onSubOutlineChange,
            onSubMarginChange = onSubMarginChange,
            onSubLiftGapChange = onSubLiftGapChange,
            onSubBoldChange = onSubBoldChange,
            onSubShadowChange = onSubShadowChange,
            onResetSubPosition = onResetSubPosition,
            onAspectChange = {
                mpvView.setAspectMode(it)
                if (settings.rememberAspectRatio) {
                    onAspectModeChange(it)
                }
                videoScale = 1f
                videoOffset = Offset.Zero
            },
            onZoomChange = { videoScale = it.coerceIn(0.5f, 4.0f) },
            onResetAspectZoom = {
                videoScale = 1f
                videoOffset = Offset.Zero
                mpvView.setVideoZoomAndPan(1f, 0f, 0f)
            },
            onSelectRotation = { videoRotationDeg = it },
            onToggleMirror = { mirrorFlip = it },
            onToggleNightMode = {
                nightMode = it
                onSaveNightMode(it)
            },
            onPicValuesChange = { b, c, s, g, sh ->
                picBrightness = b
                picContrast = c
                picSaturation = s
                picGamma = g
                picSharpness = sh
                mpvView.setPictureFilters(b, c, s, g, sh)
            },
            onCycleDeinterlace = {
                val next = when (deinterlaceMode) {
                    "no" -> "auto"
                    "auto" -> "yes"
                    else -> "no"
                }
                deinterlaceMode = next
                mpvView.setDeinterlace(next)
                onSaveDeinterlaceMode(next)
            },
            onApplyPictureFilters = {
                mpvView.setPictureFilters(
                    brightness = picBrightness,
                    contrast = picContrast,
                    saturation = picSaturation,
                    gamma = picGamma,
                    sharpness = picSharpness
                )
                onSavePictureFilters(picBrightness, picContrast, picSaturation, picGamma, picSharpness)
                hudState.showBadge("Filters applied")
            },
            onResetPicture = {
                videoScale = 1f
                videoOffset = Offset.Zero
                mpvView.setVideoZoomAndPan(1f, 0f, 0f)
                videoRotationDeg = 0
                mirrorFlip = false
                nightMode = false
                picBrightness = 0
                picContrast = 0
                picSaturation = 0
                picGamma = 0
                picSharpness = 0
                deinterlaceMode = "no"
                mpvView.setVideoRotate(0)
                mpvView.setHorizontalFlip(false)
                mpvView.setPictureFilters(0, 0, 0, 0, 0)
                mpvView.setDeinterlace("no")
                onSaveNightMode(false)
                onSaveDeinterlaceMode("no")
                onSavePictureFilters(0, 0, 0, 0, 0)
            },
            onToggleAudioOnly = {
                toggleAudioOnlyMode(closeSheet = true)
            },
            onSelectSleepAction = { sleepAction = it },
            onSelectSleepMinutes = { mins ->
                sleepAtEndOfVideo = false
                sleepTimerMinutes = mins
            },
            onSelectSleepEndOfVideo = {
                sleepTimerMinutes = null
                val next = !sleepAtEndOfVideo
                sleepAtEndOfVideo = next
                if (next && playbackState.loopMode == LoopMode.ONE) {
                    mpvView.setLoopMode(LoopMode.OFF)
                    hudState.showBadge("Loop disabled for Sleep Timer")
                }
            },
            onSetAbA = { mpvView.setABRepeatA() },
            onSetAbB = { mpvView.setABRepeatB() },
            onClearABRepeat = { mpvView.clearABRepeat() },
            onAddBookmark = {
                val posMs = (mpvView.positionSec.value * 1000.0).toLong()
                onAddBookmark(posMs)
            },
            onSeekToBookmark = { posMs ->
                mpvView.seekTo(posMs / 1000.0)
            },
            onDeleteBookmark = onDeleteBookmark,
            onResumeModeChange = onResumeModeChange,
            onToggleFavorite = onToggleFavorite,
            onAddVideoToPlaylist = onAddVideoToPlaylist,
            onCreatePlaylistWithVideo = onCreatePlaylistWithVideo,
            onShareVideo = ::shareCurrentVideo,
            onOpenSettings = {
                saveCurrentProgress(force = true)
                if (settings.rememberBrightness) onSaveBrightness(currentBrightness)
                onOpenSettings()
            }
        )

        if (isCustomizingHud && !isInPipMode) {
            PlayerControlsCustomizerOverlay(
                draftLayout = draftHudLayout,
                accentColor = accentColor,
                onDraftChange = { draftHudLayout = it },
                onSave = { layout ->
                    onSaveHudLayout(layout)
                    activeSheet = ActivePlayerSheet.NONE
                    hudState.showBadge("Controls layout saved")
                    bumpInteraction()
                },
                onCancel = {
                    draftHudLayout = settings.hudLayout
                    activeSheet = ActivePlayerSheet.NONE
                    bumpInteraction()
                }
            )
        }
        }

        if (showPipPermissionDialog) {
            val palette = NexaTheme.colors
            AlertDialog(
                onDismissRequest = { showPipPermissionDialog = false },
                containerColor = palette.surfaceElevated,
                title = {
                    Text(
                        text = "Allow Picture-in-Picture?",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                },
                text = {
                    Text(
                        text = "KinoX can float playing videos in a compact window and automatically enter Picture-in-Picture when you press Home.",
                        fontFamily = InterFamily,
                        fontSize = 13.5.sp,
                        color = palette.inkSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showPipPermissionDialog = false
                            onPipPermissionChoice(true)
                            if (hasOsPipPermission(context)) {
                                launchOsPipNow()
                            } else {
                                onSuppressNextAutoLock()
                                val pipSettingsIntent = Intent(
                                    "android.settings.PICTURE_IN_PICTURE_SETTINGS",
                                    Uri.parse("package:${context.packageName}")
                                )
                                val appDetailsIntent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                runCatching { context.startActivity(pipSettingsIntent) }
                                    .onFailure {
                                        runCatching { context.startActivity(appDetailsIntent) }
                                            .onFailure { hudState.showBadge("Open device Settings to enable PiP") }
                                    }
                            }
                        },
                        modifier = Modifier.testTag("pip_permission_allow_button")
                    ) {
                        Text(
                            text = "Allow",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showPipPermissionDialog = false
                            onPipPermissionChoice(false)
                            hudState.showBadge("Picture-in-Picture off · Enable in Settings")
                        },
                        modifier = Modifier.testTag("pip_permission_deny_button")
                    ) {
                        Text(
                            text = "Deny",
                            fontFamily = InterFamily,
                            color = palette.inkSecondary
                        )
                    }
                }
            )
        }
    }
}

@SuppressLint("InlinedApi")
internal fun hasOsPipPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return true
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
            Process.myUid(),
            context.packageName
        )
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
            Process.myUid(),
            context.packageName
        )
    }
    return mode == AppOpsManager.MODE_ALLOWED || mode == AppOpsManager.MODE_DEFAULT
}

/**
 * Isolated gesture overlay reader:
 * - Brightness & Volume display a single compact top-center pill just below the Title row.
 * - Double-tap seek displays left/right side pills 42.dp from edges.
 * - Seek drag, zoom, and status badges appear cleanly centered.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoxScope.GestureOverlayHost(
    hudState: GestureHudState,
    durationSec: Double,
    accentColor: Color,
    transportOffsetXDp: Float = 0f
) {
    val type = hudState.type
    val tick = hudState.eventTick
    val density = LocalDensity.current

    LaunchedEffect(tick, type) {
        if (type == GestureHudType.DOUBLE_TAP_REW ||
            type == GestureHudType.DOUBLE_TAP_FWD ||
            type == GestureHudType.ZOOM ||
            type == GestureHudType.DECODER
        ) {
            delay(900L)
            hudState.clear()
        } else if (type == GestureHudType.VOLUME && tick > 0L) {
            delay(1200L)
            hudState.clear()
        }
    }

    val topPillModifier = Modifier
        .align(Alignment.TopCenter)
        .windowInsetsPadding(
            WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal)
        )
        .windowInsetsPadding(
            WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Top)
        )
        .padding(top = 42.dp)
        .graphicsLayer {
            translationX = with(density) { transportOffsetXDp.dp.toPx() }
        }

    when (type) {
        GestureHudType.NONE -> Unit
        GestureHudType.BRIGHTNESS -> {
            TopVolumeBrightnessPill(
                isBrightness = true,
                percentValue = hudState.intValue,
                accentColor = accentColor,
                modifier = topPillModifier
            )
        }
        GestureHudType.VOLUME -> {
            TopVolumeBrightnessPill(
                isBrightness = false,
                percentValue = hudState.intValue,
                accentColor = accentColor,
                modifier = topPillModifier
            )
        }
        GestureHudType.DOUBLE_TAP_REW -> {
            DoubleTapSidePill(
                isForward = false,
                seconds = hudState.intValue,
                accentColor = accentColor,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.union(WindowInsets.navigationBarsIgnoringVisibility)
                            .only(WindowInsetsSides.Start)
                    )
                    .padding(start = 42.dp)
            )
        }
        GestureHudType.DOUBLE_TAP_FWD -> {
            DoubleTapSidePill(
                isForward = true,
                seconds = hudState.intValue,
                accentColor = accentColor,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.union(WindowInsets.navigationBarsIgnoringVisibility)
                            .only(WindowInsetsSides.End)
                    )
                    .padding(end = 42.dp)
            )
        }
        else -> {
            CenterGestureHud(
                hudType = type,
                intValue = hudState.intValue,
                seekTargetSec = hudState.seekTargetSec,
                seekDeltaSec = hudState.seekDeltaSec,
                durationSec = durationSec,
                badgeText = hudState.badgeText,
                accentColor = accentColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

private fun shouldResumeFromPosition(positionMs: Long, durationMs: Long): Boolean {
    if (positionMs < 2_000L) return false
    if (durationMs <= 0L) return true
    val endCutoffMs = (durationMs - 3_000L).coerceAtLeast((durationMs * 0.92).toLong())
    return positionMs < endCutoffMs
}

private fun saveBitmapToMediaStore(context: Context, bitmap: Bitmap, title: String): Boolean {
    return runCatching {
        val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(36).ifBlank { "frame" }
        val fileName = "KinoX_${safeName}_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/KinoX")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        } ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        true
    }.getOrDefault(false)
}

private fun isVaultPlaybackUri(context: Context, uriString: String): Boolean =
    VaultContentProvider.isVaultUri(uriString, context.packageName)

private fun resolveSafeShareUri(context: Context, uriString: String): Uri? =
    ShareUriHelper.resolveSafeShareUri(context, uriString)
