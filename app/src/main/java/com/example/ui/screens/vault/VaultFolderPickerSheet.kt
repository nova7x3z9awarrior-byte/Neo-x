package com.example.ui.screens.vault

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.local.FolderEntity
import com.example.data.local.VideoEntity
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaBackChevronIcon
import com.example.ui.theme.NexaFolderIcon
import com.example.ui.theme.NexaFolderLockIcon
import com.example.ui.theme.NexaSearchIcon
import com.example.ui.theme.NexaSelectAllIcon
import com.example.ui.theme.NexaSelectionCheckbox
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor
import com.example.utils.VideoThumbnailFetcher
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize
import com.example.utils.formatResolutionTag

private val PickerThumbShape = RoundedCornerShape(10.dp)
private val PickerBadgeShape = RoundedCornerShape(5.dp)

@Composable
internal fun VaultFolderPickerScreen(
    folders: List<FolderEntity>,
    videos: List<VideoEntity>,
    folderSizesBytes: Map<String, Long>,
    accentColor: Color,
    imageLoader: ImageLoader? = null,
    onConfirm: (List<VideoEntity>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val context = LocalContext.current
    val resolvedImageLoader = imageLoader ?: remember(context) {
        ImageLoader.Builder(context.applicationContext)
            .components {
                add(VideoThumbnailFetcher.Factory(context.applicationContext))
                add(VideoFrameDecoder.Factory())
            }
            .allowHardware(false)
            .build()
    }

    var searchExpanded by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var openFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) runCatching { searchFocusRequester.requestFocus() }
    }

    val videosByFolder = remember(videos) {
        videos.groupBy { it.folderUri.orEmpty() }
    }

    val visibleFolders = remember(folders, videosByFolder, search) {
        val q = search.trim()
        folders.filter { f ->
            val hasVideos = !videosByFolder[f.treeUri].isNullOrEmpty()
            hasVideos && (q.isEmpty() || f.name.contains(q, ignoreCase = true))
        }
    }

    val currentFolderVideos = remember(openFolder, videosByFolder, search) {
        val folder = openFolder ?: return@remember emptyList()
        val q = search.trim()
        videosByFolder[folder.treeUri].orEmpty()
            .filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) }
    }

    val activeFolder = openFolder

    val selectableVideosInScope = remember(activeFolder, currentFolderVideos) {
        if (activeFolder != null) currentFolderVideos else emptyList()
    }

    val allInScopeSelected = selectableVideosInScope.isNotEmpty() &&
        selectableVideosInScope.all { it.uri in selectedUris }

    val toggleSelectAll: () -> Unit = {
        val scopeUris = selectableVideosInScope.map { it.uri }.toSet()
        if (scopeUris.isNotEmpty()) {
            selectedUris = if (allInScopeSelected) {
                selectedUris - scopeUris
            } else {
                selectedUris + scopeUris
            }
        }
    }

    val navigateBack: () -> Unit = {
        when {
            searchExpanded -> {
                searchExpanded = false
                search = ""
            }
            activeFolder != null -> {
                selectedUris = emptySet()
                openFolder = null
                search = ""
            }
            else -> onDismiss()
        }
    }

    BackHandler(onBack = navigateBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("vault_folder_picker_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar matching Library / Private Vault header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(palette.bgPlain)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = navigateBack,
                    modifier = Modifier.testTag("vault_picker_back")
                ) {
                    NexaBackChevronIcon(
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = activeFolder?.name ?: "Add to Vault",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 2.dp)
                )

                IconButton(
                    onClick = {
                        if (searchExpanded) {
                            searchExpanded = false
                            search = ""
                        } else {
                            searchExpanded = true
                        }
                    },
                    modifier = Modifier.testTag("vault_picker_search_toggle")
                ) {
                    NexaSearchIcon(
                        tint = if (searchExpanded) accentColor else palette.inkPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                if (activeFolder != null) {
                    IconButton(
                        onClick = toggleSelectAll,
                        enabled = selectableVideosInScope.isNotEmpty(),
                        modifier = Modifier
                            .semantics {
                                contentDescription = if (allInScopeSelected) "Deselect all" else "Select all"
                            }
                            .testTag("vault_picker_select_all")
                    ) {
                        NexaSelectAllIcon(
                            tint = when {
                                selectableVideosInScope.isEmpty() -> palette.inkSecondary.copy(alpha = 0.45f)
                                allInScopeSelected -> accentColor
                                else -> palette.inkPrimary
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)

            if (searchExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.pillBg)
                        .border(
                            width = 1.dp,
                            color = if (search.isNotEmpty()) accentColor else palette.borderPopover,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexaSearchIcon(tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (search.isEmpty()) {
                            Text(
                                text = if (activeFolder == null) "Search folders..." else "Search videos...",
                                fontFamily = InterFamily,
                                fontSize = 14.sp,
                                color = palette.inkSecondary
                            )
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            cursorBrush = SolidColor(accentColor),
                            textStyle = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 14.sp,
                                color = palette.inkPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                                .testTag("vault_picker_search_input")
                        )
                    }
                    IconButton(
                        onClick = {
                            if (search.isNotEmpty()) {
                                search = ""
                            } else {
                                searchExpanded = false
                            }
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            // Sub-bar summary matching Library / Vault counts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val summaryText = if (activeFolder == null) {
                    val count = visibleFolders.size
                    "$count ${if (count == 1) "folder" else "folders"}"
                } else {
                    val count = currentFolderVideos.size
                    "$count ${if (count == 1) "video" else "videos"}"
                }
                Text(
                    text = summaryText,
                    fontFamily = InterFamily,
                    fontSize = 13.sp,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (selectedUris.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${selectedUris.size} selected",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = accentColor
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedUris = emptySet() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("vault_picker_clear_selected")
                        ) {
                            Text(
                                text = "Clear",
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                color = palette.lineSubtle,
                thickness = 0.8.dp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            val listBottomPadding = if (selectedUris.isNotEmpty()) 104.dp else 24.dp

            if (activeFolder == null) {
                if (visibleFolders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (folders.isEmpty()) "No folders found" else "No matching folders",
                            fontFamily = InterFamily,
                            fontSize = 14.5.sp,
                            color = palette.inkSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = listBottomPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = visibleFolders,
                            key = { _, f -> f.treeUri },
                            contentType = { _, _ -> "vault_picker_folder" }
                        ) { index, folder ->
                            val folderVideos = videosByFolder[folder.treeUri].orEmpty()
                            val count = folderVideos.size
                            val bytes = folderSizesBytes[folder.treeUri] ?: 0L
                            val sizeStr = if (bytes > 0L) " · ${formatFileSize(bytes)}" else ""
                            val selectedInFolder = folderVideos.count { it.uri in selectedUris }
                            val meta = "$count video${if (count == 1) "" else "s"}$sizeStr"

                            VaultPickerFolderRow(
                                folder = folder,
                                meta = meta,
                                selectedInFolder = selectedInFolder,
                                colorIndex = index,
                                accentColor = accentColor,
                                onClick = {
                                    selectedUris = emptySet()
                                    openFolder = folder
                                    search = ""
                                    searchExpanded = false
                                }
                            )
                        }
                    }
                }
            } else {
                if (currentFolderVideos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (search.isNotBlank()) "No matching videos" else "No videos in this folder",
                            fontFamily = InterFamily,
                            fontSize = 14.5.sp,
                            color = palette.inkSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = listBottomPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = currentFolderVideos,
                            key = { it.uri },
                            contentType = { "vault_picker_video" }
                        ) { video ->
                            val checked = video.uri in selectedUris
                            VaultPickerVideoRow(
                                video = video,
                                isSelected = checked,
                                imageLoader = resolvedImageLoader,
                                accentColor = accentColor,
                                onToggle = {
                                    selectedUris = if (checked) {
                                        selectedUris - video.uri
                                    } else {
                                        selectedUris + video.uri
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = selectedUris.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val count = selectedUris.size
            val buttonLabel = "Move to Vault ($count ${if (count == 1) "video" else "videos"})"
            val onAccent = onAccentColor(accentColor)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceElevated)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .shadow(4.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(accentColor)
                            .clickable {
                                onConfirm(videos.filter { it.uri in selectedUris })
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp)
                            .testTag("vault_library_import_confirm"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        NexaFolderLockIcon(
                            tint = onAccent,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = buttonLabel,
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = onAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultPickerFolderRow(
    folder: FolderEntity,
    meta: String,
    selectedInFolder: Int,
    colorIndex: Int,
    accentColor: Color,
    onClick: () -> Unit
) {
    val palette = NexaTheme.colors
    val hasSelection = selectedInFolder > 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (hasSelection) palette.surfaceHover.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("vault_picker_folder_${folder.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            NexaFolderIcon(
                darkMode = palette.isDark,
                highlighted = hasSelection,
                accentColor = accentColor,
                colorIndex = colorIndex,
                modifier = Modifier.size(50.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = meta,
                    fontFamily = InterFamily,
                    fontSize = 12.5.sp,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasSelection) {
                    Text(
                        text = "• $selectedInFolder selected",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = accentColor,
                        maxLines = 1
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.inkSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun VaultPickerVideoRow(
    video: VideoEntity,
    isSelected: Boolean,
    imageLoader: ImageLoader,
    accentColor: Color,
    onToggle: () -> Unit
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
    val metaText = remember(durationText, sizeText) {
        buildList {
            if (durationText.isNotEmpty()) add(durationText)
            if (sizeText.isNotEmpty()) add(sizeText)
        }.joinToString(" • ")
    }
    val thumbRequest = remember(video.uri) {
        ImageRequest.Builder(context)
            .data(parsedUri)
            .memoryCacheKey(video.uri)
            .diskCacheKey(video.uri)
            .size(320, 180)
            .precision(Precision.INEXACT)
            .allowHardware(false)
            .crossfade(false)
            .build()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) palette.surfaceHover else Color.Transparent)
            .clickable(onClick = onToggle)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("vault_picker_video_${video.title}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(114.dp)
                .height(66.dp)
                .clip(PickerThumbShape)
                .background(palette.thumbBg)
                .border(1.dp, palette.borderPopover, PickerThumbShape)
        ) {
            AsyncImage(
                model = thumbRequest,
                imageLoader = imageLoader,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (durationText.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 4.dp, end = 4.dp)
                        .clip(PickerBadgeShape)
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
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                color = if (isSelected) accentColor else palette.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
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
                        color = onAccentColor(accentColor),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(PickerBadgeShape)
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

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            NexaSelectionCheckbox(
                isSelected = isSelected,
                accentColor = accentColor
            )
        }
    }
}
