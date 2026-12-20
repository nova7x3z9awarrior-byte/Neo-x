package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.FolderEntity
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaFolderIcon
import com.example.ui.theme.NexaTheme
import com.example.utils.formatDurationMs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FolderTabShape(
    private val cornerRadius: Dp = 18.dp,
    private val tabWidthFraction: Float = 0.50f,
    private val tabDrop: Dp = 14.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(size.minDimension / 4f)
        val drop = with(density) { tabDrop.toPx() }.coerceAtMost(size.height * 0.25f)
        val tabEnd = (size.width * tabWidthFraction).coerceIn(r * 2f, size.width - r * 2.5f)
        val slope = drop * 1.15f

        val path = Path().apply {
            moveTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
            lineTo(tabEnd - r * 0.4f, 0f)
            cubicTo(
                tabEnd + slope * 0.25f, 0f,
                tabEnd + slope * 0.35f, drop,
                tabEnd + slope, drop
            )
            lineTo(size.width - r, drop)
            quadraticTo(size.width, drop, size.width, drop + r)
            lineTo(size.width, size.height - r)
            quadraticTo(size.width, size.height, size.width - r, size.height)
            lineTo(r, size.height)
            quadraticTo(0f, size.height, 0f, size.height - r)
            close()
        }
        return Outline.Generic(path)
    }
}

private fun isRecentFolder(addedAt: Long): Boolean {
    if (addedAt <= 0L) return false
    val ageMs = System.currentTimeMillis() - addedAt
    return ageMs in 0L..(3L * 24L * 60L * 60L * 1000L)
}

private fun formatFolderMeta(folder: FolderEntity): String {
    val countPart = if (folder.videoCount == 1) "1 video" else "${folder.videoCount} videos"
    val durPart = if (folder.totalDurationMs > 0L) " • ${formatDurationMs(folder.totalDurationMs)}" else ""
    val datePart = if (folder.addedAt > 0L) {
        val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
        " • ${fmt.format(Date(folder.addedAt))}"
    } else ""
    return "$countPart$durPart$datePart"
}

/**
 * NexaTheme Folder Grid Tile matching FolderAdapter styling.
 */
@Composable
fun FolderTabTile(
    folder: FolderEntity,
    isLarge: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onRescan: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val accent = palette.accent
    val highlighted = isRecentFolder(folder.addedAt) || isSelected
    val isHidden = folder.name.startsWith(".")
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) palette.surfaceHover else palette.surfaceElevated)
            .border(1.dp, palette.lineSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(if (isLarge) 16.dp else 14.dp)
            .testTag("folder_tab_tile_${folder.name}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    NexaFolderIcon(
                        darkMode = palette.isDark,
                        highlighted = highlighted,
                        accentColor = accent,
                        modifier = Modifier.size(if (isLarge) 64.dp else 52.dp)
                    )
                    if (highlighted && folder.videoCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accent)
                                .border(1.5.dp, palette.bgPlain, RoundedCornerShape(9.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "NEW",
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("folder_menu_${folder.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = "Folder options",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    FolderOptionsMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onRescan = onRescan,
                        onRemove = onRemove
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isLarge) 14.dp else 10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = folder.name,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (isLarge) 16.sp else 14.5.sp,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isHidden) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.pillBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "HIDDEN",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = formatFolderMeta(folder),
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * NexaTheme Folder List Row matching FolderAdapter.onBindViewHolder:
 * Custom FolderIcon Canvas, Inter 600 name, Inter 400 metadata, NEW/HIDDEN badges.
 */
@Composable
fun FolderFlatRow(
    folder: FolderEntity,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onRescan: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val accent = palette.accent
    val highlighted = isRecentFolder(folder.addedAt) || isSelected
    val isHidden = folder.name.startsWith(".")
    val subtitleText = remember(folder.videoCount, folder.totalDurationMs, folder.addedAt) {
        formatFolderMeta(folder)
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isSelected) palette.surfaceHover else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp)
            .testTag("folder_list_row_${folder.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            NexaFolderIcon(
                darkMode = palette.isDark,
                highlighted = highlighted,
                accentColor = accent,
                modifier = Modifier.size(48.dp)
            )
            if (highlighted && folder.videoCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent)
                        .border(1.5.dp, palette.bgPlain, RoundedCornerShape(9.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${folder.videoCount}",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = folder.name,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isHidden) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.pillBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "HIDDEN",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = palette.inkSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitleText,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("folder_row_menu_${folder.name}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Folder options",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            FolderOptionsMenu(
                expanded = menuExpanded,
                onDismiss = { menuExpanded = false },
                onRescan = onRescan,
                onRemove = onRemove
            )
        }
    }
}

@Composable
private fun FolderOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRescan: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = NexaTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    "Rescan folder",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Medium,
                    color = palette.inkPrimary
                )
            },
            onClick = {
                onDismiss()
                onRescan()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    "Unlink folder",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Medium,
                    color = palette.danger
                )
            },
            onClick = {
                onDismiss()
                onRemove()
            }
        )
    }
}
