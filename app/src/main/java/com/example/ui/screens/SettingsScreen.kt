package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.PlayerSettings
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.ResumeMode
import com.example.player.VideoOrientationMode
import com.example.ui.KinoXViewModel
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import `is`.xyz.mpv.Utils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: PlayerSettings,
    accentColor: Color,
    viewModel: KinoXViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }
    val versions = remember { runCatching { Utils.VERSIONS }.getOrNull() }

    // Plain Obsidian background — clean matte rows without nested wrapper cards
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = InkPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Column {
                    Text(
                        text = "Player Customization",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                    Text(
                        text = "MX-GRADE GESTURES · LIBMPV ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        item {
            SettingsSectionLabel("ACCENT THEME")
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                AccentPreset.entries.forEach { preset ->
                    val selected = settings.accentPreset == preset
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(preset.color)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) InkPrimary else SurfaceBorder,
                                shape = CircleShape
                            )
                            .clickable { viewModel.updateAccent(preset) }
                    )
                }
            }
            SettingsDivider()
        }

        item {
            SettingsSectionLabel("DECODER & PLAYBACK")
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DecoderMode.entries.forEach { mode ->
                    SettingChoiceChip(
                        label = "${mode.label} (${mode.mpvValue})",
                        selected = settings.defaultDecoder == mode,
                        accentColor = accentColor,
                        onClick = { viewModel.updateDecoder(mode) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("Default Video Orientation", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoOrientationMode.entries.forEach { mode ->
                    SettingChoiceChip(
                        label = mode.label,
                        selected = settings.orientationMode == mode,
                        accentColor = accentColor,
                        onClick = { viewModel.updateOrientationMode(mode) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("Default Aspect Ratio", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectMode.entries.forEach { mode ->
                    SettingChoiceChip(
                        label = mode.label,
                        selected = settings.defaultAspectMode == mode,
                        accentColor = accentColor,
                        onClick = { viewModel.updateAspectMode(mode) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("Resume Playback Behavior", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ResumeMode.entries.forEach { mode ->
                    SettingChoiceChip(
                        label = mode.label,
                        selected = settings.resumeMode == mode,
                        accentColor = accentColor,
                        onClick = { viewModel.updateResumeMode(mode) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("Default Playback Speed", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f to "0.75x", 1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x", 2.0f to "2.0x").forEach { (spd, label) ->
                    SettingChoiceChip(
                        label = label,
                        selected = kotlin.math.abs(settings.defaultSpeed - spd) < 0.01f,
                        accentColor = accentColor,
                        onClick = { viewModel.updateDefaultSpeed(spd) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            SettingsToggleRow(
                title = "Keep Screen On During Playback",
                subtitle = "Prevent display timeout while a video is playing",
                checked = settings.keepScreenOn,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateKeepScreenOn
            )
            SettingsToggleRow(
                title = "Auto-Play Next Video",
                subtitle = "Advance automatically to next item in folder",
                checked = settings.autoPlayNextEnabled,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateAutoPlayNext
            )
            SettingsToggleRow(
                title = "Volume Software Boost (200%)",
                subtitle = "Amplify quiet audio beyond 100% via libmpv",
                checked = settings.volumeBoostEnabled,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateVolumeBoost
            )
            SettingsToggleRow(
                title = "Remember Screen Brightness",
                subtitle = "Restore last brightness level across videos",
                checked = settings.rememberBrightness,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateRememberBrightness
            )
            SettingsDivider()
        }

        item {
            SettingsSectionLabel("MX GESTURES")
            SettingsToggleRow(
                title = "Brightness Swipe (Left Half)",
                subtitle = "Swipe vertically on left side to adjust brightness",
                checked = settings.gestureBrightnessEnabled,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateGestureBrightness
            )
            SettingsToggleRow(
                title = "Volume Swipe (Right Half)",
                subtitle = "Swipe vertically on right side to adjust volume",
                checked = settings.gestureVolumeEnabled,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateGestureVolume
            )
            SettingsToggleRow(
                title = "Horizontal Seek Swipe",
                subtitle = "Drag horizontally anywhere to scrub timeline",
                checked = settings.gestureSeekEnabled,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateGestureSeek
            )
            SettingsToggleRow(
                title = "Double-Tap Seek & Play/Pause",
                subtitle = "Double-tap left/right to skip, center to pause",
                checked = settings.gestureDoubleTapEnabled,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateGestureDoubleTap
            )
            SettingsToggleRow(
                title = "Hold for 2.0x Speed Boost",
                subtitle = "Long-press video to fast-forward at 2.0x speed",
                checked = settings.gestureLongPress2xEnabled,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateGestureLongPress2x
            )
            SettingsToggleRow(
                title = "Pinch to Zoom & Pan",
                subtitle = "Two-finger pinch to zoom up to 400%",
                checked = settings.gesturePinchZoomEnabled,
                accentColor = accentColor,
                onCheckedChange = viewModel::updateGesturePinchZoom
            )

            Spacer(modifier = Modifier.height(10.dp))
            Text("Double-Tap Skip Interval", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { sec ->
                    SettingChoiceChip(
                        label = "${sec}s",
                        selected = settings.doubleTapSeekSeconds == sec,
                        accentColor = accentColor,
                        onClick = { viewModel.updateDoubleTapSeek(sec) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text("Controls Auto-Hide Delay", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2500L to "2.5s", 3500L to "3.5s", 5000L to "5.0s", 8000L to "8.0s").forEach { (ms, label) ->
                    SettingChoiceChip(
                        label = label,
                        selected = settings.autoHideControlsMs == ms,
                        accentColor = accentColor,
                        onClick = { viewModel.updateAutoHideMs(ms) }
                    )
                }
            }
            SettingsDivider()
        }

        item {
            SettingsSectionLabel("ENGINE INFO")
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCarbon)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EngineInfoRow("Core", versions?.mpv ?: "libmpv")
                EngineInfoRow("FFmpeg", versions?.ffmpeg ?: "Embedded")
                EngineInfoRow("libplacebo", versions?.libPlacebo ?: "Enabled")
                EngineInfoRow("Build", versions?.buildDate ?: "Release")
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
        color = InkSecondary,
        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = SurfaceBorder.copy(alpha = 0.5f),
        thickness = 0.8.dp,
        modifier = Modifier.padding(vertical = 16.dp)
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = InkOnAccent,
                checkedTrackColor = accentColor,
                uncheckedTrackColor = SurfaceElevated,
                uncheckedBorderColor = SurfaceBorder
            )
        )
    }
}

@Composable
private fun SettingChoiceChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accentColor else SurfaceCarbon)
            .border(1.dp, if (selected) accentColor else SurfaceBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) InkOnAccent else InkPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EngineInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary, maxLines = 1)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
