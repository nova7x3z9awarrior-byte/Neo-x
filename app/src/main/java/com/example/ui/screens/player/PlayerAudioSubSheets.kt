package com.example.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.TrackItem
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun SpeedSheetContent(
    speed: Float,
    pitchCorrection: Boolean,
    accentColor: Color,
    onSpeedChange: (Float) -> Unit,
    onPitchCorrectionToggle: (Boolean) -> Unit
) {
    val speedLabel = remember(speed) { String.format(Locale.US, "%.2fx", speed) }
    val presetRows = remember {
        listOf(
            (0.5f to "0.5x") to (0.75f to "0.75x"),
            (1.0f to "1.0x (Normal)") to (1.25f to "1.25x"),
            (1.5f to "1.5x") to (2.0f to "2.0x")
        )
    }

    OverlaySheetTitle(title = "Playback speed")

    Column(modifier = Modifier.fillMaxWidth()) {
        presetRows.forEach { (left, right) ->
            Row(modifier = Modifier.fillMaxWidth()) {
                OverlayRadioRow(
                    label = left.second,
                    selected = abs(speed - left.first) < 0.02f,
                    accentColor = accentColor,
                    onClick = { onSpeedChange(left.first) },
                    modifier = Modifier.weight(1f)
                )
                OverlayRadioRow(
                    label = right.second,
                    selected = abs(speed - right.first) < 0.02f,
                    accentColor = accentColor,
                    onClick = { onSpeedChange(right.first) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    OverlayStepperRow(
        label = "Custom Speed",
        valueText = speedLabel,
        onMinus = {
            val next = (((speed - 0.05f) * 20f).roundToInt() / 20f).coerceIn(0.25f, 4.0f)
            onSpeedChange(next)
        },
        onReset = { onSpeedChange(1.0f) },
        onPlus = {
            val next = (((speed + 0.05f) * 20f).roundToInt() / 20f).coerceIn(0.25f, 4.0f)
            onSpeedChange(next)
        }
    )

    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPitchCorrectionToggle(!pitchCorrection) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Pitch correction",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
            color = InkPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = pitchCorrection,
            onCheckedChange = onPitchCorrectionToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = InkOnAccent,
                checkedTrackColor = accentColor,
                uncheckedTrackColor = SurfaceElevated
            )
        )
    }
}

@Composable
internal fun ColumnScope.AudioSheetContent(
    tracks: List<TrackItem>,
    audioDelaySec: Double,
    accentColor: Color,
    onSelectTrack: (Int) -> Unit,
    onAudioDelayChange: (Double) -> Unit,
    onAddExternalAudio: () -> Unit,
    onOpenEqualizer: () -> Unit
) {
    OverlaySheetTitle(title = "Audio", bottomSpacing = 14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
    ) {
        OverlayRadioRow(
            label = "Disable",
            selected = tracks.none { it.isSelected },
            accentColor = accentColor,
            onClick = { onSelectTrack(-1) }
        )
        tracks.forEach { track ->
            OverlayRadioRow(
                label = track.title,
                selected = track.isSelected,
                accentColor = accentColor,
                onClick = { onSelectTrack(track.id) }
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    OverlayStepperRow(
        label = "Synchronization",
        valueText = String.format(Locale.US, "%.2fs", audioDelaySec).let {
            if (audioDelaySec > 0.005) "+$it" else it
        },
        onMinus = { onAudioDelayChange(audioDelaySec - 0.1) },
        onReset = { onAudioDelayChange(0.0) },
        onPlus = { onAudioDelayChange(audioDelaySec + 0.1) }
    )

    OverlayFooterLinks(
        leftLabel = "Open audio file",
        rightLabel = "Equalizer & Boost",
        accentColor = accentColor,
        onLeftClick = onAddExternalAudio,
        onRightClick = onOpenEqualizer
    )
}

@Composable
internal fun EqualizerSheetContent(
    enabled: Boolean,
    preampDb: Float,
    bandsDb: List<Float>,
    mpvVolume: Int,
    volumeBoostEnabled: Boolean,
    maxVolumeLimit: Int = 200,
    loudnessNormalization: Boolean = false,
    accentColor: Color,
    onEnabledChange: (Boolean) -> Unit,
    onLoudnessNormChange: (Boolean) -> Unit = {},
    onPreampChange: (Float) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onMpvVolumeChange: (Int) -> Unit,
    onPresetApply: (Float, List<Float>, Boolean) -> Unit
) {
    val freqLabels = remember {
        listOf("31 Hz", "62 Hz", "125 Hz", "250 Hz", "500 Hz", "1 kHz", "2 kHz", "4 kHz", "8 kHz", "16 kHz")
    }
    val presets = remember {
        listOf(
            "Flat" to (0f to List(10) { 0f }),
            "Bass Boost" to (2f to listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f)),
            "Vocal Clear" to (0f to listOf(-2f, -1f, 0f, 2f, 4f, 4.5f, 3f, 2f, 2f, 1f)),
            "Acoustic" to (0.5f to listOf(3f, 2.5f, 1.5f, 1f, 0.5f, 1.5f, 2.5f, 2.5f, 3f, 2.5f)),
            "Pop Punch" to (0.5f to listOf(3.5f, 3f, 1.5f, 0f, -1f, 1f, 2.5f, 3.5f, 4f, 3.5f)),
            "Rock" to (1f to listOf(4.5f, 3.5f, 2f, 0f, -1.5f, 1f, 2.5f, 3.5f, 4.5f, 4f)),
            "Cinema" to (1f to listOf(4f, 3f, 1f, 0f, 0f, 1f, 2f, 3f, 3f, 2f)),
            "Reset" to (0f to List(10) { 0f })
        )
    }

    CompactSheetTitle(
        title = "10-Band Equalizer",
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = InkOnAccent,
                    checkedTrackColor = accentColor,
                    uncheckedTrackColor = SurfaceElevated
                )
            )
        }
    )

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { (name, vals) ->
            SheetChip(
                label = name,
                selected = false,
                accentColor = accentColor,
                height = 30.dp,
                cornerRadius = 10.dp,
                onClick = {
                    val isReset = name == "Reset"
                    onPresetApply(vals.first, vals.second, isReset)
                }
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Volume boost",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = InkPrimary
        )
        Text(
            text = "$mpvVolume%",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (mpvVolume > 100) SignalCoral else accentColor
        )
    }
    val maxAllowed = if (volumeBoostEnabled && maxVolumeLimit > 100) {
        maxVolumeLimit.coerceIn(100, 200).toFloat()
    } else 100f
    KinoXThinSlider(
        value = mpvVolume.toFloat().coerceIn(0f, maxAllowed),
        valueRange = 0f..maxAllowed,
        accentColor = accentColor,
        onValueChange = { onMpvVolumeChange(it.roundToInt()) },
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCarbon)
            .clickable { onLoudnessNormChange(!loudnessNormalization) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = "Loudness normalization",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = InkPrimary
            )
            Text(
                text = "Balance quiet dialogue & loud peaks",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = InkSecondary
            )
        }
        Switch(
            checked = loudnessNormalization,
            onCheckedChange = onLoudnessNormChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = InkOnAccent,
                checkedTrackColor = accentColor,
                uncheckedTrackColor = SurfaceElevated
            )
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    EqSliderRow(
        label = "Preamp",
        valueDb = preampDb,
        enabled = enabled,
        accentColor = accentColor,
        onValueChange = onPreampChange
    )
    freqLabels.forEachIndexed { idx, label ->
        EqSliderRow(
            label = label,
            valueDb = bandsDb.getOrElse(idx) { 0f },
            enabled = enabled,
            accentColor = accentColor,
            onValueChange = { onBandChange(idx, it) }
        )
    }
}

