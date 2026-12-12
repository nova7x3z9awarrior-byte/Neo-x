package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.data.preferences.PlayerSettings
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.LoopMode
import com.example.player.PlaybackUiState
import com.example.player.TrackItem
import com.example.ui.components.SwissSpeedDial
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import com.example.utils.formatDurationSeconds
import java.util.Locale
import kotlin.math.roundToInt

enum class ActivePlayerSheet {
    NONE,
    SPEED,
    AUDIO,
    SUBTITLES,
    DECODER_TOOLS,
    MEDIA_INFO
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSheetHost(
    activeSheet: ActivePlayerSheet,
    playbackState: PlaybackUiState,
    settings: PlayerSettings,
    accentColor: Color,
    sleepTimerMinutesRemaining: Int?,
    lastScreenshot: Bitmap?,
    onDismiss: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchCorrectionToggle: (Boolean) -> Unit,
    onSelectAudioTrack: (Int) -> Unit,
    onAudioDelayChange: (Double) -> Unit,
    onMpvVolumeChange: (Int) -> Unit,
    onSelectSubtitleTrack: (Int) -> Unit,
    onAddExternalSubtitle: () -> Unit,
    onSubDelayChange: (Double) -> Unit,
    onSubStyleChange: (Int, Int, String, Boolean) -> Unit,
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
    if (activeSheet == ActivePlayerSheet.NONE) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCarbon,
        contentColor = InkPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceBorder)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            when (activeSheet) {
                ActivePlayerSheet.SPEED -> SpeedSheetContent(
                    speed = playbackState.speed,
                    pitchCorrection = playbackState.audioPitchCorrection,
                    accentColor = accentColor,
                    onSpeedChange = onSpeedChange,
                    onPitchCorrectionToggle = onPitchCorrectionToggle
                )
                ActivePlayerSheet.AUDIO -> AudioSheetContent(
                    tracks = playbackState.tracks.filter { it.type == "audio" },
                    audioDelaySec = playbackState.audioDelaySec,
                    mpvVolume = playbackState.mpvVolume,
                    volumeBoostEnabled = settings.volumeBoostEnabled,
                    accentColor = accentColor,
                    onSelectTrack = onSelectAudioTrack,
                    onAudioDelayChange = onAudioDelayChange,
                    onMpvVolumeChange = onMpvVolumeChange
                )
                ActivePlayerSheet.SUBTITLES -> SubtitleSheetContent(
                    tracks = playbackState.tracks.filter { it.type == "sub" },
                    subDelaySec = playbackState.subDelaySec,
                    subSize = settings.subtitleFontSize,
                    subPos = settings.subtitlePosition,
                    subColorHex = settings.subtitleColorHex,
                    subBold = settings.subtitleBold,
                    accentColor = accentColor,
                    onSelectTrack = onSelectSubtitleTrack,
                    onAddExternalSubtitle = onAddExternalSubtitle,
                    onSubDelayChange = onSubDelayChange,
                    onSubStyleChange = onSubStyleChange
                )
                ActivePlayerSheet.DECODER_TOOLS -> DecoderAndToolsSheetContent(
                    playbackState = playbackState,
                    accentColor = accentColor,
                    sleepTimerMinutesRemaining = sleepTimerMinutesRemaining,
                    lastScreenshot = lastScreenshot,
                    onDecoderChange = onDecoderChange,
                    onAspectChange = onAspectChange,
                    onLoopModeChange = onLoopModeChange,
                    onToggleABRepeat = onToggleABRepeat,
                    onClearABRepeat = onClearABRepeat,
                    onSelectSleepTimer = onSelectSleepTimer,
                    onEnterPip = onEnterPip,
                    onCaptureFrame = onCaptureFrame,
                    onOpenMediaInfo = onOpenMediaInfo
                )
                ActivePlayerSheet.MEDIA_INFO -> MediaInfoSheetContent(
                    playbackState = playbackState,
                    accentColor = accentColor
                )
                ActivePlayerSheet.NONE -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedSheetContent(
    speed: Float,
    pitchCorrection: Boolean,
    accentColor: Color,
    onSpeedChange: (Float) -> Unit,
    onPitchCorrectionToggle: (Boolean) -> Unit
) {
    SheetTitleRow(icon = Icons.Rounded.Speed, title = "Playback Speed", accentColor = accentColor)
    Spacer(modifier = Modifier.height(14.dp))

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        SwissSpeedDial(speed = speed, accentColor = accentColor)
    }

    Spacer(modifier = Modifier.height(10.dp))

    Slider(
        value = speed,
        onValueChange = { onSpeedChange(((it * 20f).roundToInt() / 20f).coerceIn(0.25f, 4.0f)) },
        valueRange = 0.25f..4.0f,
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = SurfaceElevated
        ),
        modifier = Modifier.testTag("speed_slider")
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f).forEach { preset ->
            val selected = kotlin.math.abs(speed - preset) < 0.03f
            SheetChip(
                label = "${preset}x",
                selected = selected,
                accentColor = accentColor,
                onClick = { onSpeedChange(preset) }
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Audio Pitch Correction", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text("Keep natural voice pitch at faster speeds", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        }
        Switch(
            checked = pitchCorrection,
            onCheckedChange = onPitchCorrectionToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = InkOnAccent,
                checkedTrackColor = accentColor,
                uncheckedTrackColor = SurfaceCarbon
            )
        )
    }
}

