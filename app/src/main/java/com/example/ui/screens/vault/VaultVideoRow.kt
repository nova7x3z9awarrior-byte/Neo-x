package com.example.ui.screens.vault

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import com.example.ui.theme.NexaSelectionCheckbox
import com.example.ui.theme.NexaTheme
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VaultVideoRow(
    item: VaultVideoEntity,
    isVaultLocked: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    accentColor: Color,
    loadThumbnail: suspend (VaultVideoEntity) -> Bitmap?,
    onPlay: () -> Unit,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onMoreClick: () -> Unit
) {
    val palette = NexaTheme.colors

    val thumbBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = item.id,
        key2 = item.encryptedThumbPath,
        key3 = isVaultLocked
    ) {
        value = if (isVaultLocked) null else loadThumbnail(item)
    }

    val metaText = remember(item.durationMs, item.sizeBytes) {
        buildList {
            if (item.durationMs > 0L) add(formatDurationMs(item.durationMs))
            if (item.sizeBytes > 0L) add(formatFileSize(item.sizeBytes))
        }.joinToString(" • ").ifEmpty { "Encrypted" }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) palette.surfaceHover else Color.Transparent)
            .combinedClickable(
                onClick = { if (isSelectionMode) onToggleSelect() else onPlay() },
                onLongClick = onLongPress
            )
            .padding(start = 20.dp, end = 6.dp, top = 14.dp, bottom = 14.dp)
            .testTag("vault_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Clean Zynk-style thumbnail: 96x56dp, NO play icon overlay, NO quality badge
        Box(
            modifier = Modifier
                .width(96.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.thumbBg),
            contentAlignment = Alignment.Center
        ) {
            val currentThumb = thumbBitmap
            if (currentThumb != null) {
                Image(
                    bitmap = currentThumb.asImageBitmap(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                color = palette.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = metaText,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(2.dp))

        if (isSelectionMode) {
            NexaSelectionCheckbox(
                isSelected = isSelected,
                accentColor = accentColor,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMoreClick)
                    .testTag("vault_menu_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Vault video options",
                    tint = palette.inkSilver,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
