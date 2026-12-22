package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.ui.theme.NexaSelectionCheckbox
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.onAccentColor
import com.example.utils.formatFileSize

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

private fun formatHtmlFolderMeta(folder: FolderEntity, sizeBytes: Long): String {
    val countPart = if (folder.videoCount == 1) "1 video" else "${folder.videoCount} videos"
    val sizePart = if (sizeBytes > 0L) " · ${formatFileSize(sizeBytes)}" else ""
    return "$countPart$sizePart"
}

/**
 * Folder Grid Tile matching HTML Folder icon gradient styling + multi-select + Action Sheet trigger.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderTabTile(
    folder: FolderEntity,
    folderSizeBytes: Long = 0L,
    newVideoCount: Int = 0,
    colorIndex: Int = 0,
    isLarge: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val accent = palette.accent
    val badgeInk = onAccentColor(accent)
    val highlighted = isSelected
    val isHidden = folder.name.startsWith(".")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) palette.surfaceHover else palette.cardBg)
            .border(
                width = 1.dp,
                color = if (isSelected) accent else palette.borderPopover,
                shape = RoundedCornerShape(16.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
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
                        colorIndex = colorIndex,
                        modifier = Modifier.size(if (isLarge) 62.dp else 52.dp)
                    )
                    if (newVideoCount > 0 && !isSelectionMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-4).dp)
                                .defaultMinSize(minWidth = 18.dp)
                                .height(18.dp)
                                .clip(CircleShape)
                                .background(SignalCoral)
                                .border(2.dp, palette.bgPlain, CircleShape)
                                .padding(horizontal = 4.dp)
                                .testTag("folder_new_badge_${folder.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (newVideoCount > 99) "99+" else newVideoCount.toString(),
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                lineHeight = 10.sp,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (isSelectionMode) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        NexaSelectionCheckbox(isSelected = isSelected, accentColor = accent)
                    }
                } else {
                    IconButton(
                        onClick = onMoreClick,
                        modifier = Modifier.testTag("folder_menu_${folder.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = "Options for ${folder.name}",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
                text = formatHtmlFolderMeta(folder, folderSizeBytes),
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
 * Exact HTML Folder List Row:
 * Plain row (no heavy card), 50dp rounded-13dp gradient folder icon, 15sp SemiBold name,
 * 12.5sp subtitle "N videos · X.X GB", trailing 3-dot button opening bottom sheet.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderFlatRow(
    folder: FolderEntity,
    folderSizeBytes: Long = 0L,
    newVideoCount: Int = 0,
    colorIndex: Int = 0,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val accent = palette.accent
    val badgeInk = onAccentColor(accent)
    val highlighted = isSelected
    val isHidden = folder.name.startsWith(".")
    val subtitleText = remember(folder.videoCount, folderSizeBytes) {
        formatHtmlFolderMeta(folder, folderSizeBytes)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) palette.surfaceHover else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("folder_list_row_${folder.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            NexaFolderIcon(
                darkMode = palette.isDark,
                highlighted = highlighted,
                accentColor = accent,
                colorIndex = colorIndex,
                modifier = Modifier.size(50.dp)
            )
            if (newVideoCount > 0 && !isSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                        .defaultMinSize(minWidth = 18.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(SignalCoral)
                        .border(2.dp, palette.bgPlain, CircleShape)
                        .padding(horizontal = 4.dp)
                        .testTag("folder_new_badge_${folder.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (newVideoCount > 99) "99+" else newVideoCount.toString(),
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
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
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitleText,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.5.sp,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        if (isSelectionMode) {
            NexaSelectionCheckbox(
                isSelected = isSelected,
                accentColor = accent,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMoreClick)
                    .testTag("folder_row_menu_${folder.name}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Options for ${folder.name}",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
