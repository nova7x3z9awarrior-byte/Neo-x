package com.example

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import com.example.data.vault.VaultAuthResult
import com.example.ui.screens.player.hasOsPipPermission
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.data.vault.BiometricHelper
import com.example.data.vault.VaultContentProvider
import com.example.player.PipHelper
import com.example.player.PlaybackServiceBridge
import com.example.player.VideoOrientationMode
import com.example.ui.KinoXViewModel
import com.example.ui.PendingDeletePrompt
import com.example.ui.components.AllFilesAccessDialog
import com.example.ui.components.LocalNexaBottomSheetHost
import com.example.ui.components.NexaBottomSheetHostOverlay
import com.example.ui.components.rememberNexaBottomSheetHostState
import com.example.ui.screens.MeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.library.LibraryScreen
import com.example.ui.screens.player.PlayerScreen
import com.example.ui.screens.vault.PrivateVaultScreen
import com.example.ui.theme.InterFamily
import com.example.ui.theme.KinoXTheme
import com.example.ui.theme.NexaMeNavIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.NexaVideoNavIcon
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.onAccentColor
import com.example.ui.theme.resolveIsDark
import com.example.music.MusicFullPlayerOverlay
import com.example.music.MusicHostScreen
import com.example.music.data.LibraryTab
import com.example.music.ui.MusicPlayerViewModel
import com.example.music.ui.screens.MiniPlayerDock
import com.example.music.ui.theme.MusicSpeedTheme
import com.example.utils.VideoThumbnailFetcher
import com.example.utils.VideoThumbCache
import com.example.utils.formatLockoutSeconds
import java.io.File

private object KinoXRoutes {
    const val HOME = "home"
    const val MUSIC = "music"
    const val ME = "me"
    const val VAULT = "vault"
    const val SETTINGS = "settings"
    const val MUSIC_SETTINGS = "music_settings"
}

class MainActivity : FragmentActivity() {

    private val viewModel: KinoXViewModel by viewModels()
    private val musicViewModel: MusicPlayerViewModel by viewModels()
    private var showingCrashRecovery = false
    private var appUnlocked by mutableStateOf(false)
    private var pipDismissCheckPending = false
    private var volumeKeyHandler: ((isUp: Boolean) -> Unit)? = null
    private var activeVideoImageLoader: ImageLoader? = null
    private var pendingOpenAudioUri by mutableStateOf<Uri?>(null)
    private var pendingOpenMusicTab by mutableStateOf(false)

