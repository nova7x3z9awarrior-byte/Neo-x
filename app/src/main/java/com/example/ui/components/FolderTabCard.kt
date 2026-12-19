package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.example.ui.theme.FolderPalette
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceElevated
import com.example.utils.formatDurationMs

/**
 * Signature Folder-Tab silhouette for optional grid modes:
 * Raised tab on top-left, smooth S-curve down to the right shoulder
 * where the `•••` action sits cleanly in the open notch cutout.
 */
class FolderTabShape(
    private val cornerRadius: Dp = 24.dp,
    private val tabWidthFraction: Float = 0.54f,
    private val tabDrop: Dp = 20.dp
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

/**
 * Directly placed on the plain Obsidian background — NO wrapper card beneath it.
 */
@Composable
fun FolderTabTile(
    folder: FolderEntity,
    isLarge: Boolean = false,
    onClick: () -> Unit,
    onRescan: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = FolderPalette[folder.colorIndex.mod(FolderPalette.size)]
    val shape = remember(isLarge) {
        if (isLarge) {
            FolderTabShape(cornerRadius = 26.dp, tabWidthFraction = 0.42f, tabDrop = 24.dp)
        } else {
            FolderTabShape()
        }
    }
    val durationLabel = remember(folder.totalDurationMs) {
        if (folder.totalDurationMs > 0L) formatDurationMs(folder.totalDurationMs) else ""
    }
    val videoLabel = remember(folder.videoCount) {
        if (folder.videoCount == 1) "1 VIDEO" else "${folder.videoCount} VIDEOS"
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(accent)
                .clickable(onClick = onClick)
                .padding(
                    horizontal = if (isLarge) 20.dp else 16.dp,
                    vertical = if (isLarge) 18.dp else 14.dp
                )
                .testTag("folder_tab_tile_${folder.name}"),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(if (isLarge) 50.dp else 40.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = folder.name,
                    tint = accent,
                    modifier = Modifier.size(if (isLarge) 25.dp else 20.dp)
                )
            }

            Spacer(modifier = Modifier.height(if (isLarge) 24.dp else 18.dp))

            if (isLarge) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${folder.videoCount}",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 38.sp
                            ),
                            color = InkOnAccent
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = InkOnAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = videoLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = InkOnAccent.copy(alpha = 0.78f),
                            maxLines = 1,
                            softWrap = false
                        )
                        if (durationLabel.isNotEmpty()) {
                            Text(
                                text = durationLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily
                                ),
                                color = InkOnAccent.copy(alpha = 0.75f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "${folder.videoCount}",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp
                    ),
                    color = InkOnAccent,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkOnAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = videoLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = InkOnAccent.copy(alpha = 0.72f),
                        maxLines = 1,
                        softWrap = false
                    )
                    if (durationLabel.isNotEmpty()) {
                        Text(
                            text = "· $durationLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily
                            ),
                            color = InkOnAccent.copy(alpha = 0.72f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Unsized IconButton preserves 48.dp touch target
        Box(modifier = Modifier.align(Alignment.TopEnd)) {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("folder_menu_${folder.name}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = "Folder options",
                    tint = InkSecondary,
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
}

/**
 * Default crisp flat Folder Row for List view — directly on plain Obsidian background,
 * ZERO wrapper cards underneath, balanced MX-style proportions & 48.dp menu target.
 */
@Composable
fun FolderFlatRow(
    folder: FolderEntity,
    onClick: () -> Unit,
    onRescan: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = FolderPalette[folder.colorIndex.mod(FolderPalette.size)]
    val iconShape = remember { RoundedCornerShape(14.dp) }
    val subtitleText = remember(folder.videoCount, folder.totalDurationMs) {
        buildString {
            append(if (folder.videoCount == 1) "1 video" else "${folder.videoCount} videos")
            if (folder.totalDurationMs > 0L) {
                append("  ·  ${formatDurationMs(folder.totalDurationMs)}")
            }
        }
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag("folder_list_row_${folder.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(iconShape)
                .background(accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = folder.name,
                tint = InkOnAccent,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                ),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                color = InkSecondary,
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
                    tint = InkSecondary,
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
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated
    ) {
        DropdownMenuItem(
            text = { Text("Rescan folder", color = InkPrimary) },
            onClick = {
                onDismiss()
                onRescan()
            }
        )
        DropdownMenuItem(
            text = { Text("Unlink folder", color = SignalCoral) },
            onClick = {
                onDismiss()
                onRemove()
            }
        )
    }
}