@Composable
private fun AudioSheetContent(
    tracks: List<TrackItem>,
    audioDelaySec: Double,
    mpvVolume: Int,
    volumeBoostEnabled: Boolean,
    accentColor: Color,
    onSelectTrack: (Int) -> Unit,
    onAudioDelayChange: (Double) -> Unit,
    onMpvVolumeChange: (Int) -> Unit
) {
    SheetTitleRow(icon = Icons.Rounded.GraphicEq, title = "Audio & Sync", accentColor = accentColor)
    Spacer(modifier = Modifier.height(14.dp))

    Text("AUDIO TRACKS", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    Spacer(modifier = Modifier.height(8.dp))

    TrackOptionRow(
        label = "Mute / Disable Audio",
        selected = tracks.none { it.isSelected },
        accentColor = accentColor,
        onClick = { onSelectTrack(-1) }
    )
    tracks.forEach { track ->
        TrackOptionRow(
            label = track.title,
            selected = track.isSelected,
            accentColor = accentColor,
            onClick = { onSelectTrack(track.id) }
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Audio Sync Stepper
    DelayStepperRow(
        title = "Audio Sync Delay",
        delaySec = audioDelaySec,
        accentColor = accentColor,
        onStep = { delta -> onAudioDelayChange(audioDelaySec + delta) },
        onReset = { onAudioDelayChange(0.0) }
    )

    Spacer(modifier = Modifier.height(14.dp))

    // Software Gain / Volume Boost up to 200%
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MPV Software Volume Boost", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text(
                text = "$mpvVolume%",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = accentColor
            )
        }
        Slider(
            value = mpvVolume.toFloat(),
            onValueChange = { onMpvVolumeChange(it.roundToInt()) },
            valueRange = 0f..(if (volumeBoostEnabled) 200f else 100f),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = SurfaceCarbon
            )
        )
    }
}

