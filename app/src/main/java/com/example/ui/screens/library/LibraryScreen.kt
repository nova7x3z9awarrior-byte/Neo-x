package com.example.ui.screens.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.ImageLoader
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.FolderViewSize
import com.example.player.HomeQuickFilter
import com.example.player.SortOrder
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaFolderLockIcon
import com.example.ui.theme.NexaPlayTriangleIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.NexaTrashIcon
import com.example.ui.theme.onAccentColor
import com.example.utils.formatFileSize
import java.io.File

@Composable
fun LibraryScreen(
    selectedFolder: FolderEntity?,
    selectedPlaylist: PlaylistWithCount?,
    activeQuickFilter: HomeQuickFilter?,
    folders: List<FolderEntity>,
    folderSizesBytes: Map<String, Long>,
    newVideoCountsByFolder: Map<String, Int> = emptyMap(),
    rawVideos: List<VideoEntity>,
    allVideos: List<VideoEntity>,
    folderVideos: List<VideoEntity>,
    recentlyPlayedVideos: List<VideoEntity>,
    recentlyAddedVideos: List<VideoEntity>,
    favoriteVideos: List<VideoEntity>,
    continueVideos: List<VideoEntity>,
    lastPlayedVideo: VideoEntity?,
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
    onCreatePlaylistWithVideos: (String, List<String>) -> Unit,
    onDeletePlaylist: (PlaylistWithCount) -> Unit,
    onAddVideosToPlaylist: (Long, List<String>) -> Unit,
    onRemoveVideoFromPlaylist: (Long, String) -> Unit,
    onOpenVault: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onRescanAll: () -> Unit,
    onRescanFolder: (FolderEntity) -> Unit,
    onRenameFolder: (FolderEntity, String) -> Unit,
    onRenameVideo: (VideoEntity, String) -> Unit,
    onHideFolder: (FolderEntity) -> Unit,
    onHideFolders: (List<FolderEntity>) -> Unit,
    onRemoveFolder: (FolderEntity) -> Unit,
    onDeleteFoldersBatch: (List<FolderEntity>) -> Unit,
    onPlayVideo: (VideoEntity, List<VideoEntity>) -> Unit,
    onPlayInBackground: (VideoEntity, List<VideoEntity>) -> Unit = onPlayVideo,
    onToggleFavorite: (VideoEntity) -> Unit,
    onMoveVideosToVault: (List<VideoEntity>) -> Unit,
    onRemoveVideo: (VideoEntity) -> Unit,
    onHideVideos: (List<VideoEntity>) -> Unit = {},
    onDeleteVideosBatch: (List<VideoEntity>) -> Unit,
    onSelectFolderViewSize: (FolderViewSize) -> Unit,
    onChangeHomeShowAllVideos: (Boolean) -> Unit,
    onChangeSortOrder: (SortOrder) -> Unit,
    onOpenSettings: () -> Unit,
    onGetSavedScroll: (String) -> Pair<Int, Int> = { 0 to 0 },
    onSaveScroll: (String, Int, Int) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val context = LocalContext.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var topMenuExpanded by remember { mutableStateOf(false) }
    var selectionOverflowExpanded by remember { mutableStateOf(false) }
    var browseDropdownExpanded by remember { mutableStateOf(false) }
    var sortSheetOpen by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<ActionSheetTarget?>(null) }
    var renameTarget by remember { mutableStateOf<ActionSheetTarget?>(null) }
    var propertiesTarget by remember { mutableStateOf<PropertiesDialogTarget?>(null) }
    var playlistTargetUris by remember { mutableStateOf<List<String>?>(null) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var deleteConfirmAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var vaultConfirmVideos by remember { mutableStateOf<List<VideoEntity>?>(null) }

    var selectedFolderUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedVideoUris by remember { mutableStateOf<Set<String>>(emptySet()) }

    val searchFocusRequester = remember { FocusRequester() }
    val folderNamesByUri = remember(folders) { folders.associate { it.treeUri to it.name } }

    val isHomeRoot = selectedFolder == null && selectedPlaylist == null
    val isHomeDefault = isHomeRoot && activeQuickFilter == null
    val showAllVideos = settings.homeShowAllVideos
    val isFolderSelectionMode = selectedFolderUris.isNotEmpty()
    val isVideoSelectionMode = selectedVideoUris.isNotEmpty()
    val isAnySelectionMode = isFolderSelectionMode || isVideoSelectionMode

    val currentVisibleVideos: List<VideoEntity> = remember(
        selectedFolder,
        selectedPlaylist,
        activeQuickFilter,
        showAllVideos,
        folderVideos,
        selectedPlaylistVideos,
        recentlyPlayedVideos,
        recentlyAddedVideos,
        favoriteVideos,
        continueVideos,
        allVideos
    ) {
        when {
            selectedFolder != null -> folderVideos
            selectedPlaylist != null -> selectedPlaylistVideos
            activeQuickFilter == HomeQuickFilter.RECENTLY_PLAYED -> recentlyPlayedVideos
            activeQuickFilter == HomeQuickFilter.RECENTLY_ADDED -> recentlyAddedVideos
            activeQuickFilter == HomeQuickFilter.FAVORITES -> favoriteVideos
            activeQuickFilter == HomeQuickFilter.CONTINUE_PLAY -> continueVideos
            activeQuickFilter == HomeQuickFilter.PLAYLISTS -> emptyList()
            showAllVideos -> allVideos
            else -> emptyList()
        }
    }

    val resumeCandidate: Pair<VideoEntity, List<VideoEntity>>? = remember(
        selectedFolder,
        selectedPlaylist,
        activeQuickFilter,
        folderVideos,
        selectedPlaylistVideos,
        currentVisibleVideos,
        lastPlayedVideo,
        allVideos
    ) {
        when {
            selectedFolder != null -> {
                val latest = folderVideos.filter { it.lastPlayedAt > 0L || it.lastPositionMs > 0L }
                    .maxByOrNull { maxOf(it.lastPlayedAt, if (it.lastPositionMs > 0L) 1L else 0L) }
                    ?: folderVideos.firstOrNull()
                latest?.let { it to folderVideos }
            }
            selectedPlaylist != null -> {
                val latest = selectedPlaylistVideos.filter { it.lastPlayedAt > 0L || it.lastPositionMs > 0L }
                    .maxByOrNull { maxOf(it.lastPlayedAt, if (it.lastPositionMs > 0L) 1L else 0L) }
                    ?: selectedPlaylistVideos.firstOrNull()
                latest?.let { it to selectedPlaylistVideos }
            }
            activeQuickFilter != null && activeQuickFilter != HomeQuickFilter.PLAYLISTS -> {
                val latest = currentVisibleVideos.filter { it.lastPlayedAt > 0L || it.lastPositionMs > 0L }
                    .maxByOrNull { maxOf(it.lastPlayedAt, if (it.lastPositionMs > 0L) 1L else 0L) }
                    ?: currentVisibleVideos.firstOrNull()
                latest?.let { it to currentVisibleVideos }
            }
            else -> lastPlayedVideo?.let { it to (if (allVideos.isNotEmpty()) allVideos else rawVideos) }
        }
    }

    when {
        actionTarget != null -> BackHandler { actionTarget = null }
        sortSheetOpen -> BackHandler { sortSheetOpen = false }
        isAnySelectionMode -> BackHandler {
            selectedFolderUris = emptySet()
            selectedVideoUris = emptySet()
        }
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

    LaunchedEffect(selectedFolder?.treeUri, selectedPlaylist?.id, activeQuickFilter, showAllVideos) {
        selectedFolderUris = emptySet()
        selectedVideoUris = emptySet()
        if (searchExpanded || searchQuery.isNotEmpty()) {
            searchExpanded = false
            onSearchQueryChange("")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // --- TOP HEADER OR SELECTION TOOLBAR ---
            if (isAnySelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bgPlain)
                        .padding(start = 6.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
                        .heightIn(min = 48.dp)
                        .testTag("selection_toolbar"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        selectionOverflowExpanded = false
                        selectedFolderUris = emptySet()
                        selectedVideoUris = emptySet()
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = palette.inkPrimary)
                    }
                    val count = if (isFolderSelectionMode) selectedFolderUris.size else selectedVideoUris.size
                    Text(
                        text = "$count Selected",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp,
                        color = palette.inkPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    IconButton(
                        onClick = {
                            val vids = if (isFolderSelectionMode) {
                                rawVideos.filter { it.folderUri in selectedFolderUris }
                            } else {
                                currentVisibleVideos.filter { it.uri in selectedVideoUris }
                            }
                            if (vids.isNotEmpty()) vaultConfirmVideos = vids
                        },
                        modifier = Modifier
                            .semantics { contentDescription = "Move selected to Private Vault" }
                            .testTag("selection_move_to_vault")
                    ) {
                        NexaFolderLockIcon(
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isFolderSelectionMode) {
                                val targets = folders.filter { it.treeUri in selectedFolderUris }
                                val totalFiles = targets.sumOf { it.videoCount }
                                deleteConfirmAction = "$totalFiles video(s) will be removed from your KinoX library (device files stay untouched)." to {
                                    onDeleteFoldersBatch(targets)
                                    selectedFolderUris = emptySet()
                                }
                            } else if (selectedPlaylist != null) {
                                val targets = currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                val msg = "Remove ${targets.size} video(s) from \"${selectedPlaylist.name}\"?"
                                deleteConfirmAction = msg to {
                                    targets.forEach { onRemoveVideoFromPlaylist(selectedPlaylist.id, it.uri) }
                                    selectedVideoUris = emptySet()
                                }
                            } else {
                                val targets = currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                val msg = if (targets.size == 1) "1 video will be removed from your KinoX library (device file stays untouched)."
                                else "${targets.size} videos will be removed from your KinoX library (device files stay untouched)."
                                deleteConfirmAction = msg to {
                                    onDeleteVideosBatch(targets)
                                    selectedVideoUris = emptySet()
                                }
                            }
                        },
                        modifier = Modifier
                            .semantics { contentDescription = "Delete selected" }
                            .testTag("selection_delete")
                    ) {
                        NexaTrashIcon(
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { selectionOverflowExpanded = true },
                            modifier = Modifier.testTag("selection_more")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More selection options", tint = palette.inkPrimary)
                        }
                        DropdownMenu(
                            expanded = selectionOverflowExpanded,
                            onDismissRequest = { selectionOverflowExpanded = false },
                            containerColor = palette.surfaceElevated
                        ) {
                            DropdownMenuItem(
                                text = { Text("Play in background", fontFamily = InterFamily, color = palette.inkPrimary) },
                                onClick = {
                                    selectionOverflowExpanded = false
                                    val vids = if (isFolderSelectionMode) {
                                        rawVideos.filter { it.folderUri in selectedFolderUris }
                                    } else {
                                        currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                    }
                                    selectedFolderUris = emptySet()
                                    selectedVideoUris = emptySet()
                                    vids.firstOrNull()?.let { onPlayInBackground(it, vids) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Hide", fontFamily = InterFamily, color = palette.inkPrimary) },
                                onClick = {
                                    selectionOverflowExpanded = false
                                    if (isFolderSelectionMode) {
                                        val targets = folders.filter { it.treeUri in selectedFolderUris }
                                        selectedFolderUris = emptySet()
                                        onHideFolders(targets)
                                    } else {
                                        val targets = currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                        selectedVideoUris = emptySet()
                                        onHideVideos(targets)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share", fontFamily = InterFamily, color = palette.inkPrimary) },
                                onClick = {
                                    selectionOverflowExpanded = false
                                    val vids = if (isFolderSelectionMode) {
                                        rawVideos.filter { it.folderUri in selectedFolderUris }
                                    } else {
                                        currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                    }
                                    shareSelectedVideos(context, vids)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Properties", fontFamily = InterFamily, color = palette.inkPrimary) },
                                onClick = {
                                    selectionOverflowExpanded = false
                                    if (isFolderSelectionMode) {
                                        val targets = folders.filter { it.treeUri in selectedFolderUris }
                                        if (targets.size == 1) {
                                            val f = targets.first()
                                            propertiesTarget = PropertiesDialogTarget.SingleTarget(
                                                ActionSheetTarget.FolderTarget(f, folderSizesBytes[f.treeUri] ?: 0L)
                                            )
                                        } else if (targets.isNotEmpty()) {
                                            val sumSize = targets.sumOf { folderSizesBytes[it.treeUri] ?: 0L }
                                            propertiesTarget = PropertiesDialogTarget.BatchFoldersTarget(targets, sumSize)
                                        }
                                    } else {
                                        val targets = currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                        if (targets.size == 1) {
                                            val v = targets.first()
                                            val folderName = selectedFolder?.name
                                                ?: v.folderUri?.let { folderNamesByUri[it] }.orEmpty()
                                            propertiesTarget = PropertiesDialogTarget.SingleTarget(
                                                ActionSheetTarget.VideoTarget(v, folderName)
                                            )
                                        } else if (targets.isNotEmpty()) {
                                            val folderLabel = selectedFolder?.name
                                                ?: targets.firstOrNull()?.folderUri?.let { folderNamesByUri[it] }
                                                ?: "Multiple locations"
                                            propertiesTarget = PropertiesDialogTarget.BatchVideosTarget(targets, folderLabel)
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to playlist", fontFamily = InterFamily, color = palette.inkPrimary) },
                                onClick = {
                                    selectionOverflowExpanded = false
                                    val uris = if (isFolderSelectionMode) {
                                        rawVideos.filter { it.folderUri in selectedFolderUris }.map { it.uri }
                                    } else {
                                        selectedVideoUris.toList()
                                    }
                                    if (uris.isNotEmpty()) playlistTargetUris = uris
                                }
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
                ) {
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
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to All Folders", tint = palette.inkSilver)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedFolder.name,
                                        fontFamily = InterFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val totalBytes = folderSizesBytes[selectedFolder.treeUri] ?: 0L
                                    val sizeLabel = if (totalBytes > 0L) " · ${formatFileSize(totalBytes)}" else ""
                                    val totalInFolder = remember(rawVideos, selectedFolder.treeUri) {
                                        rawVideos.count { it.folderUri == selectedFolder.treeUri }
                                    }
                                    val countText = if (searchQuery.isNotBlank()) {
                                        "${folderVideos.size} of $totalInFolder videos$sizeLabel"
                                    } else {
                                        "${folderVideos.size} videos$sizeLabel"
                                    }
                                    Text(
                                        text = countText,
                                        fontFamily = InterFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 12.sp,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            selectedPlaylist != null -> {
                                IconButton(
                                    onClick = { onOpenPlaylist(null) },
                                    modifier = Modifier.testTag("playlist_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to playlists", tint = palette.inkSilver)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedPlaylist.name,
                                        fontFamily = InterFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${selectedPlaylistVideos.size} videos",
                                        fontFamily = InterFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 12.sp,
                                        color = palette.inkSecondary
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
                                contentDescription = "Search folders and videos",
                                tint = if (searchExpanded) accentColor else palette.inkSilver
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { topMenuExpanded = true },
                                modifier = Modifier.testTag("header_more_button")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = palette.inkSilver)
                            }
                            DropdownMenu(
                                expanded = topMenuExpanded,
                                onDismissRequest = { topMenuExpanded = false },
                                containerColor = palette.surfaceElevated
                            ) {
                                if (selectedFolder != null) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accentColor) },
                                        text = { Text("Refresh Folder", fontFamily = InterFamily, color = palette.inkPrimary) },
                                        onClick = {
                                            topMenuExpanded = false
                                            onRescanFolder(selectedFolder)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rename Folder", fontFamily = InterFamily, color = palette.inkSilver) },
                                        onClick = {
                                            topMenuExpanded = false
                                            renameTarget = ActionSheetTarget.FolderTarget(
                                                selectedFolder,
                                                folderSizesBytes[selectedFolder.treeUri] ?: 0L
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move to Private Vault", fontFamily = InterFamily, color = palette.inkSilver) },
                                        onClick = {
                                            topMenuExpanded = false
                                            if (folderVideos.isNotEmpty()) vaultConfirmVideos = folderVideos
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Hide Folder", fontFamily = InterFamily, color = palette.inkSecondary) },
                                        onClick = {
                                            topMenuExpanded = false
                                            onHideFolder(selectedFolder)
                                        }
                                    )
                                } else {
                                    if (!hasMediaPermission) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "Allow Video Access",
                                                    fontFamily = InterFamily,
                                                    color = accentColor,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            },
                                            onClick = {
                                                topMenuExpanded = false
                                                onRequestPermission()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accentColor) },
                                        text = { Text("Scan Media", fontFamily = InterFamily, color = palette.inkPrimary) },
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
                                                        text = "Folder Layout: ${size.label}",
                                                        fontFamily = InterFamily,
                                                        color = if (settings.folderViewSize == size) accentColor else palette.inkSilver,
                                                        fontWeight = if (settings.folderViewSize == size) FontWeight.SemiBold else FontWeight.Normal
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
                                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null, tint = palette.inkSilver) },
                                        text = { Text("Player Settings", fontFamily = InterFamily, color = palette.inkPrimary) },
                                        onClick = {
                                            topMenuExpanded = false
                                            onOpenSettings()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (searchExpanded) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(modifier = Modifier.padding(end = 8.dp, bottom = 4.dp)) {
                            SearchPillBar(
                                query = searchQuery,
                                onQueryChange = onSearchQueryChange,
                                accentColor = accentColor,
                                focusRequester = searchFocusRequester,
                                onClose = {
                                    searchExpanded = false
                                    onSearchQueryChange("")
                                },
                                placeholder = if (selectedFolder != null) "Search videos in this folder..." else "Search folders or videos..."
                            )
                        }
                    }
                }
            }

            if (selectedFolder != null || selectedPlaylist != null) {
                HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)
            }

            // --- HORIZONTAL QUICK-ACTION PILLS (Home root) ---
            if (isHomeRoot) {
                Spacer(modifier = Modifier.height(6.dp))
                QuickFilterStrip(
                    activeFilter = activeQuickFilter,
                    accentColor = accentColor,
                    onSelect = { filter ->
                        if (filter == HomeQuickFilter.PRIVATE_VAULT) onOpenVault()
                        else onSelectQuickFilter(filter)
                    }
                )
            }

            // --- SUB-HEADER ROW (Left Folders / All Videos toggle | Right Sort button) ---
            if (activeQuickFilter != HomeQuickFilter.PLAYLISTS && selectedPlaylist == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
                                    .padding(end = 8.dp, top = 6.dp, bottom = 6.dp)
                                    .testTag("home_browse_mode_toggle"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = if (showAllVideos) "All Videos" else "Folders",
                                    fontFamily = InterFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Switch browse mode",
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = browseDropdownExpanded,
                                onDismissRequest = { browseDropdownExpanded = false },
                                containerColor = palette.surfaceElevated
                            ) {
                                val foldersSelected = !showAllVideos && activeQuickFilter == null
                                val videosSelected = showAllVideos && activeQuickFilter == null
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.width(120.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Folders",
                                                fontFamily = InterFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (foldersSelected) palette.inkPrimary else palette.inkSilver
                                            )
                                            if (foldersSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(accentColor)
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        browseDropdownExpanded = false
                                        onChangeHomeShowAllVideos(false)
                                        if (activeQuickFilter != null) onSelectQuickFilter(null)
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.width(120.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "All Videos",
                                                fontFamily = InterFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (videosSelected) palette.inkPrimary else palette.inkSilver
                                            )
                                            if (videosSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(accentColor)
                                                )
                                            }
                                        }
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
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("library_sort_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (selectedFolder != null) "Sort: ${settings.sortOrder.shortLabel}" else settings.sortOrder.shortLabel,
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = palette.inkSilver,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (selectedFolder == null) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            if (isHomeRoot && activeQuickFilter != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Filtered by: ${activeQuickFilter.label}",
                        fontFamily = InterFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = accentColor
                    )
                    Text(
                        text = "Clear",
                        fontFamily = InterFamily,
                        fontSize = 12.sp,
                        color = palette.inkSecondary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelectQuickFilter(null) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("clear_quick_filter_button")
                    )
                }
            }

            // --- MAIN CONTENT LIST ---
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    selectedFolder != null -> VideoFlatList(
                        videos = folderVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        scrollKey = "folder_${selectedFolder.treeUri}",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        emptyTitle = "Folder Is Empty",
                        emptySubtitle = "No matching videos found in this folder.",
                        emptyActionLabel = "Rescan",
                        onEmptyAction = { onRescanFolder(selectedFolder) },
                        onPlayVideo = { onPlayVideo(it, folderVideos) },
                        onToggleSelectVideo = { v ->
                            selectedVideoUris = if (v.uri in selectedVideoUris) selectedVideoUris - v.uri
                            else selectedVideoUris + v.uri
                        },
                        onLongPressVideo = { v -> selectedVideoUris = selectedVideoUris + v.uri },
                        onMoreClick = { v ->
                            actionTarget = ActionSheetTarget.VideoTarget(v, selectedFolder.name)
                        }
                    )
                    selectedPlaylist != null -> Column(modifier = Modifier.fillMaxSize()) {
                        if (selectedPlaylistVideos.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor)
                                    .clickable { onPlayVideo(selectedPlaylistVideos.first(), selectedPlaylistVideos) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = onAccentColor(accentColor),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Play All (${selectedPlaylistVideos.size})",
                                    fontFamily = InterFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = onAccentColor(accentColor)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        VideoFlatList(
                            videos = selectedPlaylistVideos,
                            folderNamesByUri = folderNamesByUri,
                            detailedBadges = settings.detailedVideoBadges,
                            selectedVideoUris = selectedVideoUris,
                            imageLoader = videoImageLoader,
                            accentColor = accentColor,
                            sortOrder = settings.sortOrder,
                            scrollKey = "playlist_${selectedPlaylist.id}",
                            onGetSavedScroll = onGetSavedScroll,
                            onSaveScroll = onSaveScroll,
                            emptyTitle = "Playlist Is Empty",
                            emptySubtitle = "Open any video's menu and choose Add to Playlist.",
                            emptyActionLabel = "Browse Folders",
                            onEmptyAction = {
                                onOpenPlaylist(null)
                                onSelectQuickFilter(null)
                            },
                            onPlayVideo = { onPlayVideo(it, selectedPlaylistVideos) },
                            onToggleSelectVideo = { v ->
                                selectedVideoUris = if (v.uri in selectedVideoUris) selectedVideoUris - v.uri
                                else selectedVideoUris + v.uri
                            },
                            onLongPressVideo = { v -> selectedVideoUris = selectedVideoUris + v.uri },
                            onMoreClick = { v ->
                                actionTarget = ActionSheetTarget.VideoTarget(
                                    v,
                                    v.folderUri?.let { folderNamesByUri[it] } ?: selectedPlaylist.name
                                )
                            }
                        )
                    }
                    activeQuickFilter == HomeQuickFilter.RECENTLY_PLAYED -> VideoFlatList(
                        videos = recentlyPlayedVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        scrollKey = "filter_RECENTLY_PLAYED",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        emptyTitle = "No Recently Played Videos",
                        emptySubtitle = "Play any video from your library and it will appear here.",
                        emptyActionLabel = "View All Folders",
                        onEmptyAction = { onSelectQuickFilter(null) },
                        onPlayVideo = { onPlayVideo(it, recentlyPlayedVideos) },
                        onToggleSelectVideo = { v ->
                            selectedVideoUris = if (v.uri in selectedVideoUris) selectedVideoUris - v.uri
                            else selectedVideoUris + v.uri
                        },
                        onLongPressVideo = { v -> selectedVideoUris = selectedVideoUris + v.uri },
                        onMoreClick = { v ->
                            actionTarget = ActionSheetTarget.VideoTarget(v, v.folderUri?.let { folderNamesByUri[it] }.orEmpty())
                        }
                    )
                    activeQuickFilter == HomeQuickFilter.RECENTLY_ADDED -> VideoFlatList(
                        videos = recentlyAddedVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        scrollKey = "filter_RECENTLY_ADDED",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        emptyTitle = "No Videos Found",
                        emptySubtitle = "Rescan device folders to load videos.",
                        emptyActionLabel = "Rescan Folders",
                        onEmptyAction = onRescanAll,
                        onPlayVideo = { onPlayVideo(it, recentlyAddedVideos) },
                        onToggleSelectVideo = { v ->
                            selectedVideoUris = if (v.uri in selectedVideoUris) selectedVideoUris - v.uri
                            else selectedVideoUris + v.uri
                        },
                        onLongPressVideo = { v -> selectedVideoUris = selectedVideoUris + v.uri },
                        onMoreClick = { v ->
                            actionTarget = ActionSheetTarget.VideoTarget(v, v.folderUri?.let { folderNamesByUri[it] }.orEmpty())
                        }
                    )
                    activeQuickFilter == HomeQuickFilter.FAVORITES -> VideoFlatList(
                        videos = favoriteVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        scrollKey = "filter_FAVORITES",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        emptyTitle = "No Favorites Yet",
                        emptySubtitle = "Open any video menu and tap Add to Favorites.",
                        emptyActionLabel = "Browse Folders",
                        onEmptyAction = { onSelectQuickFilter(null) },
                        onPlayVideo = { onPlayVideo(it, favoriteVideos) },
                        onToggleSelectVideo = { v ->
                            selectedVideoUris = if (v.uri in selectedVideoUris) selectedVideoUris - v.uri
                            else selectedVideoUris + v.uri
                        },
                        onLongPressVideo = { v -> selectedVideoUris = selectedVideoUris + v.uri },
                        onMoreClick = { v ->
                            actionTarget = ActionSheetTarget.VideoTarget(v, v.folderUri?.let { folderNamesByUri[it] }.orEmpty())
                        }
                    )
                    activeQuickFilter == HomeQuickFilter.CONTINUE_PLAY -> VideoFlatList(
                        videos = continueVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        scrollKey = "filter_CONTINUE_PLAY",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        emptyTitle = "Nothing in Progress",
                        emptySubtitle = "Videos you pause partway through will appear here to resume.",
                        emptyActionLabel = "View All Folders",
                        onEmptyAction = { onSelectQuickFilter(null) },
                        onPlayVideo = { onPlayVideo(it, continueVideos) },
                        onToggleSelectVideo = { v ->
                            selectedVideoUris = if (v.uri in selectedVideoUris) selectedVideoUris - v.uri
                            else selectedVideoUris + v.uri
                        },
                        onLongPressVideo = { v -> selectedVideoUris = selectedVideoUris + v.uri },
                        onMoreClick = { v ->
                            actionTarget = ActionSheetTarget.VideoTarget(v, v.folderUri?.let { folderNamesByUri[it] }.orEmpty())
                        }
                    )
                    activeQuickFilter == HomeQuickFilter.PLAYLISTS -> PlaylistsContent(
                        playlists = playlists,
                        accentColor = accentColor,
                        scrollKey = "playlists_root",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onCreateNewClick = { showNewPlaylistDialog = true },
                        onOpenPlaylist = onOpenPlaylist,
                        onDeletePlaylist = onDeletePlaylist
                    )
                    showAllVideos -> VideoFlatList(
                        videos = allVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        scrollKey = "all_videos",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        emptyTitle = "No Videos Found",
                        emptySubtitle = "No matching videos were found on your device.",
                        emptyActionLabel = "Rescan Folders",
                        onEmptyAction = onRescanAll,
                        onPlayVideo = { onPlayVideo(it, allVideos) },
                        onToggleSelectVideo = { v ->
                            selectedVideoUris = if (v.uri in selectedVideoUris) selectedVideoUris - v.uri
                            else selectedVideoUris + v.uri
                        },
                        onLongPressVideo = { v -> selectedVideoUris = selectedVideoUris + v.uri },
                        onMoreClick = { v ->
                            actionTarget = ActionSheetTarget.VideoTarget(v, v.folderUri?.let { folderNamesByUri[it] }.orEmpty())
                        }
                    )
                    else -> FoldersContent(
                        folders = folders,
                        folderSizesBytes = folderSizesBytes,
                        newVideoCountsByFolder = newVideoCountsByFolder,
                        viewSize = settings.folderViewSize,
                        sortOrder = settings.sortOrder,
                        hasMediaPermission = hasMediaPermission,
                        isScanning = isScanning,
                        selectedFolderUris = selectedFolderUris,
                        accentColor = accentColor,
                        scrollKey = "folders_${settings.folderViewSize.name}",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onOpenFolder = { onOpenFolder(it) },
                        onToggleSelectFolder = { f ->
                            selectedFolderUris = if (f.treeUri in selectedFolderUris) selectedFolderUris - f.treeUri
                            else selectedFolderUris + f.treeUri
                        },
                        onLongPressFolder = { f -> selectedFolderUris = selectedFolderUris + f.treeUri },
                        onFolderMoreClick = { f ->
                            actionTarget = ActionSheetTarget.FolderTarget(f, folderSizesBytes[f.treeUri] ?: 0L)
                        },
                        onRequestPermission = onRequestPermission,
                        onRescanAll = onRescanAll
                    )
                }
            }
        }

        // --- FLOATING RESUME FAB (Exact HTML 52dp rounded-16dp square play triangle icon) ---
        if (resumeCandidate != null && !searchExpanded && !sortSheetOpen && actionTarget == null && !isAnySelectionMode) {
            val (video, queueList) = resumeCandidate
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .then(
                        if (selectedFolder != null || selectedPlaylist != null) {
                            Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        } else Modifier
                    )
                    .padding(end = 20.dp, bottom = 16.dp)
                    .shadow(elevation = 10.dp, shape = RoundedCornerShape(16.dp))
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor)
                    .clickable { onPlayVideo(video, queueList) }
                    .semantics { contentDescription = "Resume ${video.title}" }
                    .testTag("floating_resume_button"),
                contentAlignment = Alignment.Center
            ) {
                NexaPlayTriangleIcon(
                    tint = onAccentColor(accentColor),
                    modifier = Modifier
                        .size(20.dp)
                        .offset(x = 1.5.dp)
                )
            }
        }

        // --- SORT BOTTOM SHEET ---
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

        // --- 3-DOT ITEM ACTION BOTTOM SHEET ---
        actionTarget?.let { target ->
            ItemActionBottomSheet(
                target = target,
                accentColor = accentColor,
                onPlay = {
                    when (target) {
                        is ActionSheetTarget.FolderTarget -> {
                            val queue = rawVideos.filter { it.folderUri == target.folder.treeUri }
                            queue.firstOrNull()?.let { onPlayVideo(it, queue) }
                        }
                        is ActionSheetTarget.VideoTarget -> {
                            val queue = if (currentVisibleVideos.isNotEmpty()) currentVisibleVideos else allVideos
                            onPlayVideo(target.video, queue)
                        }
                    }
                },
                onToggleFavorite = (target as? ActionSheetTarget.VideoTarget)?.let { vt ->
                    { onToggleFavorite(vt.video) }
                },
                onAddToPlaylist = {
                    val uris = when (target) {
                        is ActionSheetTarget.FolderTarget -> rawVideos.filter { it.folderUri == target.folder.treeUri }.map { it.uri }
                        is ActionSheetTarget.VideoTarget -> listOf(target.video.uri)
                    }
                    if (uris.isNotEmpty()) playlistTargetUris = uris
                },
                onRename = { renameTarget = target },
                onProperties = {
                    propertiesTarget = PropertiesDialogTarget.SingleTarget(target)
                },
                onMoveToVault = {
                    val vids = when (target) {
                        is ActionSheetTarget.FolderTarget -> rawVideos.filter { it.folderUri == target.folder.treeUri }
                        is ActionSheetTarget.VideoTarget -> listOf(target.video)
                    }
                    if (vids.isNotEmpty()) vaultConfirmVideos = vids
                },
                onHide = {
                    when (target) {
                        is ActionSheetTarget.FolderTarget -> onHideFolder(target.folder)
                        is ActionSheetTarget.VideoTarget -> {
                            if (selectedPlaylist != null) onRemoveVideoFromPlaylist(selectedPlaylist.id, target.video.uri)
                            else onHideVideos(listOf(target.video))
                        }
                    }
                },
                deleteLabel = if (selectedPlaylist != null && target is ActionSheetTarget.VideoTarget) {
                    "Remove from playlist"
                } else {
                    "Remove from library"
                },
                onDelete = {
                    when (target) {
                        is ActionSheetTarget.FolderTarget -> {
                            deleteConfirmAction = "${target.folder.videoCount} video(s) from ${target.folder.name} will be removed from your KinoX library (device files stay untouched)." to {
                                onRemoveFolder(target.folder)
                            }
                        }
                        is ActionSheetTarget.VideoTarget -> {
                            if (selectedPlaylist != null) {
                                deleteConfirmAction = "Remove \"${target.video.title}\" from \"${selectedPlaylist.name}\"?" to {
                                    onRemoveVideoFromPlaylist(selectedPlaylist.id, target.video.uri)
                                }
                            } else {
                                deleteConfirmAction = "\"${target.video.title}\" will be removed from your KinoX library (device file stays untouched)." to {
                                    onRemoveVideo(target.video)
                                }
                            }
                        }
                    }
                },
                onDismiss = { actionTarget = null }
            )
        }
    }

    renameTarget?.let { target ->
        val currentName = when (target) {
            is ActionSheetTarget.FolderTarget -> target.folder.name
            is ActionSheetTarget.VideoTarget -> target.video.title
        }
        RenameItemDialog(
            initialTitle = currentName,
            accentColor = accentColor,
            onSave = { newName ->
                when (target) {
                    is ActionSheetTarget.FolderTarget -> onRenameFolder(target.folder, newName)
                    is ActionSheetTarget.VideoTarget -> onRenameVideo(target.video, newName)
                }
            },
            onDismiss = { renameTarget = null }
        )
    }

    propertiesTarget?.let { target ->
        ItemPropertiesDialog(
            target = target,
            accentColor = accentColor,
            onDismiss = { propertiesTarget = null }
        )
    }

    deleteConfirmAction?.let { (message, action) ->
        DeleteConfirmDialog(
            message = message,
            onConfirm = action,
            onDismiss = { deleteConfirmAction = null }
        )
    }

    vaultConfirmVideos?.let { vids ->
        MoveToVaultConfirmDialog(
            count = vids.size,
            accentColor = accentColor,
            onConfirm = {
                selectedFolderUris = emptySet()
                selectedVideoUris = emptySet()
                onMoveVideosToVault(vids)
            },
            onDismiss = { vaultConfirmVideos = null }
        )
    }

    playlistTargetUris?.let { uris ->
        AddBatchToPlaylistDialog(
            targetUris = uris,
            playlists = playlists,
            accentColor = accentColor,
            onAddExisting = onAddVideosToPlaylist,
            onCreateAndAdd = onCreatePlaylistWithVideos,
            onDismiss = { playlistTargetUris = null }
        )
    }

    if (showNewPlaylistDialog) {
        NewPlaylistDialog(
            accentColor = accentColor,
            onCreate = { name -> onCreatePlaylistWithVideos(name, emptyList()) },
            onDismiss = { showNewPlaylistDialog = false }
        )
    }
}

private fun shareSelectedVideos(context: Context, videos: List<VideoEntity>) {
    val shareUris = videos.mapNotNull { video ->
        val parsed = runCatching { Uri.parse(video.uri) }.getOrNull() ?: return@mapNotNull null
        when {
            parsed.scheme.equals("content", ignoreCase = true) -> parsed
            parsed.scheme.equals("file", ignoreCase = true) -> {
                val file = parsed.path?.let(::File)?.takeIf { it.exists() } ?: return@mapNotNull null
                runCatching { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file) }.getOrNull()
            }
            else -> null
        }
    }
    if (shareUris.isEmpty()) {
        Toast.makeText(context, "No shareable video files selected", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val intent = if (shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, shareUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(shareUris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share"))
    }.onFailure {
        Toast.makeText(context, "Share is not available on this device", Toast.LENGTH_SHORT).show()
    }
}
