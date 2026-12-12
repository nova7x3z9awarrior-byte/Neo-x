package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.data.local.FolderEntity
import com.example.data.local.StreamEntity
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.SortOrder
import com.example.ui.LibraryTab
import com.example.ui.components.FolderFlatRow
import com.example.ui.components.FolderTabTile
import com.example.ui.components.KinoXBrandMark
import com.example.ui.components.ResumeCapsulePill
import com.example.ui.components.SegmentedPillBar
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
    selectedTab: LibraryTab,
    selectedFolder: FolderEntity?,
    folders: List<FolderEntity>,
    allVideos: List<VideoEntity>,
    folderVideos: List<VideoEntity>,
    lastPlayedVideo: VideoEntity?,
    streams: List<StreamEntity>,
    searchQuery: String,
    isScanning: Boolean,
    settings: PlayerSettings,
    accentColor: Color,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenFolder: (FolderEntity?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddFolderClick: () -> Unit,
    onPickVideosClick: () -> Unit,
    onOpenFileClick: () -> Unit,
    onRescanFolder: (FolderEntity) -> Unit,
    onRemoveFolder: (FolderEntity) -> Unit,
    onPlayVideo: (VideoEntity, List<VideoEntity>) -> Unit,
    onPlayFromStart: (VideoEntity, List<VideoEntity>) -> Unit,
    onRemoveVideo: (VideoEntity) -> Unit,
    onPlayStream: (String, String) -> Unit,
    onDeleteStream: (StreamEntity) -> Unit,
    onToggleFoldersView: () -> Unit,
    onChangeSortOrder: (SortOrder) -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedFolder != null) {
        BackHandler { onOpenFolder(null) }
    }

    val context = LocalContext.current
    val videoImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()
    }

    // Plain Obsidian background — ZERO cards behind folders or lists
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Top Brand Header
        if (selectedFolder == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KinoXBrandMark(accentColor = accentColor, size = 34.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "KinoX",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                    Text(
                        text = "MPV ENGINE · PRO PLAYER",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }

                if (isScanning) {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                if (selectedTab == LibraryTab.FOLDERS) {
                    IconButton(
                        onClick = onToggleFoldersView,
                        modifier = Modifier.testTag("toggle_folder_view_button")
                    ) {
                        Icon(
                            imageVector = if (settings.foldersGridView) Icons.Filled.ViewAgenda else Icons.Filled.GridView,
                            contentDescription = "Toggle grid or list",
                            tint = InkPrimary
                        )
                    }
                } else if (selectedTab == LibraryTab.VIDEOS) {
                    SortMenuButton(
                        currentSort = settings.sortOrder,
                        accentColor = accentColor,
                        onSelectSort = onChangeSortOrder
                    )
                }

                // Quick Pick Video button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentColor)
                        .clickable(onClick = onPickVideosClick)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("header_pick_video_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pick", style = MaterialTheme.typography.labelLarge, color = InkOnAccent)
                    }
                }
            }
        } else {
            // Opened Folder Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onOpenFolder(null) },
                    modifier = Modifier.testTag("folder_back_button")
                ) {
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
                    Text(
                        text = "${folderVideos.size} VIDEOS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
                SortMenuButton(
                    currentSort = settings.sortOrder,
                    accentColor = accentColor,
                    onSelectSort = onChangeSortOrder
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Search Pill (matching Image 4 dark search pill)
        if (selectedTab != LibraryTab.STREAMS) {
            SearchPillBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                accentColor = accentColor
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Dynamic Island Resume Capsule if recent video exists
        if (selectedFolder == null && selectedTab != LibraryTab.STREAMS && lastPlayedVideo != null) {
            val frac = if (lastPlayedVideo.durationMs > 0L) {
                (lastPlayedVideo.lastPositionMs.toFloat() / lastPlayedVideo.durationMs.toFloat()).coerceIn(0.05f, 1f)
            } else 0.1f
            ResumeCapsulePill(
                title = lastPlayedVideo.title,
                progressText = formatDurationMs(lastPlayedVideo.lastPositionMs),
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

        // Segmented Pill Switcher (Folders | Videos | Streams) when at root
        if (selectedFolder == null) {
            SegmentedPillBar(
                items = LibraryTab.entries,
                selected = selectedTab,
                labelProvider = { it.label },
                onSelect = onSelectTab,
                accentColor = accentColor
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Content Area — directly on plain Obsidian background!
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (selectedFolder != null) {
                VideoFlatList(
                    videos = folderVideos,
                    imageLoader = videoImageLoader,
                    accentColor = accentColor,
                    emptyTitle = "Folder Has No Videos",
                    emptySubtitle = "Add videos to this folder or rescan it.",
                    onAddFolderClick = { onRescanFolder(selectedFolder) },
                    onPickVideosClick = onPickVideosClick,
                    primaryActionLabel = "Rescan Folder",
                    onPlayVideo = { vid -> onPlayVideo(vid, folderVideos) },
                    onPlayFromStart = { vid -> onPlayFromStart(vid, folderVideos) },
                    onRemoveVideo = onRemoveVideo
                )
            } else {
                when (selectedTab) {
                    LibraryTab.FOLDERS -> {
                        FoldersContent(
                            folders = folders,
                            gridView = settings.foldersGridView,
                            accentColor = accentColor,
                            onOpenFolder = { onOpenFolder(it) },
                            onAddFolderClick = onAddFolderClick,
                            onPickVideosClick = onPickVideosClick,
                            onOpenFileClick = onOpenFileClick,
                            onRescanFolder = onRescanFolder,
                            onRemoveFolder = onRemoveFolder
                        )
                    }
                    LibraryTab.VIDEOS -> {
                        VideoFlatList(
                            videos = allVideos,
                            imageLoader = videoImageLoader,
                            accentColor = accentColor,
                            emptyTitle = "No Videos Yet",
                            emptySubtitle = "Pick videos from your device or link a folder without broad storage permissions.",
                            onAddFolderClick = onAddFolderClick,
                            onPickVideosClick = onPickVideosClick,
                            primaryActionLabel = "Add Folder",
                            onPlayVideo = { vid -> onPlayVideo(vid, allVideos) },
                            onPlayFromStart = { vid -> onPlayFromStart(vid, allVideos) },
                            onRemoveVideo = onRemoveVideo
                        )
                    }
                    LibraryTab.STREAMS -> {
                        StreamsContent(
                            streams = streams,
                            accentColor = accentColor,
                            onPlayStream = onPlayStream,
                            onDeleteStream = onDeleteStream
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FoldersContent(
    folders: List<FolderEntity>,
    gridView: Boolean,
    accentColor: Color,
    onOpenFolder: (FolderEntity) -> Unit,
    onAddFolderClick: () -> Unit,
    onPickVideosClick: () -> Unit,
    onOpenFileClick: () -> Unit,
    onRescanFolder: (FolderEntity) -> Unit,
    onRemoveFolder: (FolderEntity) -> Unit
) {
    if (folders.isEmpty()) {
        EmptyLibraryActionView(
            title = "Link a Video Folder",
            subtitle = "Browse device folders in crisp Folder-Tab tiles or pick videos directly — zero storage permissions required.",
            primaryLabel = "Add Folder",
            secondaryLabel = "Pick Videos",
            tertiaryLabel = "Browse File",
            accentColor = accentColor,
            onPrimaryClick = onAddFolderClick,
            onSecondaryClick = onPickVideosClick,
            onTertiaryClick = onOpenFileClick
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Quick Action Strip directly on plain background
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickFlatPill(
                icon = Icons.Rounded.CreateNewFolder,
                label = "Add Folder",
                accentColor = accentColor,
                onClick = onAddFolderClick,
                modifier = Modifier.weight(1f).testTag("add_folder_button")
            )
            QuickFlatPill(
                icon = Icons.Rounded.VideoLibrary,
                label = "Open File",
                accentColor = InkPrimary,
                onClick = onOpenFileClick,
                modifier = Modifier.weight(1f).testTag("open_file_button")
            )
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val columns = if (maxWidth >= 600.dp) 3 else 2
            if (gridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(folders, key = { it.treeUri }) { folder ->
                        FolderTabTile(
                            folder = folder,
                            onClick = { onOpenFolder(folder) },
                            onRescan = { onRescanFolder(folder) },
                            onRemove = { onRemoveFolder(folder) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(folders, key = { it.treeUri }) { folder ->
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
    primaryActionLabel: String,
    onAddFolderClick: () -> Unit,
    onPickVideosClick: () -> Unit,
    onPlayVideo: (VideoEntity) -> Unit,
    onPlayFromStart: (VideoEntity) -> Unit,
    onRemoveVideo: (VideoEntity) -> Unit
) {
    if (videos.isEmpty()) {
        EmptyLibraryActionView(
            title = emptyTitle,
            subtitle = emptySubtitle,
            primaryLabel = primaryActionLabel,
            secondaryLabel = "Pick Videos",
            tertiaryLabel = null,
            accentColor = accentColor,
            onPrimaryClick = onAddFolderClick,
            onSecondaryClick = onPickVideosClick,
            onTertiaryClick = null
        )
        return
    }

    // Flat list directly on plain Obsidian background — NO cards under items!
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(videos, key = { it.uri }) { video ->
            VideoFlatRow(
                video = video,
                imageLoader = imageLoader,
                accentColor = accentColor,
                onClick = { onPlayVideo(video) },
                onPlayFromStart = { onPlayFromStart(video) },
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
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    val progressFraction = if (video.durationMs > 0L && video.lastPositionMs > 2_000L) {
        (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0.03f, 1f)
    } else 0f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp)
            .testTag("video_row_${video.title}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Video Thumbnail with duration pill & watch bar
        Box(
            modifier = Modifier
                .width(116.dp)
                .height(68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCarbon)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(Uri.parse(video.uri))
                    .videoFrameMillis(2000L)
                    .crossfade(true)
                    .build(),
                imageLoader = imageLoader,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Center subtle play icon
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

            if (video.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = formatDurationMs(video.durationMs),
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
                val res = formatResolutionTag(video.width, video.height)
                if (res.isNotBlank()) {
                    Text(
                        text = res,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = InkOnAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (video.sizeBytes > 0L) {
                    Text(
                        text = formatFileSize(video.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
                if (video.lastPositionMs > 5_000L) {
                    Text(
                        text = "· ${formatDurationMs(video.lastPositionMs)} left",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
            }
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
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
                    text = { Text("Remove from library", color = SignalCoral) },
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
private fun StreamsContent(
    streams: List<StreamEntity>,
    accentColor: Color,
    onPlayStream: (String, String) -> Unit,
    onDeleteStream: (StreamEntity) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "OPEN NETWORK STREAM",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            StreamTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                placeholder = "https://, rtsp://, rtmp://, .m3u8, .mkv",
                accentColor = accentColor,
                modifier = Modifier.testTag("stream_url_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            StreamTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                placeholder = "Optional stream title",
                accentColor = accentColor
            )
            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (urlInput.isNotBlank()) accentColor else SurfaceElevated)
                    .clickable(enabled = urlInput.isNotBlank()) {
                        onPlayStream(titleInput, urlInput)
                    }
                    .testTag("play_stream_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = if (urlInput.isNotBlank()) InkOnAccent else InkMuted
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Play in libmpv",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (urlInput.isNotBlank()) InkOnAccent else InkMuted
                    )
                }
            }
        }

        if (streams.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("RECENT STREAMS", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            }
            items(streams, key = { it.id }) { stream ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayStream(stream.title, stream.url) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCarbon),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = accentColor)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stream.title, style = MaterialTheme.typography.titleMedium, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stream.url, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onDeleteStream(stream) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete stream", tint = InkSecondary)
                    }
                }
                HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.4f), thickness = 0.6.dp)
            }
        }
    }
}

@Composable
private fun SearchPillBar(
    query: String,
    onQueryChange: (String) -> Unit,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(50))
            .background(SurfacePill)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = InkSecondary, modifier = Modifier.size(20.dp))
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
                modifier = Modifier.fillMaxWidth().testTag("search_input")
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = InkSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun StreamTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCarbon)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = InkMuted, maxLines = 1)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(accentColor),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun QuickFlatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCarbon)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(7.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = InkPrimary, maxLines = 1)
    }
}

@Composable
private fun SortMenuButton(
    currentSort: SortOrder,
    accentColor: Color,
    onSelectSort: (SortOrder) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", tint = InkPrimary)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = SurfaceElevated
        ) {
            SortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = order.label,
                            color = if (order == currentSort) accentColor else InkPrimary,
                            fontWeight = if (order == currentSort) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectSort(order)
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryActionView(
    title: String,
    subtitle: String,
    primaryLabel: String,
    secondaryLabel: String,
    tertiaryLabel: String?,
    accentColor: Color,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit,
    onTertiaryClick: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(SurfaceCarbon)
                .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp))
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor)
                    .clickable(onClick = onPrimaryClick)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("empty_primary_button")
            ) {
                Text(primaryLabel, style = MaterialTheme.typography.labelLarge, color = InkOnAccent)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onSecondaryClick)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("empty_secondary_button")
            ) {
                Text(secondaryLabel, style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            }
        }
        if (tertiaryLabel != null && onTertiaryClick != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = tertiaryLabel,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTertiaryClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
