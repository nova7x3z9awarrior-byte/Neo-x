package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.FolderViewSize
import com.example.player.HomeQuickFilter
import com.example.player.SortOrder
import com.example.ui.components.FolderFlatRow
import com.example.ui.components.FolderTabTile
import com.example.ui.components.ResumeCapsulePill
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfacePill
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize
import com.example.utils.formatResolutionTag

@Composable
fun LibraryScreen(
    selectedFolder: FolderEntity?,
    selectedPlaylist: PlaylistWithCount?,
    activeQuickFilter: HomeQuickFilter?,
    folders: List<FolderEntity>,
    allVideos: List<VideoEntity>,
    folderVideos: List<VideoEntity>,
    recentlyPlayedVideos: List<VideoEntity>,
    recentlyAddedVideos: List<VideoEntity>,
    favoriteVideos: List<VideoEntity>,
    unplayedVideos: List<VideoEntity>,
    playlists: List<PlaylistWithCount>,
    selectedPlaylistVideos: List<VideoEntity>,
    lastPlayedVideo: VideoEntity?,
    searchQuery: String,
    isScanning: Boolean,
    hasMediaPermission: Boolean,
    settings: PlayerSettings,
    accentColor: Color,
    videoImageLoader: ImageLoader,
    onOpenFolder: (FolderEntity?) -> Unit,
    onSelectQuickFilter: (HomeQuickFilter?) -> Unit,
    onOpenPlaylist: (PlaylistWithCount?) -> Unit,
    onCreatePlaylist: (String, String?) -> Unit,
    onDeletePlaylist: (PlaylistWithCount) -> Unit,
    onAddVideoToPlaylist: (Long, String) -> Unit,
    onRemoveVideoFromPlaylist: (Long, String) -> Unit,
    onOpenVault: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onRescanAll: () -> Unit,
    onRescanFolder: (FolderEntity) -> Unit,
    onRemoveFolder: (FolderEntity) -> Unit,
    onPlayVideo: (VideoEntity, List<VideoEntity>) -> Unit,
    onPlayFromStart: (VideoEntity, List<VideoEntity>) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onMoveToVault: (VideoEntity) -> Unit,
    onRemoveVideo: (VideoEntity) -> Unit,
    onCycleFolderViewSize: () -> Unit,
    onSelectFolderViewSize: (FolderViewSize) -> Unit,
    onChangeSortOrder: (SortOrder) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var topMenuExpanded by remember { mutableStateOf(false) }
    var playlistPickerVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    when {
        searchExpanded -> BackHandler {
            searchExpanded = false
            onSearchQueryChange("")
        }
        selectedPlaylist != null -> BackHandler { onOpenPlaylist(null) }
        selectedFolder != null -> BackHandler { onOpenFolder(null) }
        activeQuickFilter != null -> BackHandler { onSelectQuickFilter(null) }
    }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    // Plain Obsidian background — ZERO cards behind folders or lists
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Clean Header: "All Folders" (no logo), Folder Size Toggle + Search + Three-Dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                selectedFolder != null -> {
                    IconButton(
                        onClick = { onOpenFolder(null) },
                        modifier = Modifier.testTag("folder_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to folders",
                            tint = InkPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedFolder.name,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${folderVideos.size} VIDEOS",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }
                selectedPlaylist != null -> {
                    IconButton(
                        onClick = { onOpenPlaylist(null) },
                        modifier = Modifier.testTag("playlist_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to playlists",
                            tint = InkPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedPlaylist.name,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${selectedPlaylistVideos.size} VIDEOS",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }
                else -> {
                    Text(
                        text = "All Folders",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isScanning) {
                CircularProgressIndicator(
                    color = accentColor,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            // Folder Size Toggle (Compact 2-col -> Large 1-col -> List)
            if (selectedFolder == null && selectedPlaylist == null && activeQuickFilter == null) {
                val toggleIcon = when (settings.folderViewSize) {
                    FolderViewSize.COMPACT -> Icons.Rounded.OpenInFull
                    FolderViewSize.LARGE -> Icons.AutoMirrored.Rounded.ViewList
                    FolderViewSize.LIST -> Icons.Rounded.GridView
                }
                IconButton(
                    onClick = onCycleFolderViewSize,
                    modifier = Modifier.testTag("toggle_folder_view_button")
                ) {
                    Icon(
                        imageVector = toggleIcon,
                        contentDescription = "Change folder size (${settings.folderViewSize.label})",
                        tint = InkPrimary
                    )
                }
            }

            // Search Icon Button
            IconButton(
                onClick = {
                    if (searchExpanded) {
                        searchExpanded = false
                        onSearchQueryChange("")
                    } else {
                        searchExpanded = true
                    }
                },
                modifier = Modifier.testTag("header_search_button")
            ) {
                Icon(
                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = if (searchExpanded) accentColor else InkPrimary
                )
            }

            // Three-Dots Menu Button
            Box {
                IconButton(
                    onClick = { topMenuExpanded = true },
                    modifier = Modifier.testTag("header_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Menu",
                        tint = InkPrimary
                    )
                }
                DropdownMenu(
                    expanded = topMenuExpanded,
                    onDismissRequest = { topMenuExpanded = false },
                    containerColor = SurfaceElevated
                ) {
                    if (!hasMediaPermission) {
                        DropdownMenuItem(
                            text = { Text("Allow Device Video Access", color = accentColor, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                topMenuExpanded = false
                                onRequestPermission()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Refresh & Scan Folders", color = InkPrimary) },
                        onClick = {
                            topMenuExpanded = false
                            onRescanAll()
                        }
                    )
                    if (selectedFolder == null && selectedPlaylist == null && activeQuickFilter == null) {
                        FolderViewSize.entries.forEach { size ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Folder Size: ${size.label}",
                                        color = if (settings.folderViewSize == size) accentColor else InkPrimary,
                                        fontWeight = if (settings.folderViewSize == size) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    topMenuExpanded = false
                                    onSelectFolderViewSize(size)
                                }
                            )
                        }
                    } else if (selectedFolder != null) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Sort: ${order.label}",
                                        color = if (order == settings.sortOrder) accentColor else InkPrimary,
                                        fontWeight = if (order == settings.sortOrder) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    topMenuExpanded = false
                                    onChangeSortOrder(order)
                                }
                            )
                        }
                    }
                    DropdownMenuItem(
                        text = { Text("Player Settings", color = InkPrimary) },
                        onClick = {
                            topMenuExpanded = false
                            onOpenSettings()
                        }
                    )
                }
            }
        }

        // Expandable Search Bar — only visible when Search icon is clicked
        AnimatedVisibility(
            visible = searchExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(modifier = Modifier.height(10.dp))
                SearchPillBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    accentColor = accentColor,
                    focusRequester = searchFocusRequester,
                    onClose = {
                        searchExpanded = false
                        onSearchQueryChange("")
                    }
                )
            }
        }

        // Architectural KinoX Quick-Access Strip below Header (NOT oval screenshot pills)
        if (selectedFolder == null && selectedPlaylist == null) {
            Spacer(modifier = Modifier.height(10.dp))
            QuickFilterStrip(
                activeFilter = activeQuickFilter,
                accentColor = accentColor,
                onSelect = { filter ->
                    if (filter == HomeQuickFilter.PRIVATE_VAULT) {
                        onOpenVault()
                    } else {
                        onSelectQuickFilter(filter)
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Continue Watching Pill (only on main All Folders view)
        if (selectedFolder == null && selectedPlaylist == null && activeQuickFilter == null && lastPlayedVideo != null) {
            val frac = remember(lastPlayedVideo.lastPositionMs, lastPlayedVideo.durationMs) {
                if (lastPlayedVideo.durationMs > 0L) {
                    (lastPlayedVideo.lastPositionMs.toFloat() / lastPlayedVideo.durationMs.toFloat()).coerceIn(0.05f, 1f)
                } else 0.1f
            }
            ResumeCapsulePill(
                title = lastPlayedVideo.title,
                progressText = remember(lastPlayedVideo.lastPositionMs) { formatDurationMs(lastPlayedVideo.lastPositionMs) },
                progressFraction = frac,
                accentColor = accentColor,
                onClick = {
                    val queue = allVideos.ifEmpty { listOf(lastPlayedVideo) }
                    onPlayVideo(lastPlayedVideo, queue)
                },
                modifier = Modifier.testTag("resume_capsule_pill")
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Main Content directly on plain Obsidian background
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                selectedFolder != null -> {
                    VideoFlatList(
                        videos = folderVideos,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        emptyTitle = "Folder Is Empty",
                        emptySubtitle = "No matching videos found in this folder.",
                        emptyActionLabel = "Rescan",
                        onEmptyAction = { onRescanFolder(selectedFolder) },
                        onPlayVideo = { vid -> onPlayVideo(vid, folderVideos) },
                        onPlayFromStart = { vid -> onPlayFromStart(vid, folderVideos) },
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { vid -> playlistPickerVideo = vid },
                        onMoveToVault = onMoveToVault,
                        onRemoveVideo = onRemoveVideo
                    )
                }
                selectedPlaylist != null -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (selectedPlaylistVideos.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accentColor)
                                    .clickable { onPlayVideo(selectedPlaylistVideos.first(), selectedPlaylistVideos) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All (${selectedPlaylistVideos.size})", style = MaterialTheme.typography.labelLarge, color = InkOnAccent)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        VideoFlatList(
                            videos = selectedPlaylistVideos,
                            imageLoader = videoImageLoader,
                            accentColor = accentColor,
                            emptyTitle = "Playlist Is Empty",
                            emptySubtitle = "Open any video's menu and choose Add to Playlist.",
                            emptyActionLabel = "Browse Folders",
                            onEmptyAction = {
                                onOpenPlaylist(null)
                                onSelectQuickFilter(null)
                            },
                            onPlayVideo = { vid -> onPlayVideo(vid, selectedPlaylistVideos) },
                            onPlayFromStart = { vid -> onPlayFromStart(vid, selectedPlaylistVideos) },
                            onToggleFavorite = onToggleFavorite,
                            onAddToPlaylist = { vid -> playlistPickerVideo = vid },
                            onMoveToVault = onMoveToVault,
                            onRemoveVideo = { vid -> onRemoveVideoFromPlaylist(selectedPlaylist.id, vid.uri) }
                        )
                    }
                }
                activeQuickFilter == HomeQuickFilter.RECENTLY_PLAYED -> {
                    VideoFlatList(
                        videos = recentlyPlayedVideos,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        emptyTitle = "No Recently Played Videos",
                        emptySubtitle = "Play any video from All Folders and it will appear here.",
                        emptyActionLabel = "View All Folders",
                        onEmptyAction = { onSelectQuickFilter(null) },
                        onPlayVideo = { vid -> onPlayVideo(vid, recentlyPlayedVideos) },
                        onPlayFromStart = { vid -> onPlayFromStart(vid, recentlyPlayedVideos) },
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { vid -> playlistPickerVideo = vid },
                        onMoveToVault = onMoveToVault,
                        onRemoveVideo = onRemoveVideo
                    )
                }
                activeQuickFilter == HomeQuickFilter.RECENTLY_ADDED -> {
                    VideoFlatList(
                        videos = recentlyAddedVideos,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        emptyTitle = "No Videos Found",
                        emptySubtitle = "Rescan device folders to load videos.",
                        emptyActionLabel = "Rescan Folders",
                        onEmptyAction = onRescanAll,
                        onPlayVideo = { vid -> onPlayVideo(vid, recentlyAddedVideos) },
                        onPlayFromStart = { vid -> onPlayFromStart(vid, recentlyAddedVideos) },
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { vid -> playlistPickerVideo = vid },
                        onMoveToVault = onMoveToVault,
                        onRemoveVideo = onRemoveVideo
                    )
                }
                activeQuickFilter == HomeQuickFilter.FAVORITES -> {
                    VideoFlatList(
                        videos = favoriteVideos,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        emptyTitle = "No Favorites Yet",
                        emptySubtitle = "Tap the heart icon on any video to mark it as a favorite.",
                        emptyActionLabel = "Browse Folders",
                        onEmptyAction = { onSelectQuickFilter(null) },
                        onPlayVideo = { vid -> onPlayVideo(vid, favoriteVideos) },
                        onPlayFromStart = { vid -> onPlayFromStart(vid, favoriteVideos) },
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { vid -> playlistPickerVideo = vid },
                        onMoveToVault = onMoveToVault,
                        onRemoveVideo = onRemoveVideo
                    )
                }
                activeQuickFilter == HomeQuickFilter.UNPLAYED -> {
                    VideoFlatList(
                        videos = unplayedVideos,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        emptyTitle = "All Videos Played",
                        emptySubtitle = "Every video in your library has been started.",
                        emptyActionLabel = "View All Folders",
                        onEmptyAction = { onSelectQuickFilter(null) },
                        onPlayVideo = { vid -> onPlayVideo(vid, unplayedVideos) },
                        onPlayFromStart = { vid -> onPlayFromStart(vid, unplayedVideos) },
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { vid -> playlistPickerVideo = vid },
                        onMoveToVault = onMoveToVault,
                        onRemoveVideo = onRemoveVideo
                    )
                }
                activeQuickFilter == HomeQuickFilter.PLAYLISTS -> {
                    PlaylistsContent(
                        playlists = playlists,
                        accentColor = accentColor,
                        onCreateNewClick = { showNewPlaylistDialog = true },
                        onOpenPlaylist = onOpenPlaylist,
                        onDeletePlaylist = onDeletePlaylist
                    )
                }
                else -> {
                    FoldersContent(
                        folders = folders,
                        viewSize = settings.folderViewSize,
                        hasMediaPermission = hasMediaPermission,
                        isScanning = isScanning,
                        accentColor = accentColor,
                        onOpenFolder = { onOpenFolder(it) },
                        onRequestPermission = onRequestPermission,
                        onRescanAll = onRescanAll,
                        onRescanFolder = onRescanFolder,
                        onRemoveFolder = onRemoveFolder
                    )
                }
            }
        }
    }

    // Add to Playlist Picker Dialog
    playlistPickerVideo?.let { targetVideo ->
        var newListName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { playlistPickerVideo = null },
            containerColor = SurfaceElevated,
            title = { Text("Add to Playlist", color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (playlists.isNotEmpty()) {
                        playlists.forEach { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceCarbon)
                                    .clickable {
                                        onAddVideoToPlaylist(pl.id, targetVideo.uri)
                                        playlistPickerVideo = null
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(pl.name, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("${pl.videoCount}", style = MaterialTheme.typography.labelMedium, color = accentColor)
                            }
                        }
                        HorizontalDivider(color = SurfaceBorder, thickness = 0.7.dp)
                    }
                    OutlinedTextField(
                        value = newListName,
                        onValueChange = { newListName = it },
                        label = { Text("Create new playlist") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newListName.isNotBlank()) {
                            onCreatePlaylist(newListName, targetVideo.uri)
                            playlistPickerVideo = null
                        }
                    }
                ) {
                    Text("Create & Add", color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistPickerVideo = null }) {
                    Text("Close", color = InkSecondary)
                }
            }
        )
    }

    if (showNewPlaylistDialog) {
        var nameInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            containerColor = SurfaceElevated,
            title = { Text("New Playlist", color = InkPrimary) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            onCreatePlaylist(nameInput, null)
                            showNewPlaylistDialog = false
                        }
                    }
                ) {
                    Text("Create", color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }
}

/**
 * KinoX architectural quick-access strip directly below the header:
 * Matte rectangular tiles (10.dp corners) with hairline borders and bottom accent bar —
 * purposefully distinct from the oval pill style in the screenshot.
 */
@Composable
private fun QuickFilterStrip(
    activeFilter: HomeQuickFilter?,
    accentColor: Color,
    onSelect: (HomeQuickFilter) -> Unit
) {
    val items = remember {
        listOf(
            HomeQuickFilter.RECENTLY_PLAYED to Icons.Rounded.History,
            HomeQuickFilter.PRIVATE_VAULT to Icons.Rounded.Lock,
            HomeQuickFilter.RECENTLY_ADDED to Icons.Rounded.NewReleases,
            HomeQuickFilter.FAVORITES to Icons.Rounded.Favorite,
            HomeQuickFilter.PLAYLISTS to Icons.AutoMirrored.Rounded.PlaylistPlay,
            HomeQuickFilter.UNPLAYED to Icons.Rounded.PlayCircleOutline
        )
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_filter_strip")
    ) {
        items(items, key = { it.first.name }) { (filter, icon) ->
            QuickFilterTile(
                label = filter.label,
                icon = icon,
                selected = activeFilter == filter,
                accentColor = accentColor,
                onClick = { onSelect(filter) }
            )
        }
    }
}

@Composable
private fun QuickFilterTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    Column(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) accentColor.copy(alpha = 0.14f) else SurfaceCarbon)
            .border(
                width = if (selected) 1.2.dp else 1.dp,
                color = if (selected) accentColor else SurfaceBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("quick_filter_${label.lowercase().replace(' ', '_')}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accentColor else InkSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) InkPrimary else InkSecondary,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 26.dp else 0.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) accentColor else Color.Transparent)
        )
    }
}

@Composable
private fun PlaylistsContent(
    playlists: List<PlaylistWithCount>,
    accentColor: Color,
    onCreateNewClick: () -> Unit,
    onOpenPlaylist: (PlaylistWithCount) -> Unit,
    onDeletePlaylist: (PlaylistWithCount) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "new_playlist_action", contentType = "action") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCarbon)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onCreateNewClick)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("create_playlist_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Create New Playlist",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (playlists.isEmpty()) {
            item(key = "empty_playlists", contentType = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No playlists yet. Create one above or add any video via its options menu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(playlists, key = { it.id }, contentType = { "playlist_row" }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlaylist(pl) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCarbon),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = pl.name,
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pl.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${pl.videoCount} videos",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                    IconButton(onClick = { onDeletePlaylist(pl) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = SignalCoral)
                    }
                }
                HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.4f), thickness = 0.6.dp)
            }
        }
    }
}