    private fun showCrashRecovery(report: String) {
        showingCrashRecovery = true
        setContent {
            com.example.ui.CrashRecoveryScreen(
                report = report,
                onCopy = {
                    runCatching {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("KinoX Error", report))
                        android.widget.Toast.makeText(
                            this,
                            getString(R.string.crash_recovery_copied),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onRetry = {
                    KinoXApp.clearLastCrash(this)
                    showingCrashRecovery = false
                    recreate()
                }
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KinoXApp.installCrashRecorder(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.Transparent.toArgb(), Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.auto(Color.Transparent.toArgb(), Color.Transparent.toArgb())
        )
        val lastCrash = KinoXApp.readLastCrash(this)
        if (lastCrash != null) {
            showCrashRecovery(lastCrash)
            return
        }
        try {
            handleIncomingIntent(intent)
            runCatching { com.example.player.KinoXMpvView.prewarmAssets(applicationContext) }
            setContent {
            val context = LocalContext.current
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val isSettingsLoaded by viewModel.isSettingsLoaded.collectAsStateWithLifecycle()
            val accentColor = settings.accentPreset.color
            val isDark = resolveIsDark(settings.themeMode)
            val playbackQueue by viewModel.playbackQueue.collectAsStateWithLifecycle()
            val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()
            val activeBookmarks by viewModel.activeVideoBookmarks.collectAsStateWithLifecycle()
            val playlists by viewModel.playlists.collectAsStateWithLifecycle()
            var pendingOpenSettings by remember { mutableStateOf(false) }
            var isBottomBarVisible by remember { mutableStateOf(true) }
            var isMusicFullPlayerExpanded by remember { mutableStateOf(false) }
            var musicEverOpened by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(settings.showMusicTab) {
                if (settings.showMusicTab) {
                    musicEverOpened = true
                } else if (musicEverOpened) {
                    musicViewModel.stopPlaybackCompletely()
                }
            }
            val musicState = if (musicEverOpened) {
                musicViewModel.uiState.collectAsStateWithLifecycle().value
            } else {
                null
            }
            LaunchedEffect(settings.musicSpeedChangerEnabled, musicEverOpened) {
                if (musicEverOpened) {
                    musicViewModel.setSpeedChangerEnabled(settings.musicSpeedChangerEnabled)
                }
            }
            LaunchedEffect(isSettingsLoaded, settings.musicPlayOverOtherMedia, musicEverOpened) {
                if (isSettingsLoaded) {
                    if (musicEverOpened) {
                        musicViewModel.setIgnoreAudioFocus(settings.musicPlayOverOtherMedia)
                    } else {
                        com.example.music.audio.DspEngineController.updateIgnoreAudioFocus(
                            settings.musicPlayOverOtherMedia
                        )
                    }
                }
            }
            var prevMusicPlaying by remember { mutableStateOf(false) }
            var pausedVideoByMusic by remember { mutableStateOf(false) }
            LaunchedEffect(musicState?.isPlaying, playbackQueue != null, settings.musicPlayOverOtherMedia, isSettingsLoaded) {
                if (settings.musicPlayOverOtherMedia) {
                    pausedVideoByMusic = false
                    prevMusicPlaying = musicState?.isPlaying == true
                    return@LaunchedEffect
                }
                val nowPlaying = musicState?.isPlaying == true
                if (playbackQueue == null) {
                    pausedVideoByMusic = false
                } else if (nowPlaying && !prevMusicPlaying) {
                    pausedVideoByMusic = true
                } else if (!nowPlaying && prevMusicPlaying) {
                    pausedVideoByMusic = false
                }
                prevMusicPlaying = nowPlaying
            }
            LaunchedEffect(playbackQueue != null, musicState?.isPlaying, settings.musicPlayOverOtherMedia, isSettingsLoaded) {
                if (isSettingsLoaded && !settings.musicPlayOverOtherMedia &&
                    playbackQueue != null && musicEverOpened && musicState?.isPlaying == true && !pausedVideoByMusic
                ) {
                    musicViewModel.pausePlayback()
                }
            }

            val appLockLockoutRemainingMs by viewModel.appLockLockoutRemainingMs.collectAsStateWithLifecycle()
            val isPlayerActivelyPlaying by viewModel.isPlayerActivelyPlaying.collectAsStateWithLifecycle()
            LaunchedEffect(isPlayerActivelyPlaying, settings.musicPlayOverOtherMedia, isSettingsLoaded) {
                if (isSettingsLoaded && !settings.musicPlayOverOtherMedia &&
                    isPlayerActivelyPlaying && musicEverOpened && musicViewModel.uiState.value.isPlaying
                ) {
                    pausedVideoByMusic = false
                    musicViewModel.pausePlayback()
                }
            }
            val isPlayerAudioOnly by viewModel.isPlayerAudioOnly.collectAsStateWithLifecycle()
            val activeVideoDimensions by viewModel.activeVideoDimensions.collectAsStateWithLifecycle()
            val activePlayerError by viewModel.activePlayerError.collectAsStateWithLifecycle()

            var appLockError by remember { mutableStateOf<String?>(null) }
            var startedCount by remember { mutableIntStateOf(0) }
            var suppressNextAutoLock by remember { mutableStateOf(false) }
            var biometricAvailable by remember {
                mutableStateOf(BiometricHelper.canUseBiometricWeak(context))
            }
            var deviceCredentialAvailable by remember {
                mutableStateOf(BiometricHelper.canUseDeviceCredential(context))
            }

            val latestIsVaultPlaying by rememberUpdatedState(
                VaultContentProvider.isVaultUri(playbackQueue?.currentVideo?.uri, packageName)
            )
            val latestIsInPip by rememberUpdatedState(isInPipMode)
            val latestAppLockEnabled by rememberUpdatedState(settings.appLockEnabled)

            LaunchedEffect(viewModel) {
                viewModel.uiMessage.collect { message ->
                    android.widget.Toast.makeText(this@MainActivity, message, android.widget.Toast.LENGTH_SHORT).show()
                }
            }

            // Handle Scoped Storage pending-delete dialog for Move-to-Vault and Permanent Delete
            val pendingDeletePrompt by viewModel.pendingDeletePrompt.collectAsStateWithLifecycle()
            var activeDeleteRequest by remember { mutableStateOf<PendingDeletePrompt?>(null) }

            val deleteSenderLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartIntentSenderForResult()
            ) { result ->
                val req = activeDeleteRequest
                activeDeleteRequest = null
                when (req) {
                    is PendingDeletePrompt.VaultMove -> {
                        if (result.resultCode == Activity.RESULT_OK) {
                            viewModel.confirmPendingVaultMove(req)
                        } else {
                            viewModel.rollbackPendingVaultMove(req)
                        }
                    }
                    is PendingDeletePrompt.PermanentDelete -> {
                        if (result.resultCode == Activity.RESULT_OK) {
                            viewModel.confirmPendingPermanentDelete(req)
                        } else {
                            viewModel.cancelPendingPermanentDelete()
                        }
                    }
                    is PendingDeletePrompt.RenameVideo -> {
                        if (result.resultCode == Activity.RESULT_OK) {
                            viewModel.confirmPendingVideoRename(req)
                        } else {
                            viewModel.cancelPendingVideoRename()
                        }
                    }
                    null -> Unit
                }
            }

            LaunchedEffect(pendingDeletePrompt) {
                val req = pendingDeletePrompt ?: return@LaunchedEffect
                activeDeleteRequest = req
                suppressNextAutoLock = true
                runCatching {
                    deleteSenderLauncher.launch(IntentSenderRequest.Builder(req.intentSender).build())
                }.onFailure {
                    activeDeleteRequest = null
                    when (req) {
                        is PendingDeletePrompt.VaultMove -> viewModel.rollbackPendingVaultMove(req)
                        is PendingDeletePrompt.PermanentDelete -> viewModel.cancelPendingPermanentDelete()
                        is PendingDeletePrompt.RenameVideo -> viewModel.cancelPendingVideoRename()
                    }
                }
            }

            // Track foreground/background & screen-off auto-relock
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> {
                            startedCount++
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            pipDismissCheckPending = false
                            suppressNextAutoLock = false
                            biometricAvailable = BiometricHelper.canUseBiometricWeak(context)
                            deviceCredentialAvailable = BiometricHelper.canUseDeviceCredential(context)
                        }
                        Lifecycle.Event.ON_STOP -> {
                            startedCount = (startedCount - 1).coerceAtLeast(0)
                            if (pipDismissCheckPending) {
                                handlePipDismissedCleanup()
                            } else {
                                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                                val screenOff = pm?.isInteractive == false
                                if (!latestIsInPip && !this@MainActivity.isInPictureInPictureMode &&
                                    (screenOff || (!suppressNextAutoLock && startedCount == 0))
                                ) {
                                    suppressNextAutoLock = false
                                    viewModel.lockVault()
                                    if (latestIsVaultPlaying) {
                                        viewModel.closePlayer()
                                    }
                                    if (latestAppLockEnabled) {
                                        appUnlocked = false
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            // Lock immediately on screen off even if MainActivity is already in ON_STOP (e.g. during a file picker or delete dialog)
            DisposableEffect(context) {
                val screenOffReceiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                            suppressNextAutoLock = false
                            viewModel.lockVault()
                            if (latestIsVaultPlaying) {
                                viewModel.closePlayer()
                            }
                            if (latestAppLockEnabled) {
                                appUnlocked = false
                            }
                        }
                    }
                }
                ContextCompat.registerReceiver(
                    context,
                    screenOffReceiver,
                    IntentFilter(Intent.ACTION_SCREEN_OFF),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                onDispose { runCatching { context.unregisterReceiver(screenOffReceiver) } }
            }

            val needsAppGate = settings.appLockEnabled && !appUnlocked

            LaunchedEffect(
                playbackQueue,
                playbackQueue?.isBackgroundMinimized,
                latestIsVaultPlaying,
                needsAppGate,
                isPlayerActivelyPlaying,
                isPlayerAudioOnly,
                settings.pipPermissionPromptHandled,
                settings.pipAutoEnabled
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val canAutoPip = playbackQueue != null &&
                        playbackQueue?.isBackgroundMinimized == false &&
                        !latestIsVaultPlaying &&
                        !needsAppGate &&
                        isPlayerActivelyPlaying &&
                        !isPlayerAudioOnly &&
                        settings.pipPermissionPromptHandled &&
                        settings.pipAutoEnabled &&
                        hasOsPipPermission(context)
                    if (!canAutoPip) {
                        PipHelper.disableAutoPipIfSupported(this@MainActivity)
                    }
                }
            }

            LaunchedEffect(needsAppGate, biometricAvailable, appLockLockoutRemainingMs) {
                if (needsAppGate) {
                    viewModel.refreshAppLockLockout()
                    if (biometricAvailable && appLockLockoutRemainingMs <= 0L) {
                        BiometricHelper.promptBiometric(
                            activity = this@MainActivity,
                            title = "Unlock KinoX",
                            subtitle = "Confirm biometric to continue",
                            negativeButtonText = "Use PIN",
                            onSuccess = {
                                appUnlocked = true
                                appLockError = null
                            },
                            onCancelOrError = { err -> appLockError = err }
                        )
                    }
                }
            }

            val sharedVideoImageLoader = remember(context) {
                ImageLoader.Builder(context.applicationContext)
                    .components {
                        add(VideoThumbnailFetcher.Factory(context.applicationContext))
                        add(VideoFrameDecoder.Factory())
                    }
                    .allowHardware(false)
                    .memoryCache {
                        MemoryCache.Builder(context.applicationContext)
                            .maxSizePercent(0.15)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(context.applicationContext.cacheDir.resolve("video_thumbs"))
                            .maxSizeBytes(60L * 1024L * 1024L)
                            .build()
                    }
                    .build()
            }
            SideEffect {
                activeVideoImageLoader = sharedVideoImageLoader
            }

            KinoXTheme(themeMode = settings.themeMode, accentColor = accentColor) {
                val palette = NexaTheme.colors
                // Apply Light/Dark system bars for outer app & Music player; keep dark inside video PlayerScreen
                SideEffect {
                    val isPlayerFullscreen = playbackQueue != null && playbackQueue?.isBackgroundMinimized == false
                    val useDarkBars = isPlayerFullscreen || isDark
                    val barBg = if (isPlayerFullscreen) ObsidianBg else palette.bgPlain
                    window.setBackgroundDrawable(ColorDrawable(barBg.toArgb()))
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
                    val controller = WindowInsetsControllerCompat(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !useDarkBars
                    controller.isAppearanceLightNavigationBars = !useDarkBars
                }

                val bottomSheetHostState = rememberNexaBottomSheetHostState()
                CompositionLocalProvider(LocalNexaBottomSheetHost provides bottomSheetHostState) {
                Box(modifier = Modifier.fillMaxSize().background(palette.bgPlain)) {
                    val hasBackgroundMiniBar = playbackQueue != null && playbackQueue?.isBackgroundMinimized == true
                    val isPlayerFullscreenNow = playbackQueue != null && playbackQueue?.isBackgroundMinimized == false
                    MainShell(
                        viewModel = viewModel,
                        musicViewModelProvider = { musicViewModel },
                        accentColor = accentColor,
                        sharedVideoImageLoader = sharedVideoImageLoader,
                        openSettingsTrigger = pendingOpenSettings,
                        onSettingsTriggerConsumed = { pendingOpenSettings = false },
                        onSuppressNextAutoLock = { suppressNextAutoLock = true },
                        onBottomBarVisibilityChange = { isBottomBarVisible = it },
                        isMusicFullPlayerExpanded = isMusicFullPlayerExpanded,
                        onMusicFullPlayerExpandedChange = { isMusicFullPlayerExpanded = it },
                        pendingOpenAudioUri = pendingOpenAudioUri,
                        onAudioUriConsumed = { pendingOpenAudioUri = null },
                        pendingOpenMusicTab = pendingOpenMusicTab,
                        onMusicTabShortcutConsumed = { pendingOpenMusicTab = false },
                        onEnsureMusicInitialized = { musicEverOpened = true },
                        allowDoubleBackExit = !needsAppGate && !isPlayerFullscreenNow && !isMusicFullPlayerExpanded && bottomSheetHostState.entries.isEmpty(),
                        hasBackgroundMiniBar = hasBackgroundMiniBar
                    )

                    // Fullscreen libmpv PlayerScreen synced to active theme accentColor
                    val activeQueue = playbackQueue
                    val isPlayingNonVaultInBackground = activeQueue != null &&
                        !latestIsVaultPlaying &&
                        (activeQueue.isBackgroundMinimized || isPlayerAudioOnly || settings.backgroundAudio)
                    val pausePlayerForAppLock = needsAppGate && !isPlayingNonVaultInBackground
                    if (activeQueue != null) {
                        PlayerScreen(
                            queue = activeQueue,
                            settings = settings,
                            accentColor = accentColor,
                            isInPipMode = isInPipMode,
                            pausedByAppLock = pausePlayerForAppLock || (pausedVideoByMusic && !settings.musicPlayOverOtherMedia),
                            bookmarks = activeBookmarks,
                            playlists = playlists,
                            onNextVideo = { viewModel.playNextInQueue() },
                            onPreviousVideo = { viewModel.playPreviousInQueue() },
                            onSaveProgress = viewModel::saveVideoProgress,
                            onSaveBrightness = viewModel::saveBrightness,
                            onPitchCorrectionChange = viewModel::updatePitchCorrection,
                            onResumeModeChange = viewModel::updateResumeMode,
                            onAspectModeChange = viewModel::updateAspectMode,
                            onToggleFavorite = {
                                activeQueue.currentVideo?.let { viewModel.toggleFavorite(it) }
                            },
                            onAddVideoToPlaylist = viewModel::addVideoToPlaylist,
                            onCreatePlaylistWithVideo = { name, uri ->
                                viewModel.createPlaylist(name, uri)
                            },
                            onAddBookmark = { posMs ->
                                activeQueue.currentVideo?.let {
                                    viewModel.addBookmark(it.uri, posMs)
                                }
                            },
                            onDeleteBookmark = viewModel::deleteBookmark,
                            onSubFontChange = viewModel::updateSubtitleFont,
                            onSubSizeChange = viewModel::updateSubtitleSize,
                            onSubColorChange = viewModel::updateSubtitleColor,
                            onSubBoxOpacityChange = viewModel::updateSubtitleBoxOpacity,
                            onSubOutlineChange = viewModel::updateSubtitleOutlineDp,
                            onSubMarginChange = viewModel::updateSubtitleBottomMarginDp,
                            onSubLiftGapChange = viewModel::updateSubtitleHudLiftGapDp,
                            onSubBoldChange = viewModel::updateSubtitleBold,
                            onSubShadowChange = viewModel::updateSubtitleDropShadow,
                            onSubOffsetChange = viewModel::updateSubtitleOffset,
                            onResetSubPosition = viewModel::resetSubtitlePosition,
                            onLogWatchMinutes = viewModel::logWatchMinutes,
                            onLogWatchSeconds = viewModel::logWatchSeconds,
                            onSaveEqSettings = viewModel::updateEqSettings,
                            onSaveLoudnessNormalization = viewModel::updateLoudnessNormalization,
                            onSaveNightMode = viewModel::updateNightMode,
                            onSaveDeinterlaceMode = viewModel::updateDeinterlaceMode,
                            onSavePictureFilters = viewModel::updatePictureFilters,
                            onSaveAudioTrackId = viewModel::saveAudioTrackId,
                            onGetSavedAudioTrackId = viewModel::getSavedAudioTrackId,
                            onSaveSubtitleTrackId = viewModel::saveSubtitleTrackId,
                            onGetSavedSubtitleTrackId = viewModel::getSavedSubtitleTrackId,
                            onSaveSoftwareFallback = viewModel::updateSoftwareFallback,
                            onSaveFastLavcDecode = viewModel::updateFastLavcDecode,
                            isMinimized = activeQueue.isBackgroundMinimized,
                            onSaveHudLayout = viewModel::updateHudLayout,
                            onPipPermissionChoice = viewModel::markPipPermissionPromptHandled,
                            onPlaybackStatusChange = viewModel::updateLivePlayerStatus,
                            onSuppressNextAutoLock = { suppressNextAutoLock = true },
                            onRegisterVolumeKeyHandler = { handler -> volumeKeyHandler = handler },
                            onOpenSettings = {
                                viewModel.closePlayer()
                                pendingOpenSettings = true
                            },
                            onMinimizeToBackground = { viewModel.minimizePlayerToBackground() },
                            onExitPlayer = { viewModel.closePlayer() }
                        )
                    }

                    // Compact mini bar when user pressed Back with Background Play armed
                    if (activeQueue != null && activeQueue.isBackgroundMinimized) {
                        val bgVideo = activeQueue.currentVideo
                        if (bgVideo != null) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(
                                        start = 12.dp,
                                        end = 12.dp,
                                        top = 8.dp,
                                        bottom = if (isBottomBarVisible) 68.dp else 12.dp
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surfaceElevated)
                                    .clickable {
                                        val effectiveVideo = bgVideo.copy(
                                            width = bgVideo.width.takeIf { it > 0 } ?: activeVideoDimensions.first,
                                            height = bgVideo.height.takeIf { it > 0 } ?: activeVideoDimensions.second
                                        )
                                        applyInitialVideoOrientation(this@MainActivity, effectiveVideo, settings)
                                        viewModel.restorePlayerFromBackground()
                                    }
                                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("background_audio_mini_bar"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val hasMiniBarError = !activePlayerError.isNullOrBlank()
                                Icon(
                                    imageVector = if (hasMiniBarError) Icons.Rounded.WarningAmber else Icons.Rounded.Headphones,
                                    contentDescription = if (hasMiniBarError) "Playback error" else "Playing in background",
                                    tint = if (hasMiniBarError) Color(0xFFFFB020) else accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bgVideo.title,
                                        fontFamily = InterFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (hasMiniBarError) "Playback error · Tap to open" else "Playing in background · Tap to open",
                                        fontFamily = InterFamily,
                                        fontSize = 11.sp,
                                        color = if (hasMiniBarError) Color(0xFFFFB020) else palette.inkSecondary,
                                        maxLines = 1
                                    )
                                }
                                IconButton(onClick = { viewModel.closePlayer() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Stop background playback",
                                        tint = palette.inkSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    NexaBottomSheetHostOverlay(
                        state = bottomSheetHostState,
                        visible = !isPlayerFullscreenNow && !needsAppGate
                    )

                    if (needsAppGate) {
                        AppLockGateOverlay(
                            accentColor = accentColor,
                            errorMessage = appLockError,
                            biometricAvailable = biometricAvailable,
                            hasPinFallback = settings.hasAppLockPin || settings.hasVaultPin,
                            deviceCredentialAvailable = deviceCredentialAvailable,
                            lockoutRemainingMs = appLockLockoutRemainingMs,
                            onRefreshLockout = viewModel::refreshAppLockLockout,
                            onVerifyPin = { pin, cb ->
                                viewModel.verifyAppLockPin(pin) { res ->
                                    when (res) {
                                        is VaultAuthResult.Success -> {
                                            appUnlocked = true
                                            appLockError = null
                                            cb(null)
                                        }
                                        is VaultAuthResult.LockedOut -> {
                                            val msg = "Too many attempts. Try again in ${formatLockoutSeconds(res.remainingSeconds)}."
                                            appLockError = msg
                                            cb(msg)
                                        }
                                        is VaultAuthResult.InvalidPin -> {
                                            val msg = "Incorrect PIN (${res.attemptsRemaining} attempts left)."
                                            appLockError = msg
                                            cb(msg)
                                        }
                                        is VaultAuthResult.KeystoreError -> {
                                            val msg = "Unable to verify PIN."
                                            appLockError = msg
                                            cb(msg)
                                        }
                                    }
                                }
                            },
                            onBiometricUnlockClick = {
                                appLockError = null
                                BiometricHelper.promptBiometric(
                                    activity = this@MainActivity,
                                    title = "Unlock KinoX",
                                    subtitle = "Confirm biometric to continue",
                                    negativeButtonText = "Use PIN",
                                    onSuccess = {
                                        appUnlocked = true
                                        appLockError = null
                                    },
                                    onCancelOrError = { err -> appLockError = err }
                                )
                            },
                            onDeviceCredentialUnlockClick = {
                                appLockError = null
                                BiometricHelper.promptDeviceCredential(
                                    activity = this@MainActivity,
                                    title = "Unlock KinoX",
                                    subtitle = "Confirm your device passcode to continue",
                                    onSuccess = {
                                        appUnlocked = true
                                        appLockError = null
                                    },
                                    onCancelOrError = { err -> appLockError = err }
                                )
                            },
                            onEmergencyUnlock = {
                                appUnlocked = true
                                appLockError = null
                                viewModel.updateAppLockEnabled(false)
                            }
                        )
                    }
                }
                }
            }
        }
        } catch (t: Throwable) {
            KinoXApp.recordCrash(this, t)
            showCrashRecovery(KinoXApp.readLastCrash(this) ?: t.stackTraceToString())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (showingCrashRecovery) return
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (showingCrashRecovery) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            !isInPictureInPictureMode
        ) {
            val q = viewModel.playbackQueue.value ?: return
            val uri = q.currentVideo?.uri.orEmpty()
            val isVault = VaultContentProvider.isVaultUri(uri, packageName)
            val settings = viewModel.settings.value
            val needsGate = settings.appLockEnabled && !appUnlocked
            if (!q.isBackgroundMinimized &&
                !isVault &&
                !needsGate &&
                viewModel.isPlayerActivelyPlaying.value &&
                !viewModel.isPlayerAudioOnly.value &&
                settings.pipPermissionPromptHandled &&
                settings.pipAutoEnabled &&
                hasOsPipPermission(this)
            ) {
                val (rawW, rawH) = viewModel.activeVideoDimensions.value
                runCatching {
                    val params = PipHelper.buildPipParams(
                        context = this,
                        width = rawW,
                        height = rawH,
                        isPlaying = true,
                        hasPrevious = q.hasPrevious,
                        hasNext = q.hasNext,
                        autoEnterEnabled = true
                    )
                    enterPictureInPictureMode(params)
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (showingCrashRecovery) return
        viewModel.setPipMode(isInPictureInPictureMode)
        if (isInPictureInPictureMode) {
            pipDismissCheckPending = false
        } else {
            if (lifecycle.currentState == Lifecycle.State.CREATED) {
                handlePipDismissedCleanup()
            } else {
                pipDismissCheckPending = true
            }
        }
    }

    private fun handlePipDismissedCleanup() {
        pipDismissCheckPending = false
        viewModel.closePlayer()
        PlaybackServiceBridge.stop(this)
        viewModel.lockVault()
        if (viewModel.settings.value.appLockEnabled) {
            appUnlocked = false
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handler = volumeKeyHandler
        if (handler != null && (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                handler(event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        com.example.music.ui.components.TrackArtworkLoader.trimMemory(level)
        VideoThumbCache.trimMemory(level)
        @Suppress("DEPRECATION")
        if (level >= TRIM_MEMORY_RUNNING_MODERATE || level >= TRIM_MEMORY_BACKGROUND) {
            runCatching { activeVideoImageLoader?.memoryCache?.clear() }
                .onFailure { err -> Log.w("MainActivity", "Failed to trim video image cache", err) }
        }
    }

    private fun isAudioIntentUri(intent: Intent, dataUri: Uri): Boolean {
        val intentMime = intent.type?.lowercase().orEmpty()
        val resolvedMime = runCatching { contentResolver.getType(dataUri)?.lowercase().orEmpty() }
            .getOrDefault("")
        val mime = intentMime.ifBlank { resolvedMime }
        if (mime.startsWith("audio/") || mime in AUDIO_EXTRA_MIME_TYPES) {
            return true
        }
        val path = (dataUri.lastPathSegment ?: dataUri.path).orEmpty().lowercase()
        return AUDIO_EXTENSIONS.any { ext -> path.endsWith(ext) }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        runCatching {
            if (intent?.action == ACTION_OPEN_MUSIC_SHORTCUT) {
                pendingOpenMusicTab = true
                return
            }
            if (intent?.action == Intent.ACTION_VIEW) {
                val dataUri = intent.data ?: return
                val scheme = dataUri.scheme?.lowercase().orEmpty()
                if (scheme !in ALLOWED_EXTERNAL_SCHEMES) return
                // Never let external intents point at our own internal Vault ContentProvider
                if (VaultContentProvider.isVaultUri(dataUri, packageName)) return
                if (scheme == "file") {
                    val rawPath = dataUri.path ?: return
                    val canonical = File(rawPath).canonicalPath
                    val appDataDir = File(applicationInfo.dataDir).canonicalPath
                    if (canonical.startsWith(appDataDir + File.separator)) {
                        return
                    }
                }
                if (isAudioIntentUri(intent, dataUri)) {
                    pendingOpenAudioUri = dataUri
                } else {
                    viewModel.openExternalUri(dataUri)
                }
            }
        }.onFailure { err ->
            Log.w("MainActivity", "Failed to handle incoming intent", err)
        }
    }

    companion object {
        const val ACTION_OPEN_MUSIC_SHORTCUT = "com.example.action.OPEN_MUSIC"
        private val ALLOWED_EXTERNAL_SCHEMES = setOf("https", "rtsp", "rtmp", "content", "file")
        private val AUDIO_EXTRA_MIME_TYPES = setOf(
            "application/ogg",
            "application/flac",
            "application/x-flac"
        )
        private val AUDIO_EXTENSIONS = setOf(
            ".mp3", ".m4a", ".aac", ".wav", ".flac", ".ogg", ".opus", ".wma", ".mka", ".aiff", ".alac"
        )
    }
}

@Composable
private fun AppLockGateOverlay(
    accentColor: Color,
    errorMessage: String?,
    biometricAvailable: Boolean,
    hasPinFallback: Boolean,
    deviceCredentialAvailable: Boolean,
    lockoutRemainingMs: Long,
    onRefreshLockout: () -> Unit,
    onVerifyPin: (String, (String?) -> Unit) -> Unit,
    onBiometricUnlockClick: () -> Unit,
    onDeviceCredentialUnlockClick: () -> Unit,
    onEmergencyUnlock: () -> Unit = {}
) {
    val palette = NexaTheme.colors
    var showPinEntry by remember(biometricAvailable, hasPinFallback) {
        mutableStateOf(!biometricAvailable && hasPinFallback)
    }
    var pinInput by remember { mutableStateOf("") }
    var localPinError by remember { mutableStateOf<String?>(null) }
    val lockoutSec = ((lockoutRemainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
    val isLockedOut = lockoutSec > 0

    LaunchedEffect(lockoutRemainingMs) {
        if (lockoutRemainingMs > 0L) {
            delay(1000L)
            onRefreshLockout()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgPlain)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "App locked",
                tint = accentColor,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "KinoX is Locked",
            fontFamily = InterFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = palette.inkPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        val lockoutLabel = formatLockoutSeconds(lockoutSec)
        val currentLocalPinError = localPinError
        val statusText = when {
            isLockedOut -> "Too many failed attempts. Try again in $lockoutLabel."
            !currentLocalPinError.isNullOrBlank() -> currentLocalPinError
            !errorMessage.isNullOrBlank() -> errorMessage
            showPinEntry -> "Enter your 4-digit App Lock PIN"
            biometricAvailable -> "Verify biometric to unlock your library"
            deviceCredentialAvailable -> "Verify device passcode to unlock your library"
            else -> "No PIN or screen lock is currently configured on this device."
        }
        Text(
            text = statusText,
            fontFamily = InterFamily,
            fontSize = 13.5.sp,
            color = if (isLockedOut || !localPinError.isNullOrBlank() || !errorMessage.isNullOrBlank()) {
                palette.danger
            } else {
                palette.inkSecondary
            }
        )
        Spacer(modifier = Modifier.height(24.dp))

        if (showPinEntry && hasPinFallback) {
            OutlinedTextField(
                value = pinInput,
                onValueChange = {
                    if (it.length <= 4 && it.all(Char::isDigit)) {
                        pinInput = it
                        localPinError = null
                    }
                },
                enabled = !isLockedOut,
                label = { Text("4-digit App Lock PIN", fontFamily = InterFamily) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = palette.borderPopover,
                    focusedTextColor = palette.inkPrimary,
                    unfocusedTextColor = palette.inkPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_lock_pin_input")
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isLockedOut) palette.pillBg else accentColor)
                    .clickable(enabled = !isLockedOut) {
                        if (pinInput.length != 4) {
                            localPinError = "Enter a 4-digit PIN."
                        } else {
                            onVerifyPin(pinInput) { err ->
                                if (err != null) {
                                    localPinError = err
                                    pinInput = ""
                                }
                            }
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 13.dp)
                    .testTag("app_lock_pin_submit"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                val onAccent = onAccentColor(accentColor)
                Icon(
                    Icons.Rounded.Password,
                    contentDescription = null,
                    tint = if (isLockedOut) palette.inkSecondary else onAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isLockedOut) "Locked ($lockoutLabel)" else "Unlock with PIN",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (isLockedOut) palette.inkSecondary else onAccent
                )
            }
            if (biometricAvailable) {
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = {
                        showPinEntry = false
                        onBiometricUnlockClick()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("app_lock_switch_bio")
                ) {
                    Text(
                        text = "Use Biometric Instead",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                }
            }
        } else {
            if (biometricAvailable) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor)
                        .clickable(onClick = onBiometricUnlockClick)
                        .padding(horizontal = 24.dp, vertical = 13.dp)
                        .testTag("app_lock_unlock_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val onAccent = onAccentColor(accentColor)
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = onAccent, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Unlock with Biometric",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = onAccent
                    )
                }
                if (hasPinFallback) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(
                        onClick = { showPinEntry = true },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("app_lock_use_pin_button")
                    ) {
                        Text(
                            text = "Unlock with PIN",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }
            } else if (deviceCredentialAvailable) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor)
                        .clickable(onClick = onDeviceCredentialUnlockClick)
                        .padding(horizontal = 24.dp, vertical = 13.dp)
                        .testTag("app_lock_credential_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val onAccent = onAccentColor(accentColor)
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = onAccent, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Unlock with Device Passcode",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = onAccent
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor)
                        .clickable(onClick = onEmergencyUnlock)
                        .padding(horizontal = 24.dp, vertical = 13.dp)
                        .testTag("app_lock_emergency_unlock_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val onAccent = onAccentColor(accentColor)
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = onAccent, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Continue & Disable Lock",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = onAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    viewModel: KinoXViewModel,
    musicViewModelProvider: () -> MusicPlayerViewModel,
    accentColor: Color,
    sharedVideoImageLoader: ImageLoader,
    openSettingsTrigger: Boolean,
    onSettingsTriggerConsumed: () -> Unit,
    onSuppressNextAutoLock: () -> Unit,
    onBottomBarVisibilityChange: (Boolean) -> Unit = {},
    isMusicFullPlayerExpanded: Boolean = false,
    onMusicFullPlayerExpandedChange: (Boolean) -> Unit = {},
    pendingOpenAudioUri: Uri? = null,
    onAudioUriConsumed: () -> Unit = {},
    pendingOpenMusicTab: Boolean = false,
    onMusicTabShortcutConsumed: () -> Unit = {},
    onEnsureMusicInitialized: () -> Unit = {},
    allowDoubleBackExit: Boolean = true,
    hasBackgroundMiniBar: Boolean = false
) {
    val palette = NexaTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: KinoXRoutes.HOME

    LaunchedEffect(openSettingsTrigger) {
        if (openSettingsTrigger) {
            navController.navigate(KinoXRoutes.SETTINGS) { launchSingleTop = true }
            onSettingsTriggerConsumed()
        }
    }

    var hasRequestedStorageRuntimeOnce by rememberSaveable { mutableStateOf(false) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hasPartialMediaAccess by viewModel.hasPartialMediaAccess.collectAsStateWithLifecycle()

    var lastLaunchWasMediaOnlyPrompt by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val granted = hasAllFilesAccessPermission(context)
        val partial = hasPartialVisualAccessOnly(context)
        viewModel.setMediaPermissionGranted(granted, partialOnly = partial, forceScan = lastLaunchWasMediaOnlyPrompt && granted)
        lastLaunchWasMediaOnlyPrompt = false
        if (granted) {
            viewModel.silentScanIfNeeded()
        }
        if (settings.showMusicTab) {
            val hasAudio = granted || ContextCompat.checkSelfPermission(
                context,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.READ_MEDIA_AUDIO
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }
            ) == PackageManager.PERMISSION_GRANTED
            if (hasAudio) {
                musicViewModelProvider().onPermissionStatusUpdated(true)
            }
        }
    }

    val openAppPermissionSettings: () -> Unit = {
        onSuppressNextAutoLock()
        val appDetails = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        runCatching { context.startActivity(appDetails) }
    }

    val openAllFilesAccessSettings: () -> Unit = {
        onSuppressNextAutoLock()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            val fallbackIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            runCatching { context.startActivity(appIntent) }
                .onFailure {
                    runCatching { context.startActivity(fallbackIntent) }
                }
        } else if ((settings.storagePermissionRequestedOnce || hasRequestedStorageRuntimeOnce) &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_EXTERNAL_STORAGE)
        ) {
            openAppPermissionSettings()
        } else {
            viewModel.markStoragePermissionRequestedOnce()
            hasRequestedStorageRuntimeOnce = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    val openMediaOnlyPermissionPrompt: (() -> Unit)? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        {
            onSuppressNextAutoLock()
            lastLaunchWasMediaOnlyPrompt = true
            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                arrayOf(
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                )
            } else {
                arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
            }
            permissionLauncher.launch(perms)
        }
    } else null

    var showAllFilesDialog by rememberSaveable { mutableStateOf(false) }
    var promptedAllFilesOnLaunch by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val granted = hasAllFilesAccessPermission(context)
        val partial = hasPartialVisualAccessOnly(context)
        viewModel.setMediaPermissionGranted(granted, partialOnly = partial)
        if (!granted && !promptedAllFilesOnLaunch) {
            promptedAllFilesOnLaunch = true
            showAllFilesDialog = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = hasAllFilesAccessPermission(context)
                val partial = hasPartialVisualAccessOnly(context)
                viewModel.setMediaPermissionGranted(granted, partialOnly = partial)
                if (granted) {
                    showAllFilesDialog = false
                    viewModel.silentScanIfNeeded()
                }
                if (settings.showMusicTab) {
                    val hasAudio = granted || ContextCompat.checkSelfPermission(
                        context,
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Manifest.permission.READ_MEDIA_AUDIO
                        } else {
                            Manifest.permission.READ_EXTERNAL_STORAGE
                        }
                    ) == PackageManager.PERMISSION_GRANTED
                    musicViewModelProvider().onPermissionStatusUpdated(hasAudio)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val selectedFolder by viewModel.selectedFolder.collectAsStateWithLifecycle()
    val selectedPlaylist by viewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val activeQuickFilter by viewModel.activeQuickFilter.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val folderSizesBytes by viewModel.folderSizesBytes.collectAsStateWithLifecycle()
    val newVideoCountsByFolder by viewModel.newVideoCountsByFolder.collectAsStateWithLifecycle()
    val rawVideos by viewModel.rawVideos.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val folderVideos by viewModel.folderVideos.collectAsStateWithLifecycle()
    val recentlyPlayedVideos by viewModel.recentlyPlayedVideos.collectAsStateWithLifecycle()
    val recentlyAddedVideos by viewModel.recentlyAddedVideos.collectAsStateWithLifecycle()
    val favoriteVideos by viewModel.favoriteVideos.collectAsStateWithLifecycle()
    val continueVideos by viewModel.continueVideos.collectAsStateWithLifecycle()
    val lastPlayedVideo by viewModel.lastPlayedVideo.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val selectedPlaylistVideos by viewModel.selectedPlaylistVideos.collectAsStateWithLifecycle()
    val vaultVideos by viewModel.vaultVideos.collectAsStateWithLifecycle()
    val vaultSearchQuery by viewModel.vaultSearchQuery.collectAsStateWithLifecycle()
    val vaultLockoutRemainingMs by viewModel.vaultLockoutRemainingMs.collectAsStateWithLifecycle()
    val isVaultLocked by viewModel.isVaultLocked.collectAsStateWithLifecycle()
    val isDecoyVault by viewModel.isDecoyVault.collectAsStateWithLifecycle()
    val isVaultBusy by viewModel.isVaultBusy.collectAsStateWithLifecycle()
    val vaultError by viewModel.vaultError.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val isInitialScanPending by viewModel.isInitialScanPending.collectAsStateWithLifecycle()
    val hasMediaPermission by viewModel.hasMediaPermission.collectAsStateWithLifecycle()

    val musicBarVm = remember(settings.showMusicTab) {
        if (settings.showMusicTab) musicViewModelProvider() else null
    }
    val musicBarState = musicBarVm?.uiState?.collectAsStateWithLifecycle()?.value
    val dailyMusicMinutesFlow = remember(context, settings.showMeMusicListeningTime) {
        if (settings.showMeMusicListeningTime) {
            com.example.music.data.AppSettingsRepository.getInstance(context).dailyMusicMinutesFlow
        } else {
            kotlinx.coroutines.flow.flowOf(emptyMap())
        }
    }
    val dailyMusicMinutes by dailyMusicMinutesFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val scope = rememberCoroutineScope()
    val fullPlayerExpansion = remember { Animatable(if (isMusicFullPlayerExpanded) 1f else 0f) }
    val smoothExpandEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val smoothCollapseEasing = remember { CubicBezierEasing(0.4f, 0f, 0.2f, 1f) }

    fun openMusicFullPlayer() {
        onMusicFullPlayerExpandedChange(true)
        scope.launch {
            fullPlayerExpansion.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = smoothExpandEasing)
            )
        }
    }

    fun closeMusicFullPlayer() {
        onMusicFullPlayerExpandedChange(false)
        scope.launch {
            fullPlayerExpansion.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 250, easing = smoothCollapseEasing)
            )
        }
    }

    LaunchedEffect(pendingOpenAudioUri) {
        val uri = pendingOpenAudioUri ?: return@LaunchedEffect
        onEnsureMusicInitialized()
        val vm = musicViewModelProvider()
        vm.openExternalAudioUri(uri)
        navController.navigate(KinoXRoutes.MUSIC) { launchSingleTop = true }
        openMusicFullPlayer()
        onAudioUriConsumed()
    }

    LaunchedEffect(pendingOpenMusicTab) {
        if (pendingOpenMusicTab) {
            onEnsureMusicInitialized()
            if (!settings.showMusicTab) {
                viewModel.updateShowMusicTab(true)
            }
            viewModel.closePlayer()
            closeMusicFullPlayer()
            navController.navigate(KinoXRoutes.MUSIC) {
                popUpTo(KinoXRoutes.HOME) { inclusive = false }
                launchSingleTop = true
            }
            onMusicTabShortcutConsumed()
        }
    }

    LaunchedEffect(settings.showMusicTab, currentRoute) {
        if (!settings.showMusicTab && currentRoute == KinoXRoutes.MUSIC) {
            closeMusicFullPlayer()
            navController.navigate(KinoXRoutes.HOME) {
                popUpTo(KinoXRoutes.HOME) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val isMusicDrilledDown = musicBarState != null && (
        (musicBarState.activeTab == LibraryTab.PLAYLISTS && musicBarState.selectedPlaylistId != null) ||
        ((musicBarState.activeTab == LibraryTab.ALBUMS ||
            musicBarState.activeTab == LibraryTab.ARTISTS ||
            musicBarState.activeTab == LibraryTab.OTHER) && musicBarState.selectedGroupFilter != null)
    )

    val showBottomBar = (currentRoute == KinoXRoutes.HOME && selectedFolder == null && selectedPlaylist == null) ||
        (currentRoute == KinoXRoutes.MUSIC && !isMusicDrilledDown) ||
        currentRoute == KinoXRoutes.ME

    val isMusicPlayingNow = musicBarState?.isPlaying == true && musicBarState.currentTrack != null
    var allowMiniPlayerOutsideMusic by rememberSaveable { mutableStateOf(false) }
    var lastRouteForMiniPlayer by rememberSaveable { mutableStateOf(currentRoute) }
    LaunchedEffect(currentRoute, isMusicPlayingNow, musicBarState?.currentTrack, settings.showMusicTab) {
        if (!settings.showMusicTab || musicBarState?.currentTrack == null) {
            allowMiniPlayerOutsideMusic = false
        } else if (isMusicPlayingNow) {
            allowMiniPlayerOutsideMusic = true
        } else if (currentRoute != KinoXRoutes.MUSIC && lastRouteForMiniPlayer == KinoXRoutes.MUSIC) {
            // Left Music tab while paused: do not carry mini player to Home/Me/Settings
            allowMiniPlayerOutsideMusic = false
        }
        lastRouteForMiniPlayer = currentRoute
    }

    val showPersistentMiniPlayer = settings.showMusicTab &&
        musicBarVm != null &&
        musicBarState != null &&
        !musicBarState.miniPlayerDismissed &&
        musicBarState.currentTrack != null &&
        currentRoute != KinoXRoutes.VAULT &&
        (currentRoute == KinoXRoutes.MUSIC || isMusicPlayingNow || allowMiniPlayerOutsideMusic)

    LaunchedEffect(showBottomBar) {
        onBottomBarVisibilityChange(showBottomBar)
    }

    var showExitConfirmToast by remember { mutableStateOf(false) }
    var lastBackPressElapsedMs by remember { mutableLongStateOf(0L) }
    val exitConfirmWindowMs = 2000L

    val isAtHomeRoot = currentRoute == KinoXRoutes.HOME &&
        selectedFolder == null &&
        selectedPlaylist == null &&
        activeQuickFilter == null

    LaunchedEffect(showExitConfirmToast, lastBackPressElapsedMs) {
        if (showExitConfirmToast) {
            delay(exitConfirmWindowMs)
            showExitConfirmToast = false
        }
    }

    LaunchedEffect(isAtHomeRoot, allowDoubleBackExit) {
        if ((!isAtHomeRoot || !allowDoubleBackExit) && showExitConfirmToast) {
            showExitConfirmToast = false
        }
    }

    // Registered before NavHost so inner screens, sheets, search, selection, and folders always handle Back first.
    BackHandler(enabled = isAtHomeRoot && allowDoubleBackExit && !showAllFilesDialog) {
        val now = SystemClock.elapsedRealtime()
        if (showExitConfirmToast && (now - lastBackPressElapsedMs) in 0L..exitConfirmWindowMs) {
            showExitConfirmToast = false
            activity?.finish()
        } else {
            lastBackPressElapsedMs = now
            showExitConfirmToast = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val shellHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

    Scaffold(
        containerColor = palette.bgPlain,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showPersistentMiniPlayer || showBottomBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bgPlain)
                        .then(
                            if (!showBottomBar) Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            else Modifier
                        )
                ) {
                    if (showPersistentMiniPlayer && musicBarVm != null && musicBarState != null) {
                        MusicSpeedTheme(hostAccent = accentColor) {
                            MiniPlayerDock(
                                state = musicBarState,
                                progressFlow = musicBarVm.progressState,
                                speedChangerEnabled = settings.musicSpeedChangerEnabled,
                                onTapExpand = {
                                    if (musicBarState.currentTrack != null || musicBarState.allTracks.isNotEmpty()) {
                                        openMusicFullPlayer()
                                    }
                                },
                                onDragUpDelta = { deltaPx ->
                                    scope.launch {
                                        val dragRange = (shellHeightPx * 0.55f).coerceAtLeast(1f)
                                        fullPlayerExpansion.snapTo((deltaPx / dragRange).coerceIn(0f, 1f))
                                    }
                                },
                                onDragUpEnd = { shouldOpen ->
                                    if (shouldOpen || fullPlayerExpansion.value >= 0.22f) {
                                        openMusicFullPlayer()
                                    } else {
                                        closeMusicFullPlayer()
                                    }
                                },
                                onTogglePlayPause = { musicBarVm.togglePlayPause() },
                                onSwipeNext = { musicBarVm.skipToNext() },
                                onSwipePrev = { musicBarVm.skipToPrevious() },
                                onClose = {
                                    allowMiniPlayerOutsideMusic = false
                                    musicBarVm.dismissMiniPlayer()
                                },
                                modifier = Modifier.padding(
                                    top = 6.dp,
                                    bottom = if (showBottomBar) 8.dp else 10.dp
                                )
                            )
                        }
                    }
                    if (showBottomBar) {
                        NexaBottomBar(
                            currentRoute = currentRoute,
                            showMusicTab = settings.showMusicTab,
                            accentColor = accentColor,
                            onOpenHome = {
                                if (currentRoute != KinoXRoutes.HOME) {
                                    navController.navigate(KinoXRoutes.HOME) {
                                        popUpTo(KinoXRoutes.HOME) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                } else {
                                    viewModel.openFolder(null)
                                    viewModel.selectQuickFilter(null)
                                }
                            },
                            onOpenMusic = {
                                if (currentRoute != KinoXRoutes.MUSIC) {
                                    navController.navigate(KinoXRoutes.MUSIC) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onOpenMe = {
                                if (currentRoute != KinoXRoutes.ME) {
                                    navController.navigate(KinoXRoutes.ME) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgPlain)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .then(
                    if (!showBottomBar && !showPersistentMiniPlayer) {
                        Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .consumeWindowInsets(WindowInsets.navigationBars)
                    } else {
                        Modifier
                    }
                )
        ) {
        NavHost(
            navController = navController,
            startDestination = KinoXRoutes.HOME,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
            modifier = Modifier.fillMaxSize()
        ) {
            composable(KinoXRoutes.HOME) {
                LibraryScreen(
                    selectedFolder = selectedFolder,
                    selectedPlaylist = selectedPlaylist,
                    activeQuickFilter = activeQuickFilter,
                    folders = folders,
                    folderSizesBytes = folderSizesBytes,
                    newVideoCountsByFolder = newVideoCountsByFolder,
                    rawVideos = rawVideos,
                    allVideos = allVideos,
                    folderVideos = folderVideos,
                    recentlyPlayedVideos = recentlyPlayedVideos,
                    recentlyAddedVideos = recentlyAddedVideos,
                    favoriteVideos = favoriteVideos,
                    continueVideos = continueVideos,
                    lastPlayedVideo = lastPlayedVideo,
                    playlists = playlists,
                    selectedPlaylistVideos = selectedPlaylistVideos,
                    searchQuery = searchQuery,
                    isScanning = isScanning,
                    isInitialScanPending = isInitialScanPending,
                    hasMediaPermission = hasMediaPermission,
                    hasPartialMediaAccess = hasPartialMediaAccess,
                    settings = settings,
                    accentColor = accentColor,
                    videoImageLoader = sharedVideoImageLoader,
                    onOpenFolder = viewModel::openFolder,
                    onSelectQuickFilter = viewModel::selectQuickFilter,
                    onOpenPlaylist = viewModel::openPlaylist,
                    onCreatePlaylistWithVideos = viewModel::createPlaylistWithVideos,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    onAddVideosToPlaylist = viewModel::addVideosToPlaylist,
                    onRemoveVideoFromPlaylist = viewModel::removeVideoFromPlaylist,
                    onOpenVault = {
                        viewModel.lockVault()
                        navController.navigate(KinoXRoutes.VAULT) { launchSingleTop = true }
                    },
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onRequestPermission = openAllFilesAccessSettings,
                    onRequestMediaPermission = openMediaOnlyPermissionPrompt,
                    onRescanAll = { viewModel.scanDeviceFolders() },
                    onRescanFolder = viewModel::rescanFolder,
                    onRenameFolder = viewModel::renameFolder,
                    onRenameVideo = viewModel::renameVideo,
                    onHideFolder = viewModel::hideFolder,
                    onHideFolders = viewModel::hideFolders,
                    onRemoveFolder = viewModel::removeFolder,
                    onDeleteFoldersBatch = viewModel::deleteFoldersBatch,
                    onPlayVideo = { video: VideoEntity, queue: List<VideoEntity> ->
                        applyInitialVideoOrientation(activity, video, settings)
                        viewModel.startPlayback(video, queue)
                    },
                    onPlayInBackground = { video: VideoEntity, queue: List<VideoEntity> ->
                        viewModel.startPlayback(video, queue, audioOnly = true)
                    },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onMoveVideosToVault = { videos ->
                        if (videos.isNotEmpty()) {
                            if (!settings.hasVaultPin) {
                                viewModel.queuePendingVaultVideos(videos)
                                viewModel.lockVault()
                                navController.navigate(KinoXRoutes.VAULT) { launchSingleTop = true }
                            } else {
                                viewModel.moveVideosToVault(videos)
                            }
                        }
                    },
                    onRemoveVideo = viewModel::deleteVideoEntry,
                    onHideVideos = viewModel::hideVideos,
                    onDeleteVideosBatch = viewModel::deleteVideosBatch,
                    onChangeHomeShowAllVideos = viewModel::updateHomeShowAllVideos,
                    onChangeSortOrder = viewModel::updateSortOrder,
                    onOpenSettings = {
                        navController.navigate(KinoXRoutes.SETTINGS) { launchSingleTop = true }
                    },
                    onGetSavedScroll = viewModel::getSavedScrollPosition,
                    onSaveScroll = viewModel::saveScrollPosition
                )
            }

            composable(KinoXRoutes.MUSIC) {
                val musicVm = remember { musicViewModelProvider() }
                MusicHostScreen(
                    viewModel = musicVm,
                    hostAccent = accentColor,
                    speedChangerEnabled = settings.musicSpeedChangerEnabled,
                    isActiveTab = currentRoute == KinoXRoutes.MUSIC,
                    isFullPlayerOpen = isMusicFullPlayerExpanded || fullPlayerExpansion.value > 0.005f,
                    onOpenMusicSettings = {
                        navController.navigate(KinoXRoutes.MUSIC_SETTINGS) { launchSingleTop = true }
                    },
                    onSuppressNextAutoLock = onSuppressNextAutoLock
                )
            }

            composable(KinoXRoutes.ME) {
                MeScreen(
                    rawVideos = if (hasMediaPermission) rawVideos else emptyList(),
                    dailyWatchMinutes = settings.dailyWatchMinutes,
                    hasVaultPin = settings.hasVaultPin,
                    accentColor = accentColor,
                    onOpenVault = {
                        viewModel.lockVault()
                        navController.navigate(KinoXRoutes.VAULT) { launchSingleTop = true }
                    },
                    onOpenSettings = {
                        navController.navigate(KinoXRoutes.SETTINGS) { launchSingleTop = true }
                    },
                    musicTracks = musicBarState?.allTracks.orEmpty(),
                    dailyMusicMinutes = dailyMusicMinutes,
                    showVideoStorage = settings.showMeVideoStorage,
                    showWeeklyWatchTime = settings.showMeWeeklyWatchTime,
                    showMusicStats = settings.showMeMusicListeningTime
                )
            }

            composable(KinoXRoutes.VAULT) {
                val hostActivity = LocalContext.current as? Activity
                DisposableEffect(hostActivity) {
                    onDispose {
                        if (hostActivity?.isChangingConfigurations != true) {
                            viewModel.lockVault()
                        }
                    }
                }
                PrivateVaultScreen(
                    hasVaultPin = settings.hasVaultPin,
                    isVaultLocked = isVaultLocked,
                    isDecoyVault = isDecoyVault,
                    vaultBiometricEnabled = settings.vaultBiometricEnabled,
                    hasRecoverySecret = settings.hasRecoverySecret,
                    hasDecoyPin = settings.hasDecoyPin,
                    vaultSortOrder = settings.vaultSortOrder,
                    vaultSearchQuery = vaultSearchQuery,
                    lockoutRemainingMs = vaultLockoutRemainingMs,
                    vaultVideos = vaultVideos,
                    libraryVideos = if (hasMediaPermission) rawVideos else emptyList(),
                    libraryFolders = if (hasMediaPermission) folders else emptyList(),
                    folderSizesBytes = folderSizesBytes,
                    isBusy = isVaultBusy,
                    vaultError = vaultError,
                    accentColor = accentColor,
                    videoImageLoader = sharedVideoImageLoader,
                    loadThumbnail = viewModel::loadVaultThumbnail,
                    onSetupPin = viewModel::setupVaultPin,
                    onUnlockPin = viewModel::unlockVault,
                    onUnlockWithBiometric = viewModel::unlockVaultWithBiometric,
                    onChangePin = viewModel::changeVaultPin,
                    onSetDecoyPin = viewModel::setDecoyVaultPin,
                    onRemoveDecoyPin = viewModel::removeDecoyVaultPin,
                    onUpdateRecoverySecret = viewModel::updateRecoverySecret,
                    onResetPinWithRecovery = viewModel::resetPinWithRecovery,
                    onResetPinWithBiometric = viewModel::resetPinWithBiometric,
                    onToggleVaultBiometric = viewModel::updateVaultBiometricEnabled,
                    onRefreshLockout = viewModel::refreshVaultLockout,
                    onSearchQueryChange = viewModel::setVaultSearchQuery,
                    onSortOrderChange = viewModel::updateVaultSortOrder,
                    onLockVault = viewModel::lockVault,
                    onImportPickedVideos = viewModel::importPickedVideosToVault,
                    onImportLibraryVideos = viewModel::moveVideosToVault,
                    onPlayVaultVideo = { viewModel.playVaultVideo(it, audioOnly = false) },
                    onPlayVaultVideoBackground = { viewModel.playVaultVideo(it, audioOnly = true) },
                    onRestoreVaultVideo = viewModel::restoreVaultVideo,
                    onRestoreVaultVideos = viewModel::restoreVaultVideos,
                    onDeleteVaultVideo = viewModel::deleteVaultVideo,
                    onDeleteVaultVideos = viewModel::deleteVaultVideos,
                    onClearError = viewModel::clearVaultError,
                    onPickerError = viewModel::reportVaultError,
                    onSuppressNextAutoLock = onSuppressNextAutoLock,
                    onBack = {
                        viewModel.lockVault()
                        navController.popBackStack()
                    }
                )
            }

            composable(KinoXRoutes.SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    accentColor = accentColor,
                    viewModel = viewModel,
                    musicViewModel = musicBarVm ?: musicViewModelProvider(),
                    onClearThumbCaches = { viewModel.clearThumbnailCaches(sharedVideoImageLoader) },
                    onSuppressNextAutoLock = onSuppressNextAutoLock,
                    backEnabled = !(isMusicFullPlayerExpanded || fullPlayerExpansion.value > 0.005f),
                    onBack = { navController.popBackStack() }
                )
            }

            composable(KinoXRoutes.MUSIC_SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    accentColor = accentColor,
                    viewModel = viewModel,
                    musicViewModel = musicBarVm ?: musicViewModelProvider(),
                    onClearThumbCaches = { viewModel.clearThumbnailCaches(sharedVideoImageLoader) },
                    onSuppressNextAutoLock = onSuppressNextAutoLock,
                    musicOnly = true,
                    backEnabled = !(isMusicFullPlayerExpanded || fullPlayerExpansion.value > 0.005f),
                    onBack = { navController.popBackStack() }
                )
            }
        }

        AnimatedVisibility(
            visible = showExitConfirmToast,
            enter = fadeIn(animationSpec = tween(durationMillis = 180)) +
                slideInVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 2 }
                ) +
                scaleIn(
                    initialScale = 0.94f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ),
            exit = fadeOut(animationSpec = tween(durationMillis = 160)) +
                slideOutVertically(
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    targetOffsetY = { it / 2 }
                ) +
                scaleOut(
                    targetScale = 0.95f,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (hasBackgroundMiniBar) 78.dp else 18.dp)
        ) {
            ExitConfirmPill()
        }
        }
    }

        if (settings.showMusicTab && musicBarVm != null) {
            MusicFullPlayerOverlay(
                viewModel = musicBarVm,
                hostAccent = accentColor,
                speedChangerEnabled = settings.musicSpeedChangerEnabled,
                expansionProgress = fullPlayerExpansion.value,
                isExpanded = isMusicFullPlayerExpanded,
                onDragProgress = { next ->
                    scope.launch { fullPlayerExpansion.snapTo(next) }
                },
                onDragEnd = { shouldCollapse ->
                    if (shouldCollapse) closeMusicFullPlayer() else openMusicFullPlayer()
                },
                onCollapseRequested = { closeMusicFullPlayer() },
                onOpenMusicSettings = {
                    closeMusicFullPlayer()
                    navController.navigate(KinoXRoutes.MUSIC_SETTINGS) { launchSingleTop = true }
                },
                onSuppressNextAutoLock = onSuppressNextAutoLock
            )
        }
    }

    if (showAllFilesDialog && !hasMediaPermission) {
        AllFilesAccessDialog(
            accentColor = accentColor,
            onOpenSettings = {
                showAllFilesDialog = false
                openAllFilesAccessSettings()
            },
            onUseMediaPermission = openMediaOnlyPermissionPrompt?.let { launchMedia ->
                {
                    showAllFilesDialog = false
                    launchMedia()
                }
            },
            onNotNow = {
                showAllFilesDialog = false
            }
        )
    }
}

private fun isExternalStorageManagerSafe(): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
}

private fun hasAllFilesAccessPermission(context: Context): Boolean {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            isExternalStorageManagerSafe() ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                ) == PackageManager.PERMISSION_GRANTED
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            isExternalStorageManagerSafe() ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
            isExternalStorageManagerSafe()
        }
        else -> {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }
}

private fun hasPartialVisualAccessOnly(context: Context): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        !isExternalStorageManagerSafe() &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun ExitConfirmPill() {
    val palette = NexaTheme.colors
    val pillShape = remember { RoundedCornerShape(999.dp) }
    val surfaceColor = if (palette.isDark) palette.surfaceHover else palette.surfaceElevated
    Row(
        modifier = Modifier
            .shadow(
                elevation = if (palette.isDark) 10.dp else 8.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.18f)
            )
            .clip(pillShape)
            .background(surfaceColor)
            .padding(start = 13.dp, end = 17.dp, top = 10.dp, bottom = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("exit_confirm_toast"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = 1.72f
                        scaleY = 1.72f
                    }
            )
        }
        Text(
            text = stringResource(id = R.string.tap_again_to_exit),
            fontFamily = InterFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = palette.inkPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun NexaBottomBar(
    currentRoute: String,
    showMusicTab: Boolean,
    accentColor: Color,
    onOpenHome: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenMe: () -> Unit
) {
    val palette = NexaTheme.colors
    val dividerColor = if (palette.isDark) Color(0xFF1A1C1F) else palette.lineSubtle
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.bgPlain)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        HorizontalDivider(color = dividerColor, thickness = 1.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 24.dp)
        ) {
            val homeSelected = currentRoute == KinoXRoutes.HOME
            NexaBottomNavItem(
                selected = homeSelected,
                label = "Video",
                accentColor = accentColor,
                onClick = onOpenHome,
                testTag = "nav_home",
                horizontalPadding = 32.dp,
                modifier = Modifier.align(Alignment.CenterStart),
                icon = { tint ->
                    NexaVideoNavIcon(
                        filled = false,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
            if (showMusicTab) {
                val musicSelected = currentRoute == KinoXRoutes.MUSIC
                NexaBottomNavItem(
                    selected = musicSelected,
                    label = "Music",
                    accentColor = accentColor,
                    onClick = onOpenMusic,
                    testTag = "nav_music",
                    horizontalPadding = 24.dp,
                    modifier = Modifier.align(Alignment.Center),
                    icon = { tint ->
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = "Music",
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                )
            }
            val meSelected = currentRoute == KinoXRoutes.ME
            NexaBottomNavItem(
                selected = meSelected,
                label = "Me",
                accentColor = accentColor,
                onClick = onOpenMe,
                testTag = "nav_me",
                horizontalPadding = 32.dp,
                modifier = Modifier.align(Alignment.CenterEnd),
                icon = { tint ->
                    NexaMeNavIcon(
                        filled = false,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun NexaBottomNavItem(
    selected: Boolean,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = 32.dp,
    icon: @Composable (tint: Color) -> Unit
) {
    val palette = NexaTheme.colors
    val tint = if (selected) accentColor else palette.inkSecondary
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        icon(tint)
        Text(
            text = label,
            fontFamily = InterFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 11.sp,
            color = tint
        )
    }
}

private fun applyInitialVideoOrientation(
    activity: Activity?,
    video: VideoEntity,
    settings: PlayerSettings
) {
    if (activity == null) return
    val target = when (settings.orientationMode) {
        VideoOrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        VideoOrientationMode.VIDEO_AUTO -> when {
            video.width > 0 && video.height > 0 && video.width > video.height ->
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            video.width > 0 && video.height > 0 ->
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> return
        }
        VideoOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        VideoOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        VideoOrientationMode.SENSOR -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
    }
    runCatching { activity.requestedOrientation = target }
}
