package com.example.ui.screens.library

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.utils.VideoThumbCache
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.player.FolderViewSize
import com.example.player.SortOrder
import com.example.ui.components.AllFilesAccessEmptyScreen
import com.example.ui.components.FolderFlatRow
import com.example.ui.components.FolderTabTile
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaSelectionCheckbox
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize
import com.example.utils.formatResolutionTag

private val VideoThumbShape = RoundedCornerShape(10.dp)
private val VideoBadgeShape = RoundedCornerShape(5.dp)

private fun findLastPlayedUri(videos: List<VideoEntity>): String? {
    var bestUri: String? = null
    var bestTime = 0L
    for (v in videos) {
        if (v.lastPlayedAt > bestTime) {
            bestTime = v.lastPlayedAt
            bestUri = v.uri
        }
    }
    return bestUri
}

@Composable
internal fun FoldersContent(
    folders: List<FolderEntity>,
    folderSizesBytes: Map<String, Long>,
    newVideoCountsByFolder: Map<String, Int> = emptyMap(),
    viewSize: FolderViewSize,
    sortOrder: SortOrder = SortOrder.NAME_ASC,
    sortResetNonce: Int = 0,
    hasMediaPermission: Boolean,
    isScanning: Boolean,
    selectedFolderUris: Set<String>,
    isSelectionMode: Boolean = selectedFolderUris.isNotEmpty(),
    accentColor: Color,
    scrollKey: String = "folders_${viewSize.name}",
    onGetSavedScroll: (String) -> Pair<Int, Int> = { 0 to 0 },
    onSaveScroll: (String, Int, Int) -> Unit = { _, _, _ -> },
    onAtTopChanged: (Boolean) -> Unit = {},
    onOpenFolder: (FolderEntity) -> Unit,
    onToggleSelectFolder: (FolderEntity) -> Unit,
    onLongPressFolder: (FolderEntity) -> Unit,
    onFolderMoreClick: (FolderEntity) -> Unit,
    onRequestPermission: () -> Unit,
    onRequestMediaPermission: (() -> Unit)? = null,
    onRescanAll: () -> Unit
) {
    val palette = NexaTheme.colors
    if (!hasMediaPermission && folders.isEmpty()) {
        AllFilesAccessEmptyScreen(
            accentColor = accentColor,
            onAllowAccess = onRequestPermission,
            onUseMediaPermission = onRequestMediaPermission
        )
        return
    }

    if (folders.isEmpty()) {
        if (isScanning) {
            MediaScanningWaveState(accentColor = accentColor)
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

    val folderOrderSignature = remember(folders) {
        "${folders.size}|${folders.firstOrNull()?.treeUri.orEmpty()}|${folders.getOrNull(1)?.treeUri.orEmpty()}|${folders.lastOrNull()?.treeUri.orEmpty()}"
    }

    key(scrollKey, sortOrder) {
        val sortScopedKey = "${scrollKey}_${sortOrder.name}"
        val initialScroll = remember(sortScopedKey, sortResetNonce) {
            if (sortResetNonce > 0) 0 to 0 else onGetSavedScroll(sortScopedKey)
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp
            when (viewSize) {
                FolderViewSize.LIST -> {
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = initialScroll.first,
                        initialFirstVisibleItemScrollOffset = initialScroll.second
                    )
                    var resetPending by remember(sortScopedKey, sortResetNonce) {
                        mutableStateOf(sortResetNonce > 0 || (initialScroll.first == 0 && initialScroll.second == 0))
                    }
                    LaunchedEffect(sortScopedKey, sortResetNonce) {
                        if (sortResetNonce > 0) {
                            resetPending = true
                            listState.scrollToItem(0, 0)
                            onSaveScroll(sortScopedKey, 0, 0)
                        }
                    }
                    LaunchedEffect(sortScopedKey, sortResetNonce, folderOrderSignature) {
                        if (resetPending && folders.isNotEmpty()) {
                            listState.scrollToItem(0, 0)
                            onSaveScroll(sortScopedKey, 0, 0)
                            delay(220L)
                            listState.scrollToItem(0, 0)
                            resetPending = false
                        }
                    }
                    LaunchedEffect(sortScopedKey, listState) {
                        var lastAtTop: Boolean? = null
                        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                            .distinctUntilChanged()
                            .collect { (idx, off) ->
                                val atTop = idx == 0 && off <= 4
                                if (atTop != lastAtTop) {
                                    lastAtTop = atTop
                                    onAtTopChanged(atTop)
                                }
                                if (!resetPending) {
                                    onSaveScroll(sortScopedKey, idx, off)
                                }
                            }
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = 96.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(
                                items = folders,
                                key = { _, it -> it.treeUri },
                                contentType = { _, _ -> "folder_list" }
                            ) { index, folder ->
                                FolderFlatRow(
                                    folder = folder,
                                    folderSizeBytes = folderSizesBytes[folder.treeUri] ?: 0L,
                                    newVideoCount = newVideoCountsByFolder[folder.treeUri] ?: 0,
                                    colorIndex = index,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = folder.treeUri in selectedFolderUris,
                                    onClick = {
                                        if (isSelectionMode) onToggleSelectFolder(folder)
                                        else onOpenFolder(folder)
                                    },
                                    onLongClick = { onLongPressFolder(folder) },
                                    onMoreClick = { onFolderMoreClick(folder) }
                                )
                            }
                        }
                        LazyColumnFastScroller(
                            listState = listState,
                            totalItems = folders.size,
                            accentColor = accentColor,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
                FolderViewSize.COMPACT, FolderViewSize.LARGE -> {
                    val isLarge = viewSize == FolderViewSize.LARGE
                    val columns = when {
                        isLarge && isWide -> 2
                        isLarge -> 1
                        isWide -> 3
                        else -> 2
                    }
                    val gridState = rememberLazyGridState(
                        initialFirstVisibleItemIndex = initialScroll.first,
                        initialFirstVisibleItemScrollOffset = initialScroll.second
                    )
                    var resetPending by remember(sortScopedKey, sortResetNonce) {
                        mutableStateOf(sortResetNonce > 0 || (initialScroll.first == 0 && initialScroll.second == 0))
                    }
                    LaunchedEffect(sortScopedKey, sortResetNonce) {
                        if (sortResetNonce > 0) {
                            resetPending = true
                            gridState.scrollToItem(0, 0)
                            onSaveScroll(sortScopedKey, 0, 0)
                        }
                    }
                    LaunchedEffect(sortScopedKey, sortResetNonce, folderOrderSignature) {
                        if (resetPending && folders.isNotEmpty()) {
                            gridState.scrollToItem(0, 0)
                            onSaveScroll(sortScopedKey, 0, 0)
                            delay(220L)
                            gridState.scrollToItem(0, 0)
                            resetPending = false
                        }
                    }
                    LaunchedEffect(sortScopedKey, gridState) {
                        var lastAtTop: Boolean? = null
                        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
                            .distinctUntilChanged()
                            .collect { (idx, off) ->
                                val atTop = idx == 0 && off <= 4
                                if (atTop != lastAtTop) {
                                    lastAtTop = atTop
                                    onAtTopChanged(atTop)
                                }
                                if (!resetPending) {
                                    onSaveScroll(sortScopedKey, idx, off)
                                }
                            }
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = folders,
                            key = { _, it -> it.treeUri },
                            contentType = { _, _ -> if (isLarge) "folder_large" else "folder_compact" }
                        ) { index, folder ->
                            FolderTabTile(
                                folder = folder,
                                folderSizeBytes = folderSizesBytes[folder.treeUri] ?: 0L,
                                newVideoCount = newVideoCountsByFolder[folder.treeUri] ?: 0,
                                colorIndex = index,
                                isLarge = isLarge,
                                isSelectionMode = isSelectionMode,
                                isSelected = folder.treeUri in selectedFolderUris,
                                onClick = {
                                    if (isSelectionMode) onToggleSelectFolder(folder)
                                    else onOpenFolder(folder)
                                },
                                onLongClick = { onLongPressFolder(folder) },
                                onMoreClick = { onFolderMoreClick(folder) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlaylistsContent(
    playlists: List<PlaylistWithCount>,
    accentColor: Color,
    scrollKey: String = "playlists_root",
    onGetSavedScroll: (String) -> Pair<Int, Int> = { 0 to 0 },
    onSaveScroll: (String, Int, Int) -> Unit = { _, _, _ -> },
    onAtTopChanged: (Boolean) -> Unit = {},
    onCreateNewClick: () -> Unit,
    onOpenPlaylist: (PlaylistWithCount) -> Unit,
    onDeletePlaylist: (PlaylistWithCount) -> Unit
) {
    val palette = NexaTheme.colors
    key(scrollKey) {
        val initialScroll = remember(scrollKey) { onGetSavedScroll(scrollKey) }
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = initialScroll.first,
            initialFirstVisibleItemScrollOffset = initialScroll.second
        )
        LaunchedEffect(scrollKey, listState) {
            var lastAtTop: Boolean? = null
            snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                .distinctUntilChanged()
                .collect { (idx, off) ->
                    val atTop = idx == 0 && off <= 4
                    if (atTop != lastAtTop) {
                        lastAtTop = atTop
                        onAtTopChanged(atTop)
                    }
                    onSaveScroll(scrollKey, idx, off)
                }
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            modifier = Modifier.fillMaxSize()
        ) {
        item(key = "new_playlist_action", contentType = "action") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.borderPopover, RoundedCornerShape(14.dp))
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
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = onAccentColor(accentColor),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Create New Playlist",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = palette.inkPrimary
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
                        fontFamily = InterFamily,
                        fontSize = 13.sp,
                        color = palette.inkSecondary,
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
                        .padding(vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.pillBg)
                            .border(1.dp, palette.borderPopover, RoundedCornerShape(12.dp)),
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
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${pl.videoCount} videos",
                            fontFamily = InterFamily,
                            fontSize = 12.sp,
                            color = palette.inkSecondary
                        )
                    }
                    IconButton(onClick = { onDeletePlaylist(pl) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = palette.danger)
                    }
                }
                HorizontalDivider(color = palette.lineSubtle, thickness = 0.6.dp)
            }
        }
    }
    }
}

@Composable
internal fun VideoFlatList(
    videos: List<VideoEntity>,
    folderNamesByUri: Map<String, String>,
    detailedBadges: Boolean,
    selectedVideoUris: Set<String>,
    isSelectionMode: Boolean = selectedVideoUris.isNotEmpty(),
    imageLoader: ImageLoader,
    accentColor: Color,
    sortOrder: SortOrder = SortOrder.NAME_ASC,
    sortResetNonce: Int = 0,
    scrollKey: String = "videos",
    onGetSavedScroll: (String) -> Pair<Int, Int> = { 0 to 0 },
    onSaveScroll: (String, Int, Int) -> Unit = { _, _, _ -> },
    onAtTopChanged: (Boolean) -> Unit = {},
    emptyTitle: String,
    emptySubtitle: String,
    emptyActionLabel: String,
    onEmptyAction: () -> Unit,
    onPlayVideo: (VideoEntity) -> Unit,
    onToggleSelectVideo: (VideoEntity) -> Unit,
    onLongPressVideo: (VideoEntity) -> Unit,
    onMoreClick: (VideoEntity) -> Unit
) {
    val palette = NexaTheme.colors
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

    val lastPlayedUri = remember(videos) { findLastPlayedUri(videos) }
    val newVideoCutoffMs = remember {
        System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
    }

    val videoOrderSignature = remember(videos) {
        "${videos.size}|${videos.firstOrNull()?.uri.orEmpty()}|${videos.getOrNull(1)?.uri.orEmpty()}|${videos.lastOrNull()?.uri.orEmpty()}"
    }

    key(scrollKey, sortOrder) {
        val sortScopedKey = "${scrollKey}_${sortOrder.name}"
        val initialScroll = remember(sortScopedKey, sortResetNonce) {
            if (sortResetNonce > 0) 0 to 0 else onGetSavedScroll(sortScopedKey)
        }
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = initialScroll.first,
            initialFirstVisibleItemScrollOffset = initialScroll.second
        )
        var resetPending by remember(sortScopedKey, sortResetNonce) {
            mutableStateOf(sortResetNonce > 0 || (initialScroll.first == 0 && initialScroll.second == 0))
        }
        LaunchedEffect(sortScopedKey, sortResetNonce) {
            if (sortResetNonce > 0) {
                resetPending = true
                listState.scrollToItem(0, 0)
                onSaveScroll(sortScopedKey, 0, 0)
            }
        }
        LaunchedEffect(sortScopedKey, sortResetNonce, videoOrderSignature) {
            if (resetPending && videos.isNotEmpty()) {
                listState.scrollToItem(0, 0)
                onSaveScroll(sortScopedKey, 0, 0)
                delay(220L)
                listState.scrollToItem(0, 0)
                resetPending = false
            }
        }
        LaunchedEffect(sortScopedKey, listState) {
            var lastAtTop: Boolean? = null
            snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                .distinctUntilChanged()
                .collect { (idx, off) ->
                    val atTop = idx == 0 && off <= 4
                    if (atTop != lastAtTop) {
                        lastAtTop = atTop
                        onAtTopChanged(atTop)
                    }
                    if (!resetPending) {
                        onSaveScroll(sortScopedKey, idx, off)
                    }
                }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 96.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(videos, key = { it.uri }, contentType = { "video_row" }) { video ->
                    val folderName = video.folderUri?.let { folderNamesByUri[it] }.orEmpty()
                    val isNew = video.lastPlayedAt == 0L && video.lastPositionMs == 0L && video.addedAt >= newVideoCutoffMs
                    VideoFlatRow(
                        video = video,
                        folderName = folderName,
                        detailedBadges = detailedBadges,
                        isNew = isNew,
                        isActiveResume = video.uri == lastPlayedUri,
                        isSelectionMode = isSelectionMode,
                        isSelected = video.uri in selectedVideoUris,
                        imageLoader = imageLoader,
                        accentColor = accentColor,
                        onClick = {
                            if (isSelectionMode) onToggleSelectVideo(video)
                            else onPlayVideo(video)
                        },
                        onLongClick = { onLongPressVideo(video) },
                        onMoreClick = { onMoreClick(video) }
                    )
                }
            }
            LazyColumnFastScroller(
                listState = listState,
                totalItems = videos.size,
                accentColor = accentColor,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VideoFlatRow(
    video: VideoEntity,
    folderName: String,
    detailedBadges: Boolean,
    isNew: Boolean,
    isActiveResume: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    imageLoader: ImageLoader,
    accentColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val palette = NexaTheme.colors
    val context = LocalContext.current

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
    val progressFraction = remember(video.durationMs, video.lastPositionMs) {
        if (video.durationMs > 0L && video.lastPositionMs > 2_000L) {
            (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0.03f, 1f)
        } else 0f
    }
    val metaText = remember(durationText, sizeText, folderName) {
        buildList {
            if (durationText.isNotEmpty()) add(durationText)
            if (sizeText.isNotEmpty()) add(sizeText)
            if (folderName.isNotEmpty()) add(folderName)
        }.joinToString(" • ")
    }
    val updatedThumbMap by VideoThumbCache.updatedUris.collectAsStateWithLifecycle()
    val thumbVersion = updatedThumbMap[video.uri] ?: 0
    val thumbRequest = remember(video.uri, thumbVersion) {
        val cacheKey = if (thumbVersion > 0) "${video.uri}#v$thumbVersion" else video.uri
        ImageRequest.Builder(context)
            .data(parsedUri)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .size(320, 180)
            .precision(Precision.INEXACT)
            .allowHardware(false)
            .crossfade(false)
            .build()
    }
    var thumbLoaded by remember(video.uri, thumbVersion) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) palette.surfaceHover else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("video_row_${video.title}"),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            modifier = Modifier
                .width(114.dp)
                .height(66.dp)
                .clip(VideoThumbShape)
                .background(palette.thumbBg)
                .border(1.dp, palette.borderPopover, VideoThumbShape)
        ) {
            if (!thumbLoaded) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = palette.inkSecondary.copy(alpha = 0.35f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(24.dp)
                )
            }
            AsyncImage(
                model = thumbRequest,
                imageLoader = imageLoader,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                onSuccess = { thumbLoaded = true },
                onError = { thumbLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
            if (isNew) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 4.dp, start = 4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(SignalCoral)
                        .padding(horizontal = 4.5.dp, vertical = 1.5.dp)
                        .testTag("video_new_badge_${video.title}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "NEW",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        lineHeight = 9.5.sp,
                        letterSpacing = 0.35.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (detailedBadges && durationText.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = if (progressFraction > 0f) 6.dp else 4.dp, end = 4.dp)
                        .clip(VideoBadgeShape)
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = durationText,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color(0xFF26292E))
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

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                color = if (isActiveResume) accentColor else palette.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (detailedBadges && resTag.isNotBlank()) {
                    Text(
                        text = resTag,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = onAccentColor(accentColor),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(VideoBadgeShape)
                            .background(accentColor)
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    )
                }
                if (metaText.isNotEmpty()) {
                    Text(
                        text = metaText,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        if (isSelectionMode) {
            NexaSelectionCheckbox(
                isSelected = isSelected,
                accentColor = accentColor,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMoreClick)
                    .testTag("video_menu_${video.title}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Options for ${video.title}",
                    tint = palette.inkSilver,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun HomeSearchResultsList(
    folders: List<FolderEntity>,
    videos: List<VideoEntity>,
    folderSizesBytes: Map<String, Long>,
    newVideoCountsByFolder: Map<String, Int>,
    folderNamesByUri: Map<String, String>,
    detailedBadges: Boolean,
    selectedFolderUris: Set<String>,
    selectedVideoUris: Set<String>,
    isFolderSelectionMode: Boolean,
    isVideoSelectionMode: Boolean,
    imageLoader: ImageLoader,
    accentColor: Color,
    onAtTopChanged: (Boolean) -> Unit = {},
    onClearSearch: () -> Unit,
    onOpenFolder: (FolderEntity) -> Unit,
    onToggleSelectFolder: (FolderEntity) -> Unit,
    onLongPressFolder: (FolderEntity) -> Unit,
    onFolderMoreClick: (FolderEntity) -> Unit,
    onPlayVideo: (VideoEntity) -> Unit,
    onToggleSelectVideo: (VideoEntity) -> Unit,
    onLongPressVideo: (VideoEntity) -> Unit,
    onVideoMoreClick: (VideoEntity) -> Unit
) {
    val palette = NexaTheme.colors
    if (folders.isEmpty() && videos.isEmpty()) {
        PlainEmptyPrompt(
            title = "No Matches Found",
            subtitle = "No folders or videos matched your search.",
            buttonLabel = "Clear Search",
            accentColor = accentColor,
            onActionClick = onClearSearch
        )
        return
    }

    val lastPlayedUri = remember(videos) { findLastPlayedUri(videos) }
    val newVideoCutoffMs = remember {
        System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= 4 }
            .distinctUntilChanged()
            .collect { atTop ->
                onAtTopChanged(atTop)
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 96.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_search_results_list")
        ) {
            if (folders.isNotEmpty()) {
                item(key = "search_header_folders", contentType = "search_header") {
                    Text(
                        text = "Folders (${folders.size})",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        letterSpacing = 0.3.sp,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp)
                    )
                }
                itemsIndexed(
                    items = folders,
                    key = { _, it -> "sf_${it.treeUri}" },
                    contentType = { _, _ -> "folder_list" }
                ) { index, folder ->
                    FolderFlatRow(
                        folder = folder,
                        folderSizeBytes = folderSizesBytes[folder.treeUri] ?: 0L,
                        newVideoCount = newVideoCountsByFolder[folder.treeUri] ?: 0,
                        colorIndex = index,
                        isSelectionMode = isFolderSelectionMode,
                        isSelected = folder.treeUri in selectedFolderUris,
                        onClick = {
                            if (isFolderSelectionMode) onToggleSelectFolder(folder)
                            else onOpenFolder(folder)
                        },
                        onLongClick = { onLongPressFolder(folder) },
                        onMoreClick = { onFolderMoreClick(folder) }
                    )
                }
            }
            if (videos.isNotEmpty()) {
                item(key = "search_header_videos", contentType = "search_header") {
                    Text(
                        text = "Videos (${videos.size})",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        letterSpacing = 0.3.sp,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = if (folders.isNotEmpty()) 14.dp else 8.dp,
                            bottom = 2.dp
                        )
                    )
                }
                items(
                    items = videos,
                    key = { "sv_${it.uri}" },
                    contentType = { "video_row" }
                ) { video ->
                    val folderName = video.folderUri?.let { folderNamesByUri[it] }.orEmpty()
                    val isNew = video.lastPlayedAt == 0L && video.lastPositionMs == 0L && video.addedAt >= newVideoCutoffMs
                    VideoFlatRow(
                        video = video,
                        folderName = folderName,
                        detailedBadges = detailedBadges,
                        isNew = isNew,
                        isActiveResume = video.uri == lastPlayedUri,
                        isSelectionMode = isVideoSelectionMode,
                        isSelected = video.uri in selectedVideoUris,
                        imageLoader = imageLoader,
                        accentColor = accentColor,
                        onClick = {
                            if (isVideoSelectionMode) onToggleSelectVideo(video)
                            else onPlayVideo(video)
                        },
                        onLongClick = { onLongPressVideo(video) },
                        onMoreClick = { onVideoMoreClick(video) }
                    )
                }
            }
        }
        LazyColumnFastScroller(
            listState = listState,
            totalItems = folders.size + videos.size,
            accentColor = accentColor,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}
