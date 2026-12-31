package com.example.ui.screens.library

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.HomeQuickFilter
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaFolderLockIcon
import com.example.ui.theme.NexaFolderPermissionIcon
import com.example.ui.theme.NexaQuickFilterIcon
import com.example.ui.theme.NexaSearchIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor

/**
 * Exact HTML Horizontal Quick-Action Pill Strip:
 * #151618 background, 1dp border (#222428 idle / accentColor active),
 * rounded-xl (12dp), icon in accentColor or inkSilver, label in inkPrimary (active) / inkSilver (idle).
 */
@Composable
internal fun QuickFilterStrip(
    activeFilter: HomeQuickFilter?,
    accentColor: Color,
    onSelect: (HomeQuickFilter) -> Unit
) {
    val palette = NexaTheme.colors
    val items = remember {
        listOf(
            HomeQuickFilter.RECENTLY_PLAYED to true,
            HomeQuickFilter.PRIVATE_VAULT to false,
            HomeQuickFilter.RECENTLY_ADDED to true,
            HomeQuickFilter.PLAYLISTS to false,
            HomeQuickFilter.FAVORITES to true,
            HomeQuickFilter.CONTINUE_PLAY to true
        )
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_filter_strip")
    ) {
        items(items, key = { it.first.name }) { (filter, _) ->
            val selected = activeFilter == filter
            QuickFilterTile(
                filter = filter,
                label = filter.label,
                selected = selected,
                iconTint = if (selected) accentColor else palette.inkSilver,
                accentColor = accentColor,
                onClick = { onSelect(filter) }
            )
        }
    }
}

@Composable
private fun QuickFilterTile(
    filter: HomeQuickFilter,
    label: String,
    selected: Boolean,
    iconTint: Color,
    accentColor: Color,
    onClick: () -> Unit
) {
    val palette = NexaTheme.colors
    val shape = remember { RoundedCornerShape(12.dp) }
    val tag = remember(label) { "quick_filter_${label.lowercase().replace(' ', '_')}" }
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(palette.pillBg)
                .border(
                    width = 1.dp,
                    color = if (selected) accentColor else palette.borderPopover,
                    shape = shape
                )
                .indication(interactionSource, LocalIndication.current)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filter == HomeQuickFilter.PRIVATE_VAULT) {
                    NexaFolderLockIcon(
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    NexaQuickFilterIcon(
                        filter = filter,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = label,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = if (selected) accentColor else palette.inkSilver,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * HTML Expandable Search Pill: #151618 fill, 1dp #222428 border (accent focus border),
 * 12dp radius, inkSecondary search icon, circular surfaceElevated clear button.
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
    val shape = remember { RoundedCornerShape(12.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(palette.pillBg)
            .border(1.dp, if (query.isNotEmpty()) accentColor else palette.borderPopover, shape)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexaSearchIcon(
            tint = palette.inkSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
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
                    .background(palette.surfaceHover),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close search",
                    tint = palette.inkSilver,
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
                .clip(RoundedCornerShape(12.dp))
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
                color = onAccentColor(accentColor)
            )
        }
    }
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
                        onCreate(nameInput.trim())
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
