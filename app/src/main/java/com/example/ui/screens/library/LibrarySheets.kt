package com.example.ui.screens.library

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.FolderEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.player.SortOrder
import com.example.ui.components.NexaBottomSheetDialog
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaFolderLockIcon
import com.example.ui.theme.NexaShareIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.NexaTrashIcon
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize
import com.example.utils.formatResolutionTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    val sheetBg = if (palette.isDark) Color(0xFF16181B) else palette.surfaceElevated
    val handleBg = if (palette.isDark) Color(0xFF3A3E46) else palette.borderPopover
    val ringOff = if (palette.isDark) Color(0xFF3E434C) else palette.borderPopover
    val dividerColor = if (palette.isDark) Color(0xFF22252B) else palette.lineSubtle
    val checkInk = onAccentColor(accentColor)

    NexaBottomSheetDialog(
        sheetBackground = sheetBg,
        isDark = palette.isDark,
        onDismiss = onDismiss,
        scrimAlpha = 0.70f,
        cornerRadius = 24.dp,
        horizontalPadding = 16.dp,
        topPadding = 10.dp,
        bottomPadding = 8.dp,
        bottomInsetExtra = 6.dp,
        testTag = "library_sort_sheet"
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(handleBg)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Sort by",
            fontFamily = InterFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = palette.inkPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = dividerColor, thickness = 1.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            val entries = SortOrder.entries
            entries.forEachIndexed { idx, order ->
                val selected = order == currentOrder
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectOrder(order)
                            onDismiss()
                        }
                        .padding(horizontal = 4.dp, vertical = 14.dp)
                        .testTag("sort_sheet_option_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = order.label,
                        fontFamily = InterFamily,
                        fontSize = 14.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) palette.inkPrimary else palette.inkSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (selected) accentColor else Color.Transparent)
                            .then(
                                if (selected) Modifier
                                else Modifier.border(2.dp, ringOff, CircleShape)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = checkInk,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
                if (idx < entries.lastIndex) {
                    HorizontalDivider(
                        color = if (palette.isDark) Color(0xFF1E2025) else palette.lineSubtle,
                        thickness = 0.75.dp
                    )
                }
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
    onShare: (() -> Unit)? = null,
    onMoveToVault: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit,
    deleteLabel: String = "Delete",
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors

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

    NexaBottomSheetDialog(
        sheetBackground = palette.surfaceElevated,
        isDark = palette.isDark,
        onDismiss = onDismiss,
        cornerRadius = 26.dp,
        maxWidth = 480.dp,
        horizontalPadding = 20.dp,
        topPadding = 12.dp,
        bottomPadding = 6.dp,
        bottomInsetExtra = 4.dp,
        testTag = "item_action_sheet"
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
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(0.dp)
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
            if (onShare != null) {
                SheetActionRow(
                    icon = null,
                    iconContent = {
                        NexaShareIcon(
                            tint = palette.inkSilver,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    label = "Share",
                    labelColor = palette.inkSilver,
                    iconTint = palette.inkSilver,
                    onClick = { onDismiss(); onShare() }
                )
            }
            SheetActionRow(
                icon = null,
                iconContent = {
                    NexaFolderLockIcon(
                        tint = palette.inkSilver,
                        modifier = Modifier.size(19.dp)
                    )
                },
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
                icon = null,
                iconContent = {
                    NexaTrashIcon(
                        tint = palette.danger,
                        modifier = Modifier.size(19.dp)
                    )
                },
                label = deleteLabel,
                labelColor = palette.danger,
                iconTint = palette.danger,
                onClick = { onDismiss(); onDelete() }
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector?,
    label: String,
    labelColor: Color,
    iconTint: Color,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (iconContent != null) {
            iconContent()
        } else if (icon != null) {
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
            fontSize = 14.5.sp,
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
                singleLine = false,
                minLines = 1,
                maxLines = 5,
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
                        val cleaned = input.replace("\n", " ").trim()
                        if (cleaned.isNotEmpty()) {
                            onSave(cleaned)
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
    title: String = "Delete",
    confirmLabel: String = "Delete",
    confirmColor: Color? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val buttonColor = confirmColor ?: palette.danger
    val buttonTextColor = if (confirmColor == null) Color.White else onAccentColor(buttonColor)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceElevated)
                .padding(22.dp)
        ) {
            Text(
                text = title,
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
                    label = confirmLabel,
                    backgroundColor = buttonColor,
                    textColor = buttonTextColor,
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
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()) }

    val fallbackLocation = remember(target) {
        when (target) {
            is PropertiesDialogTarget.SingleTarget -> when (val single = target.target) {
                is ActionSheetTarget.FolderTarget ->
                    single.folder.treeUri
                        .takeIf { it.startsWith("/") || it.startsWith("file://") }
                        ?.removePrefix("file://")
                        ?: single.folder.name
                is ActionSheetTarget.VideoTarget ->
                    single.folderName.ifBlank { "Device Storage" }
            }
            is PropertiesDialogTarget.BatchFoldersTarget ->
                if (target.folders.size == 1) target.folders.first().name else "Multiple folders"
            is PropertiesDialogTarget.BatchVideosTarget ->
                target.folderLabel.ifBlank { "Device Storage" }
        }
    }

    var resolvedLocation by remember(target) { mutableStateOf(fallbackLocation) }

    LaunchedEffect(target) {
        resolvedLocation = withContext(Dispatchers.IO) {
            when (target) {
                is PropertiesDialogTarget.SingleTarget -> when (val single = target.target) {
                    is ActionSheetTarget.FolderTarget ->
                        resolveFolderLocationPath(context, single.folder.treeUri, single.folder.name)
                    is ActionSheetTarget.VideoTarget ->
                        resolveVideoLocationPath(context, single.video, single.folderName)
                }
                is PropertiesDialogTarget.BatchFoldersTarget ->
                    if (target.folders.size == 1) {
                        val f = target.folders.first()
                        resolveFolderLocationPath(context, f.treeUri, f.name)
                    } else {
                        "Multiple folders"
                    }
                is PropertiesDialogTarget.BatchVideosTarget -> {
                    val distinctFolders = target.videos.mapNotNull { it.folderUri }.distinct()
                    if (distinctFolders.size == 1 && target.videos.isNotEmpty()) {
                        resolveVideoLocationPath(context, target.videos.first(), target.folderLabel)
                    } else {
                        target.folderLabel.ifBlank { "Device Storage" }
                    }
                }
            }
        }
    }

    val rows = remember(target, resolvedLocation) {
        when (target) {
            is PropertiesDialogTarget.SingleTarget -> when (val single = target.target) {
                is ActionSheetTarget.FolderTarget -> listOf(
                    "Name" to single.folder.name,
                    "Location" to resolvedLocation,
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
                        "Location" to resolvedLocation,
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
                    "Location" to resolvedLocation,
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
                    "Location" to resolvedLocation,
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

private fun decodeSafStoragePath(docId: String?): String? {
    if (docId.isNullOrBlank()) return null
    val colon = docId.indexOf(':')
    if (colon < 0) return null
    val volume = docId.substring(0, colon)
    val rel = docId.substring(colon + 1).trim('/')
    val root = if (volume.equals("primary", ignoreCase = true)) {
        Environment.getExternalStorageDirectory().absolutePath
    } else {
        "/storage/$volume"
    }
    return if (rel.isEmpty()) root else "$root/$rel"
}

private fun resolveFolderLocationPath(context: Context, treeUri: String, fallbackName: String): String {
    if (treeUri.startsWith("mediastore://")) {
        val bucketId = treeUri.removePrefix("mediastore://")
        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(MediaStore.Video.Media.DATA, MediaStore.Video.Media.RELATIVE_PATH)
        } else {
            arrayOf(MediaStore.Video.Media.DATA)
        }
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Video.Media.BUCKET_ID} = ?",
                arrayOf(bucketId),
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val dataIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                    if (dataIdx >= 0) {
                        val dataPath = cursor.getString(dataIdx)
                        if (!dataPath.isNullOrBlank()) {
                            File(dataPath).parent?.takeIf { it.isNotBlank() }?.let { return it }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val relIdx = cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                        if (relIdx >= 0) {
                            val relPath = cursor.getString(relIdx)?.trim('/')
                            val base = Environment.getExternalStorageDirectory().absolutePath
                            return if (relPath.isNullOrEmpty()) base else "$base/$relPath"
                        }
                    }
                }
            }
        }
    } else if (treeUri.startsWith("content://")) {
        val parsed = runCatching { Uri.parse(treeUri) }.getOrNull()
        if (parsed != null) {
            val docId = runCatching { DocumentsContract.getTreeDocumentId(parsed) }.getOrNull()
            decodeSafStoragePath(docId)?.let { return it }
        }
    } else if (treeUri.startsWith("file://")) {
        return Uri.parse(treeUri).path ?: fallbackName
    } else if (treeUri.startsWith("/")) {
        return treeUri
    }
    return fallbackName.ifBlank { "Device Storage" }
}

private fun resolveVideoLocationPath(context: Context, video: VideoEntity, fallbackFolderName: String): String {
    val parsed = runCatching { Uri.parse(video.uri) }.getOrNull()
    if (parsed != null) {
        when (parsed.scheme?.lowercase()) {
            "file" -> {
                parsed.path?.let { path ->
                    File(path).parent?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
            "content" -> {
                if (parsed.authority?.contains("vault", ignoreCase = true) == true) {
                    return "Private Vault"
                }
                if (parsed.authority == MediaStore.AUTHORITY) {
                    val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        arrayOf(MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.RELATIVE_PATH)
                    } else {
                        arrayOf(MediaStore.MediaColumns.DATA)
                    }
                    runCatching {
                        context.contentResolver.query(parsed, projection, null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                                if (dataIdx >= 0) {
                                    val dataPath = cursor.getString(dataIdx)
                                    if (!dataPath.isNullOrBlank()) {
                                        File(dataPath).parent?.takeIf { it.isNotBlank() }?.let { return it }
                                    }
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val relIdx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                                    if (relIdx >= 0) {
                                        val relPath = cursor.getString(relIdx)?.trim('/')
                                        val base = Environment.getExternalStorageDirectory().absolutePath
                                        return if (relPath.isNullOrEmpty()) base else "$base/$relPath"
                                    }
                                }
                            }
                        }
                    }
                } else if (parsed.authority == "com.android.externalstorage.documents") {
                    val docId = runCatching { DocumentsContract.getDocumentId(parsed) }.getOrNull()
                    decodeSafStoragePath(docId)?.let { full ->
                        File(full).parent?.takeIf { it.isNotBlank() }?.let { return it }
                    }
                }
            }
        }
    } else if (video.uri.startsWith("/")) {
        File(video.uri).parent?.takeIf { it.isNotBlank() }?.let { return it }
    }

    val folderUri = video.folderUri
    if (!folderUri.isNullOrBlank()) {
        val resolved = resolveFolderLocationPath(context, folderUri, fallbackFolderName)
        if (resolved.isNotBlank()) return resolved
    }
    return fallbackFolderName.ifBlank { "Device Storage" }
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
 * Slim right-edge draggable fast scroller overlay that auto-hides when idle and never intercepts taps on row 3-dot menus.
 */
@Composable
internal fun LazyColumnFastScroller(
    listState: LazyListState,
    totalItems: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (totalItems <= 12) return
    val canScroll = listState.canScrollForward || listState.canScrollBackward
    if (!canScroll) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(0f) }
    var isVisible by remember { mutableStateOf(false) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(listState.isScrollInProgress, isDragging) {
        if (listState.isScrollInProgress || isDragging) {
            isVisible = true
        } else if (isVisible) {
            delay(1400L)
            isVisible = false
        }
    }

    val scrollerAlpha by animateFloatAsState(
        targetValue = if (isVisible || isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = if (isVisible || isDragging) 150 else 320),
        label = "videoFastScrollAlpha"
    )
    if (scrollerAlpha <= 0.01f && !isVisible && !isDragging) return

    val layoutInfo = listState.layoutInfo
    val visibleCount = layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
    val maxIndex = (totalItems - visibleCount).coerceAtLeast(1)
    val scrollFrac = (listState.firstVisibleItemIndex.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)
    val activeFrac = if (isDragging) dragFrac else scrollFrac
    val isInteractive = isVisible || isDragging

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 5.5.dp else 3.5.dp,
        animationSpec = tween(durationMillis = 140),
        label = "videoFastScrollWidth"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (isDragging) accentColor else NexaTheme.colors.inkSecondary.copy(alpha = 0.58f),
        animationSpec = tween(durationMillis = 160),
        label = "videoFastScrollColor"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(14.dp)
            .padding(top = 6.dp, bottom = 104.dp, end = 2.5.dp)
            .graphicsLayer { alpha = scrollerAlpha }
    ) {
        val visibleFraction = (visibleCount.toFloat() / totalItems.toFloat()).coerceIn(0.08f, 0.45f)
        val thumbHeight = (maxHeight * visibleFraction).coerceIn(36.dp, 84.dp)
        val trackPx = with(density) { (maxHeight - thumbHeight).coerceAtLeast(1.dp).toPx() }
        val latestTrackPx by rememberUpdatedState(trackPx)
        val latestTotalItems by rememberUpdatedState(totalItems)
        val offsetY = (activeFrac * trackPx).roundToInt()

        fun scrubToY(yPx: Float) {
            val frac = (yPx / latestTrackPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
            dragFrac = frac
            val count = latestTotalItems
            if (count <= 0) return
            val target = (frac * (count - 1)).roundToInt().coerceIn(0, count - 1)
            scrollJob?.cancel()
            scrollJob = scope.launch { listState.scrollToItem(target) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isInteractive) {
                        Modifier.pointerInput(listState, isInteractive) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val dragStart = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ ->
                                    change.consume()
                                }
                                if (dragStart != null) {
                                    isDragging = true
                                    scrubToY(dragStart.position.y)
                                    val completed = verticalDrag(dragStart.id) { change ->
                                        if (change.positionChange() != androidx.compose.ui.geometry.Offset.Zero) {
                                            change.consume()
                                        }
                                        scrubToY(change.position.y)
                                    }
                                    isDragging = false
                                    if (!completed) {
                                        isVisible = true
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, offsetY) }
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}
