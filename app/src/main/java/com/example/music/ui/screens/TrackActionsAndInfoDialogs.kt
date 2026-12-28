package com.example.music.ui.screens

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.music.audio.ReverbPreset
import com.example.music.data.AudioTrackItem
import com.example.music.data.ExportFormat
import com.example.music.ui.components.AppVectors
import com.example.music.ui.components.TrackArtworkBox
import com.example.music.ui.components.premiumClickable
import com.example.music.ui.theme.AccentAppleRed
import com.example.music.ui.theme.BorderSheet
import com.example.music.ui.theme.InterFont
import com.example.music.ui.theme.LocalAppAccent
import com.example.music.ui.theme.OutfitFont
import com.example.music.ui.theme.SurfaceIcon
import com.example.music.ui.theme.SurfaceInput
import com.example.music.ui.theme.SurfaceSheet
import com.example.music.ui.theme.TextMuted
import com.example.music.ui.theme.TextPrimary
import com.example.music.ui.theme.TextSecondary
import com.example.music.ui.theme.TrackBg
import com.example.ui.components.NexaBottomSheetDialog
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaShareIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.NexaTrashIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Track 3-dot bottom sheet matching the Video Player's ItemActionBottomSheet
 * (NexaBottomSheetDialog container, icons, typography, and colors).
 */
