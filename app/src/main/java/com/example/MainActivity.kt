package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
import com.example.ui.KinoXViewModel
import com.example.ui.screens.MeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.library.LibraryScreen
import com.example.ui.screens.player.PlayerScreen
import com.example.ui.screens.vault.PrivateVaultScreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.KinoXTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceBorder

private object KinoXRoutes {
    const val HOME = "home"
    const val ME = "me"
    const val VAULT = "vault"
    const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {

    private val viewModel: KinoXViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
        )
        handleIncomingIntent(intent)

        setContent {
            val context = LocalContext.current
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val accentColor = settings.accentPreset.color
            val playbackQueue by viewModel.playbackQueue.collectAsStateWithLifecycle()
            val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()

            // Single process-scoped ImageLoader preserved across player open/close
            val sharedVideoImageLoader = remember(context) {
                ImageLoader.Builder(context.applicationContext)
                    .components { add(VideoFrameDecoder.Factory()) }
                    .allowHardware(true)
                    .allowRgb565(true)
                    .memoryCache {
                        MemoryCache.Builder(context.applicationContext)
                            .maxSizePercent(0.22)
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

            KinoXTheme(accentColor = accentColor) {
                Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
                    // Keep MainShell alive behind the player so scroll state, NavHost route,
                    // and thumbnail caches survive video playback instantaneously.
                    MainShell(
                        viewModel = viewModel,
                        accentColor = accentColor,
                        sharedVideoImageLoader = sharedVideoImageLoader
                    )

                    val activeQueue = playbackQueue
                    if (activeQueue != null) {
                        PlayerScreen(
                            queue = activeQueue,
                            settings = settings,
                            accentColor = accentColor,
                            isInPipMode = isInPipMode,
                            onNextVideo = { viewModel.playNextInQueue() },
                            onPreviousVideo = { viewModel.playPreviousInQueue() },
                            onSaveProgress = viewModel::saveVideoProgress,
                            onSaveBrightness = viewModel::saveBrightness,
                            onPitchCorrectionChange = viewModel::updatePitchCorrection,
                            onSubStyleChange = { size, pos, color, bold ->
                                viewModel.updateSubtitleSize(size)
                                viewModel.updateSubtitlePos(pos)
                                viewModel.updateSubtitleColor(color)
                                viewModel.updateSubtitleBold(bold)
                            },
                            onExitPlayer = { viewModel.closePlayer() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setPipMode(isInPictureInPictureMode)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val dataUri = intent.data ?: return
            if (dataUri.scheme.equals("file", ignoreCase = true)) {
                val rawPath = dataUri.path ?: return
                val canonical = runCatching { File(rawPath).canonicalPath }.getOrNull() ?: return
                val appDataDir = runCatching { File(applicationInfo.dataDir).canonicalPath }.getOrNull()
                if (appDataDir != null && canonical.startsWith(appDataDir + File.separator)) {
                    return
                }
            }
            viewModel.openExternalUri(dataUri)
        }
    }
}

@Composable
private fun MainShell(
    viewModel: KinoXViewModel,
    accentColor: Color,
    sharedVideoImageLoader: ImageLoader
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: KinoXRoutes.HOME

    val requiredVideoPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setMediaPermissionGranted(granted)
    }

    // Check permission & scan device folders on startup
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            requiredVideoPermission
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setMediaPermissionGranted(granted)
        if (!granted) {
            permissionLauncher.launch(requiredVideoPermission)
        }
    }

    val playbackQueue by viewModel.playbackQueue.collectAsStateWithLifecycle()
    val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()
    val latestIsPlaying by rememberUpdatedState(playbackQueue != null)
    val latestIsInPip by rememberUpdatedState(isInPipMode)
    var suppressNextAutoLock by remember { mutableStateOf(false) }

    // Re-scan automatically on resume; auto-lock vault when leaving app (not during playback, PiP, or picker)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    suppressNextAutoLock = false
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        requiredVideoPermission
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.setMediaPermissionGranted(granted)
                }
                Lifecycle.Event.ON_STOP -> {
                    if (!suppressNextAutoLock && !latestIsPlaying && !latestIsInPip) {
                        viewModel.lockVault()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedFolder.collectAsStateWithLifecycle()
    val selectedPlaylist by viewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val activeQuickFilter by viewModel.activeQuickFilter.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val folderVideos by viewModel.folderVideos.collectAsStateWithLifecycle()
    val recentlyPlayedVideos by viewModel.recentlyPlayedVideos.collectAsStateWithLifecycle()
    val recentlyAddedVideos by viewModel.recentlyAddedVideos.collectAsStateWithLifecycle()
    val favoriteVideos by viewModel.favoriteVideos.collectAsStateWithLifecycle()
    val unplayedVideos by viewModel.unplayedVideos.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val selectedPlaylistVideos by viewModel.selectedPlaylistVideos.collectAsStateWithLifecycle()
    val vaultVideos by viewModel.vaultVideos.collectAsStateWithLifecycle()
    val vaultCount by viewModel.vaultCount.collectAsStateWithLifecycle()
    val isVaultLocked by viewModel.isVaultLocked.collectAsStateWithLifecycle()
    val isVaultBusy by viewModel.isVaultBusy.collectAsStateWithLifecycle()
    val vaultError by viewModel.vaultError.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val hasMediaPermission by viewModel.hasMediaPermission.collectAsStateWithLifecycle()

    val showBottomBar = currentRoute == KinoXRoutes.HOME || currentRoute == KinoXRoutes.ME

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                KinoXBottomBar(
                    currentRoute = currentRoute,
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
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = KinoXRoutes.HOME,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(innerPadding)
        ) {
            composable(KinoXRoutes.HOME) {
                LibraryScreen(
                    selectedFolder = selectedFolder,
                    selectedPlaylist = selectedPlaylist,
                    activeQuickFilter = activeQuickFilter,
                    folders = folders,
                    allVideos = allVideos,
                    folderVideos = folderVideos,
                    recentlyPlayedVideos = recentlyPlayedVideos,
                    recentlyAddedVideos = recentlyAddedVideos,
                    favoriteVideos = favoriteVideos,
                    unplayedVideos = unplayedVideos,
                    playlists = playlists,
                    selectedPlaylistVideos = selectedPlaylistVideos,
                    searchQuery = searchQuery,
                    isScanning = isScanning,
                    hasMediaPermission = hasMediaPermission,
                    settings = settings,
                    accentColor = accentColor,
                    videoImageLoader = sharedVideoImageLoader,
                    onOpenFolder = viewModel::openFolder,
                    onSelectQuickFilter = viewModel::selectQuickFilter,
                    onOpenPlaylist = viewModel::openPlaylist,
                    onCreatePlaylist = viewModel::createPlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    onAddVideoToPlaylist = viewModel::addVideoToPlaylist,
                    onRemoveVideoFromPlaylist = viewModel::removeVideoFromPlaylist,
                    onOpenVault = {
                        navController.navigate(KinoXRoutes.VAULT) { launchSingleTop = true }
                    },
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onRequestPermission = { permissionLauncher.launch(requiredVideoPermission) },
                    onRescanAll = { viewModel.scanDeviceFolders() },
                    onRescanFolder = viewModel::rescanFolder,
                    onRemoveFolder = viewModel::removeFolder,
                    onPlayVideo = { video: VideoEntity, queue: List<VideoEntity> ->
                        viewModel.startPlayback(video, queue)
                    },
                    onPlayFromStart = { video: VideoEntity, queue: List<VideoEntity> ->
                        viewModel.startPlayback(video.copy(lastPositionMs = 0L), queue)
                    },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onMoveToVault = { video ->
                        if (!settings.hasVaultPin || isVaultLocked) {
                            viewModel.queuePendingVaultVideo(video)
                            navController.navigate(KinoXRoutes.VAULT) { launchSingleTop = true }
                        } else {
                            viewModel.moveVideoToVault(video)
                        }
                    },
                    onRemoveVideo = viewModel::deleteVideoEntry,
                    onCycleFolderViewSize = viewModel::cycleFolderViewSize,
                    onSelectFolderViewSize = viewModel::setFolderViewSize,
                    onChangeSortOrder = viewModel::updateSortOrder,
                    onOpenSettings = {
                        navController.navigate(KinoXRoutes.SETTINGS) { launchSingleTop = true }
                    }
                )
            }

            composable(KinoXRoutes.ME) {
                MeScreen(
                    totalVideosCount = allVideos.size,
                    vaultCount = vaultCount,
                    playlistsCount = playlists.size,
                    isVaultLocked = isVaultLocked,
                    hasVaultPin = settings.hasVaultPin,
                    accentColor = accentColor,
                    onOpenVault = {
                        navController.navigate(KinoXRoutes.VAULT) { launchSingleTop = true }
                    },
                    onOpenSettings = {
                        navController.navigate(KinoXRoutes.SETTINGS) { launchSingleTop = true }
                    }
                )
            }

            composable(KinoXRoutes.VAULT) {
                PrivateVaultScreen(
                    hasVaultPin = settings.hasVaultPin,
                    isVaultLocked = isVaultLocked,
                    vaultVideos = vaultVideos,
                    isBusy = isVaultBusy,
                    vaultError = vaultError,
                    accentColor = accentColor,
                    loadThumbnail = viewModel::loadVaultThumbnail,
                    onSetupPin = viewModel::setupVaultPin,
                    onUnlockPin = viewModel::unlockVault,
                    onChangePin = viewModel::changeVaultPin,
                    onLockVault = viewModel::lockVault,
                    onImportPickedVideos = viewModel::importPickedVideosToVault,
                    onPlayVaultVideo = viewModel::playVaultVideo,
                    onRestoreVaultVideo = viewModel::restoreVaultVideo,
                    onDeleteVaultVideo = viewModel::deleteVaultVideo,
                    onClearError = viewModel::clearVaultError,
                    onSuppressNextAutoLock = { suppressNextAutoLock = true },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(KinoXRoutes.SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    accentColor = accentColor,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun KinoXBottomBar(
    currentRoute: String,
    accentColor: Color,
    onOpenHome: () -> Unit,
    onOpenMe: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.6f), thickness = 0.8.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                selected = currentRoute == KinoXRoutes.HOME,
                activeIcon = Icons.Filled.Home,
                inactiveIcon = Icons.Outlined.Home,
                label = "Home",
                accentColor = accentColor,
                onClick = onOpenHome,
                testTag = "nav_home"
            )
            BottomNavItem(
                selected = currentRoute == KinoXRoutes.ME,
                activeIcon = Icons.Filled.Person,
                inactiveIcon = Icons.Outlined.Person,
                label = "Me",
                accentColor = accentColor,
                onClick = onOpenMe,
                testTag = "nav_me"
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    selected: Boolean,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accentColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (selected) activeIcon else inactiveIcon,
            contentDescription = label,
            tint = if (selected) InkOnAccent else InkMuted,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) InkOnAccent else InkPrimary
        )
    }
}
