package com.example.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.player.SortOrder
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize
import com.example.utils.formatResolutionTag
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

internal sealed interface ActionSheetTarget {
    data class FolderTarget(val folder: FolderEntity, val sizeBytes: Long) : ActionSheetTarget
    data class VideoTarget(val video: VideoEntity, val folderName: String) : ActionSheetTarget
}

internal sealed interface PropertiesDialogTarget {
    data class SingleTarget(val target: ActionSheetTarget) : PropertiesDialogTarget
    data class BatchFoldersTarget(val folders: List<FolderEntity>, val totalSizeBytes: Long) : PropertiesDialogTarget
    data class BatchVideosTarget(val videos: List<VideoEntity>, val folderLabel: String) : PropertiesDialogTarget
}

@Composable
internal fun LibrarySortBottomSheet(
    currentOrder: SortOrder,
    accentColor: Color,
    onSelectOrder: (SortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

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
                .background(Color.Black.copy(alpha = 0.65f))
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
                    .clickable(
                        interactionSource = sheetInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("library_sort_sheet")
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 14.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.toggleOff)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sort by",
                        fontFamily = InterFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("sort_sheet_cancel")
                    ) {
                        Text(
                            text = "Cancel",
                            fontFamily = InterFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                SortOrder.entries.forEach { order ->
                    val selected = order == currentOrder
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.surfaceHover else Color.Transparent)
                            .clickable { onSelectOrder(order) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = order.label,
                            fontFamily = InterFamily,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.inkPrimary else palette.inkSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
internal fun ItemActionBottomSheet(
    target: ActionSheetTarget,
    accentColor: Color,
    onPlay: () -> Unit,
    onToggleFavorite: (() -> Unit)?,
    onAddToPlaylist: () -> Unit,
    onRename: () -> Unit,
    onProperties: () -> Unit,
    onMoveToVault: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    val title = when (target) {
        is ActionSheetTarget.FolderTarget -> target.folder.name
        is ActionSheetTarget.VideoTarget -> target.video.title
    }
    val meta = when (target) {
        is ActionSheetTarget.FolderTarget -> {
            val countPart = if (target.folder.videoCount == 1) "1 video" else "${target.folder.videoCount} videos"
            val sizePart = if (target.sizeBytes > 0L) " · ${formatFileSize(target.sizeBytes)}" else ""
            "$countPart$sizePart"
        }
        is ActionSheetTarget.VideoTarget -> {
            val parts = buildList {
                if (target.folderName.isNotBlank()) add(target.folderName)
                if (target.video.durationMs > 0L) add(formatDurationMs(target.video.durationMs))
                if (target.video.sizeBytes > 0L) add(formatFileSize(target.video.sizeBytes))
            }
            parts.joinToString(" · ")
        }
    }
    val isFav = (target as? ActionSheetTarget.VideoTarget)?.video?.isFavorite == true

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
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(palette.surfaceElevated)
                    .clickable(interactionSource = sheetInteraction, indication = null, onClick = {})
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("item_action_sheet")
            ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.toggleOff)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .padding(bottom = 10.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (meta.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = meta,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = palette.borderPopover, thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SheetActionRow(
                    icon = Icons.Rounded.PlayArrow,
                    label = if (target is ActionSheetTarget.FolderTarget) "Play folder queue" else "Play",
                    labelColor = palette.inkPrimary,
                    iconTint = accentColor,
                    onClick = { onDismiss(); onPlay() }
                )
                if (onToggleFavorite != null) {
                    SheetActionRow(
                        icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = if (isFav) "Remove from Favorites" else "Add to Favorites",
                        labelColor = accentColor,
                        iconTint = accentColor,
                        onClick = { onDismiss(); onToggleFavorite() }
                    )
                }
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = "Add to Playlist",
                    labelColor = palette.inkSilver,
                    iconTint = palette.inkSilver,
                    onClick = { onDismiss(); onAddToPlaylist() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.DriveFileRenameOutline,
                    label = "Rename",
                    labelColor = palette.inkSilver,
                    iconTint = palette.inkSilver,
                    onClick = { onDismiss(); onRename() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.Info,
                    label = "Properties",
                    labelColor = palette.inkSilver,
                    iconTint = palette.inkSilver,
                    onClick = { onDismiss(); onProperties() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.Lock,
                    label = "Move to Private Vault",
                    labelColor = palette.inkSilver,
                    iconTint = palette.inkSilver,
                    onClick = { onDismiss(); onMoveToVault() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.VisibilityOff,
                    label = if (target is ActionSheetTarget.FolderTarget) "Hide folder" else "Hide video",
                    labelColor = palette.inkSilver,
                    iconTint = palette.inkSecondary,
                    onClick = { onDismiss(); onHide() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete",
                    labelColor = palette.danger,
                    iconTint = palette.danger,
                    onClick = { onDismiss(); onDelete() }
                )
                SheetActionRow(
                    icon = null,
                    label = "Cancel",
                    labelColor = palette.inkSecondary,
                    iconTint = palette.inkSecondary,
                    onClick = onDismiss
                )
            }
        }
    }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector?,
    label: String,
    labelColor: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }
        Text(
            text = label,
            fontFamily = InterFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun RenameItemDialog(
    initialTitle: String,
    accentColor: Color,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var input by remember(initialTitle) { mutableStateOf(initialTitle) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceElevated)
                .padding(22.dp)
        ) {
            Text(
                text = "Rename",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                label = { Text("Title", fontFamily = InterFamily) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = palette.borderPopover,
                    focusedTextColor = palette.inkPrimary,
                    unfocusedTextColor = palette.inkPrimary,
                    focusedLabelColor = accentColor,
                    unfocusedLabelColor = palette.inkSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                DialogPillButton(
                    label = "Cancel",
                    backgroundColor = Color.Transparent,
                    textColor = palette.inkSilver,
                    borderColor = palette.borderPopover,
                    onClick = onDismiss
                )
                DialogPillButton(
                    label = "Save",
                    backgroundColor = accentColor,
                    textColor = onAccentColor(accentColor),
                    borderColor = Color.Transparent,
                    onClick = {
                        if (input.isNotBlank()) {
                            onSave(input.trim())
                            onDismiss()
                        }
                    }
                )
            }
        }
    }
}

@Composable
internal fun DeleteConfirmDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceElevated)
                .padding(22.dp)
        ) {
            Text(
                text = "Delete",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                fontFamily = InterFamily,
                fontSize = 14.sp,
                color = palette.inkSilver,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                DialogPillButton(
                    label = "Cancel",
                    backgroundColor = Color.Transparent,
                    textColor = palette.inkSilver,
                    borderColor = palette.borderPopover,
                    onClick = onDismiss
                )
                DialogPillButton(
                    label = "Delete",
                    backgroundColor = palette.danger,
                    textColor = Color.White,
                    borderColor = Color.Transparent,
                    onClick = {
                        onConfirm()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
internal fun MoveToVaultConfirmDialog(
    count: Int,
    accentColor: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val label = if (count == 1) "1 video will be moved to Private Vault, which is only accessible to you."
    else "$count videos will be moved to Private Vault, which is only accessible to you."

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceElevated)
                .padding(22.dp)
        ) {
            Text(
                text = "Move to Private Vault",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = label,
                fontFamily = InterFamily,
                fontSize = 14.sp,
                color = palette.inkSilver,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                DialogPillButton(
                    label = "Cancel",
                    backgroundColor = Color.Transparent,
                    textColor = palette.inkSilver,
                    borderColor = palette.borderPopover,
                    onClick = onDismiss
                )
                DialogPillButton(
                    label = "Move",
                    backgroundColor = accentColor,
                    textColor = onAccentColor(accentColor),
                    borderColor = Color.Transparent,
                    onClick = {
                        onConfirm()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
internal fun ItemPropertiesDialog(
    target: PropertiesDialogTarget,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val dateFmt = remember { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()) }

    val rows = remember(target) {
        when (target) {
            is PropertiesDialogTarget.SingleTarget -> when (val single = target.target) {
                is ActionSheetTarget.FolderTarget -> listOf(
                    "Name" to single.folder.name,
                    "Location" to (single.folder.treeUri.ifBlank { "Device Storage/${single.folder.name}" }),
                    "Date" to (if (single.folder.addedAt > 0L) dateFmt.format(Date(single.folder.addedAt)) else "—"),
                    "Size" to formatFileSize(single.sizeBytes.coerceAtLeast(0L)),
                    "Files" to "${single.folder.videoCount} video${if (single.folder.videoCount == 1) "" else "s"}"
                )
                is ActionSheetTarget.VideoTarget -> {
                    val res = formatResolutionTag(single.video.width, single.video.height).ifBlank {
                        if (single.video.width > 0 && single.video.height > 0) "${single.video.width}×${single.video.height}" else "—"
                    }
                    listOf(
                        "Name" to single.video.title,
                        "Location" to (single.folderName.ifBlank { "Device Storage" }),
                        "Date" to (if (single.video.addedAt > 0L) dateFmt.format(Date(single.video.addedAt)) else "—"),
                        "Size" to formatFileSize(single.video.sizeBytes.coerceAtLeast(0L)),
                        "Duration" to (if (single.video.durationMs > 0L) formatDurationMs(single.video.durationMs) else "—"),
                        "Resolution" to res
                    )
                }
            }
            is PropertiesDialogTarget.BatchFoldersTarget -> {
                val totalVideos = target.folders.sumOf { it.videoCount }
                val latestDate = target.folders.maxOfOrNull { it.addedAt } ?: 0L
                listOf(
                    "Selected" to "${target.folders.size} folder${if (target.folders.size == 1) "" else "s"}",
                    "Location" to (if (target.folders.size == 1) target.folders.first().name else "Multiple folders"),
                    "Date" to (if (latestDate > 0L) dateFmt.format(Date(latestDate)) else "—"),
                    "Size" to formatFileSize(target.totalSizeBytes.coerceAtLeast(0L)),
                    "Files" to "$totalVideos video${if (totalVideos == 1) "" else "s"}"
                )
            }
            is PropertiesDialogTarget.BatchVideosTarget -> {
                val totalSize = target.videos.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                val totalDur = target.videos.sumOf { it.durationMs.coerceAtLeast(0L) }
                val latestDate = target.videos.maxOfOrNull { it.addedAt } ?: 0L
                listOf(
                    "Selected" to "${target.videos.size} video${if (target.videos.size == 1) "" else "s"}",
                    "Location" to target.folderLabel.ifBlank { "Device Storage" },
                    "Date" to (if (latestDate > 0L) dateFmt.format(Date(latestDate)) else "—"),
                    "Size" to formatFileSize(totalSize),
                    "Duration" to (if (totalDur > 0L) formatDurationMs(totalDur) else "—")
                )
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceElevated)
                .padding(22.dp)
        ) {
            Text(
                text = "Properties",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { (key, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = key,
                            fontFamily = InterFamily,
                            fontSize = 13.5.sp,
                            color = palette.inkSecondary,
                            modifier = Modifier.width(92.dp)
                        )
                        Text(
                            text = value,
                            fontFamily = InterFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                DialogPillButton(
                    label = "OK",
                    backgroundColor = accentColor,
                    textColor = onAccentColor(accentColor),
                    borderColor = Color.Transparent,
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
internal fun AddBatchToPlaylistDialog(
    targetUris: List<String>,
    playlists: List<PlaylistWithCount>,
    accentColor: Color,
    onAddExisting: (Long, List<String>) -> Unit,
    onCreateAndAdd: (String, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var newListName by remember(targetUris) { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceElevated)
                .padding(22.dp)
        ) {
            Text(
                text = if (targetUris.size > 1) "Add ${targetUris.size} Videos to Playlist" else "Add to Playlist",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (playlists.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.pillBg)
                                .clickable {
                                    onAddExisting(pl.id, targetUris)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = pl.name,
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "${pl.videoCount}",
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = accentColor
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)
                Spacer(modifier = Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = newListName,
                onValueChange = { newListName = it },
                label = { Text("Create new playlist", fontFamily = InterFamily) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = palette.borderPopover,
                    focusedTextColor = palette.inkPrimary,
                    unfocusedTextColor = palette.inkPrimary,
                    focusedLabelColor = accentColor,
                    unfocusedLabelColor = palette.inkSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                DialogPillButton(
                    label = "Close",
                    backgroundColor = Color.Transparent,
                    textColor = palette.inkSilver,
                    borderColor = palette.borderPopover,
                    onClick = onDismiss
                )
                DialogPillButton(
                    label = "Create & Add",
                    backgroundColor = accentColor,
                    textColor = onAccentColor(accentColor),
                    borderColor = Color.Transparent,
                    onClick = {
                        if (newListName.isNotBlank()) {
                            onCreateAndAdd(newListName.trim(), targetUris)
                            onDismiss()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DialogPillButton(
    label: String,
    backgroundColor: Color,
    textColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .then(
                if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, RoundedCornerShape(50))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Slim right-edge draggable fast scroller overlay for long LazyColumn lists (> 12 items).
 */
@Composable
internal fun LazyColumnFastScroller(
    listState: LazyListState,
    totalItems: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (totalItems <= 12) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(0f) }

    val layoutInfo = listState.layoutInfo
    val visibleCount = layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
    val maxIndex = (totalItems - visibleCount).coerceAtLeast(1)
    val scrollFrac = (listState.firstVisibleItemIndex.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)
    val activeFrac = if (isDragging) dragFrac else scrollFrac

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(24.dp)
            .padding(top = 6.dp, bottom = 92.dp, end = 2.dp)
    ) {
        val thumbHeight = 42.dp
        val trackPx = with(density) { (maxHeight - thumbHeight).coerceAtLeast(1.dp).toPx() }
        val offsetY = (activeFrac * trackPx).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(totalItems, trackPx) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val frac = (offset.y / trackPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            dragFrac = frac
                            val target = (frac * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { listState.scrollToItem(target) }
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.y / trackPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            dragFrac = frac
                            val target = (frac * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                            scope.launch { listState.scrollToItem(target) }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, offsetY) }
                    .width(if (isDragging) 6.dp else 4.dp)
                    .height(thumbHeight)
                    .clip(CircleShape)
                    .background(
                        if (isDragging) accentColor else NexaTheme.colors.inkSecondary.copy(alpha = 0.45f)
                    )
            )
        }
    }
}
