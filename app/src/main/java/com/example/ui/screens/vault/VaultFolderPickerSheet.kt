package com.example.ui.screens.vault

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.FolderEntity
import com.example.data.local.VideoEntity
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaBackChevronIcon
import com.example.ui.theme.NexaFolderIcon
import com.example.ui.theme.NexaSearchIcon
import com.example.ui.theme.NexaSelectionCheckbox
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize

@Composable
internal fun VaultFolderPickerSheet(
    folders: List<FolderEntity>,
    videos: List<VideoEntity>,
    folderSizesBytes: Map<String, Long>,
    accentColor: Color,
    onConfirm: (List<VideoEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }
    var search by remember { mutableStateOf("") }
    var openFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler(enabled = openFolder != null) {
        openFolder = null
        search = ""
    }

    val videosByFolder = remember(videos) {
        videos.groupBy { it.folderUri.orEmpty() }
    }

    val sortedFolders = remember(folders, videosByFolder, search) {
        val q = search.trim()
        folders
            .filter { f ->
                val hasVideos = !videosByFolder[f.treeUri].isNullOrEmpty()
                hasVideos && (q.isEmpty() || f.name.contains(q, ignoreCase = true))
            }
            .sortedBy { it.name.lowercase() }
    }

    val currentFolderVideos = remember(openFolder, videosByFolder, search) {
        val folder = openFolder ?: return@remember emptyList()
        val q = search.trim()
        videosByFolder[folder.treeUri].orEmpty()
            .filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) }
    }

    val activeFolder = openFolder

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(palette.surfaceElevated)
                    .clickable(interactionSource = sheetInteraction, indication = null, onClick = {})
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 10.dp)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (palette.isDark) Color(0xFF3A3E46) else palette.borderPopover)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeFolder != null) {
                            IconButton(
                                onClick = {
                                    openFolder = null
                                    search = ""
                                },
                                modifier = Modifier.testTag("vault_picker_back")
                            ) {
                                NexaBackChevronIcon(
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }
                        Text(
                            text = if (activeFolder != null) activeFolder.name else "Select Folder",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (activeFolder != null && currentFolderVideos.isNotEmpty()) {
                        val allInFolderSelected = currentFolderVideos.all { it.uri in selectedUris }
                        TextButton(
                            onClick = {
                                val uris = currentFolderVideos.map { it.uri }.toSet()
                                selectedUris = if (allInFolderSelected) {
                                    selectedUris - uris
                                } else {
                                    selectedUris + uris
                                }
                            },
                            modifier = Modifier.testTag("vault_picker_select_all")
                        ) {
                            Text(
                                text = if (allInFolderSelected) "Deselect" else "Select all",
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = accentColor
                            )
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = "Cancel",
                                fontFamily = InterFamily,
                                fontSize = 14.sp,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.pillBg)
                        .border(1.dp, palette.borderPopover, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexaSearchIcon(tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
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
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (activeFolder == null) {
                    if (sortedFolders.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (folders.isEmpty()) "No folders found" else "No matching folders",
                                fontFamily = InterFamily,
                                fontSize = 14.sp,
                                color = palette.inkSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(sortedFolders, key = { it.treeUri }) { folder ->
                                val count = videosByFolder[folder.treeUri]?.size ?: folder.videoCount
                                val bytes = folderSizesBytes[folder.treeUri] ?: 0L
                                val sizeStr = if (bytes > 0L) " · ${formatFileSize(bytes)}" else ""
                                val selectedInFolder = videosByFolder[folder.treeUri]
                                    ?.count { it.uri in selectedUris } ?: 0
                                val meta = "$count video${if (count == 1) "" else "s"}$sizeStr"

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            openFolder = folder
                                            search = ""
                                        }
                                        .padding(horizontal = 6.dp, vertical = 10.dp)
                                        .testTag("vault_picker_folder_${folder.name}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexaFolderIcon(
                                        darkMode = palette.isDark,
                                        highlighted = false,
                                        accentColor = accentColor,
                                        modifier = Modifier.size(48.dp)
                                    )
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
                                        Text(
                                            text = if (selectedInFolder > 0) "$meta · $selectedInFolder selected" else meta,
                                            fontFamily = InterFamily,
                                            fontSize = 12.5.sp,
                                            color = if (selectedInFolder > 0) accentColor else palette.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = palette.inkSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (currentFolderVideos.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching videos",
                                fontFamily = InterFamily,
                                fontSize = 14.sp,
                                color = palette.inkSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(currentFolderVideos, key = { it.uri }) { video ->
                                val checked = video.uri in selectedUris
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (checked) palette.accentSoft else Color.Transparent)
                                        .clickable {
                                            selectedUris = if (checked) selectedUris - video.uri else selectedUris + video.uri
                                        }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexaSelectionCheckbox(
                                        isSelected = checked,
                                        accentColor = accentColor
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.VideoFile,
                                        contentDescription = null,
                                        tint = palette.inkSilver,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = video.title,
                                            fontFamily = InterFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.sp,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val dur = if (video.durationMs > 0L) formatDurationMs(video.durationMs) else ""
                                        val sz = if (video.sizeBytes > 0L) formatFileSize(video.sizeBytes) else ""
                                        val meta = listOf(dur, sz).filter { it.isNotEmpty() }.joinToString(" · ")
                                        if (meta.isNotEmpty()) {
                                            Text(
                                                text = meta,
                                                fontFamily = InterFamily,
                                                fontSize = 12.sp,
                                                color = palette.inkSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selectedUris.isNotEmpty()) accentColor else palette.pillBg)
                        .clickable(enabled = selectedUris.isNotEmpty()) {
                            onConfirm(videos.filter { it.uri in selectedUris })
                        }
                        .testTag("vault_library_import_confirm"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedUris.isEmpty()) "Select videos to move" else "Move ${selectedUris.size} to Vault",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = if (selectedUris.isNotEmpty()) onAccentColor(accentColor) else palette.inkSecondary
                    )
                }
            }
        }
    }
}
