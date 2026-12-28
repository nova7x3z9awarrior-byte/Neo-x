package com.example.music

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.data.AudioTrackItem
import com.example.music.data.LibraryTab
import com.example.music.data.PlaylistBackupManager
import com.example.music.data.PlaylistItem
import com.example.music.ui.MusicPlayerViewModel
import com.example.music.ui.screens.CreateOrPickPlaylistDialog
import com.example.music.ui.screens.DeleteConfirmDialog
import com.example.music.ui.screens.EqualizerBottomSheet
import com.example.music.ui.screens.ExportAudioDialog
import com.example.music.ui.screens.FloatingToastBanner
import com.example.music.ui.screens.FullPlayerScreen
import com.example.music.ui.screens.HiddenTracksDialog
import com.example.music.ui.screens.LibraryScreen
import com.example.music.ui.screens.MiniPlayerDock
import com.example.music.ui.screens.NumericDspInputDialog
import com.example.music.ui.screens.NumericDspInputMode
import com.example.music.ui.screens.QueueBottomSheet
import com.example.music.ui.screens.RenameTrackDialog
import com.example.music.ui.screens.SleepTimerDialog
import com.example.music.ui.screens.SongOptionsBottomSheet
import com.example.music.ui.screens.TrackInfoDialog
import com.example.music.ui.screens.fractionToPitch
import com.example.music.ui.screens.fractionToTempo
import com.example.music.ui.theme.BgMain
import com.example.music.ui.theme.MusicSpeedTheme
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun MusicHostScreen(
    viewModel: MusicPlayerViewModel,
    hostAccent: Color,
    speedChangerEnabled: Boolean,
    isActiveTab: Boolean,
    onOpenMusicSettings: () -> Unit,
    onFullPlayerExpandedChange: (Boolean) -> Unit,
    openFullPlayerTrigger: Boolean = false,
    onFullPlayerTriggerConsumed: () -> Unit = {},
    onSuppressNextAutoLock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val displayState by viewModel.libraryDisplayState.collectAsStateWithLifecycle()
    val pendingDeleteConsent by viewModel.pendingDeleteConsent.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val smoothEaseOut = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    var permissionsPrompted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(speedChangerEnabled) {
        viewModel.setSpeedChangerEnabled(speedChangerEnabled)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.persistCurrentSessionNow()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                val hasRuntimeAudio = ContextCompat.checkSelfPermission(
                    context,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Manifest.permission.READ_MEDIA_AUDIO
                    } else {
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    }
                ) == PackageManager.PERMISSION_GRANTED
                val hasAllFiles = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    android.os.Environment.isExternalStorageManager()
                viewModel.onPermissionStatusUpdated(hasRuntimeAudio || hasAllFiles)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val audioReadPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasAudioPermission(): Boolean {
        val hasRuntimeAudio = ContextCompat.checkSelfPermission(context, audioReadPermission) ==
            PackageManager.PERMISSION_GRANTED
        val hasAllFiles = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            android.os.Environment.isExternalStorageManager()
        return hasRuntimeAudio || hasAllFiles
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    fun requestNotificationIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                onSuppressNextAutoLock()
                runCatching {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val effectiveGranted = granted || hasAudioPermission()
        viewModel.onPermissionStatusUpdated(effectiveGranted)
        if (effectiveGranted) {
            viewModel.refreshLibrary(hasPermission = true, showScanBar = true, announceCount = true)
        } else {
            viewModel.showError("Audio access denied. Allow Audio permission in Settings or use Add Folder.")
        }
        requestNotificationIfNeeded()
    }

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onDeleteConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(pendingDeleteConsent) {
        val sender = pendingDeleteConsent ?: return@LaunchedEffect
        onSuppressNextAutoLock()
        try {
            deleteConsentLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } catch (_: Throwable) {
            viewModel.onDeleteConsentResult(false)
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAudioUris(uris)
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.importFolderTree(treeUri)
        }
    }

    var pendingExportPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    val exportBackupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val targetId = pendingExportPlaylistId
        pendingExportPlaylistId = null
        if (uri != null) {
            if (targetId != null) {
                viewModel.exportPlaylistToUri(targetId, uri, asM3u8 = false)
            } else {
                viewModel.exportAllPlaylistsToUri(uri)
            }
        }
    }

    val exportPlaylistM3u8Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        val targetId = pendingExportPlaylistId
        pendingExportPlaylistId = null
        if (uri != null && targetId != null) {
            viewModel.exportPlaylistToUri(targetId, uri, asM3u8 = true)
        }
    }

    val importPlaylistsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPlaylistsFromUri(uri)
        }
    }

    val launchBackupAllPlaylists: () -> Unit = {
        pendingExportPlaylistId = null
        onSuppressNextAutoLock()
        exportBackupJsonLauncher.launch(
            PlaylistBackupManager.sanitizeBackupFileName("playlists_backup", "json")
        )
    }

    val launchRestorePlaylists: () -> Unit = {
        onSuppressNextAutoLock()
        importPlaylistsLauncher.launch(
            arrayOf(
                "application/json",
                "audio/x-mpegurl",
                "application/vnd.apple.mpegurl",
                "application/x-mpegurl",
                "text/plain",
                "application/octet-stream"
            )
        )
    }

    val launchExportSinglePlaylist: (PlaylistItem, Boolean) -> Unit = { playlist, asM3u8 ->
        pendingExportPlaylistId = playlist.id
        onSuppressNextAutoLock()
        if (asM3u8) {
            exportPlaylistM3u8Launcher.launch(
                PlaylistBackupManager.sanitizeBackupFileName(playlist.name, "m3u8")
            )
        } else {
            exportBackupJsonLauncher.launch(
                PlaylistBackupManager.sanitizeBackupFileName(playlist.name, "json")
            )
        }
    }

    LaunchedEffect(isActiveTab) {
        if (!isActiveTab) return@LaunchedEffect
        val granted = hasAudioPermission()
        viewModel.onPermissionStatusUpdated(granted)
        if (!permissionsPrompted) {
            permissionsPrompted = true
            if (!granted) {
                onSuppressNextAutoLock()
                runCatching { audioPermissionLauncher.launch(audioReadPermission) }
            } else {
                requestNotificationIfNeeded()
            }
        }
    }

    var queueSheetOpen by rememberSaveable { mutableStateOf(false) }
    var equalizerSheetOpen by rememberSaveable { mutableStateOf(false) }
    var sleepTimerDialogOpen by rememberSaveable { mutableStateOf(false) }
    var hiddenTracksDialogOpen by rememberSaveable { mutableStateOf(false) }
    var createPlaylistDialogOpen by rememberSaveable { mutableStateOf(false) }
    var saveQueueDialogOpen by rememberSaveable { mutableStateOf(false) }
    var optionsTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var optionsSourceList by remember { mutableStateOf<List<AudioTrackItem>>(emptyList()) }
    var infoTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var playlistDialogTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var batchPlaylistTargetIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var exportTargetTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var renameTargetTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    var renamePlaylistTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteTrackConfirmId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletePlaylistConfirmId by rememberSaveable { mutableStateOf<String?>(null) }
    var numericInputModeName by rememberSaveable { mutableStateOf<String?>(null) }

    fun findTrackById(id: String?): AudioTrackItem? {
        if (id.isNullOrBlank()) return null
        return state.allTracks.firstOrNull { it.id == id }
            ?: state.queue.firstOrNull { it.id == id }
            ?: if (state.currentTrack?.id == id) state.currentTrack else null
    }

    fun findPlaylistById(id: String?): PlaylistItem? {
        if (id.isNullOrBlank()) return null
        return state.playlists.firstOrNull { it.id == id }
    }

    val optionsTrack = findTrackById(optionsTrackId)
    val infoTrack = findTrackById(infoTrackId)
    val playlistDialogTrack = findTrackById(playlistDialogTrackId)
    val exportTargetTrack = findTrackById(exportTargetTrackId)
    val renameTargetTrack = findTrackById(renameTargetTrackId)
    val renamePlaylistTarget = findPlaylistById(renamePlaylistTargetId)
    val deleteTrackConfirm = findTrackById(deleteTrackConfirmId)
    val deletePlaylistConfirm = findPlaylistById(deletePlaylistConfirmId)
    val numericInputMode = numericInputModeName?.let { name ->
        runCatching { NumericDspInputMode.valueOf(name) }.getOrNull()
    }

    var isPlayerExpandedState by rememberSaveable { mutableStateOf(false) }
    val playerExpansion = remember { Animatable(if (isPlayerExpandedState) 1f else 0f) }
    val showFullPlayer by remember { derivedStateOf { playerExpansion.value > 0.005f || isPlayerExpandedState } }

    LaunchedEffect(showFullPlayer) {
        onFullPlayerExpandedChange(showFullPlayer)
    }

    DisposableEffect(Unit) {
        onDispose { onFullPlayerExpandedChange(false) }
    }

    fun openPlayerAnimated() {
        isPlayerExpandedState = true
        scope.launch {
            playerExpansion.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = smoothEaseOut)
            )
        }
    }

    fun closePlayerAnimated() {
        isPlayerExpandedState = false
        scope.launch {
            playerExpansion.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 270, easing = smoothEaseOut)
            )
        }
    }

    LaunchedEffect(openFullPlayerTrigger) {
        if (openFullPlayerTrigger) {
            onFullPlayerTriggerConsumed()
            if (state.currentTrack != null || state.allTracks.isNotEmpty()) {
                openPlayerAnimated()
            }
        }
    }

    val hasAnyOverlay = queueSheetOpen || equalizerSheetOpen ||
        sleepTimerDialogOpen || hiddenTracksDialogOpen ||
        optionsTrack != null || infoTrack != null ||
        playlistDialogTrack != null || createPlaylistDialogOpen || saveQueueDialogOpen ||
        exportTargetTrack != null || renameTargetTrack != null ||
        renamePlaylistTarget != null ||
        deleteTrackConfirm != null || deletePlaylistConfirm != null ||
        numericInputMode != null ||
        isPlayerExpandedState ||
        state.searchVisible ||
        state.selectedGroupFilter != null ||
        state.selectedPlaylistId != null

    BackHandler(enabled = isActiveTab && hasAnyOverlay) {
        when {
            exportTargetTrack != null -> {
                if (state.isExporting) viewModel.cancelExport()
                exportTargetTrackId = null
            }
            numericInputMode != null -> numericInputModeName = null
            renamePlaylistTarget != null -> renamePlaylistTargetId = null
            renameTargetTrack != null -> renameTargetTrackId = null
            deleteTrackConfirm != null -> deleteTrackConfirmId = null
            deletePlaylistConfirm != null -> deletePlaylistConfirmId = null
            infoTrack != null -> infoTrackId = null
            hiddenTracksDialogOpen -> hiddenTracksDialogOpen = false
            sleepTimerDialogOpen -> sleepTimerDialogOpen = false
            equalizerSheetOpen -> equalizerSheetOpen = false
            saveQueueDialogOpen -> saveQueueDialogOpen = false
            playlistDialogTrack != null || createPlaylistDialogOpen -> {
                playlistDialogTrackId = null
                createPlaylistDialogOpen = false
            }
            optionsTrack != null -> optionsTrackId = null
            queueSheetOpen -> queueSheetOpen = false
            isPlayerExpandedState -> closePlayerAnimated()
            state.searchVisible -> viewModel.toggleSearchVisible()
            state.selectedPlaylistId != null -> viewModel.selectPlaylist(null)
            state.selectedGroupFilter != null -> viewModel.selectGroupFilter(null)
        }
    }

    MusicSpeedTheme(hostAccent = hostAccent) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(BgMain),
            contentAlignment = Alignment.TopCenter
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .background(BgMain)
            ) {
                val density = LocalDensity.current
                val containerHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

                // Layer 1: Music Library Screen
                Box(modifier = Modifier.fillMaxSize()) {
                    LibraryScreen(
                        state = state,
                        displayState = displayState,
                        bottomInsetPadding = PaddingValues(bottom = 12.dp),
                        onToggleSearch = { viewModel.toggleSearchVisible() },
                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                        onSelectTab = { viewModel.selectTab(it) },
                        onSelectGroupFilter = { viewModel.selectGroupFilter(it) },
                        onSelectPlaylist = { viewModel.selectPlaylist(it) },
                        onTrackClick = { track, list ->
                            viewModel.playTrackFromList(track, list)
                        },
                        onPlayAll = { list -> viewModel.playAll(list) },
                        onShuffleAll = { list -> viewModel.shuffleAll(list) },
                        onTrackMoreClick = { track, sourceList ->
                            optionsTrackId = track.id
                            optionsSourceList = sourceList
                        },
                        onLoadLocalAudio = {
                            onSuppressNextAutoLock()
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        onScanDeviceLibrary = {
                            if (hasAudioPermission()) {
                                viewModel.refreshLibrary(hasPermission = true, showScanBar = true, announceCount = true)
                            } else {
                                onSuppressNextAutoLock()
                                audioPermissionLauncher.launch(audioReadPermission)
                            }
                        },
                        onAddMusicFolder = {
                            onSuppressNextAutoLock()
                            folderPickerLauncher.launch(null)
                        },
                        onOpenEqualizer = { equalizerSheetOpen = true },
                        onOpenSettings = onOpenMusicSettings,
                        onOpenHiddenTracks = { hiddenTracksDialogOpen = true },
                        onSortOrderSelected = { viewModel.setSortOrder(it) },
                        onCreatePlaylistClick = { createPlaylistDialogOpen = true },
                        onRenamePlaylistClick = { renamePlaylistTargetId = it.id },
                        onMovePlaylistTrack = { plId, fromIdx, toIdx ->
                            viewModel.movePlaylistTrack(plId, fromIdx, toIdx)
                        },
                        onDeletePlaylistClick = { deletePlaylistConfirmId = it.id },
                        onBackupPlaylists = launchBackupAllPlaylists,
                        onRestorePlaylists = launchRestorePlaylists,
                        onExportPlaylist = launchExportSinglePlaylist,
                        onHideTracksBatch = { tracks -> viewModel.hideTracks(tracks) },
                        onDeleteTracksBatch = { tracks -> viewModel.deleteTracksBatch(tracks) },
                        onRemoveTracksFromPlaylistBatch = { plId, tracks ->
                            viewModel.removeTracksFromPlaylist(plId, tracks.map { it.id })
                        },
                        onAddTracksToPlaylistBatch = { tracks ->
                            if (tracks.isNotEmpty()) {
                                batchPlaylistTargetIds = tracks.map { it.id }
                            }
                        },
                        onShareSingleTrack = { track ->
                            val launched = shareAudioTrack(context, track)
                            if (!launched) {
                                viewModel.showError("Unable to share this audio file")
                            }
                        }
                    )
                }

                // Layer 2: Full Music Player Sheet (Bidirectional split expand/collapse from mini player bounds)
                if (showFullPlayer) {
                    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
                    val bottomBarReservePx = with(density) { (61.dp + 8.dp).toPx() } + navBottomPx
                    val miniHeightPx = with(density) { 68.dp.toPx() }
                    val anchorBottomPx = (containerHeightPx - bottomBarReservePx).coerceIn(miniHeightPx, containerHeightPx)
                    val anchorTopPx = (anchorBottomPx - miniHeightPx).coerceAtLeast(0f)
                    val sideInsetPx = with(density) { 10.dp.toPx() }
                    val capsuleRadiusPx = with(density) { 16.dp.toPx() }
                    val anchorCenterFrac = (((anchorTopPx + anchorBottomPx) * 0.5f) / containerHeightPx).coerceIn(0.1f, 0.95f)
                    val popoverBorderColor = com.example.ui.theme.NexaTheme.colors.borderPopover

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val progress = playerExpansion.value.coerceIn(0f, 1f)
                                val top = lerp(anchorTopPx, 0f, progress)
                                val bottom = lerp(anchorBottomPx, size.height, progress)
                                val insetX = lerp(sideInsetPx, 0f, progress)
                                val corner = lerp(capsuleRadiusPx, 0f, progress)
                                clip = true
                                shape = GenericShape { layerSize, _ ->
                                    addRoundRect(
                                        RoundRect(
                                            left = insetX,
                                            top = top,
                                            right = (layerSize.width - insetX).coerceAtLeast(insetX + 1f),
                                            bottom = bottom.coerceAtLeast(top + 1f),
                                            cornerRadius = CornerRadius(corner, corner)
                                        )
                                    )
                                }
                                transformOrigin = TransformOrigin(0.5f, anchorCenterFrac)
                                scaleX = lerp(0.95f, 1f, progress)
                                scaleY = lerp(0.92f, 1f, progress)
                                alpha = (progress * 3.4f).coerceIn(0f, 1f)
                            }
                            .drawWithContent {
                                drawContent()
                                val progress = playerExpansion.value.coerceIn(0f, 1f)
                                val borderAlpha = ((1f - progress) * 0.9f).coerceIn(0f, 1f)
                                if (borderAlpha > 0.02f) {
                                    val top = lerp(anchorTopPx, 0f, progress)
                                    val bottom = lerp(anchorBottomPx, size.height, progress)
                                    val insetX = lerp(sideInsetPx, 0f, progress)
                                    val corner = lerp(capsuleRadiusPx, 0f, progress)
                                    val rectW = (size.width - insetX * 2f).coerceAtLeast(1f)
                                    val rectH = (bottom - top).coerceAtLeast(1f)
                                    drawRoundRect(
                                        color = popoverBorderColor.copy(alpha = borderAlpha),
                                        topLeft = Offset(insetX, top),
                                        size = Size(rectW, rectH),
                                        cornerRadius = CornerRadius(corner, corner),
                                        style = Stroke(width = 0.75.dp.toPx())
                                    )
                                }
                            }
                    ) {
                        FullPlayerScreen(
                            state = state,
                            progressFlow = viewModel.progressState,
                            speedChangerEnabled = speedChangerEnabled,
                            onCollapseClick = { closePlayerAnimated() },
                            onHeaderDragDownDelta = { dragDownPx ->
                                scope.launch {
                                    val dragRange = anchorTopPx.coerceAtLeast(containerHeightPx * 0.45f)
                                    val next = (1f - (dragDownPx / dragRange)).coerceIn(0f, 1f)
                                    playerExpansion.snapTo(next)
                                }
                            },
                            onHeaderDragDownEnd = { shouldCollapse ->
                                if (shouldCollapse || playerExpansion.value < 0.82f) {
                                    closePlayerAnimated()
                                } else {
                                    openPlayerAnimated()
                                }
                            },
                            onLoadAudioClick = {
                                onSuppressNextAutoLock()
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            },
                            onExportCurrentTrack = {
                                state.currentTrack?.let { exportTargetTrackId = it.id }
                            },
                            onOpenQueueSheet = { queueSheetOpen = true },
                            onOpenEqualizerSheet = { equalizerSheetOpen = true },
                            onOpenSleepTimerDialog = { sleepTimerDialogOpen = true },
                            onOpenSettingsSheet = onOpenMusicSettings,
                            onToggleLinkTempoPitch = { viewModel.toggleLinkTempoAndPitch() },
                            onTempoFractionChange = { frac ->
                                viewModel.setTempoPercent(fractionToTempo(frac))
                            },
                            onTempoStep = { delta -> viewModel.stepTempo(delta) },
                            onTempoReset = { viewModel.resetTempo() },
                            onOpenTempoInput = { numericInputModeName = NumericDspInputMode.TEMPO.name },
                            onPitchFractionChange = { frac ->
                                viewModel.setPitchSemitones(fractionToPitch(frac))
                            },
                            onPitchStep = { sign -> viewModel.stepPitch(sign) },
                            onPitchReset = { viewModel.resetPitch() },
                            onOpenPitchInput = { numericInputModeName = NumericDspInputMode.PITCH.name },
                            onToggleReverb = { viewModel.toggleReverb() },
                            onSelectReverbPreset = { preset -> viewModel.selectReverbPreset(preset) },
                            onReverbWetMixChange = { wet -> viewModel.setReverbWetMix(wet) },
                            onReverbDryMixChange = { dry -> viewModel.setReverbDryMix(dry) },
                            onReverbRoomSizeChange = { room -> viewModel.setReverbRoomSize(room) },
                            onApplyQuickPreset = { preset -> viewModel.applyQuickEffectPreset(preset) },
                            onResetReverb = { viewModel.resetReverb() },
                            onResetAllEffects = { viewModel.resetAllEffects() },
                            onShareCurrentTrack = {
                                state.currentTrack?.let { current ->
                                    val launched = shareAudioTrack(context, current)
                                    if (!launched) {
                                        viewModel.showError("Unable to share this audio file")
                                    }
                                }
                            },
                            onShowCurrentInfo = {
                                state.currentTrack?.let { infoTrackId = it.id }
                            },
                            onSeekToMs = { viewModel.seekTo(it) },
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onCycleRepeat = { viewModel.cycleRepeatMode() },
                            onPreviousTrack = { viewModel.skipToPrevious() },
                            onNextTrack = { viewModel.skipToNext() },
                            onRewindStep = { viewModel.seekRelative(-state.seekStepSeconds) },
                            onForwardStep = { viewModel.seekRelative(state.seekStepSeconds) },
                            onToggleShuffle = { viewModel.toggleShuffle() },
                            isCurrentFavorite = state.currentTrack?.let { state.isFavorite(it.id) } == true,
                            onToggleFavoriteCurrent = {
                                state.currentTrack?.let { viewModel.toggleFavorite(it) }
                            },
                            onAddCurrentToPlaylist = {
                                state.currentTrack?.let { playlistDialogTrackId = it.id }
                            }
                        )
                    }
                }

                // Layer 3: Bottom Sheets & Dialogs
                if (queueSheetOpen) {
                    QueueBottomSheet(
                        state = state,
                        onSelectQueueIndex = { idx -> viewModel.jumpToQueueIndex(idx) },
                        onMoveQueueItem = { from, to -> viewModel.moveQueueItem(from, to) },
                        onMoveShuffleItem = { fromDisplay, toDisplay -> viewModel.moveShuffleQueueItem(fromDisplay, toDisplay) },
                        onRemoveQueueIndex = { idx -> viewModel.removeFromQueue(idx) },
                        onClearQueue = { viewModel.clearQueue() },
                        onSaveAsPlaylist = { saveQueueDialogOpen = true },
                        onLoadAudioClick = {
                            queueSheetOpen = false
                            onSuppressNextAutoLock()
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        onDismiss = { queueSheetOpen = false }
                    )
                }

                if (equalizerSheetOpen) {
                    EqualizerBottomSheet(
                        settings = state.equalizer,
                        trackThicknessDp = state.sliderThicknessDp,
                        onUpdateSettings = { viewModel.updateEqualizer(it) },
                        onSelectPreset = { viewModel.selectEqPreset(it) },
                        onReset = { viewModel.resetEqualizer() },
                        onDismiss = { equalizerSheetOpen = false }
                    )
                }

                if (sleepTimerDialogOpen) {
                    SleepTimerDialog(
                        remainingSec = state.sleepTimerRemainingSec,
                        selectedMinutes = state.sleepTimerSelectedMinutes,
                        onSelectMinutes = { viewModel.setSleepTimerMinutes(it) },
                        onDismiss = { sleepTimerDialogOpen = false }
                    )
                }

                if (hiddenTracksDialogOpen) {
                    HiddenTracksDialog(
                        hiddenTracks = state.hiddenTracks,
                        onRestoreTrack = { viewModel.unhideTrack(it) },
                        onRestoreAll = { viewModel.unhideAllTracks() },
                        onDismiss = { hiddenTracksDialogOpen = false }
                    )
                }

                val currentOptionsTrack = optionsTrack
                if (currentOptionsTrack != null) {
                    val activePlaylistId = if (state.activeTab == LibraryTab.PLAYLISTS) state.selectedPlaylistId else null
                    val canRemoveFromList = activePlaylistId != null || currentOptionsTrack.isImported
                    val canRenameFile = currentOptionsTrack.isExported ||
                        currentOptionsTrack.uri.startsWith("file://") ||
                        currentOptionsTrack.uri.startsWith("content://")
                    SongOptionsBottomSheet(
                        track = currentOptionsTrack,
                        isInsidePlaylist = activePlaylistId != null,
                        speedChangerEnabled = speedChangerEnabled,
                        onPlayNow = {
                            val listToPlay = optionsSourceList.ifEmpty { state.allTracks }
                            optionsTrackId = null
                            viewModel.playTrackFromList(currentOptionsTrack, listToPlay)
                        },
                        onPlayNext = {
                            optionsTrackId = null
                            viewModel.enqueuePlayNext(currentOptionsTrack)
                        },
                        onAddToQueue = {
                            optionsTrackId = null
                            viewModel.enqueueAddToEnd(currentOptionsTrack)
                        },
                        onAddToPlaylist = {
                            optionsTrackId = null
                            playlistDialogTrackId = currentOptionsTrack.id
                        },
                        isFavorite = state.isFavorite(currentOptionsTrack.id),
                        onToggleFavorite = {
                            optionsTrackId = null
                            viewModel.toggleFavorite(currentOptionsTrack)
                        },
                        onExportTrack = {
                            optionsTrackId = null
                            exportTargetTrackId = currentOptionsTrack.id
                        },
                        onShareTrack = {
                            optionsTrackId = null
                            val launched = shareAudioTrack(context, currentOptionsTrack)
                            if (!launched) {
                                viewModel.showError("Unable to share this audio file")
                            }
                        },
                        onShowInfo = {
                            optionsTrackId = null
                            infoTrackId = currentOptionsTrack.id
                        },
                        onHideTrack = {
                            optionsTrackId = null
                            viewModel.hideTrack(currentOptionsTrack)
                        },
                        onRenameFile = if (canRenameFile) {
                            {
                                optionsTrackId = null
                                renameTargetTrackId = currentOptionsTrack.id
                            }
                        } else null,
                        onDeleteFile = {
                            optionsTrackId = null
                            deleteTrackConfirmId = currentOptionsTrack.id
                        },
                        onRemoveFromList = if (canRemoveFromList) {
                            {
                                optionsTrackId = null
                                if (activePlaylistId != null) {
                                    viewModel.removeTrackFromPlaylist(activePlaylistId, currentOptionsTrack.id)
                                } else {
                                    viewModel.removeImportedTrack(currentOptionsTrack)
                                }
                            }
                        } else null,
                        onMoveUp = if (activePlaylistId != null && state.searchQuery.isBlank()) {
                            val playlistTrackIndex = displayState.activePlaylistTracks.indexOfFirst { it.id == currentOptionsTrack.id }
                            if (playlistTrackIndex > 0) {
                                {
                                    optionsTrackId = null
                                    viewModel.movePlaylistTrack(activePlaylistId, playlistTrackIndex, playlistTrackIndex - 1)
                                }
                            } else null
                        } else null,
                        onMoveDown = if (activePlaylistId != null && state.searchQuery.isBlank()) {
                            val playlistTracks = displayState.activePlaylistTracks
                            val playlistTrackIndex = playlistTracks.indexOfFirst { it.id == currentOptionsTrack.id }
                            if (playlistTrackIndex in 0 until playlistTracks.lastIndex) {
                                {
                                    optionsTrackId = null
                                    viewModel.movePlaylistTrack(activePlaylistId, playlistTrackIndex, playlistTrackIndex + 1)
                                }
                            } else null
                        } else null,
                        onDismiss = { optionsTrackId = null }
                    )
                }

                val dialogTrack = playlistDialogTrack
                val hasBatchPlaylistTargets = batchPlaylistTargetIds.isNotEmpty()
                if (dialogTrack != null || createPlaylistDialogOpen || hasBatchPlaylistTargets) {
                    CreateOrPickPlaylistDialog(
                        playlistSummaries = displayState.playlistSummaries,
                        targetTrack = dialogTrack,
                        onSelectPlaylist = { pl ->
                            if (hasBatchPlaylistTargets) {
                                viewModel.addTrackIdsToPlaylist(pl.id, batchPlaylistTargetIds)
                                batchPlaylistTargetIds = emptyList()
                            } else if (dialogTrack != null) {
                                viewModel.toggleTrackInPlaylist(pl.id, dialogTrack)
                            }
                        },
                        onCreatePlaylist = { name ->
                            if (hasBatchPlaylistTargets) {
                                viewModel.createPlaylistWithTrackIds(name, batchPlaylistTargetIds)
                                batchPlaylistTargetIds = emptyList()
                            } else {
                                viewModel.createPlaylist(name, dialogTrack)
                            }
                        },
                        onDismiss = {
                            playlistDialogTrackId = null
                            batchPlaylistTargetIds = emptyList()
                            createPlaylistDialogOpen = false
                        }
                    )
                }

                if (saveQueueDialogOpen) {
                    RenameTrackDialog(
                        title = "Save Queue as Playlist",
                        currentTitle = "",
                        placeholder = "Playlist name...",
                        onConfirmRename = { name -> viewModel.saveQueueAsPlaylist(name) },
                        onDismiss = { saveQueueDialogOpen = false }
                    )
                }

                val currentInfoTrack = infoTrack
                if (currentInfoTrack != null) {
                    TrackInfoDialog(
                        track = currentInfoTrack,
                        onDismiss = { infoTrackId = null }
                    )
                }

                val activeExportTrack = exportTargetTrack
                if (activeExportTrack != null) {
                    val exportDsp = remember(
                        activeExportTrack.id,
                        state.currentTrack?.id,
                        state.rememberPerTrackEffects,
                        state.tempoPercent,
                        state.pitchSemitones,
                        state.reverbEnabled,
                        state.reverbPreset,
                        state.reverbWetMix,
                        state.reverbDryMix,
                        state.reverbRoomSize,
                        state.preserveFormants,
                        state.equalizer
                    ) {
                        viewModel.resolveEffectiveDspForTrack(activeExportTrack)
                    }
                    ExportAudioDialog(
                        track = activeExportTrack,
                        tempoPercent = exportDsp.tempoPercent,
                        pitchSemitones = exportDsp.pitchSemitones,
                        reverbEnabled = exportDsp.reverbEnabled,
                        reverbPreset = exportDsp.reverbPreset,
                        equalizerEnabled = exportDsp.equalizer.enabled,
                        isExporting = state.isExporting,
                        exportProgress = state.exportProgress,
                        onStartExport = { fmt -> viewModel.startExport(activeExportTrack, fmt) },
                        onCancelExport = { viewModel.cancelExport() },
                        onDismiss = { exportTargetTrackId = null }
                    )
                }

                val activeRenameTrack = renameTargetTrack
                if (activeRenameTrack != null) {
                    RenameTrackDialog(
                        currentTitle = activeRenameTrack.title,
                        onConfirmRename = { newName -> viewModel.renameTrackFile(activeRenameTrack, newName) },
                        onDismiss = { renameTargetTrackId = null }
                    )
                }

                val activeRenamePlaylist = renamePlaylistTarget
                if (activeRenamePlaylist != null) {
                    RenameTrackDialog(
                        title = "Rename Playlist",
                        currentTitle = activeRenamePlaylist.name,
                        onConfirmRename = { newName -> viewModel.renamePlaylist(activeRenamePlaylist.id, newName) },
                        onDismiss = { renamePlaylistTargetId = null }
                    )
                }

                val activeDeleteTrack = deleteTrackConfirm
                if (activeDeleteTrack != null) {
                    DeleteConfirmDialog(
                        title = "Delete File?",
                        message = "Permanently delete \"${activeDeleteTrack.title}\" from storage?",
                        confirmLabel = "Delete",
                        onConfirm = { viewModel.deleteTrackFile(activeDeleteTrack) },
                        onDismiss = { deleteTrackConfirmId = null }
                    )
                }

                val activeDeletePlaylist = deletePlaylistConfirm
                if (activeDeletePlaylist != null) {
                    DeleteConfirmDialog(
                        title = "Delete Playlist?",
                        message = "Delete \"${activeDeletePlaylist.name}\"? Your audio files will not be deleted.",
                        confirmLabel = "Delete",
                        onConfirm = { viewModel.deletePlaylist(activeDeletePlaylist.id) },
                        onDismiss = { deletePlaylistConfirmId = null }
                    )
                }

                val activeNumericMode = numericInputMode
                if (activeNumericMode != null) {
                    NumericDspInputDialog(
                        mode = activeNumericMode,
                        currentValue = if (activeNumericMode == NumericDspInputMode.TEMPO) {
                            state.tempoPercent
                        } else {
                            state.pitchSemitones
                        },
                        onApply = { entered ->
                            if (activeNumericMode == NumericDspInputMode.TEMPO) {
                                viewModel.setTempoPercent(entered)
                            } else {
                                viewModel.setPitchSemitones(entered)
                            }
                        },
                        onReset = {
                            if (activeNumericMode == NumericDspInputMode.TEMPO) {
                                viewModel.resetTempo()
                            } else {
                                viewModel.resetPitch()
                            }
                        },
                        onDismiss = { numericInputModeName = null }
                    )
                }

                val bannerMsg = state.toastMessage
                AnimatedVisibility(
                    visible = bannerMsg != null,
                    enter = fadeIn(animationSpec = tween(durationMillis = 160)),
                    exit = fadeOut(animationSpec = tween(durationMillis = 160)),
                    modifier = if (showFullPlayer) {
                        Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 56.dp)
                    } else {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 86.dp)
                    }
                ) {
                    if (bannerMsg != null) {
                        FloatingToastBanner(
                            message = bannerMsg,
                            isError = state.toastIsError,
                            onDismiss = { viewModel.dismissToast() }
                        )
                    }
                }
            }
        }
    }
}

private fun shareAudioTrack(context: Context, track: AudioTrackItem): Boolean {
    return try {
        val rawUri = Uri.parse(track.uri)
        val shareUri: Uri = when (rawUri.scheme) {
            "content" -> rawUri
            "file", null -> {
                val path = rawUri.path ?: track.uri
                val file = File(path)
                if (!file.exists()) return false
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
            else -> rawUri
        }
        val mime = track.mimeType.takeIf { it.startsWith("audio/") } ?: "audio/*"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, track.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${track.title}")
        context.startActivity(chooser)
        true
    } catch (_: Throwable) {
        false
    }
}
