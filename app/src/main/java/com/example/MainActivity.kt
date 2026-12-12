package com.example

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.KinoXViewModel
import com.example.ui.LibraryTab
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.KinoXTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceBorder

private object KinoXRoutes {
    const val LIBRARY = "library"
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
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val accentColor = settings.accentPreset.color
            val playbackQueue by viewModel.playbackQueue.collectAsStateWithLifecycle()
            val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()

            KinoXTheme(accentColor = accentColor) {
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
                } else {
                    MainShell(
                        viewModel = viewModel,
                        accentColor = accentColor
                    )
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
            viewModel.openExternalUri(dataUri)
        }
    }
}

@Composable
private fun MainShell(
    viewModel: KinoXViewModel,
    accentColor: Color
) {
    val navController = rememberNavController()
    var currentRoute by rememberSaveable { mutableStateOf(KinoXRoutes.LIBRARY) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedFolder.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val folderVideos by viewModel.folderVideos.collectAsStateWithLifecycle()
    val lastPlayedVideo by viewModel.lastPlayedVideo.collectAsStateWithLifecycle()
    val streams by viewModel.streams.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()

    // Zero-permission SAF Folder Picker
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.addFolderTree(uri)
    }

    // Zero-permission Android Photo/Video Picker
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addPickedVideos(uris, playImmediately = uris.size == 1)
    }

    // Zero-permission SAF OpenDocument (for MKV/AVI/TS files not shown by Photo Picker)
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addPickedVideos(uris, playImmediately = uris.size == 1)
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            KinoXBottomBar(
                currentRoute = currentRoute,
                selectedTab = selectedTab,
                accentColor = accentColor,
                onSelectLibraryTab = { tab ->
                    viewModel.selectTab(tab)
                    if (currentRoute != KinoXRoutes.LIBRARY) {
                        currentRoute = KinoXRoutes.LIBRARY
                        navController.navigate(KinoXRoutes.LIBRARY) {
                            popUpTo(KinoXRoutes.LIBRARY) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onOpenSettings = {
                    if (currentRoute != KinoXRoutes.SETTINGS) {
                        currentRoute = KinoXRoutes.SETTINGS
                        navController.navigate(KinoXRoutes.SETTINGS) {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = KinoXRoutes.LIBRARY,
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(innerPadding)
        ) {
            composable(KinoXRoutes.LIBRARY) {
                LibraryScreen(
                    selectedTab = selectedTab,
                    selectedFolder = selectedFolder,
                    folders = folders,
                    allVideos = allVideos,
                    folderVideos = folderVideos,
                    lastPlayedVideo = lastPlayedVideo,
                    streams = streams,
                    searchQuery = searchQuery,
                    isScanning = isScanning,
                    settings = settings,
                    accentColor = accentColor,
                    onSelectTab = viewModel::selectTab,
                    onOpenFolder = viewModel::openFolder,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onAddFolderClick = { folderPickerLauncher.launch(null) },
                    onPickVideosClick = {
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    onOpenFileClick = { openDocumentLauncher.launch(arrayOf("video/*", "*/*")) },
                    onRescanFolder = viewModel::rescanFolder,
                    onRemoveFolder = viewModel::removeFolder,
                    onPlayVideo = { video, queue -> viewModel.startPlayback(video, queue) },
                    onPlayFromStart = { video, queue ->
                        viewModel.startPlayback(video.copy(lastPositionMs = 0L), queue)
                    },
                    onRemoveVideo = viewModel::deleteVideoEntry,
                    onPlayStream = viewModel::openStreamUrl,
                    onDeleteStream = viewModel::deleteStream,
                    onToggleFoldersView = viewModel::toggleFoldersGridView,
                    onChangeSortOrder = viewModel::updateSortOrder
                )
            }
            composable(KinoXRoutes.SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    accentColor = accentColor,
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun KinoXBottomBar(
    currentRoute: String,
    selectedTab: LibraryTab,
    accentColor: Color,
    onSelectLibraryTab: (LibraryTab) -> Unit,
    onOpenSettings: () -> Unit
) {
    // Minimal flat bar directly on ObsidianBg (Image 4 aesthetic)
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                selected = currentRoute == KinoXRoutes.LIBRARY && selectedTab == LibraryTab.FOLDERS,
                activeIcon = Icons.Filled.Folder,
                inactiveIcon = Icons.Outlined.Folder,
                label = "Folders",
                accentColor = accentColor,
                onClick = { onSelectLibraryTab(LibraryTab.FOLDERS) },
                testTag = "nav_folders"
            )
            BottomNavItem(
                selected = currentRoute == KinoXRoutes.LIBRARY && selectedTab == LibraryTab.VIDEOS,
                activeIcon = Icons.Filled.VideoLibrary,
                inactiveIcon = Icons.Outlined.VideoLibrary,
                label = "Videos",
                accentColor = accentColor,
                onClick = { onSelectLibraryTab(LibraryTab.VIDEOS) },
                testTag = "nav_videos"
            )
            BottomNavItem(
                selected = currentRoute == KinoXRoutes.LIBRARY && selectedTab == LibraryTab.STREAMS,
                activeIcon = Icons.Filled.Public,
                inactiveIcon = Icons.Outlined.Public,
                label = "Streams",
                accentColor = accentColor,
                onClick = { onSelectLibraryTab(LibraryTab.STREAMS) },
                testTag = "nav_streams"
            )
            BottomNavItem(
                selected = currentRoute == KinoXRoutes.SETTINGS,
                activeIcon = Icons.Filled.Settings,
                inactiveIcon = Icons.Outlined.Settings,
                label = "Settings",
                accentColor = accentColor,
                onClick = onOpenSettings,
                testTag = "nav_settings"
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
            .clip(RoundedCornerShape(50))
            .background(if (selected) accentColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = if (selected) 16.dp else 14.dp, vertical = 9.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (selected) activeIcon else inactiveIcon,
            contentDescription = label,
            tint = if (selected) InkOnAccent else InkMuted,
            modifier = Modifier.size(21.dp)
        )
        if (selected) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = InkOnAccent
            )
        }
    }
}