@Composable
private fun EqSliderRow(
    label: String,
    valueDb: Float,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.4f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
            color = InkPrimary.copy(alpha = contentAlpha),
            maxLines = 1,
            modifier = Modifier.width(60.dp)
        )
        KinoXThinSlider(
            value = valueDb.coerceIn(-20f, 20f),
            valueRange = -20f..20f,
            accentColor = if (enabled) accentColor else InkSecondary.copy(alpha = 0.4f),
            onValueChange = { if (enabled) onValueChange((it * 2f).roundToInt() / 2f) },
            modifier = Modifier.weight(1f)
        )
        Text(
            text = String.format(Locale.US, "%+.1fdB", valueDb),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = (if (abs(valueDb) >= 0.1f) accentColor else InkSecondary).copy(alpha = contentAlpha),
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(56.dp)
        )
    }
}

@Composable
internal fun SubtitleSheetContent(
    tracks: List<TrackItem>,
    subDelaySec: Double,
    subSpeedPercent: Int,
    accentColor: Color,
    onSelectTrack: (Int) -> Unit,
    onAddExternalSubtitle: () -> Unit,
    onSubDelayChange: (Double) -> Unit,
    onSubSpeedChange: (Int) -> Unit,
    onOpenStyleSheet: () -> Unit
) {
    val activeTrack = tracks.firstOrNull { it.isSelected }
    val statusText = when {
        activeTrack == null -> "Off"
        activeTrack.isExternal -> "[EXT] ${activeTrack.title}"
        else -> activeTrack.title
    }

    CompactSheetTitle(
        title = "Subtitles",
        trailing = {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (activeTrack != null) accentColor else InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )

    Spacer(modifier = Modifier.height(10.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 180.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCarbon)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(14.dp))
            .verticalScroll(rememberScrollState())
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SubtitleTrackRow(
            label = "Off (Disable subtitles)",
            selected = activeTrack == null,
            accentColor = accentColor,
            onClick = { onSelectTrack(-1) }
        )
        tracks.forEach { track ->
            SubtitleTrackRow(
                label = if (track.isExternal) "[EXT] ${track.title}" else track.title,
                selected = track.isSelected,
                accentColor = accentColor,
                onClick = { onSelectTrack(track.id) }
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Subtitle Sync / Delay",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = InkPrimary
        )
        Text(
            text = String.format(Locale.US, "%.2fs", subDelaySec).let {
                if (subDelaySec > 0.005) "+$it" else it
            },
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (abs(subDelaySec) > 0.01) accentColor else InkSecondary
        )
    }
    KinoXThinSlider(
        value = subDelaySec.toFloat().coerceIn(-5f, 5f),
        valueRange = -5f..5f,
        accentColor = accentColor,
        onValueChange = { onSubDelayChange(((it * 10f).roundToInt() / 10f).toDouble()) },
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SheetChip(
            label = "-0.5s",
            selected = false,
            accentColor = accentColor,
            height = 32.dp,
            cornerRadius = 10.dp,
            onClick = { onSubDelayChange(subDelaySec - 0.5) },
            modifier = Modifier.weight(1f)
        )
        SheetChip(
            label = "-0.1s",
            selected = false,
            accentColor = accentColor,
            height = 32.dp,
            cornerRadius = 10.dp,
            onClick = { onSubDelayChange(subDelaySec - 0.1) },
            modifier = Modifier.weight(1f)
        )
        SheetChip(
            label = "Reset",
            selected = abs(subDelaySec) < 0.01,
            accentColor = accentColor,
            height = 32.dp,
            cornerRadius = 10.dp,
            onClick = { onSubDelayChange(0.0) },
            modifier = Modifier.weight(1f)
        )
        SheetChip(
            label = "+0.1s",
            selected = false,
            accentColor = accentColor,
            height = 32.dp,
            cornerRadius = 10.dp,
            onClick = { onSubDelayChange(subDelaySec + 0.1) },
            modifier = Modifier.weight(1f)
        )
        SheetChip(
            label = "+0.5s",
            selected = false,
            accentColor = accentColor,
            height = 32.dp,
            cornerRadius = 10.dp,
            onClick = { onSubDelayChange(subDelaySec + 0.5) },
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Subtitle Speed",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = InkPrimary
        )
        Text(
            text = "$subSpeedPercent%",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (subSpeedPercent != 100) accentColor else InkSecondary
        )
    }
    KinoXThinSlider(
        value = subSpeedPercent.toFloat().coerceIn(50f, 200f),
        valueRange = 50f..200f,
        accentColor = accentColor,
        onValueChange = { onSubSpeedChange(it.roundToInt().coerceIn(50, 200)) },
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(color = SurfaceBorder, thickness = 1.dp)
    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SheetActionButton(
            label = "Load Subtitle",
            accentColor = accentColor,
            filled = false,
            height = 40.dp,
            onClick = onAddExternalSubtitle,
            modifier = Modifier.weight(1f)
        )
        SheetActionButton(
            label = "Subtitle Style",
            accentColor = accentColor,
            filled = true,
            height = 40.dp,
            onClick = onOpenStyleSheet,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SubtitleTrackRow(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accentColor.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .border(
                    width = 1.8.dp,
                    color = if (selected) accentColor else InkSecondary.copy(alpha = 0.7f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) Color.White else InkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
