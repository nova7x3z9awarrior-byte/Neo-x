package com.example.ui.screens.vault

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VaultVideoEntity
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize
import com.example.utils.formatResolutionTag

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VaultVideoRow(
    item: VaultVideoEntity,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    accentColor: Color,
    loadThumbnail: suspend (VaultVideoEntity) -> Bitmap?,
    onPlay: () -> Unit,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = NexaTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    val thumbBitmap by produceState<Bitmap?>(initialValue = null, key1 = item.id) {
        value = loadThumbnail(item)
    }

    val durationText = remember(item.durationMs) {
        if (item.durationMs > 0L) formatDurationMs(item.durationMs) else ""
    }
    val resTag = remember(item.width, item.height) {
        formatResolutionTag(item.width, item.height)
    }
    val sizeText = remember(item.sizeBytes) {
        if (item.sizeBytes > 0L) formatFileSize(item.sizeBytes) else ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) palette.surfaceHover else Color.Transparent)
            .combinedClickable(
                onClick = { if (isSelectionMode) onToggleSelect() else onPlay() },
                onLongClick = onLongPress
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("vault_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) accentColor else Color.Transparent)
                    .border(
                        width = 1.8.dp,
                        color = if (isSelected) accentColor else palette.borderPopover,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .width(108.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.thumbBg),
            contentAlignment = Alignment.Center
        ) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap!!.asImageBitmap(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (durationText.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = durationText,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = palette.inkPrimary,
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
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(accentColor)
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    )
                }
                Text(
                    text = if (sizeText.isNotEmpty()) "$sizeText • Encrypted" else "Encrypted",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!isSelectionMode) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Vault video options", tint = palette.inkSecondary)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.surfaceElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Play", fontFamily = InterFamily, color = palette.inkPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accentColor) },
                        onClick = {
                            menuExpanded = false
                            onPlay()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Unlock & Restore", fontFamily = InterFamily, color = palette.inkPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = accentColor) },
                        onClick = {
                            menuExpanded = false
                            onRestore()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Permanently", fontFamily = InterFamily, color = palette.danger) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = palette.danger) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}
