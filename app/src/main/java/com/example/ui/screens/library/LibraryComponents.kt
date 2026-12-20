package com.example.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.player.HomeQuickFilter
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaFolderPermissionIcon
import com.example.ui.theme.NexaTheme

/**
 * Exact NexaTheme quick-filter chips matching styleChip():
 * pillBg idle / pillActiveBg active, 16dp radius, Inter 600,
 * pillActiveInk text when active / inkPrimary idle, accent icon when active / inkPrimary idle.
 */
@Composable
internal fun QuickFilterStrip(
    activeFilter: HomeQuickFilter?,
    accentColor: Color,
    onSelect: (HomeQuickFilter) -> Unit
) {
    val items = remember {
        listOf(
            HomeQuickFilter.RECENTLY_PLAYED to Icons.Rounded.History,
            HomeQuickFilter.PRIVATE_VAULT to Icons.Rounded.Lock,
            HomeQuickFilter.RECENTLY_ADDED to Icons.Rounded.NewReleases,
            HomeQuickFilter.FAVORITES to Icons.Rounded.Favorite,
            HomeQuickFilter.PLAYLISTS to Icons.AutoMirrored.Rounded.PlaylistPlay,
            HomeQuickFilter.UNPLAYED to Icons.Rounded.PlayCircleOutline
        )
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_filter_strip")
    ) {
        items(items, key = { it.first.name }) { (filter, icon) ->
            QuickFilterTile(
                label = filter.label,
                icon = icon,
                selected = activeFilter == filter,
                accentColor = accentColor,
                onClick = { onSelect(filter) }
            )
        }
    }
}

@Composable
private fun QuickFilterTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val palette = NexaTheme.colors
    val shape = remember { RoundedCornerShape(16.dp) }
    val tag = remember(label) { "quick_filter_${label.lowercase().replace(' ', '_')}" }
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(shape)
            .background(if (selected) palette.pillActiveBg else palette.pillBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accentColor else palette.inkPrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = if (selected) palette.pillActiveInk else palette.inkPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * NexaTheme Search Pill: pillBg fill, 16dp radius, inkSecondary search icon,
 * circular surfaceElevated clear button.
 */
@Composable
internal fun SearchPillBar(
    query: String,
    onQueryChange: (String) -> Unit,
    accentColor: Color,
    focusRequester: FocusRequester,
    onClose: () -> Unit,
    placeholder: String = "Search folders or videos..."
) {
    val palette = NexaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.pillBg)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = "Search",
            tint = palette.inkSecondary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = palette.inkSecondary
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(accentColor),
                textStyle = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = palette.inkPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("search_input")
            )
        }
        IconButton(onClick = onClose) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close search",
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
internal fun PlainEmptyPrompt(
    title: String,
    subtitle: String,
    buttonLabel: String,
    accentColor: Color,
    onActionClick: () -> Unit
) {
    val palette = NexaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NexaFolderPermissionIcon(
            darkMode = palette.isDark,
            accentColor = accentColor,
            modifier = Modifier.size(72.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            color = palette.inkPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            fontFamily = InterFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.5.sp,
            color = palette.inkSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor)
                .clickable(onClick = onActionClick)
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .testTag("empty_action_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = buttonLabel,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color.White
            )
        }
    }
}

@Composable
internal fun AddToPlaylistDialog(
    targetVideo: VideoEntity,
    playlists: List<PlaylistWithCount>,
    accentColor: Color,
    onAddExisting: (Long, String) -> Unit,
    onCreateAndAdd: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var newListName by remember(targetVideo.uri) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = {
            Text(
                "Add to Playlist",
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playlists.isNotEmpty()) {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.pillBg)
                                .clickable {
                                    onAddExisting(pl.id, targetVideo.uri)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                "${pl.videoCount}",
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = accentColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    HorizontalDivider(color = palette.lineSubtle, thickness = 0.7.dp)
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (newListName.isNotBlank()) {
                        onCreateAndAdd(newListName, targetVideo.uri)
                        onDismiss()
                    }
                }
            ) {
                Text("Create & Add", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, color = accentColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontFamily = InterFamily, color = palette.inkSecondary)
            }
        }
    )
}

@Composable
internal fun NewPlaylistDialog(
    accentColor: Color,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var nameInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = {
            Text(
                "New Playlist",
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Playlist name", fontFamily = InterFamily) },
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
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (nameInput.isNotBlank()) {
                        onCreate(nameInput)
                        onDismiss()
                    }
                }
            ) {
                Text("Create", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, color = accentColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
            }
        }
    )
}
