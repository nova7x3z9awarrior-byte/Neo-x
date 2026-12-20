package com.example.ui.screens.library

import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import coil.request.videoFrameMillis
import coil.size.Precision
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.player.FolderViewSize
import com.example.ui.components.FolderFlatRow
import com.example.ui.components.FolderTabTile
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize
import com.example.utils.formatResolutionTag

private val VideoThumbShape = RoundedCornerShape(10.dp)
private val VideoBadgeShape = RoundedCornerShape(5.dp)

@Composable
internal fun FoldersContent(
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
    val palette = NexaTheme.colors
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
                    Text(
                        "Scanning video folders...",
                        fontFamily = InterFamily,
                        fontSize = 13.5.sp,
                        color = palette.inkSecondary
                    )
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
            FolderViewSize.LIST -> {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(folders, key = { it.treeUri }, contentType = { "folder_list" }) { folder ->
                        FolderFlatRow(
                            folder = folder,
                            onClick = { onOpenFolder(folder) },
                            onRescan = { onRescanFolder(folder) },
                            onRemove = { onRemoveFolder(folder) }
                        )
                        HorizontalDivider(color = palette.lineSubtle, thickness = 0.6.dp)
                    }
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
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = folders,
                        key = { it.treeUri },
                        contentType = { if (isLarge) "folder_large" else "folder_compact" }
                    ) { folder ->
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
        }
    }
}

@Composable
internal fun PlaylistsContent(
    playlists: List<PlaylistWithCount>,
    accentColor: Color,
    onCreateNewClick: () -> Unit,
    onOpenPlaylist: (PlaylistWithCount) -> Unit,
    onDeletePlaylist: (PlaylistWithCount) -> Unit
) {
    val palette = NexaTheme.colors
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "new_playlist_action", contentType = "action") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.lineSubtle, RoundedCornerShape(12.dp))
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
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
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
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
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
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.pillBg),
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

@Composable
internal fun VideoFlatList(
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

    val lastPlayedUri = remember(videos) {
        videos.filter { it.lastPlayedAt > 0L }.maxByOrNull { it.lastPlayedAt }?.uri
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 88.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(videos, key = { it.uri }, contentType = { "video_row" }) { video ->
            VideoFlatRow(
                video = video,
                isActiveResume = video.uri == lastPlayedUri,
                imageLoader = imageLoader,
                accentColor = accentColor,
                onClick = { onPlayVideo(video) },
                onPlayFromStart = { onPlayFromStart(video) },
                onToggleFavorite = { onToggleFavorite(video) },
                onAddToPlaylist = { onAddToPlaylist(video) },
                onMoveToVault = { onMoveToVault(video) },
                onRemove = { onRemoveVideo(video) }
            )
            HorizontalDivider(color = palette.lineSubtle, thickness = 0.6.dp)
        }
    }
}

@Composable
private fun VideoFlatRow(
    video: VideoEntity,
    isActiveResume: Boolean,
    imageLoader: ImageLoader,
    accentColor: Color,
    onClick: () -> Unit,
    onPlayFromStart: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onMoveToVault: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = NexaTheme.colors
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
        if (video.lastPositionMs > 5_000L) " • ${formatDurationMs(video.lastPositionMs)}" else ""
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
            .size(280, 160)
            .precision(Precision.INEXACT)
            .allowHardware(true)
            .allowRgb565(true)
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
                .width(112.dp)
                .height(64.dp)
                .clip(VideoThumbShape)
                .background(palette.thumbBg)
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
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            if (durationText.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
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
                        .background(Color.Black.copy(alpha = 0.45f))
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
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = if (isActiveResume) accentColor else palette.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (resTag.isNotBlank()) {
                    Text(
                        text = resTag,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(VideoBadgeShape)
                            .background(accentColor)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                val metaColor = if (isActiveResume) accentColor else palette.inkSecondary
                if (sizeText.isNotEmpty() || playedText.isNotEmpty()) {
                    Text(
                        text = "$sizeText$playedText",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = metaColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (video.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (video.isFavorite) accentColor else palette.inkSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Video options", tint = palette.inkSecondary)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = palette.surfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Play from beginning", fontFamily = InterFamily, color = palette.inkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onPlayFromStart()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Add to Playlist", fontFamily = InterFamily, color = palette.inkPrimary) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = accentColor) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Move to Private Vault", fontFamily = InterFamily, color = palette.inkPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = accentColor) },
                    onClick = {
                        menuExpanded = false
                        onMoveToVault()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Hide from list", fontFamily = InterFamily, color = palette.danger) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    }
                )
            }
        }
    }
}
