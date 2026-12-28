package com.example.ui.screens.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.ImageLoader
import com.example.utils.ShareUriHelper
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.FolderViewSize
import com.example.player.HomeQuickFilter
import com.example.player.SortOrder
import com.example.ui.components.AllFilesAccessEmptyScreen
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaBackChevronIcon
import com.example.ui.theme.NexaFolderLockIcon
import com.example.ui.theme.NexaPlayTriangleIcon
import com.example.ui.theme.NexaSearchIcon
import com.example.ui.theme.NexaSelectAllIcon
import com.example.ui.theme.NexaSettingsGearIcon
import com.example.ui.theme.NexaShareIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.NexaTrashIcon
import com.example.ui.theme.onAccentColor
import com.example.utils.formatFileSize
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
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
    isInitialScanPending: Boolean = false,
    hasMediaPermission: Boolean,
    hasPartialMediaAccess: Boolean = false,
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
    onRequestMediaPermission: (() -> Unit)? = null,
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
    var confirmDialogState by remember { mutableStateOf<LibraryConfirmState?>(null) }
    var vaultConfirmVideos by remember { mutableStateOf<List<VideoEntity>?>(null) }

    var selectedFolderUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedVideoUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var manualFolderSelectionMode by remember { mutableStateOf(false) }
    var manualVideoSelectionMode by remember { mutableStateOf(false) }
    var sortResetNonce by remember { mutableIntStateOf(0) }
    var subHeaderHeightPx by remember { mutableFloatStateOf(0f) }
    var subHeaderCollapsePx by remember { mutableFloatStateOf(0f) }
    var isListAtTop by remember { mutableStateOf(true) }
    val isScrollControlsVisible = subHeaderHeightPx <= 0f || subHeaderCollapsePx < subHeaderHeightPx * 0.5f

    val clearSelectionState: () -> Unit = {
        selectionOverflowExpanded = false
        manualFolderSelectionMode = false
        manualVideoSelectionMode = false
        selectedFolderUris = emptySet()
        selectedVideoUris = emptySet()
    }

    val searchFocusRequester = remember { FocusRequester() }
    val folderNamesByUri = remember(folders) { folders.associate { it.treeUri to it.name } }

    val isHomeRoot = selectedFolder == null && selectedPlaylist == null
    val isHomeDefault = isHomeRoot && activeQuickFilter == null
    val showAllVideos = settings.homeShowAllVideos
    val isShowingFoldersList = isHomeRoot && activeQuickFilter == null && !showAllVideos
    val isFolderSelectionMode = selectedFolderUris.isNotEmpty() || (manualFolderSelectionMode && isShowingFoldersList)
    val isVideoSelectionMode = selectedVideoUris.isNotEmpty() ||
        (manualVideoSelectionMode && !isShowingFoldersList && activeQuickFilter != HomeQuickFilter.PLAYLISTS)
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
        hasMediaPermission,
        selectedFolder,
        selectedPlaylist,
        activeQuickFilter,
        folderVideos,
        selectedPlaylistVideos,
        currentVisibleVideos,
        lastPlayedVideo,
        allVideos
    ) {
        if (!hasMediaPermission) return@remember null
        when {
            selectedFolder != null -> {
                val latest = folderVideos.filter { it.lastPlayedAt > 0L || it.lastPositionMs > 0L }
                    .maxByOrNull { maxOf(it.lastPlayedAt, if (it.lastPositionMs > 0L) 1L else 0L) }
                latest?.let { it to folderVideos }
            }
            selectedPlaylist != null -> {
                val latest = selectedPlaylistVideos.filter { it.lastPlayedAt > 0L || it.lastPositionMs > 0L }
                    .maxByOrNull { maxOf(it.lastPlayedAt, if (it.lastPositionMs > 0L) 1L else 0L) }
                latest?.let { it to selectedPlaylistVideos }
            }
            activeQuickFilter != null && activeQuickFilter != HomeQuickFilter.PLAYLISTS -> {
                val latest = currentVisibleVideos.filter { it.lastPlayedAt > 0L || it.lastPositionMs > 0L }
                    .maxByOrNull { maxOf(it.lastPlayedAt, if (it.lastPositionMs > 0L) 1L else 0L) }
                latest?.let { it to currentVisibleVideos }
            }
            else -> lastPlayedVideo?.let { it to (if (allVideos.isNotEmpty()) allVideos else rawVideos) }
        }
    }

    when {
        actionTarget != null -> BackHandler { actionTarget = null }
        sortSheetOpen -> BackHandler { sortSheetOpen = false }
        isAnySelectionMode -> BackHandler {
            clearSelectionState()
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

    LaunchedEffect(hasMediaPermission) {
        if (!hasMediaPermission) {
            clearSelectionState()
            searchExpanded = false
            browseDropdownExpanded = false
            sortSheetOpen = false
            actionTarget = null
            if (searchQuery.isNotEmpty()) onSearchQueryChange("")
            if (selectedFolder != null) onOpenFolder(null)
            if (selectedPlaylist != null) onOpenPlaylist(null)
            if (activeQuickFilter != null) onSelectQuickFilter(null)
        }
    }

    val hasCollapsibleHeader = hasMediaPermission &&
        (isHomeRoot || (activeQuickFilter != HomeQuickFilter.PLAYLISTS && selectedPlaylist == null))
    val subHeaderLockedOpen = searchExpanded || isAnySelectionMode || browseDropdownExpanded
    val canCollapseSubHeader = hasCollapsibleHeader && !subHeaderLockedOpen &&
        if (isShowingFoldersList) folders.size > 4 else currentVisibleVideos.size > 4

    val latestCanCollapse = androidx.compose.runtime.rememberUpdatedState(canCollapseSubHeader)
    val latestHeaderHeight = androidx.compose.runtime.rememberUpdatedState(subHeaderHeightPx)
    val controlsNestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val maxCollapse = latestHeaderHeight.value
                if (maxCollapse <= 0f || !latestCanCollapse.value) return Offset.Zero
                val dy = available.y
                if (dy == 0f) return Offset.Zero

                if (dy < 0f && subHeaderCollapsePx < maxCollapse) {
                    // Dragging finger up / scrolling down: collapse header 1:1 with finger
                    val remaining = maxCollapse - subHeaderCollapsePx
                    val consume = maxOf(dy, -remaining)
                    subHeaderCollapsePx = (subHeaderCollapsePx - consume).coerceIn(0f, maxCollapse)
                    return Offset(0f, consume)
                } else if (dy > 0f && subHeaderCollapsePx > 0f) {
                    // Dragging finger down / scrolling up: expand header 1:1 with finger
                    val consume = minOf(dy, subHeaderCollapsePx)
                    subHeaderCollapsePx = (subHeaderCollapsePx - consume).coerceIn(0f, maxCollapse)
                    return Offset(0f, consume)
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(subHeaderLockedOpen, canCollapseSubHeader) {
        if (subHeaderLockedOpen || !canCollapseSubHeader) {
            subHeaderCollapsePx = 0f
        }
    }

    LaunchedEffect(selectedFolder?.treeUri, selectedPlaylist?.id, activeQuickFilter, showAllVideos) {
        clearSelectionState()
        subHeaderCollapsePx = 0f
        isListAtTop = true
        if (searchExpanded || searchQuery.isNotEmpty()) {
            searchExpanded = false
            onSearchQueryChange("")
        }
    }

    LaunchedEffect(isListAtTop) {
        if (isListAtTop && subHeaderCollapsePx > 0f) {
            subHeaderCollapsePx = 0f
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (selectedFolder != null || selectedPlaylist != null) {
                        Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    } else Modifier
                )
        ) {
            // --- TOP HEADER OR SELECTION TOOLBAR (STICKY) ---
            if (isAnySelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(2f)
                        .background(palette.bgPlain)
                        .padding(start = 6.dp, end = 2.dp, top = 12.dp, bottom = 4.dp)
                        .heightIn(min = 48.dp)
                        .testTag("selection_toolbar"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { clearSelectionState() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = palette.inkPrimary)
                    }
                    val count = if (isFolderSelectionMode) selectedFolderUris.size else selectedVideoUris.size
                    val allSelectedNow = if (isFolderSelectionMode) {
                        folders.isNotEmpty() && selectedFolderUris.size >= folders.size
                    } else {
                        currentVisibleVideos.isNotEmpty() && selectedVideoUris.size >= currentVisibleVideos.size
                    }
                    val toggleSelectAll: () -> Unit = {
                        if (isFolderSelectionMode) {
                            selectedFolderUris = if (allSelectedNow) emptySet()
                            else folders.map { it.treeUri }.toSet()
                        } else {
                            selectedVideoUris = if (allSelectedNow) emptySet()
                            else currentVisibleVideos.map { it.uri }.toSet()
                        }
                    }
                    Text(
                        text = "$count Selected",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 2.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((-6).dp)
                    ) {
                        IconButton(
                            onClick = toggleSelectAll,
                            modifier = Modifier
                                .semantics {
                                    contentDescription = if (allSelectedNow) "Deselect all" else "Select all"
                                }
                                .testTag("selection_select_all")
                        ) {
                            NexaSelectAllIcon(
                                tint = if (allSelectedNow) accentColor else palette.inkPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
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
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (count == 0) {
                                    Toast.makeText(context, "No items selected", Toast.LENGTH_SHORT).show()
                                    return@IconButton
                                }
                                if (isFolderSelectionMode) {
                                    val targets = folders.filter { it.treeUri in selectedFolderUris }
                                    val totalFiles = targets.sumOf { it.videoCount }
                                    confirmDialogState = LibraryConfirmState(
                                        title = "Delete permanently",
                                        message = "$totalFiles video(s) from ${targets.size} selected folder(s) will be permanently deleted from your device.",
                                        confirmLabel = "Delete",
                                        isDestructive = true,
                                        onConfirm = {
                                            onDeleteFoldersBatch(targets)
                                            clearSelectionState()
                                        }
                                    )
                                } else if (selectedPlaylist != null) {
                                    val targets = currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                    confirmDialogState = LibraryConfirmState(
                                        title = "Remove from playlist",
                                        message = "Remove ${targets.size} video(s) from \"${selectedPlaylist.name}\"?",
                                        confirmLabel = "Remove",
                                        isDestructive = true,
                                        onConfirm = {
                                            targets.forEach { onRemoveVideoFromPlaylist(selectedPlaylist.id, it.uri) }
                                            clearSelectionState()
                                        }
                                    )
                                } else {
                                    val targets = currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                    val msg = if (targets.size == 1) "1 video will be permanently deleted from your device."
                                    else "${targets.size} videos will be permanently deleted from your device."
                                    confirmDialogState = LibraryConfirmState(
                                        title = "Delete permanently",
                                        message = msg,
                                        confirmLabel = "Delete",
                                        isDestructive = true,
                                        onConfirm = {
                                            onDeleteVideosBatch(targets)
                                            clearSelectionState()
                                        }
                                    )
                                }
                            },
                            modifier = Modifier
                                .semantics { contentDescription = "Delete selected" }
                                .testTag("selection_delete")
                        ) {
                            NexaTrashIcon(
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { selectionOverflowExpanded = true },
                                modifier = Modifier.testTag("selection_more")
                            ) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "More selection options",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = selectionOverflowExpanded,
                                onDismissRequest = { selectionOverflowExpanded = false },
                                containerColor = palette.surfaceElevated
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (allSelectedNow) "Deselect all" else "Select all",
                                            fontFamily = InterFamily,
                                            color = palette.inkPrimary
                                        )
                                    },
                                    onClick = {
                                        selectionOverflowExpanded = false
                                        toggleSelectAll()
                                    }
                                )
                            DropdownMenuItem(
                                text = { Text("Play in background", fontFamily = InterFamily, color = palette.inkPrimary) },
                                onClick = {
                                    selectionOverflowExpanded = false
                                    val vids = if (isFolderSelectionMode) {
                                        rawVideos.filter { it.folderUri in selectedFolderUris }
                                    } else {
                                        currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                    }
                                    clearSelectionState()
                                    vids.firstOrNull()?.let { onPlayInBackground(it, vids) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Hide", fontFamily = InterFamily, color = palette.inkPrimary) },
                                onClick = {
                                    selectionOverflowExpanded = false
                                    if (count == 0) {
                                        Toast.makeText(context, "No items selected", Toast.LENGTH_SHORT).show()
                                        return@DropdownMenuItem
                                    }
                                    if (isFolderSelectionMode) {
                                        val targets = folders.filter { it.treeUri in selectedFolderUris }
                                        confirmDialogState = LibraryConfirmState(
                                            title = "Hide folder${if (targets.size > 1) "s" else ""}",
                                            message = if (targets.size == 1) "Hide \"${targets.first().name}\" from KinoX? You can unhide it anytime in Settings."
                                            else "Hide ${targets.size} selected folders from KinoX? You can unhide them anytime in Settings.",
                                            confirmLabel = "Hide",
                                            isDestructive = false,
                                            onConfirm = {
                                                clearSelectionState()
                                                onHideFolders(targets)
                                            }
                                        )
                                    } else {
                                        val targets = currentVisibleVideos.filter { it.uri in selectedVideoUris }
                                        confirmDialogState = LibraryConfirmState(
                                            title = "Hide video${if (targets.size > 1) "s" else ""}",
                                            message = if (targets.size == 1) "Hide \"${targets.first().title}\" from KinoX? You can unhide it anytime in Settings."
                                            else "Hide ${targets.size} selected videos from KinoX? You can unhide them anytime in Settings.",
                                            confirmLabel = "Hide",
                                            isDestructive = false,
                                            onConfirm = {
                                                clearSelectionState()
                                                onHideVideos(targets)
                                            }
                                        )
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
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(2f)
                        .background(palette.bgPlain)
                        .padding(
                            start = if (selectedFolder != null || selectedPlaylist != null) 4.dp else 16.dp,
                            end = 8.dp,
                            top = 12.dp,
                            bottom = if (selectedFolder != null) 2.dp else 4.dp
                        )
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
                                    NexaBackChevronIcon(
                                        tint = palette.inkPrimary,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .semantics { contentDescription = "Back to All Folders" }
                                    )
                                }
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = selectedFolder.name,
                                    fontFamily = InterFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 19.sp,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            selectedPlaylist != null -> {
                                IconButton(
                                    onClick = { onOpenPlaylist(null) },
                                    modifier = Modifier.testTag("playlist_back_button")
                                ) {
                                    NexaBackChevronIcon(
                                        tint = palette.inkSilver,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .semantics { contentDescription = "Back to playlists" }
                                    )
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
                                    letterSpacing = (-0.55).sp,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (hasMediaPermission) {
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
                                if (searchExpanded) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close search",
                                        tint = accentColor
                                    )
                                } else {
                                    NexaSearchIcon(
                                        tint = palette.inkSilver,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .semantics { contentDescription = "Search folders and videos" }
                                    )
                                }
                            }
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
                                        leadingIcon = {
                                            NexaSelectAllIcon(
                                                tint = palette.inkPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        text = { Text("Select", fontFamily = InterFamily, color = palette.inkPrimary) },
                                        onClick = {
                                            topMenuExpanded = false
                                            manualVideoSelectionMode = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accentColor) },
                                        text = { Text("Refresh", fontFamily = InterFamily, color = palette.inkPrimary) },
                                        onClick = {
                                            topMenuExpanded = false
                                            onRescanFolder(selectedFolder)
                                        }
                                    )
                                } else {
                                    if (hasPartialMediaAccess && onRequestMediaPermission != null) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "Select more videos",
                                                    fontFamily = InterFamily,
                                                    color = accentColor,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            },
                                            onClick = {
                                                topMenuExpanded = false
                                                onRequestMediaPermission()
                                            }
                                        )
                                    }
                                    if (!hasMediaPermission) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "Allow All Files Access",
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
                                    if (hasMediaPermission && activeQuickFilter != HomeQuickFilter.PLAYLISTS) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                NexaSelectAllIcon(
                                                    tint = palette.inkPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            text = { Text("Select", fontFamily = InterFamily, color = palette.inkPrimary) },
                                            onClick = {
                                                topMenuExpanded = false
                                                if (isShowingFoldersList) {
                                                    manualFolderSelectionMode = true
                                                } else {
                                                    manualVideoSelectionMode = true
                                                }
                                            }
                                        )
                                    }
                                    if (hasMediaPermission) {
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accentColor) },
                                            text = { Text("Refresh", fontFamily = InterFamily, color = palette.inkPrimary) },
                                            onClick = {
                                                topMenuExpanded = false
                                                onRescanAll()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            NexaSettingsGearIcon(
                                                tint = palette.inkSilver,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        },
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

            if (selectedPlaylist != null) {
                HorizontalDivider(
                    color = palette.lineSubtle,
                    thickness = 0.8.dp,
                    modifier = Modifier.zIndex(2f)
                )
            }

            // --- COLLAPSIBLE SUB-HEADER (1:1 finger-tracked Quick-Filter Pills + Folders/All Videos & Sort row) ---
            if (hasCollapsibleHeader) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(1f)
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minHeight = 0))
                            val fullH = placeable.height.toFloat()
                            if (abs(subHeaderHeightPx - fullH) > 0.5f) {
                                subHeaderHeightPx = fullH
                            }
                            val collapse = if (subHeaderLockedOpen || !canCollapseSubHeader) {
                                0
                            } else {
                                subHeaderCollapsePx.roundToInt().coerceIn(0, placeable.height)
                            }
                            val visibleH = (placeable.height - collapse).coerceAtLeast(0)
                            layout(placeable.width, visibleH) {
                                placeable.placeRelative(0, -collapse)
                            }
                        }
                ) {
                    val collapseFraction = if (subHeaderHeightPx > 0f && !subHeaderLockedOpen && canCollapseSubHeader) {
                        (subHeaderCollapsePx / subHeaderHeightPx).coerceIn(0f, 1f)
                    } else 0f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.bgPlain)
                            .graphicsLayer {
                                alpha = (1f - collapseFraction * 0.85f).coerceIn(0f, 1f)
                            }
                    ) {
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
                    } else if (selectedFolder != null) {
                        val totalBytes = folderSizesBytes[selectedFolder.treeUri] ?: 0L
                        val sizeLabel = if (totalBytes > 0L) " • ${formatFileSize(totalBytes)}" else ""
                        val totalInFolder = remember(rawVideos, selectedFolder.treeUri) {
                            rawVideos.count { it.folderUri == selectedFolder.treeUri }
                        }
                        val videoWord = if (folderVideos.size == 1 && searchQuery.isBlank()) "video" else "videos"
                        val countText = if (searchQuery.isNotBlank()) {
                            "${folderVideos.size} of $totalInFolder $videoWord$sizeLabel"
                        } else {
                            "${folderVideos.size} $videoWord$sizeLabel"
                        }
                        Text(
                            text = countText,
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .testTag("folder_meta_summary")
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { sortSheetOpen = true }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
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
                        if (selectedFolder != null) {
                            HorizontalDivider(
                                color = palette.lineSubtle,
                                thickness = 1.dp
                            )
                        }
                    }
                }
            }

            if (hasMediaPermission && (isScanning || isInitialScanPending)) {
                ScanningWaveProgressBar(accentColor = accentColor)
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

            if (hasPartialMediaAccess && hasMediaPermission && onRequestMediaPermission != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentSoft)
                        .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .clickable { onRequestMediaPermission() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("partial_media_access_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Limited video access · Tap to select more",
                        fontFamily = InterFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Manage",
                        fontFamily = InterFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }

            // --- MAIN CONTENT LIST ---
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(controlsNestedScrollConnection)
            ) {
                if (!hasMediaPermission) {
                    AllFilesAccessEmptyScreen(
                        accentColor = accentColor,
                        onAllowAccess = onRequestPermission,
                        onUseMediaPermission = onRequestMediaPermission
                    )
                } else {
                    val isScanActive = isScanning || isInitialScanPending
                    val isShowingEmptyScanState = isScanActive && when {
                        selectedFolder != null || selectedPlaylist != null -> false
                        activeQuickFilter == HomeQuickFilter.RECENTLY_ADDED -> recentlyAddedVideos.isEmpty()
                        activeQuickFilter != null -> false
                        showAllVideos -> allVideos.isEmpty()
                        else -> folders.isEmpty()
                    }
                    val latestIsScanning by androidx.compose.runtime.rememberUpdatedState(isScanning)
                    var pullRefreshNonce by remember { mutableIntStateOf(0) }
                    var localPullRefreshing by remember { mutableStateOf(false) }
                    val pullRefreshState = rememberPullToRefreshState()
                    val showPullRefreshSpinner = (isScanning || localPullRefreshing) && !isShowingEmptyScanState
                    val latestShowPullRefreshSpinner by androidx.compose.runtime.rememberUpdatedState(showPullRefreshSpinner)

                    LaunchedEffect(pullRefreshNonce) {
                        if (pullRefreshNonce == 0) return@LaunchedEffect
                        localPullRefreshing = true
                        val startedMs = android.os.SystemClock.elapsedRealtime()
                        kotlinx.coroutines.delay(120L)
                        while (latestIsScanning) {
                            kotlinx.coroutines.delay(80L)
                        }
                        val elapsedMs = android.os.SystemClock.elapsedRealtime() - startedMs
                        if (elapsedMs < 360L) {
                            kotlinx.coroutines.delay(360L - elapsedMs)
                        }
                        localPullRefreshing = false
                        if (!latestIsScanning && pullRefreshState.distanceFraction > 0f) {
                            runCatching { pullRefreshState.snapTo(0f) }
                        }
                    }

                    LaunchedEffect(showPullRefreshSpinner) {
                        if (!showPullRefreshSpinner && pullRefreshState.distanceFraction > 0f) {
                            runCatching { pullRefreshState.snapTo(0f) }
                        }
                    }

                    LaunchedEffect(
                        searchQuery,
                        searchExpanded,
                        selectedFolder?.treeUri,
                        selectedPlaylist?.id,
                        activeQuickFilter,
                        showAllVideos
                    ) {
                        localPullRefreshing = false
                        if (!latestShowPullRefreshSpinner && pullRefreshState.distanceFraction > 0f) {
                            runCatching { pullRefreshState.snapTo(0f) }
                        }
                    }

                    PullToRefreshBox(
                        isRefreshing = showPullRefreshSpinner,
                        onRefresh = {
                            pullRefreshNonce++
                            if (selectedFolder != null) {
                                onRescanFolder(selectedFolder)
                            } else {
                                onRescanAll()
                            }
                        },
                        state = pullRefreshState,
                        modifier = Modifier.fillMaxSize(),
                        indicator = {
                            if (showPullRefreshSpinner || pullRefreshState.distanceFraction > 0.01f) {
                                PullToRefreshDefaults.Indicator(
                                    state = pullRefreshState,
                                    isRefreshing = showPullRefreshSpinner,
                                    containerColor = palette.surfaceElevated,
                                    color = accentColor,
                                    modifier = Modifier.align(Alignment.TopCenter)
                                )
                            }
                        }
                    ) {
                        when {
                            selectedFolder != null -> VideoFlatList(
                        videos = folderVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        isSelectionMode = isVideoSelectionMode,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        sortResetNonce = sortResetNonce,
                        scrollKey = "folder_${selectedFolder.treeUri}",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onAtTopChanged = { isListAtTop = it },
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
                            isSelectionMode = isVideoSelectionMode,
                            imageLoader = videoImageLoader,
                            accentColor = accentColor,
                            sortOrder = settings.sortOrder,
                            sortResetNonce = sortResetNonce,
                            scrollKey = "playlist_${selectedPlaylist.id}",
                            onGetSavedScroll = onGetSavedScroll,
                            onSaveScroll = onSaveScroll,
                            onAtTopChanged = { isListAtTop = it },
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
                        isSelectionMode = isVideoSelectionMode,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        sortResetNonce = sortResetNonce,
                        scrollKey = "filter_RECENTLY_PLAYED",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onAtTopChanged = { isListAtTop = it },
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
                    activeQuickFilter == HomeQuickFilter.RECENTLY_ADDED -> if (recentlyAddedVideos.isEmpty() && isScanActive) {
                        MediaScanningWaveState(accentColor = accentColor)
                    } else VideoFlatList(
                        videos = recentlyAddedVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        isSelectionMode = isVideoSelectionMode,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        sortResetNonce = sortResetNonce,
                        scrollKey = "filter_RECENTLY_ADDED",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onAtTopChanged = { isListAtTop = it },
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
                        isSelectionMode = isVideoSelectionMode,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        sortResetNonce = sortResetNonce,
                        scrollKey = "filter_FAVORITES",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onAtTopChanged = { isListAtTop = it },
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
                        isSelectionMode = isVideoSelectionMode,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        sortResetNonce = sortResetNonce,
                        scrollKey = "filter_CONTINUE_PLAY",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onAtTopChanged = { isListAtTop = it },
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
                        onAtTopChanged = { isListAtTop = it },
                        onCreateNewClick = { showNewPlaylistDialog = true },
                        onOpenPlaylist = onOpenPlaylist,
                        onDeletePlaylist = onDeletePlaylist
                    )
                    showAllVideos -> if (allVideos.isEmpty() && isScanActive) {
                        MediaScanningWaveState(accentColor = accentColor)
                    } else VideoFlatList(
                        videos = allVideos,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedVideoUris = selectedVideoUris,
                        isSelectionMode = isVideoSelectionMode,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        sortOrder = settings.sortOrder,
                        sortResetNonce = sortResetNonce,
                        scrollKey = "all_videos",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onAtTopChanged = { isListAtTop = it },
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
                    searchQuery.isNotBlank() -> HomeSearchResultsList(
                        folders = folders,
                        videos = allVideos,
                        folderSizesBytes = folderSizesBytes,
                        newVideoCountsByFolder = newVideoCountsByFolder,
                        folderNamesByUri = folderNamesByUri,
                        detailedBadges = settings.detailedVideoBadges,
                        selectedFolderUris = selectedFolderUris,
                        selectedVideoUris = selectedVideoUris,
                        isFolderSelectionMode = isFolderSelectionMode,
                        isVideoSelectionMode = isVideoSelectionMode,
                        imageLoader = videoImageLoader,
                        accentColor = accentColor,
                        onAtTopChanged = { isListAtTop = it },
                        onClearSearch = { onSearchQueryChange("") },
                        onOpenFolder = { onOpenFolder(it) },
                        onToggleSelectFolder = { f ->
                            selectedFolderUris = if (f.treeUri in selectedFolderUris) selectedFolderUris - f.treeUri
                            else selectedFolderUris + f.treeUri
                        },
                        onLongPressFolder = { f -> selectedFolderUris = selectedFolderUris + f.treeUri },
                        onFolderMoreClick = { f ->
                            actionTarget = ActionSheetTarget.FolderTarget(f, folderSizesBytes[f.treeUri] ?: 0L)
                        },
                        onPlayVideo = { onPlayVideo(it, allVideos) },
                        onToggleSelectVideo = { v ->
                            selectedVideoUris = if (v.uri in selectedVideoUris) selectedVideoUris - v.uri
                            else selectedVideoUris + v.uri
                        },
                        onLongPressVideo = { v -> selectedVideoUris = selectedVideoUris + v.uri },
                        onVideoMoreClick = { v ->
                            actionTarget = ActionSheetTarget.VideoTarget(v, v.folderUri?.let { folderNamesByUri[it] }.orEmpty())
                        }
                    )
                    else -> FoldersContent(
                        folders = folders,
                        folderSizesBytes = folderSizesBytes,
                        newVideoCountsByFolder = newVideoCountsByFolder,
                        viewSize = FolderViewSize.LIST,
                        sortOrder = settings.sortOrder,
                        sortResetNonce = sortResetNonce,
                        hasMediaPermission = hasMediaPermission,
                        isScanning = isScanActive,
                        selectedFolderUris = selectedFolderUris,
                        isSelectionMode = isFolderSelectionMode,
                        accentColor = accentColor,
                        scrollKey = "folders_list",
                        onGetSavedScroll = onGetSavedScroll,
                        onSaveScroll = onSaveScroll,
                        onAtTopChanged = { isListAtTop = it },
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
                            onRequestMediaPermission = onRequestMediaPermission,
                            onRescanAll = onRescanAll
                        )
                    }
                }
            }
        }
    }

        // --- FLOATING RESUME FAB (Shrinks inward/downward in place, identical position on Home & inside folders) ---
        val showResumeFab = hasMediaPermission &&
            resumeCandidate != null &&
            isScrollControlsVisible &&
            !searchExpanded &&
            !sortSheetOpen &&
            actionTarget == null &&
            !isAnySelectionMode
        val isSubScreen = selectedFolder != null || selectedPlaylist != null
        AnimatedVisibility(
            visible = showResumeFab,
            enter = scaleIn(
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                initialScale = 0.2f,
                transformOrigin = TransformOrigin(0.5f, 0.92f)
            ) + fadeIn(animationSpec = tween(durationMillis = 160)),
            exit = scaleOut(
                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                targetScale = 0.2f,
                transformOrigin = TransformOrigin(0.5f, 0.92f)
            ) + fadeOut(animationSpec = tween(durationMillis = 150)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(
                    if (isSubScreen) {
                        Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(end = 20.dp, bottom = 47.dp)
                    } else {
                        Modifier.padding(end = 20.dp, bottom = 16.dp)
                    }
                )
        ) {
            val candidate = resumeCandidate
            if (candidate != null) {
                val (video, queueList) = candidate
                Box(
                    modifier = Modifier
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
        }

        // --- SORT BOTTOM SHEET ---
        if (sortSheetOpen) {
            LibrarySortBottomSheet(
                currentOrder = settings.sortOrder,
                accentColor = accentColor,
                onSelectOrder = { order ->
                    sortResetNonce++
                    subHeaderCollapsePx = 0f
                    isListAtTop = true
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
                onShare = {
                    val vids = when (target) {
                        is ActionSheetTarget.FolderTarget -> rawVideos.filter { it.folderUri == target.folder.treeUri }
                        is ActionSheetTarget.VideoTarget -> listOf(target.video)
                    }
                    shareSelectedVideos(context, vids)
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
                        is ActionSheetTarget.FolderTarget -> {
                            confirmDialogState = LibraryConfirmState(
                                title = "Hide folder",
                                message = "Hide \"${target.folder.name}\" from KinoX? You can unhide it anytime in Settings.",
                                confirmLabel = "Hide",
                                isDestructive = false,
                                onConfirm = { onHideFolder(target.folder) }
                            )
                        }
                        is ActionSheetTarget.VideoTarget -> {
                            if (selectedPlaylist != null) {
                                confirmDialogState = LibraryConfirmState(
                                    title = "Remove from playlist",
                                    message = "Remove \"${target.video.title}\" from \"${selectedPlaylist.name}\"?",
                                    confirmLabel = "Remove",
                                    isDestructive = false,
                                    onConfirm = { onRemoveVideoFromPlaylist(selectedPlaylist.id, target.video.uri) }
                                )
                            } else {
                                confirmDialogState = LibraryConfirmState(
                                    title = "Hide video",
                                    message = "Hide \"${target.video.title}\" from KinoX? You can unhide it anytime in Settings.",
                                    confirmLabel = "Hide",
                                    isDestructive = false,
                                    onConfirm = { onHideVideos(listOf(target.video)) }
                                )
                            }
                        }
                    }
                },
                deleteLabel = if (selectedPlaylist != null && target is ActionSheetTarget.VideoTarget) {
                    "Remove from playlist"
                } else {
                    "Delete permanently"
                },
                onDelete = {
                    when (target) {
                        is ActionSheetTarget.FolderTarget -> {
                            confirmDialogState = LibraryConfirmState(
                                title = "Delete permanently",
                                message = "${target.folder.videoCount} video(s) from \"${target.folder.name}\" will be permanently deleted from your device.",
                                confirmLabel = "Delete",
                                isDestructive = true,
                                onConfirm = { onRemoveFolder(target.folder) }
                            )
                        }
                        is ActionSheetTarget.VideoTarget -> {
                            if (selectedPlaylist != null) {
                                confirmDialogState = LibraryConfirmState(
                                    title = "Remove from playlist",
                                    message = "Remove \"${target.video.title}\" from \"${selectedPlaylist.name}\"?",
                                    confirmLabel = "Remove",
                                    isDestructive = true,
                                    onConfirm = { onRemoveVideoFromPlaylist(selectedPlaylist.id, target.video.uri) }
                                )
                            } else {
                                confirmDialogState = LibraryConfirmState(
                                    title = "Delete permanently",
                                    message = "\"${target.video.title}\" will be permanently deleted from your device.",
                                    confirmLabel = "Delete",
                                    isDestructive = true,
                                    onConfirm = { onRemoveVideo(target.video) }
                                )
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

    confirmDialogState?.let { state ->
        DeleteConfirmDialog(
            title = state.title,
            message = state.message,
            confirmLabel = state.confirmLabel,
            confirmColor = if (state.isDestructive) null else accentColor,
            onConfirm = state.onConfirm,
            onDismiss = { confirmDialogState = null }
        )
    }

    vaultConfirmVideos?.let { vids ->
        MoveToVaultConfirmDialog(
            count = vids.size,
            accentColor = accentColor,
            onConfirm = {
                clearSelectionState()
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

private data class LibraryConfirmState(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val isDestructive: Boolean,
    val onConfirm: () -> Unit
)

private fun shareSelectedVideos(context: Context, videos: List<VideoEntity>) {
    val shareUris = videos.mapNotNull { video ->
        ShareUriHelper.resolveSafeShareUri(context, video.uri)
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