@Composable
private fun FoldersContent(
    folders: List<FolderEntity>,
    viewSize: FolderViewSize,
    hasMediaPermission: Boolean,
    isScanning: Boolean,
    accentColor: Color,
    onOpenFolder: (FolderEntity) -> Unit,
    onRequestPermission: () -> Unit,
    onRescanAll: () -> Unit,
    onRescanFolder: (FolderEntity) -> Unit,
    onRemoveFolder: (FolderEntity) -> Unit
) {
    if (!hasMediaPermission && folders.isEmpty()) {
        PlainEmptyPrompt(
            title = "Allow Video Access",
            subtitle = "Grant media access so KinoX can scan your device folders and list all your videos automatically.",
            buttonLabel = "Grant Access",
            accentColor = accentColor,
            onActionClick = onRequestPermission
        )
        return
    }

    if (folders.isEmpty()) {
        if (isScanning) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = accentColor, strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Scanning video folders...", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                }
            }
        } else {
            PlainEmptyPrompt(
                title = "No Video Folders Found",
                subtitle = "No videos were detected on your device storage yet. Tap below to rescan folders.",
                buttonLabel = "Rescan Folders",
                accentColor = accentColor,
                onActionClick = onRescanAll
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        when (viewSize) {
            FolderViewSize.COMPACT, FolderViewSize.LARGE -> {
                val isLarge = viewSize == FolderViewSize.LARGE
                val columns = when {
                    isLarge && isWide -> 2
                    isLarge -> 1
                    isWide -> 3
                    else -> 2
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(folders, key = { it.treeUri }, contentType = { if (isLarge) "folder_large" else "folder_compact" }) { folder ->
                        FolderTabTile(
                            folder = folder,
                            isLarge = isLarge,
                            onClick = { onOpenFolder(folder) },
                            onRescan = { onRescanFolder(folder) },
                            onRemove = { onRemoveFolder(folder) }
                        )
                    }
                }
            }
            FolderViewSize.LIST -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(folders, key = { it.treeUri }, contentType = { "folder_list" }) { folder ->
                        FolderFlatRow(
                            folder = folder,
                            onClick = { onOpenFolder(folder) },
                            onRescan = { onRescanFolder(folder) },
                            onRemove = { onRemoveFolder(folder) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoFlatList(
    videos: List<VideoEntity>,
    imageLoader: ImageLoader,
    accentColor: Color,
    emptyTitle: String,
    emptySubtitle: String,
    emptyActionLabel: String,
    onEmptyAction: () -> Unit,
    onPlayVideo: (VideoEntity) -> Unit,
    onPlayFromStart: (VideoEntity) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onAddToPlaylist: (VideoEntity) -> Unit,
    onMoveToVault: (VideoEntity) -> Unit,
    onRemoveVideo: (VideoEntity) -> Unit
) {
    if (videos.isEmpty()) {
        PlainEmptyPrompt(
            title = emptyTitle,
            subtitle = emptySubtitle,
            buttonLabel = emptyActionLabel,
            accentColor = accentColor,
            onActionClick = onEmptyAction
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(videos, key = { it.uri }, contentType = { "video_row" }) { video ->
            VideoFlatRow(
                video = video,
                imageLoader = imageLoader,
                accentColor = accentColor,
                onClick = { onPlayVideo(video) },
                onPlayFromStart = { onPlayFromStart(video) },
                onToggleFavorite = { onToggleFavorite(video) },
                onAddToPlaylist = { onAddToPlaylist(video) },
                onMoveToVault = { onMoveToVault(video) },
                onRemove = { onRemoveVideo(video) }
            )
            HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.4f), thickness = 0.6.dp)
        }
    }
}

@Composable
private fun VideoFlatRow(
    video: VideoEntity,
    imageLoader: ImageLoader,
    accentColor: Color,
    onClick: () -> Unit,
    onPlayFromStart: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onMoveToVault: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    val parsedUri = remember(video.uri) { Uri.parse(video.uri) }
    val durationText = remember(video.durationMs) {
        if (video.durationMs > 0L) formatDurationMs(video.durationMs) else ""
    }
    val resTag = remember(video.width, video.height) {
        formatResolutionTag(video.width, video.height)
    }
    val sizeText = remember(video.sizeBytes) {
        if (video.sizeBytes > 0L) formatFileSize(video.sizeBytes) else ""
    }
    val playedText = remember(video.lastPositionMs) {
        if (video.lastPositionMs > 5_000L) "· ${formatDurationMs(video.lastPositionMs)}" else ""
    }
    val progressFraction = remember(video.durationMs, video.lastPositionMs) {
        if (video.durationMs > 0L && video.lastPositionMs > 2_000L) {
            (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0.03f, 1f)
        } else 0f
    }

    val thumbRequest = remember(video.uri) {
        ImageRequest.Builder(context)
            .data(parsedUri)
            .memoryCacheKey(video.uri)
            .size(320, 180)
            .videoFrameMillis(2000L)
            .crossfade(false)
            .build()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag("video_row_${video.title}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(116.dp)
                .height(68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCarbon)
        ) {
            AsyncImage(
                model = thumbRequest,
                imageLoader = imageLoader,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
            }

            if (durationText.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = durationText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = InkPrimary
                    )
                }
            }

            if (progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(SurfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .height(3.dp)
                            .background(accentColor)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (resTag.isNotBlank()) {
                    Text(
                        text = resTag,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = InkOnAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (sizeText.isNotEmpty()) {
                    Text(
                        text = sizeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
                if (playedText.isNotEmpty()) {
                    Text(
                        text = playedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
            }
        }

        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = if (video.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (video.isFavorite) SignalCoral else InkMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Video options", tint = InkSecondary)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SurfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Play from beginning", color = InkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onPlayFromStart()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Add to Playlist", color = InkPrimary) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = accentColor) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Move to Private Vault", color = InkPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = accentColor) },
                    onClick = {
                        menuExpanded = false
                        onMoveToVault()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Hide from list", color = SignalCoral) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    }
                )
            }
        }
    }
}

@Composable
private fun SearchPillBar(
    query: String,
    onQueryChange: (String) -> Unit,
    accentColor: Color,
    focusRequester: FocusRequester,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfacePill)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = accentColor, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("Search folders or videos...", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(accentColor),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("search_input")
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Close search", tint = InkSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun PlainEmptyPrompt(
    title: String,
    subtitle: String,
    buttonLabel: String,
    accentColor: Color,
    onActionClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.FolderOpen,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(accentColor)
                .clickable(onClick = onActionClick)
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .testTag("empty_action_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(buttonLabel, style = MaterialTheme.typography.labelLarge, color = InkOnAccent)
        }
    }
}
