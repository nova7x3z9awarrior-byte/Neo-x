package com.example.ui.screens.player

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.PlaybackUiState
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NexaSettingsGearIcon
import com.example.ui.theme.NexaShareIcon
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceElevated
import java.util.Locale

private data class ToolGridItem(
    val icon: ImageVector?,
    val label: String,
    val active: Boolean = false,
    val tintOverride: Color? = null,
    val customIcon: (@Composable (Color) -> Unit)? = null,
    val onClick: () -> Unit
)

/**
 * 4-column Playback Tools grid matching screenshot proportions:
 * Top 2 rows show the exact 8 primary tools with 54.dp flat circles, 24.dp crisp white icons,
 * and evenly aligned 2-line centered labels. Additional tools remain scrollable below.
 */
@Composable
internal fun ToolsGridSheetContent(
    playbackState: PlaybackUiState,
    accentColor: Color,
    isVaultItem: Boolean,
    nightMode: Boolean,
    mirrorFlip: Boolean,
    audioOnly: Boolean,
    eqEnabled: Boolean,
    isFavorite: Boolean,
    sleepTimerMinutesRemaining: Int?,
    sleepAtEndOfVideo: Boolean,
    onOpenSheet: (ActivePlayerSheet) -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleMirrorFlip: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShareVideo: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val sleepActive = sleepAtEndOfVideo || sleepTimerMinutesRemaining != null
    val abActive = playbackState.abRepeatA != null

    val items = listOf(
        ToolGridItem(Icons.Rounded.Memory, "Decoder\n(${playbackState.decoderMode.label})") {
            onOpenSheet(ActivePlayerSheet.DECODER)
        },
        ToolGridItem(
            Icons.Rounded.Equalizer,
            "Equalizer\n& Boost",
            active = eqEnabled || playbackState.mpvVolume > 100
        ) {
            onOpenSheet(ActivePlayerSheet.EQUALIZER)
        },
        ToolGridItem(Icons.Rounded.FitScreen, "Aspect &\nZoom") {
            onOpenSheet(ActivePlayerSheet.ASPECT_ZOOM)
        },
        ToolGridItem(Icons.Rounded.Tune, "Picture\n& Rotate") {
            onOpenSheet(ActivePlayerSheet.PICTURE_ROTATE)
        },
        ToolGridItem(Icons.Rounded.ClosedCaption, "Subtitle\nStyle") {
            onOpenSheet(ActivePlayerSheet.SUBTITLE_STYLE)
        },
        ToolGridItem(
            Icons.Rounded.Timer,
            if (sleepAtEndOfVideo) "Sleep\nEnd" else if (sleepTimerMinutesRemaining != null) "Sleep\n${sleepTimerMinutesRemaining}m" else "Sleep\nTimer",
            active = sleepActive
        ) {
            onOpenSheet(ActivePlayerSheet.SLEEP_TIMER)
        },
        ToolGridItem(Icons.Rounded.Bedtime, "Night\nMode", active = nightMode, onClick = onToggleNightMode),
        ToolGridItem(Icons.Rounded.Flip, "Mirror\nFlip", active = mirrorFlip, onClick = onToggleMirrorFlip),
        // Scrollable extra tools below the primary 2×4 grid
        ToolGridItem(Icons.Rounded.Repeat, "A–B\nRepeat", active = abActive) {
            onOpenSheet(ActivePlayerSheet.AB_REPEAT)
        },
        ToolGridItem(Icons.Rounded.BookmarkAdd, "Bookmarks") {
            onOpenSheet(ActivePlayerSheet.BOOKMARKS)
        },
        ToolGridItem(
            Icons.Rounded.Headphones,
            when {
                isVaultItem -> "Vault\nLocked"
                audioOnly -> "Bg Play\nOn"
                else -> "Bg\nPlay"
            },
            active = !isVaultItem && audioOnly,
            onClick = onToggleAudioOnly
        ),
        ToolGridItem(
            if (!isVaultItem && isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            when {
                isVaultItem -> "Vault\nLocked"
                isFavorite -> "Favorited"
                else -> "Favorite"
            },
            active = !isVaultItem && isFavorite,
            tintOverride = if (!isVaultItem && isFavorite) SignalCoral else null,
            onClick = onToggleFavorite
        ),
        ToolGridItem(
            Icons.AutoMirrored.Rounded.PlaylistAdd,
            if (isVaultItem) "Vault\nLocked" else "Add to\nPlaylist"
        ) {
            if (!isVaultItem) onOpenSheet(ActivePlayerSheet.PLAYLIST_PICKER)
        },
        ToolGridItem(
            icon = null,
            label = if (isVaultItem) "Vault\nLocked" else "Share\nVideo",
            customIcon = { tint ->
                NexaShareIcon(
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            },
            onClick = onShareVideo
        ),
        ToolGridItem(Icons.Rounded.Info, "Media\nInfo") {
            onOpenSheet(ActivePlayerSheet.MEDIA_INFO)
        },
        ToolGridItem(Icons.Rounded.DashboardCustomize, "Controls\nLayout") {
            onOpenSheet(ActivePlayerSheet.CONTROLS_LAYOUT)
        },
        ToolGridItem(
            icon = null,
            label = "Settings",
            customIcon = { tint ->
                NexaSettingsGearIcon(
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            },
            onClick = onOpenSettings
        )
    )

    OverlaySheetTitle(title = "Playback tools", bottomSpacing = 10.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val rows = items.chunked(4)
        rows.forEachIndexed { rowIdx, rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                rowItems.forEach { item ->
                    val badgeBg = if (item.active) accentColor else Color.White.copy(alpha = 0.06f)
                    val borderCol = if (item.active) accentColor else Color.White.copy(alpha = 0.14f)
                    val iconTint = when {
                        item.tintOverride != null && !item.active -> item.tintOverride
                        item.active -> InkOnAccent
                        else -> Color.White
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = item.onClick)
                            .padding(horizontal = 2.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(badgeBg)
                                .border(1.dp, borderCol, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.customIcon != null) {
                                item.customIcon.invoke(iconTint)
                            } else if (item.icon != null) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label.replace('\n', ' '),
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (item.active) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (item.active) accentColor else Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Visible
                        )
                    }
                }
                repeat(4 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            if (rowIdx == 1 && rows.size > 2) {
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
internal fun MediaInfoSheetContent(
    playbackState: PlaybackUiState,
    accentColor: Color
) {
    val stats = playbackState.stats
    OverlaySheetTitle(title = "Media info", bottomSpacing = 12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        StatRow("Video Codec", stats.videoCodec)
        StatRow("Resolution", if (stats.width > 0) "${stats.width} × ${stats.height}" else "—")
        StatRow("Frame Rate", if (stats.fps > 0) String.format(Locale.US, "%.2f fps", stats.fps) else "—")
        StatRow("HWDec", stats.hwdecCurrent)
        StatRow("Audio", "${stats.audioCodec} (${stats.audioChannels})")
        StatRow("Bitrate", if (stats.videoBitrateKbps > 0) "${stats.videoBitrateKbps} kbps" else "—")
        StatRow("Cache", String.format(Locale.US, "%.1f s", stats.cacheSeconds))
        StatRow("Speed", String.format(Locale.US, "%.2fx", playbackState.speed))
    }
}

@Composable
internal fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary, maxLines = 1)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
