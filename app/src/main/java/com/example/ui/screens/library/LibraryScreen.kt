package com.example.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.FolderViewSize
import com.example.player.HomeQuickFilter
import com.example.player.SortOrder
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme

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
    onChangeHomeShowAllVideos: (Boolean) -> Unit,
    onChangeSortOrder: (SortOrder) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var topMenuExpanded by remember { mutableStateOf(false) }
    var browseDropdownExpanded by remember { mutableStateOf(false) }
    var sortSheetOpen by remember { mutableStateOf(false) }
    var playlistPickerVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    val isHomeRoot = selectedFolder == null && selectedPlaylist == null
    val isHomeDefault = isHomeRoot && activeQuickFilter == null
    val showAllVideos = settings.homeShowAllVideos

    // Compute smart Floating Resume target:
    // - Inside a Folder: latest played video inside THAT folder
    // - Inside a Playlist: latest played video inside that playlist
    // - On Home (All Folders / All Videos): latest played video across the whole app
    val resumeCandidate: Pair<VideoEntity, List<VideoEntity>>? = remember(
        selectedFolder,
        selectedPlaylist,
        activeQuickFilter,
        allVideos,
        folderVideos,
        selectedPlaylistVideos,
        recentlyPlayedVideos,
        recentlyAddedVideos,
        favoriteVideos,
        unplayedVideos
    ) {
        val (pool, fallbackFirst) = when {
            selectedFolder != null -> folderVideos to true
            selectedPlaylist != null -> selectedPlaylistVideos to false
            activeQuickFilter == HomeQuickFilter.RECENTLY_PLAYED -> recentlyPlayedVideos to false
            activeQuickFilter == HomeQuickFilter.RECENTLY_ADDED -> recentlyAddedVideos to false
            activeQuickFilter == HomeQuickFilter.FAVORITES -> favoriteVideos to false
            activeQuickFilter == HomeQuickFilter.UNPLAYED -> unplayedVideos to false
            activeQuickFilter == HomeQuickFilter.PLAYLISTS -> emptyList<VideoEntity>() to false
            else -> allVideos to false
        }
        val latest = pool
            .filter { it.lastPlayedAt > 0L || it.lastPositionMs > 0L }
            .maxByOrNull { maxOf(it.lastPlayedAt, if (it.lastPositionMs > 0L) 1L else 0L) }
        val chosen = latest ?: if (fallbackFirst) pool.firstOrNull() else null
        chosen?.let { it to pool }
    }

    when {
        sortSheetOpen -> BackHandler { sortSheetOpen = false }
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

    LaunchedEffect(selectedFolder?.treeUri, selectedPlaylist?.id, activeQuickFilter) {
        if (searchExpanded || searchQuery.isNotEmpty()) {
            searchExpanded = false
            onSearchQueryChange("")
        }
    }

    val palette = NexaTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // --- TOP HEADER ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    selectedFolder != null -> {
                        IconButton(onClick = { onOpenFolder(null) }, modifier = Modifier.testTag("folder_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to folders", tint = palette.inkPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedFolder.name,
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${folderVideos.size} VIDEOS",
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = accentColor
                            )
                        }
                    }
                    selectedPlaylist != null -> {
                        IconButton(onClick = { onOpenPlaylist(null) }, modifier = Modifier.testTag("playlist_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to playlists", tint = palette.inkPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPlaylist.name,
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${selectedPlaylistVideos.size} VIDEOS",
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = accentColor
                            )
                        }
                    }
                    else -> {
                        val headerTitle = when {
                            activeQuickFilter != null -> activeQuickFilter.label
                            showAllVideos -> "All Videos"
                            else -> "All Folders"
                        }
                        Text(
                            text = headerTitle,
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = palette.inkPrimary,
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

                // Folder Size Toggle (only when showing All Folders)
                if (isHomeDefault && !showAllVideos) {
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
                            tint = palette.inkPrimary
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
                        tint = if (searchExpanded) accentColor else palette.inkPrimary
                    )
                }

                Box {
                    IconButton(onClick = { topMenuExpanded = true }, modifier = Modifier.testTag("header_more_button")) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = palette.inkPrimary)
                    }
                    DropdownMenu(
                        expanded = topMenuExpanded,
                        onDismissRequest = { topMenuExpanded = false },
                        containerColor = palette.surfaceElevated
                    ) {
                        if (!hasMediaPermission) {
                            DropdownMenuItem(
                                text = { Text("Allow Device Video Access", fontFamily = InterFamily, color = accentColor, fontWeight = FontWeight.SemiBold) },
                                onClick = {
                                    topMenuExpanded = false
                                    onRequestPermission()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Refresh & Scan Folders", fontFamily = InterFamily, color = palette.inkPrimary) },
                            onClick = {
                                topMenuExpanded = false
                                onRescanAll()
                            }
                        )
                        if (isHomeDefault && !showAllVideos) {
                            FolderViewSize.entries.forEach { size ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Folder Size: ${size.label}",
                                            fontFamily = InterFamily,
                                            color = if (settings.folderViewSize == size) accentColor else palette.inkPrimary,
                                            fontWeight = if (settings.folderViewSize == size) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        topMenuExpanded = false
                                        onSelectFolderViewSize(size)
                                    }
                                )
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("Settings", fontFamily = InterFamily, color = palette.inkPrimary) },
                            onClick = {
                                topMenuExpanded = false
                                onOpenSettings()
                            }
                        )
                    }
                }
            }

            if (searchExpanded) {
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

            // --- SUB-HEADER ROW: Left Browse Toggle (All Folders ▾ / All Videos ▾) | Right Sort Button ---
            if (activeQuickFilter != HomeQuickFilter.PLAYLISTS) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isHomeRoot) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { browseDropdownExpanded = true }
                                    .padding(end = 8.dp, top = 7.dp, bottom = 7.dp)
                                    .testTag("home_browse_mode_toggle"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (showAllVideos) "All Videos" else "All Folders",
                                    fontFamily = InterFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Switch browse mode",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = browseDropdownExpanded,
                                onDismissRequest = { browseDropdownExpanded = false },
                                containerColor = palette.surfaceElevated
                            ) {
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = if (!showAllVideos && activeQuickFilter == null) accentColor else palette.inkSecondary
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "All Folders",
                                            fontFamily = InterFamily,
                                            color = if (!showAllVideos && activeQuickFilter == null) accentColor else palette.inkPrimary,
                                            fontWeight = if (!showAllVideos && activeQuickFilter == null) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        browseDropdownExpanded = false
                                        onChangeHomeShowAllVideos(false)
                                        if (activeQuickFilter != null) onSelectQuickFilter(null)
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.VideoLibrary,
                                            contentDescription = null,
                                            tint = if (showAllVideos && activeQuickFilter == null) accentColor else palette.inkSecondary
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "All Videos",
                                            fontFamily = InterFamily,
                                            color = if (showAllVideos && activeQuickFilter == null) accentColor else palette.inkPrimary,
                                            fontWeight = if (showAllVideos && activeQuickFilter == null) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        browseDropdownExpanded = false
                                        onChangeHomeShowAllVideos(true)
                                        if (activeQuickFilter != null) onSelectQuickFilter(null)
                                    }
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { sortSheetOpen = true }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                            .testTag("library_sort_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sort",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.5.sp,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (isHomeRoot) {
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

            Spacer(modifier = Modifier.height(10.dp))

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
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All (${selectedPlaylistVideos.size})", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color.White)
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
                        emptySubtitle = "Play any video from your library and it will appear here.",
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
                    showAllVideos -> VideoFlatList(
                        videos = allVideos,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        emptyTitle = "No Videos Found",
                        emptySubtitle = "No matching videos were found on your device.",
                        emptyActionLabel = "Rescan Folders",
                        onEmptyAction = onRescanAll,
                        onPlayVideo = { onPlayVideo(it, allVideos) },
                        onPlayFromStart = { onPlayFromStart(it, allVideos) },
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { playlistPickerVideo = it },
                        onMoveToVault = onMoveToVault,
                        onRemoveVideo = onRemoveVideo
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

        // --- FLOATING RESUME BUTTON (above Footer) ---
        if (resumeCandidate != null && !searchExpanded && !sortSheetOpen) {
            val (video, queueList) = resumeCandidate
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 16.dp)
                    .shadow(elevation = 8.dp, shape = RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor)
                    .clickable { onPlayVideo(video, queueList) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("floating_resume_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume ${video.title}",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Resume",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // --- COMPACT SORT BOTTOM SHEET (instant, zero animations) ---
        if (sortSheetOpen) {
            LibrarySortBottomSheet(
                currentOrder = settings.sortOrder,
                accentColor = accentColor,
                onSelectOrder = { order ->
                    onChangeSortOrder(order)
                    sortSheetOpen = false
                },
                onDismiss = { sortSheetOpen = false }
            )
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

@Composable
private fun LibrarySortBottomSheet(
    currentOrder: SortOrder,
    accentColor: Color,
    onSelectOrder: (SortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(palette.surfaceElevated)
                .border(
                    width = 1.dp,
                    color = palette.borderPopover,
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
                )
                .clickable(
                    interactionSource = sheetInteraction,
                    indication = null,
                    onClick = {}
                )
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .testTag("library_sort_sheet")
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 14.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.lineSubtle)
            )

            Text(
                text = "Sort by",
                fontFamily = InterFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkSecondary,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            SortOrder.entries.forEach { order ->
                val selected = order == currentOrder
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) palette.accentSoft else Color.Transparent)
                        .clickable { onSelectOrder(order) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .border(
                                width = 2.dp,
                                color = if (selected) accentColor else palette.inkSecondary.copy(alpha = 0.65f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = order.label,
                        fontFamily = InterFamily,
                        fontSize = 14.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) accentColor else palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
