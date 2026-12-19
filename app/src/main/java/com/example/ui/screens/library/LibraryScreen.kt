package com.example.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.FolderViewSize
import com.example.player.HomeQuickFilter
import com.example.player.SortOrder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceElevated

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
        if (searchExpanded) runCatching { searchFocusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                selectedFolder != null -> {
                    IconButton(onClick = { onOpenFolder(null) }, modifier = Modifier.testTag("folder_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to folders", tint = InkPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedFolder.name,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("${folderVideos.size} VIDEOS", style = MaterialTheme.typography.labelSmall, color = accentColor)
                    }
                }
                selectedPlaylist != null -> {
                    IconButton(onClick = { onOpenPlaylist(null) }, modifier = Modifier.testTag("playlist_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to playlists", tint = InkPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedPlaylist.name,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("${selectedPlaylistVideos.size} VIDEOS", style = MaterialTheme.typography.labelSmall, color = accentColor)
                    }
                }
                else -> {
                    Text(
                        text = "All Folders",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isScanning) {
                CircularProgressIndicator(color = accentColor, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
            }

            // Folder Size Toggle (LIST -> COMPACT -> LARGE -> LIST)
            if (selectedFolder == null && selectedPlaylist == null && activeQuickFilter == null) {
                val toggleIcon = when (settings.folderViewSize) {
                    FolderViewSize.LIST -> Icons.Rounded.GridView
                    FolderViewSize.COMPACT -> Icons.Rounded.OpenInFull
                    FolderViewSize.LARGE -> Icons.AutoMirrored.Rounded.ViewList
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

            Box {
                IconButton(onClick = { topMenuExpanded = true }, modifier = Modifier.testTag("header_more_button")) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = InkPrimary)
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

        if (selectedFolder == null && selectedPlaylist == null) {
            Spacer(modifier = Modifier.height(10.dp))
            QuickFilterStrip(
                activeFilter = activeQuickFilter,
                accentColor = accentColor,
                onSelect = { filter ->
                    if (filter == HomeQuickFilter.PRIVATE_VAULT) onOpenVault()
                    else onSelectQuickFilter(filter)
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                selectedFolder != null -> VideoFlatList(
                    videos = folderVideos,
                    imageLoader = videoImageLoader,
                    accentColor = accentColor,
                    emptyTitle = "Folder Is Empty",
                    emptySubtitle = "No matching videos found in this folder.",
                    emptyActionLabel = "Rescan",
                    onEmptyAction = { onRescanFolder(selectedFolder) },
                    onPlayVideo = { onPlayVideo(it, folderVideos) },
                    onPlayFromStart = { onPlayFromStart(it, folderVideos) },
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = { playlistPickerVideo = it },
                    onMoveToVault = onMoveToVault,
                    onRemoveVideo = onRemoveVideo
                )
                selectedPlaylist != null -> Column(modifier = Modifier.fillMaxSize()) {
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
                        onPlayVideo = { onPlayVideo(it, selectedPlaylistVideos) },
                        onPlayFromStart = { onPlayFromStart(it, selectedPlaylistVideos) },
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { playlistPickerVideo = it },
                        onMoveToVault = onMoveToVault,
                        onRemoveVideo = { onRemoveVideoFromPlaylist(selectedPlaylist.id, it.uri) }
                    )
                }
                activeQuickFilter == HomeQuickFilter.RECENTLY_PLAYED -> VideoFlatList(
                    videos = recentlyPlayedVideos,
                    imageLoader = videoImageLoader,
                    accentColor = accentColor,
                    emptyTitle = "No Recently Played Videos",
                    emptySubtitle = "Play any video from All Folders and it will appear here.",
                    emptyActionLabel = "View All Folders",
                    onEmptyAction = { onSelectQuickFilter(null) },
                    onPlayVideo = { onPlayVideo(it, recentlyPlayedVideos) },
                    onPlayFromStart = { onPlayFromStart(it, recentlyPlayedVideos) },
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = { playlistPickerVideo = it },
                    onMoveToVault = onMoveToVault,
                    onRemoveVideo = onRemoveVideo
                )
                activeQuickFilter == HomeQuickFilter.RECENTLY_ADDED -> VideoFlatList(
                    videos = recentlyAddedVideos,
                    imageLoader = videoImageLoader,
                    accentColor = accentColor,
                    emptyTitle = "No Videos Found",
                    emptySubtitle = "Rescan device folders to load videos.",
                    emptyActionLabel = "Rescan Folders",
                    onEmptyAction = onRescanAll,
                    onPlayVideo = { onPlayVideo(it, recentlyAddedVideos) },
                    onPlayFromStart = { onPlayFromStart(it, recentlyAddedVideos) },
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = { playlistPickerVideo = it },
                    onMoveToVault = onMoveToVault,
                    onRemoveVideo = onRemoveVideo
                )
                activeQuickFilter == HomeQuickFilter.FAVORITES -> VideoFlatList(
                    videos = favoriteVideos,
                    imageLoader = videoImageLoader,
                    accentColor = accentColor,
                    emptyTitle = "No Favorites Yet",
                    emptySubtitle = "Tap the heart icon on any video to mark it as a favorite.",
                    emptyActionLabel = "Browse Folders",
                    onEmptyAction = { onSelectQuickFilter(null) },
                    onPlayVideo = { onPlayVideo(it, favoriteVideos) },
                    onPlayFromStart = { onPlayFromStart(it, favoriteVideos) },
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = { playlistPickerVideo = it },
                    onMoveToVault = onMoveToVault,
                    onRemoveVideo = onRemoveVideo
                )
                activeQuickFilter == HomeQuickFilter.UNPLAYED -> VideoFlatList(
                    videos = unplayedVideos,
                    imageLoader = videoImageLoader,
                    accentColor = accentColor,
                    emptyTitle = "All Videos Played",
                    emptySubtitle = "Every video in your library has been started.",
                    emptyActionLabel = "View All Folders",
                    onEmptyAction = { onSelectQuickFilter(null) },
                    onPlayVideo = { onPlayVideo(it, unplayedVideos) },
                    onPlayFromStart = { onPlayFromStart(it, unplayedVideos) },
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = { playlistPickerVideo = it },
                    onMoveToVault = onMoveToVault,
                    onRemoveVideo = onRemoveVideo
                )
                activeQuickFilter == HomeQuickFilter.PLAYLISTS -> PlaylistsContent(
                    playlists = playlists,
                    accentColor = accentColor,
                    onCreateNewClick = { showNewPlaylistDialog = true },
                    onOpenPlaylist = onOpenPlaylist,
                    onDeletePlaylist = onDeletePlaylist
                )
                else -> FoldersContent(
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

    playlistPickerVideo?.let { targetVideo ->
        AddToPlaylistDialog(
            targetVideo = targetVideo,
            playlists = playlists,
            accentColor = accentColor,
            onAddExisting = onAddVideoToPlaylist,
            onCreateAndAdd = onCreatePlaylist,
            onDismiss = { playlistPickerVideo = null }
        )
    }

    if (showNewPlaylistDialog) {
        NewPlaylistDialog(
            accentColor = accentColor,
            onCreate = { onCreatePlaylist(it, null) },
            onDismiss = { showNewPlaylistDialog = false }
        )
    }
}