@Composable
private fun SubtitleSheetContent(
    tracks: List<TrackItem>,
    subDelaySec: Double,
    subSize: Int,
    subPos: Int,
    subColorHex: String,
    subBold: Boolean,
    accentColor: Color,
    onSelectTrack: (Int) -> Unit,
    onAddExternalSubtitle: () -> Unit,
    onSubDelayChange: (Double) -> Unit,
    onSubStyleChange: (Int, Int, String, Boolean) -> Unit
) {
    SheetTitleRow(
        icon = Icons.Rounded.Subtitles,
        title = "Subtitles",
        accentColor = accentColor,
        trailingAction = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accentColor)
                    .clickable(onClick = onAddExternalSubtitle)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("add_external_sub_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Open .SRT/.ASS", style = MaterialTheme.typography.labelLarge, color = InkOnAccent)
            }
        }
    )
    Spacer(modifier = Modifier.height(14.dp))

    TrackOptionRow(
        label = "Disable Subtitles",
        selected = tracks.none { it.isSelected },
        accentColor = accentColor,
        onClick = { onSelectTrack(-1) }
    )
    tracks.forEach { track ->
        TrackOptionRow(
            label = if (track.isExternal) "[EXT] ${track.title}" else track.title,
            selected = track.isSelected,
            accentColor = accentColor,
            onClick = { onSelectTrack(track.id) }
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    DelayStepperRow(
        title = "Subtitle Sync Delay",
        delaySec = subDelaySec,
        accentColor = accentColor,
        onStep = { delta -> onSubDelayChange(subDelaySec + delta) },
        onReset = { onSubDelayChange(0.0) }
    )

    Spacer(modifier = Modifier.height(14.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Subtitle Size", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text("$subSize", style = MaterialTheme.typography.labelMedium, color = accentColor)
        }
        Slider(
            value = subSize.toFloat(),
            onValueChange = { onSubStyleChange(it.roundToInt(), subPos, subColorHex, subBold) },
            valueRange = 28f..76f,
            colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Vertical Position", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text("$subPos%", style = MaterialTheme.typography.labelMedium, color = accentColor)
        }
        Slider(
            value = subPos.toFloat(),
            onValueChange = { onSubStyleChange(subSize, it.roundToInt(), subColorHex, subBold) },
            valueRange = 10f..100f,
            colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Subtitle Color", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "#FFFFFFFF" to Color.White,
                    "#FFF6E625" to Color(0xFFF6E625),
                    "#FFB8F846" to Color(0xFFB8F846),
                    "#FF29C7B8" to Color(0xFF29C7B8)
                ).forEach { (hex, col) ->
                    val selected = subColorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) SignalCoral else SurfaceBorder,
                                shape = CircleShape
                            )
                            .clickable { onSubStyleChange(subSize, subPos, hex, subBold) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bold Text", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Switch(
                checked = subBold,
                onCheckedChange = { onSubStyleChange(subSize, subPos, subColorHex, it) },
                colors = SwitchDefaults.colors(checkedThumbColor = InkOnAccent, checkedTrackColor = accentColor)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DecoderAndToolsSheetContent(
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
    SheetTitleRow(icon = Icons.Rounded.Repeat, title = "Decoder & MX Tools", accentColor = accentColor)
    Spacer(modifier = Modifier.height(14.dp))

    Text("DECODER ENGINE", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DecoderMode.entries.forEach { mode ->
            val selected = playbackState.decoderMode == mode
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) accentColor else SurfaceElevated)
                    .clickable { onDecoderChange(mode) }
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) InkOnAccent else InkPrimary
                )
                Text(
                    text = when (mode) {
                        DecoderMode.HW -> "MediaCodec"
                        DecoderMode.HW_PLUS -> "HW Copy"
                        DecoderMode.SW -> "FFmpeg"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) InkOnAccent.copy(alpha = 0.75f) else InkSecondary
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Text("ASPECT & ZOOM MODE", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AspectMode.entries.forEach { mode ->
            SheetChip(
                label = mode.label,
                selected = playbackState.aspectMode == mode,
                accentColor = accentColor,
                onClick = { onAspectChange(mode) }
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Text("REPEAT & A-B LOOP", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LoopMode.entries.forEach { mode ->
            SheetChip(
                label = mode.label,
                selected = playbackState.loopMode == mode,
                accentColor = accentColor,
                onClick = { onLoopModeChange(mode) }
            )
        }
        val abLabel = when {
            playbackState.abRepeatA == null -> "Set A"
            playbackState.abRepeatB == null -> "A: ${formatDurationSeconds(playbackState.abRepeatA)} · Set B"
            else -> "A-B Active (${formatDurationSeconds(playbackState.abRepeatA)}–${formatDurationSeconds(playbackState.abRepeatB)})"
        }
        SheetChip(
            label = abLabel,
            selected = playbackState.abRepeatA != null,
            accentColor = SignalCoral,
            onClick = onToggleABRepeat
        )
        if (playbackState.abRepeatA != null) {
            SheetChip(
                label = "Clear A-B",
                selected = false,
                accentColor = accentColor,
                onClick = onClearABRepeat
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Timer, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (sleepTimerMinutesRemaining != null) "SLEEP TIMER (${sleepTimerMinutesRemaining}m left)" else "SLEEP TIMER",
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(null to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, label) ->
            SheetChip(
                label = label,
                selected = sleepTimerMinutesRemaining == mins,
                accentColor = accentColor,
                onClick = { onSelectSleepTimer(mins) }
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        ToolActionPill(
            icon = Icons.Rounded.PictureInPictureAlt,
            label = "PiP Mode",
            modifier = Modifier.weight(1f),
            onClick = onEnterPip
        )
        ToolActionPill(
            icon = Icons.Rounded.CameraAlt,
            label = "Grab Frame",
            modifier = Modifier.weight(1f),
            onClick = onCaptureFrame
        )
        ToolActionPill(
            icon = Icons.Rounded.Info,
            label = "Stream Info",
            modifier = Modifier.weight(1f),
            onClick = onOpenMediaInfo
        )
    }

    if (lastScreenshot != null) {
        Spacer(modifier = Modifier.height(14.dp))
        Text("CAPTURED FRAME", style = MaterialTheme.typography.labelSmall, color = accentColor)
        Spacer(modifier = Modifier.height(6.dp))
        Image(
            bitmap = lastScreenshot.asImageBitmap(),
            contentDescription = "Captured video frame",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, SurfaceBorder, RoundedCornerShape(14.dp))
        )
    }
}

@Composable
private fun MediaInfoSheetContent(
    playbackState: PlaybackUiState,
    accentColor: Color
) {
    val stats = playbackState.stats
    SheetTitleRow(icon = Icons.Rounded.Info, title = "libmpv Stream Telemetry", accentColor = accentColor)
    Spacer(modifier = Modifier.height(14.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatRow("Video Codec", stats.videoCodec)
        StatRow("Resolution", if (stats.width > 0) "${stats.width} × ${stats.height}" else "—")
        StatRow("Frame Rate", if (stats.fps > 0) String.format(Locale.US, "%.2f fps", stats.fps) else "—")
        StatRow("Active HWDec", stats.hwdecCurrent)
        StatRow("Audio Codec", "${stats.audioCodec} (${stats.audioChannels})")
        StatRow("Video Bitrate", if (stats.videoBitrateKbps > 0) "${stats.videoBitrateKbps} kbps" else "—")
        StatRow("Demuxer Cache", String.format(Locale.US, "%.1f s", stats.cacheSeconds))
        StatRow("Playback Speed", String.format(Locale.US, "%.2fx", playbackState.speed))
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = InkPrimary)
    }
}

@Composable
private fun SheetTitleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    accentColor: Color,
    trailingAction: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary,
            modifier = Modifier.weight(1f)
        )
        trailingAction?.invoke()
    }
}

@Composable
private fun SheetChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accentColor else SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) InkOnAccent else InkPrimary
        )
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SurfaceElevated else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) accentColor else SurfaceBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) accentColor else InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = accentColor, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DelayStepperRow(
    title: String,
    delaySec: Double,
    accentColor: Color,
    onStep: (Double) -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text(
                text = String.format(Locale.US, "%+.2f s", delaySec),
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        IconButton(onClick = { onStep(-0.1) }) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease delay", tint = InkPrimary)
        }
        IconButton(onClick = onReset) {
            Icon(Icons.Rounded.Close, contentDescription = "Reset delay", tint = InkSecondary)
        }
        IconButton(onClick = { onStep(0.1) }) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase delay", tint = InkPrimary)
        }
    }
}

@Composable
private fun ToolActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = InkPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1)
    }
}