@Composable
fun SongOptionsBottomSheet(
    track: AudioTrackItem,
    isInsidePlaylist: Boolean,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onExportTrack: () -> Unit,
    onShareTrack: () -> Unit,
    onShowInfo: () -> Unit,
    onHideTrack: (() -> Unit)?,
    onRenameFile: (() -> Unit)?,
    onDeleteFile: (() -> Unit)?,
    onRemoveFromList: (() -> Unit)?,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    speedChangerEnabled: Boolean = false,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val accent = LocalAppAccent.current
    val meta = remember(track.artist, track.durationMs) {
        buildList {
            if (track.artist.isNotBlank()) add(track.artist)
            if (track.durationMs > 0L) add(formatTimeMs(track.durationMs))
        }.joinToString(" · ")
    }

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
        testTag = "song_action_sheet"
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
                text = track.title,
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
                label = "Play Now",
                labelColor = palette.inkPrimary,
                iconTint = accent.primary,
                testTagName = "song_option_play_now",
                onClick = { onDismiss(); onPlayNow() }
            )
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = "Play Next in Queue",
                labelColor = palette.inkSilver,
                iconTint = palette.inkSilver,
                testTagName = "song_option_play_next",
                onClick = { onDismiss(); onPlayNext() }
            )
            if (onToggleFavorite != null) {
                SheetActionRow(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                    labelColor = accent.primary,
                    iconTint = accent.primary,
                    testTagName = "song_option_favorite",
                    onClick = { onDismiss(); onToggleFavorite() }
                )
            }
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = "Add to Playlist",
                labelColor = palette.inkSilver,
                iconTint = palette.inkSilver,
                testTagName = "song_option_add_playlist",
                onClick = { onDismiss(); onAddToPlaylist() }
            )
            if (onRenameFile != null) {
                SheetActionRow(
                    icon = Icons.Rounded.DriveFileRenameOutline,
                    label = "Rename",
                    labelColor = palette.inkSilver,
                    iconTint = palette.inkSilver,
                    testTagName = "song_option_rename",
                    onClick = { onDismiss(); onRenameFile() }
                )
            }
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
                testTagName = "song_option_share",
                onClick = { onDismiss(); onShareTrack() }
            )
            if (onDeleteFile != null) {
                SheetActionRow(
                    icon = null,
                    iconContent = {
                        NexaTrashIcon(
                            tint = palette.danger,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    label = "Delete",
                    labelColor = palette.danger,
                    iconTint = palette.danger,
                    testTagName = "song_option_delete",
                    onClick = { onDismiss(); onDeleteFile() }
                )
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector?,
    label: String,
    labelColor: Color,
    iconTint: Color,
    testTagName: String? = null,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier)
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
fun ExportAudioDialog(
    track: AudioTrackItem,
    tempoPercent: Float,
    pitchSemitones: Float,
    reverbEnabled: Boolean,
    reverbPreset: ReverbPreset,
    equalizerEnabled: Boolean,
    isExporting: Boolean,
    exportProgress: Float,
    onStartExport: (ExportFormat) -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAppAccent.current
    var selectedFormat by remember { mutableStateOf(ExportFormat.M4A_AAC) }

    Dialog(onDismissRequest = { if (!isExporting) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(SurfaceSheet)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Export with Effects",
                fontFamily = OutfitFont,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = accent.primary
            )
            Text(
                text = track.title,
                fontFamily = OutfitFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val fxSummary = buildString {
                append("Tempo ${tempoPercent.roundToInt()}% • Pitch ${formatPitch(pitchSemitones)}")
                if (reverbEnabled) append(" • ${reverbPreset.label}")
                if (equalizerEnabled) append(" • EQ")
            }
            Text(
                text = fxSummary,
                fontFamily = InterFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = TextMuted
            )

            if (isExporting) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { exportProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = accent.primary,
                        trackColor = TrackBg
                    )
                    Text(
                        text = "Rendering audio ${(exportProgress * 100f).roundToInt()}%...",
                        fontFamily = InterFont,
                        fontSize = 12.5.sp,
                        color = TextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(SurfaceIcon)
                        .premiumClickable(pressScale = 0.97f, onClick = onCancelExport)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel Export",
                        fontFamily = InterFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = TextPrimary
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        val active = fmt == selectedFormat
                        val (shortTitle, subtitle) = when (fmt) {
                            ExportFormat.M4A_AAC -> "M4A" to "AAC Audio"
                            ExportFormat.WAV_PCM -> "WAV" to "Lossless"
                            ExportFormat.FLAC_LOSSLESS -> "FLAC" to "Lossless"
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) accent.primary else SurfaceIcon)
                                .testTag("export_format_${fmt.extension}")
                                .premiumClickable(pressScale = 0.95f) {
                                    selectedFormat = fmt
                                }
                                .padding(horizontal = 6.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = shortTitle,
                                fontFamily = OutfitFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (active) accent.onPrimary else TextPrimary,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = subtitle,
                                fontFamily = InterFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.5.sp,
                                color = if (active) accent.onPrimary.copy(alpha = 0.85f) else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .premiumClickable(pressScale = 0.95f, onClick = onDismiss)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            fontFamily = InterFont,
                            fontSize = 13.5.sp,
                            color = TextMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(accent.primary)
                            .testTag("confirm_export_button")
                            .premiumClickable(pressScale = 0.95f) {
                                onStartExport(selectedFormat)
                            }
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Export",
                            fontFamily = InterFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = accent.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RenameTrackDialog(
    title: String = "Rename Audio File",
    currentTitle: String,
    placeholder: String = "",
    onConfirmRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAppAccent.current
    var nameInput by remember(currentTitle) { mutableStateOf(currentTitle) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(SurfaceSheet)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                fontFamily = OutfitFont,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = TextPrimary
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(SurfaceInput)
                    .padding(horizontal = 16.dp, vertical = 11.dp)
            ) {
                if (nameInput.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontFamily = InterFont,
                        fontSize = 14.sp,
                        color = TextMuted
                    )
                }
                BasicTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    cursorBrush = SolidColor(accent.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (nameInput.isNotBlank()) {
                                onConfirmRename(nameInput.trim())
                                onDismiss()
                            }
                        }
                    ),
                    textStyle = TextStyle(
                        fontFamily = InterFont,
                        fontSize = 14.sp,
                        color = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .premiumClickable(pressScale = 0.95f, onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        fontFamily = InterFont,
                        fontSize = 13.5.sp,
                        color = TextMuted
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(accent.primary)
                        .premiumClickable(pressScale = 0.95f) {
                            if (nameInput.isNotBlank()) {
                                onConfirmRename(nameInput.trim())
                                onDismiss()
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save",
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = accent.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun DeleteConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(SurfaceSheet)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                fontFamily = OutfitFont,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = TextPrimary
            )
            Text(
                text = message,
                fontFamily = InterFont,
                fontSize = 13.5.sp,
                color = TextMuted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .premiumClickable(pressScale = 0.95f, onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        fontFamily = InterFont,
                        fontSize = 13.5.sp,
                        color = TextMuted
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(AccentAppleRed)
                        .premiumClickable(pressScale = 0.95f) {
                            onConfirm()
                            onDismiss()
                        }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val confirmTextColor = if (
                        androidx.compose.ui.graphics.Color(AccentAppleRed.value).let {
                            0.2126f * it.red + 0.7152f * it.green + 0.0722f * it.blue
                        } > 0.55f
                    ) Color(0xFF0A0A0A) else Color(0xFFFDFBFE)
                    Text(
                        text = confirmLabel,
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = confirmTextColor
                    )
                }
            }
        }
    }
}

private data class AudioTechMetadata(
    val sampleRateHz: Int? = null,
    val bitrateKbps: Int? = null,
    val channelCount: Int? = null
)

@Composable
fun TrackInfoDialog(
    track: AudioTrackItem,
    onDismiss: () -> Unit
) {
    val accent = LocalAppAccent.current
    val context = LocalContext.current
    var techMeta by remember(track.uri) { mutableStateOf(AudioTechMetadata()) }

    LaunchedEffect(track.uri, track.durationMs, track.sizeBytes) {
        techMeta = withContext(Dispatchers.IO) {
            var sampleRate: Int? = null
            var bitrateBps: Int? = null
            var channels: Int? = null

            val extractor = MediaExtractor()
            try {
                val uri = track.uri.toUri()
                if (uri.scheme == "file" && uri.path != null) {
                    extractor.setDataSource(uri.path!!)
                } else {
                    extractor.setDataSource(context, uri, null)
                }
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            bitrateBps = fmt.getInteger(MediaFormat.KEY_BIT_RATE)
                        }
                        break
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    extractor.release()
                } catch (_: Throwable) {
                }
            }

            if (bitrateBps == null || sampleRate == null) {
                val retriever = MediaMetadataRetriever()
                try {
                    val uri = track.uri.toUri()
                    if (uri.scheme == "file" && uri.path != null) {
                        retriever.setDataSource(uri.path!!)
                    } else {
                        retriever.setDataSource(context, uri)
                    }
                    if (bitrateBps == null) {
                        bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                            ?.toIntOrNull()
                    }
                    if (sampleRate == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        sampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                            ?.toIntOrNull()
                    }
                } catch (_: Throwable) {
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Throwable) {
                    }
                }
            }

            if ((bitrateBps == null || bitrateBps <= 0) && track.sizeBytes > 0L && track.durationMs > 0L) {
                bitrateBps = ((track.sizeBytes * 8000L) / track.durationMs).toInt()
            }

            AudioTechMetadata(
                sampleRateHz = sampleRate?.takeIf { it > 0 },
                bitrateKbps = bitrateBps?.takeIf { it > 0 }?.let { (it / 1000.0).roundToInt() },
                channelCount = channels?.takeIf { it > 0 }
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(SurfaceSheet)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Track Info",
                fontFamily = OutfitFont,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = accent.primary
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoLine("Title", track.title)
                InfoLine("Artist", track.artist)
                InfoLine("Album", track.album)
                InfoLine("Folder", track.folderName)
                InfoLine("Duration", formatTimeMs(track.durationMs))
                techMeta.sampleRateHz?.let { sr ->
                    InfoLine("Sample Rate", "${String.format(Locale.US, "%.1f", sr / 1000f)} kHz")
                }
                techMeta.bitrateKbps?.let { kbps ->
                    InfoLine("Bitrate", "$kbps kbps")
                }
                techMeta.channelCount?.let { ch ->
                    InfoLine("Channels", if (ch == 1) "Mono" else if (ch == 2) "Stereo" else "$ch ch")
                }
                if (track.mimeType.isNotBlank()) InfoLine("Format", formatAudioMimeLabel(track.mimeType))
                if (track.sizeBytes > 0L) {
                    val mb = track.sizeBytes / (1024f * 1024f)
                    InfoLine("Size", String.format(Locale.US, "%.2f MB", mb))
                }
                val locationDisplay = remember(track.uri) {
                    val parsed = track.uri.toUri()
                    when (parsed.scheme) {
                        "file" -> parsed.path?.let { File(it).parent ?: it } ?: track.uri
                        else -> parsed.lastPathSegment ?: track.folderName
                    }
                }
                InfoLine("Source", locationDisplay)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(SurfaceIcon)
                    .premiumClickable(pressScale = 0.97f, onClick = onDismiss)
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Close",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontFamily = InterFont,
            fontSize = 12.5.sp,
            color = TextMuted
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = TextStyle(
                fontFamily = InterFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = TextPrimary,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun formatAudioMimeLabel(mimeType: String): String {
    return when (mimeType.trim().lowercase(Locale.US)) {
        "audio/mpeg", "audio/mp3" -> "MP3"
        "audio/mp4", "audio/x-m4a", "audio/m4a" -> "M4A"
        "audio/wav", "audio/x-wav", "audio/wave" -> "WAV"
        "audio/flac", "audio/x-flac" -> "FLAC"
        "audio/ogg", "application/ogg" -> "OGG"
        "audio/aac", "audio/x-aac" -> "AAC"
        "audio/opus" -> "OPUS"
        else -> mimeType
            .substringAfter("/", mimeType)
            .removePrefix("x-")
            .uppercase(Locale.US)
            .ifBlank { mimeType }
    }
}

