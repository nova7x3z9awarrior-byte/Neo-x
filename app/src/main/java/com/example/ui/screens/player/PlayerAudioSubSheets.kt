package com.example.ui.screens.player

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeedSheetContent(
    speed: Float,
    pitchCorrection: Boolean,
    accentColor: Color,
    onSpeedChange: (Float) -> Unit,
    onPitchCorrectionToggle: (Boolean) -> Unit
) {
    val speedLabel = remember(speed) { String.format(Locale.US, "%.2fx", speed) }
    val presets = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f) }

    SheetTitleRow(
        icon = Icons.Rounded.Speed,
        title = "Playback Speed",
        accentColor = accentColor,
        trailingAction = {
            Text(
                text = speedLabel,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    )

    Spacer(modifier = Modifier.height(6.dp))

    KinoXThinSlider(
        value = speed,
        valueRange = 0.25f..4.0f,
        accentColor = accentColor,
        onValueChange = { onSpeedChange(((it * 20f).roundToInt() / 20f).coerceIn(0.25f, 4.0f)) },
        modifier = Modifier.fillMaxWidth().testTag("speed_slider")
    )

    Spacer(modifier = Modifier.height(6.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        presets.forEach { preset ->
            SheetChip(
                label = "${preset}x",
                selected = abs(speed - preset) < 0.03f,
                accentColor = accentColor,
                onClick = { onSpeedChange(preset) }
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Pitch Correction", style = MaterialTheme.typography.labelLarge, color = InkPrimary, maxLines = 1)
            Text("Keep natural voice at fast speeds", style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1)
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
internal fun AudioSheetContent(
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

    Spacer(modifier = Modifier.height(8.dp))

    DelayStepperRow(
        title = "Audio Delay",
        delaySec = audioDelaySec,
        accentColor = accentColor,
        onStep = { delta -> onAudioDelayChange(audioDelaySec + delta) },
        onReset = { onAudioDelayChange(0.0) }
    )

    Spacer(modifier = Modifier.height(8.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Volume Boost", style = MaterialTheme.typography.labelLarge, color = InkPrimary, maxLines = 1)
            Text(
                text = "$mpvVolume%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (mpvVolume > 100) SignalCoral else accentColor,
                maxLines = 1
            )
        }
        KinoXThinSlider(
            value = mpvVolume.toFloat(),
            valueRange = 0f..(if (volumeBoostEnabled) 200f else 100f),
            accentColor = accentColor,
            onValueChange = { onMpvVolumeChange(it.roundToInt()) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun SubtitleSheetContent(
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
    val colorSwatches = remember {
        listOf(
            "#FFFFFFFF" to Color.White,
            "#FFF6E625" to Color(0xFFF6E625),
            "#FFB8F846" to Color(0xFFB8F846),
            "#FF29C7B8" to Color(0xFF29C7B8)
        )
    }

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
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("add_external_sub_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = ".SRT/.ASS",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkOnAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    )
    Spacer(modifier = Modifier.height(8.dp))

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

    Spacer(modifier = Modifier.height(8.dp))

    DelayStepperRow(
        title = "Subtitle Delay",
        delaySec = subDelaySec,
        accentColor = accentColor,
        onStep = { delta -> onSubDelayChange(subDelaySec + delta) },
        onReset = { onSubDelayChange(0.0) }
    )

    Spacer(modifier = Modifier.height(8.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Text Size", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            Text("$subSize", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = accentColor)
        }
        KinoXThinSlider(
            value = subSize.toFloat(),
            valueRange = 28f..76f,
            accentColor = accentColor,
            onValueChange = { onSubStyleChange(it.roundToInt(), subPos, subColorHex, subBold) },
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Position", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            Text("$subPos%", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = accentColor)
        }
        KinoXThinSlider(
            value = subPos.toFloat(),
            valueRange = 10f..100f,
            accentColor = accentColor,
            onValueChange = { onSubStyleChange(subSize, it.roundToInt(), subColorHex, subBold) },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Color", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                colorSwatches.forEach { (hex, col) ->
                    val selected = subColorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) SignalCoral else SurfaceBorder,
                                shape = CircleShape
                            )
                            .clickable { onSubStyleChange(subSize, subPos, hex, subBold) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Bold", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                Switch(
                    checked = subBold,
                    onCheckedChange = { onSubStyleChange(subSize, subPos, subColorHex, it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = InkOnAccent, checkedTrackColor = accentColor)
                )
            }
        }
    }
}
