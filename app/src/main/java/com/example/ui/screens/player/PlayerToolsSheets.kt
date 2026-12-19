package com.example.ui.screens.player

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.LoopMode
import com.example.player.PlaybackUiState
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceElevated
import com.example.utils.formatDurationSeconds
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DecoderAndToolsSheetContent(
    playbackState: PlaybackUiState,
    accentColor: Color,
    sleepTimerMinutesRemaining: Int?,
    lastScreenshot: Bitmap?,
    onDecoderChange: (DecoderMode) -> Unit,
    onAspectChange: (AspectMode) -> Unit,
    onLoopModeChange: (LoopMode) -> Unit,
    onToggleABRepeat: () -> Unit,
    onClearABRepeat: () -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onEnterPip: () -> Unit,
    onCaptureFrame: () -> Unit,
    onOpenMediaInfo: () -> Unit
) {
    val sleepOptions = remember {
        listOf(null to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m")
    }
    val abLabel = remember(playbackState.abRepeatA, playbackState.abRepeatB) {
        when {
            playbackState.abRepeatA == null -> "Set A"
            playbackState.abRepeatB == null -> "A:${formatDurationSeconds(playbackState.abRepeatA)} · Set B"
            else -> "A-B ${formatDurationSeconds(playbackState.abRepeatA)}–${formatDurationSeconds(playbackState.abRepeatB)}"
        }
    }

    SheetTitleRow(icon = Icons.Rounded.Repeat, title = "Decoder & Tools", accentColor = accentColor)
    Spacer(modifier = Modifier.height(10.dp))

    Text("DECODER", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    Spacer(modifier = Modifier.height(5.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        DecoderMode.entries.forEach { mode ->
            val selected = playbackState.decoderMode == mode
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) accentColor else SurfaceElevated)
                    .clickable { onDecoderChange(mode) }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) InkOnAccent else InkPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = when (mode) {
                        DecoderMode.HW -> "MediaCodec"
                        DecoderMode.HW_PLUS -> "HW Copy"
                        DecoderMode.SW -> "FFmpeg"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) InkOnAccent.copy(alpha = 0.78f) else InkSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text("ASPECT RATIO", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    Spacer(modifier = Modifier.height(5.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AspectMode.entries.forEach { mode ->
            SheetChip(
                label = mode.label,
                selected = playbackState.aspectMode == mode,
                accentColor = accentColor,
                onClick = { onAspectChange(mode) }
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text("LOOP & A-B", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    Spacer(modifier = Modifier.height(5.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LoopMode.entries.forEach { mode ->
            SheetChip(
                label = mode.label,
                selected = playbackState.loopMode == mode,
                accentColor = accentColor,
                onClick = { onLoopModeChange(mode) }
            )
        }
        SheetChip(
            label = abLabel,
            selected = playbackState.abRepeatA != null,
            accentColor = SignalCoral,
            onClick = onToggleABRepeat
        )
        if (playbackState.abRepeatA != null) {
            SheetChip(
                label = "Clear",
                selected = false,
                accentColor = accentColor,
                onClick = onClearABRepeat
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Timer, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = if (sleepTimerMinutesRemaining != null) "SLEEP (${sleepTimerMinutesRemaining}m)" else "SLEEP TIMER",
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            maxLines = 1
        )
    }
    Spacer(modifier = Modifier.height(5.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        sleepOptions.forEach { (mins, label) ->
            SheetChip(
                label = label,
                selected = sleepTimerMinutesRemaining == mins,
                accentColor = accentColor,
                onClick = { onSelectSleepTimer(mins) }
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ToolActionPill(
            icon = Icons.Rounded.PictureInPictureAlt,
            label = "PiP",
            modifier = Modifier.weight(1f),
            onClick = onEnterPip
        )
        ToolActionPill(
            icon = Icons.Rounded.CameraAlt,
            label = "Frame",
            modifier = Modifier.weight(1f),
            onClick = onCaptureFrame
        )
        ToolActionPill(
            icon = Icons.Rounded.Info,
            label = "Info",
            modifier = Modifier.weight(1f),
            onClick = onOpenMediaInfo
        )
    }

    if (lastScreenshot != null) {
        Spacer(modifier = Modifier.height(10.dp))
        Image(
            bitmap = lastScreenshot.asImageBitmap(),
            contentDescription = "Captured video frame",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, SurfaceBorder, RoundedCornerShape(10.dp))
        )
    }
}

@Composable
internal fun MediaInfoSheetContent(
    playbackState: PlaybackUiState,
    accentColor: Color
) {
    val stats = playbackState.stats
    SheetTitleRow(icon = Icons.Rounded.Info, title = "Stream Info", accentColor = accentColor)
    Spacer(modifier = Modifier.height(10.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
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

@Composable
internal fun ToolActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceElevated)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = InkPrimary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}
