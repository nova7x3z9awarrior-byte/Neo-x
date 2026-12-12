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
import androidx.compose.material.icons.rounded.PlayArrow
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
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import com.example.utils.formatDurationMs

/**
 * Signature Folder-Tab silhouette inspired by the user's UI references (Images 3 & 4):
 * Raised tab on top-left, smooth S-curve transition down to the right shoulder
 * where the `•••` action sits cleanly in the open notch space on the plain background.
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
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        // Folder-tab matte surface directly on plain background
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
            // Circular dark icon badge in raised top-left tab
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
                            text = if (folder.videoCount == 1) "1 VIDEO" else "${folder.videoCount} VIDEOS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = InkOnAccent.copy(alpha = 0.78f)
                        )
                        if (durationLabel.isNotEmpty()) {
                            Text(
                                text = durationLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily
                                ),
                                color = InkOnAccent.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            } else {
                // Bold count numeral (matching Image 4 tabular typography)
                Text(
                    text = "${folder.videoCount}",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp
                    ),
                    color = InkOnAccent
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
                        text = if (folder.videoCount == 1) "1 VIDEO" else "${folder.videoCount} VIDEOS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = InkOnAccent.copy(alpha = 0.72f)
                    )
                    if (durationLabel.isNotEmpty()) {
                        Text(
                            text = "· $durationLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily
                            ),
                            color = InkOnAccent.copy(alpha = 0.72f),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // `•••` menu tucked cleanly inside the top-right notch cutout (Image 3 style)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 6.dp)
        ) {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .size(32.dp)
                    .testTag("folder_menu_${folder.name}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = "Folder options",
                    tint = InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SurfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Rescan folder", color = InkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onRescan()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Unlink folder", color = Color(0xFFFF4D1E)) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    }
                )
            }
        }
    }
}

/**
 * Clean flat Folder Row for list view — directly on plain background (no outer wrapper cards).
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
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag("folder_list_row_${folder.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = folder.name,
                tint = InkOnAccent,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = buildString {
                    append("${folder.videoCount} videos")
                    if (folder.totalDurationMs > 0L) {
                        append("  ·  ${formatDurationMs(folder.totalDurationMs)}")
                    }
                },
                style = MaterialTheme.typography.labelMedium,
                color = InkSecondary
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceCarbon)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = "Folder options",
                    tint = InkSecondary
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SurfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Rescan folder", color = InkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onRescan()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Unlink folder", color = Color(0xFFFF4D1E)) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    }
                )
            }
        }
    }
}
