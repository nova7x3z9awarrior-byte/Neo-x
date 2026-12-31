package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.PlayerSettings
import com.example.music.audio.DspQualityMode
import com.example.music.ui.MusicPlayerUiState
import com.example.music.ui.MusicPlayerViewModel
import com.example.ui.KinoXViewModel
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaPalette
import java.util.Locale

internal enum class MusicSettingsPickerKey {
    CROSSFADE,
    AUDIO_QUALITY,
    SLIDER_THICKNESS,
    SEEK_STEP,
    PITCH_STEP,
    MIN_DURATION
}

internal val MusicCrossfadeOptions = listOf(0, 1, 2, 3, 5, 7, 10)
internal val MusicSliderThicknessOptions = listOf(4f, 6f, 8f)
internal val MusicSeekStepOptions = listOf(1, 3, 5, 10)
internal val MusicPitchStepOptions = listOf(0.05f, 0.10f, 0.25f, 0.50f, 1.00f)
internal val MusicMinDurationOptions = listOf(0, 1, 5, 15, 30)

internal fun formatSliderThicknessLabel(dp: Float): String = when {
    dp <= 4.5f -> "Thin (4 dp)"
    dp <= 6.5f -> "Medium (6 dp)"
    else -> "Thick (8 dp)"
}

internal fun formatPitchStepLabel(step: Float): String =
    String.format(Locale.US, "%.2f st", step)

internal fun formatMinDurationLabel(sec: Int): String =
    if (sec <= 0) "Show all" else "${sec}s"

internal fun LazyListScope.musicSettingsItems(
    context: Context,
    musicOnly: Boolean,
    settings: PlayerSettings,
    musicState: MusicPlayerUiState?,
    accentColor: Color,
    palette: NexaPalette,
    viewModel: KinoXViewModel,
    musicViewModel: MusicPlayerViewModel?,
    matches: (Array<out String>) -> Boolean,
    onOpenPicker: (MusicSettingsPickerKey) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onMatched: () -> Unit
) {
    val showMusicTab = musicOnly || matches(arrayOf("music", "music player", "show music", "audio", "songs", "tab"))
    val showMusicSpeed = musicOnly || matches(arrayOf("music", "music player", "speed changer", "pitch", "reverb", "fx", "effects", "tempo"))
    val showMusicMix = musicOnly || matches(arrayOf("music", "music player", "play over", "other media", "simultaneous", "mix", "focus", "audio"))
    val showMusicCrossfade = musicOnly || matches(arrayOf("music", "music player", "crossfade", "fade", "gapless", "transition"))
    val showMusicBg = musicOnly || matches(arrayOf("music", "background playback", "background", "minimized"))
    val showMusicUnplug = musicOnly || matches(arrayOf("music", "headphone", "unplug", "disconnect", "pause"))

    val crossfadeSec = musicState?.crossfadeSeconds ?: settings.musicCrossfadeSeconds
    val ignoreFocus = musicState?.ignoreAudioFocus ?: settings.musicPlayOverOtherMedia

    if (showMusicTab || showMusicBg || showMusicUnplug || showMusicMix || showMusicCrossfade || showMusicSpeed) {
        onMatched()
        item { SettingsSectionHeader(context.getString(R.string.settings_section_music_player)) }
        var hasRow = false
        if (showMusicTab) {
            hasRow = true
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.MusicNote,
                    title = context.getString(R.string.music_setting_show_tab),
                    subtitle = context.getString(R.string.music_setting_show_tab_sub),
                    checked = settings.showMusicTab,
                    accentColor = accentColor,
                    onCheckedChange = viewModel::updateShowMusicTab,
                    testTag = "setting_show_music_toggle"
                )
            }
        }
        if (musicState != null && musicViewModel != null && showMusicBg) {
            val needDiv = hasRow
            hasRow = true
            item {
                if (needDiv) SettingsItemDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.MusicNote,
                    title = context.getString(R.string.music_setting_bg_playback),
                    subtitle = context.getString(R.string.music_setting_bg_playback_sub),
                    checked = musicState.backgroundPlaybackEnabled,
                    accentColor = accentColor,
                    onCheckedChange = { wantOn ->
                        musicViewModel.setBackgroundPlaybackEnabled(wantOn)
                        if (wantOn) onRequestNotificationPermission()
                    },
                    testTag = "setting_music_bg_playback_toggle"
                )
            }
        }
        if (musicState != null && musicViewModel != null && showMusicUnplug) {
            val needDiv = hasRow
            hasRow = true
            item {
                if (needDiv) SettingsItemDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.Headset,
                    title = context.getString(R.string.music_setting_unplug),
                    subtitle = context.getString(R.string.music_setting_unplug_sub),
                    checked = musicState.pauseOnHeadsetUnplug,
                    accentColor = accentColor,
                    onCheckedChange = musicViewModel::setPauseOnHeadsetUnplug,
                    testTag = "setting_music_unplug_toggle"
                )
            }
        }
        if (showMusicMix) {
            val needDiv = hasRow
            hasRow = true
            item {
                if (needDiv) SettingsItemDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.Layers,
                    title = context.getString(R.string.music_setting_play_over),
                    subtitle = context.getString(R.string.music_setting_play_over_sub),
                    checked = ignoreFocus,
                    accentColor = accentColor,
                    onCheckedChange = { enabled ->
                        musicViewModel?.setIgnoreAudioFocus(enabled)
                        viewModel.updateMusicPlayOverOtherMedia(enabled)
                    },
                    testTag = "setting_music_play_over_media_toggle"
                )
            }
        }
        if (showMusicCrossfade) {
            val needDiv = hasRow
            hasRow = true
            item {
                if (needDiv) SettingsItemDivider()
                SettingsPickerRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = context.getString(R.string.music_setting_crossfade),
                    subtitle = context.getString(R.string.music_setting_crossfade_sub),
                    value = if (crossfadeSec <= 0) "Off" else "${crossfadeSec}s",
                    accentColor = accentColor,
                    onClick = { onOpenPicker(MusicSettingsPickerKey.CROSSFADE) },
                    testTag = "setting_music_crossfade"
                )
            }
        }
        if (showMusicSpeed) {
            val needDiv = hasRow
            item {
                if (needDiv) SettingsItemDivider()
                SettingsToggleRow(
                    icon = Icons.Rounded.Speed,
                    title = context.getString(R.string.music_setting_speed_changer),
                    subtitle = context.getString(R.string.music_setting_speed_changer_sub),
                    checked = settings.musicSpeedChangerEnabled,
                    accentColor = accentColor,
                    onCheckedChange = viewModel::updateMusicSpeedChangerEnabled,
                    testTag = "setting_music_speed_changer_toggle"
                )
            }
        }
    }

    if (musicState != null && musicViewModel != null) {
        val showQuality = musicOnly || matches(arrayOf("music", "quality", "studio", "balanced", "dsp", "audio quality"))
        val showFormants = musicOnly || matches(arrayOf("music", "natural voice", "voice tone", "formant", "pitch", "vocal"))
        val showPerTrack = musicOnly || matches(arrayOf("music", "per-song", "saved effects", "remember", "preset", "track"))

        if (showQuality || showFormants || showPerTrack) {
            onMatched()
            item { SettingsSectionHeader(context.getString(R.string.settings_section_music_audio)) }
            var hasRow = false
            if (showQuality) {
                hasRow = true
                val qLabel = when (musicState.dspQualityMode) {
                    DspQualityMode.HIGH_PRECISION -> context.getString(R.string.music_setting_quality_studio)
                    DspQualityMode.SMOOTH_LOW_END -> context.getString(R.string.music_setting_quality_balanced)
                }
                item {
                    SettingsPickerRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = context.getString(R.string.music_setting_quality),
                        subtitle = musicState.dspQualityMode.subtitle,
                        value = qLabel,
                        accentColor = accentColor,
                        onClick = { onOpenPicker(MusicSettingsPickerKey.AUDIO_QUALITY) },
                        testTag = "setting_music_quality_mode"
                    )
                }
            }
            if (showFormants) {
                val needDiv = hasRow
                hasRow = true
                item {
                    if (needDiv) SettingsItemDivider()
                    SettingsToggleRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = context.getString(R.string.music_setting_formants),
                        subtitle = context.getString(R.string.music_setting_formants_sub),
                        checked = musicState.preserveFormants,
                        accentColor = accentColor,
                        onCheckedChange = musicViewModel::setPreserveFormants,
                        testTag = "setting_music_preserve_formants"
                    )
                }
            }
            if (showPerTrack) {
                val needDiv = hasRow
                item {
                    if (needDiv) SettingsItemDivider()
                    SettingsToggleRow(
                        icon = Icons.Rounded.Save,
                        title = context.getString(R.string.music_setting_per_track),
                        subtitle = context.getString(R.string.music_setting_per_track_sub),
                        checked = musicState.rememberPerTrackEffects,
                        accentColor = accentColor,
                        onCheckedChange = musicViewModel::setRememberPerTrackEffects,
                        testTag = "setting_music_per_track_effects"
                    )
                }
            }
        }

        val showSeekStep = musicOnly || matches(arrayOf("music", "seek", "step", "skip", "slider seek"))
        val showPitchStep = musicOnly || matches(arrayOf("music", "pitch", "step", "semitone"))
        val showSliderThickness = musicOnly || matches(arrayOf("music", "slider", "thickness", "size", "bar"))

        if (showSeekStep || showPitchStep || showSliderThickness) {
            onMatched()
            item { SettingsSectionHeader(context.getString(R.string.settings_section_music_controls)) }
            var hasRow = false
            if (showSeekStep) {
                hasRow = true
                item {
                    SettingsPickerRow(
                        icon = Icons.Rounded.FastForward,
                        title = context.getString(R.string.music_setting_seek_step),
                        subtitle = context.getString(R.string.music_setting_seek_step_sub),
                        value = "${musicState.seekStepSeconds}s",
                        accentColor = accentColor,
                        onClick = { onOpenPicker(MusicSettingsPickerKey.SEEK_STEP) },
                        testTag = "setting_music_seek_step"
                    )
                }
            }
            if (showPitchStep) {
                val needDiv = hasRow
                hasRow = true
                item {
                    if (needDiv) SettingsItemDivider()
                    SettingsPickerRow(
                        icon = Icons.Rounded.Speed,
                        title = context.getString(R.string.music_setting_pitch_step),
                        subtitle = context.getString(R.string.music_setting_pitch_step_sub),
                        value = formatPitchStepLabel(musicState.pitchStepSemitones),
                        accentColor = accentColor,
                        onClick = { onOpenPicker(MusicSettingsPickerKey.PITCH_STEP) },
                        testTag = "setting_music_pitch_step"
                    )
                }
            }
            if (showSliderThickness) {
                val needDiv = hasRow
                item {
                    if (needDiv) SettingsItemDivider()
                    SettingsPickerRow(
                        icon = Icons.Rounded.Tune,
                        title = context.getString(R.string.music_setting_slider_thickness),
                        subtitle = context.getString(R.string.music_setting_slider_thickness_sub),
                        value = formatSliderThicknessLabel(musicState.sliderThicknessDp),
                        accentColor = accentColor,
                        onClick = { onOpenPicker(MusicSettingsPickerKey.SLIDER_THICKNESS) },
                        testTag = "setting_music_slider_thickness"
                    )
                }
            }
        }

        val showAutoDetect = musicOnly || matches(arrayOf("music", "auto detect", "auto-detect", "new songs", "scan", "library"))
        val showMusicOnlyFiles = musicOnly || matches(arrayOf("music", "music files only", "ringtone", "voice note", "recording", "filter"))
        val showMinDuration = musicOnly || matches(arrayOf("music", "minimum", "song length", "duration", "short", "clip"))

        if (showAutoDetect || showMusicOnlyFiles || showMinDuration) {
            onMatched()
            item { SettingsSectionHeader(context.getString(R.string.settings_section_music_library)) }
            var hasRow = false
            if (showAutoDetect) {
                hasRow = true
                item {
                    SettingsToggleRow(
                        icon = Icons.Rounded.LibraryMusic,
                        title = context.getString(R.string.music_setting_auto_detect),
                        subtitle = context.getString(R.string.music_setting_auto_detect_sub),
                        checked = musicState.autoDetectNewSongs,
                        accentColor = accentColor,
                        onCheckedChange = musicViewModel::setAutoDetectNewSongs,
                        testTag = "setting_music_auto_detect"
                    )
                }
            }
            if (showMusicOnlyFiles) {
                val needDiv = hasRow
                hasRow = true
                item {
                    if (needDiv) SettingsItemDivider()
                    SettingsToggleRow(
                        icon = Icons.Rounded.Folder,
                        title = context.getString(R.string.music_setting_music_only),
                        subtitle = context.getString(R.string.music_setting_music_only_sub),
                        checked = musicState.musicFilesOnly,
                        accentColor = accentColor,
                        onCheckedChange = musicViewModel::setMusicFilesOnly,
                        testTag = "setting_music_files_only"
                    )
                }
            }
            if (showMinDuration) {
                val needDiv = hasRow
                item {
                    if (needDiv) SettingsItemDivider()
                    SettingsPickerRow(
                        icon = Icons.Rounded.Timer,
                        title = context.getString(R.string.music_setting_min_duration),
                        subtitle = context.getString(R.string.music_setting_min_duration_sub),
                        value = formatMinDurationLabel(musicState.minTrackDurationSec),
                        accentColor = accentColor,
                        onClick = { onOpenPicker(MusicSettingsPickerKey.MIN_DURATION) },
                        testTag = "setting_music_min_duration"
                    )
                }
            }
        }
    }

    if (musicOnly) {
        item {
            Text(
                text = context.getString(R.string.music_settings_footer_tip),
                fontFamily = InterFamily,
                fontSize = 12.sp,
                lineHeight = 16.5.sp,
                fontWeight = FontWeight.Normal,
                color = palette.inkSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

internal fun buildMusicPickerModel(
    context: Context,
    key: MusicSettingsPickerKey,
    settings: PlayerSettings,
    musicState: MusicPlayerUiState?,
    viewModel: KinoXViewModel,
    musicViewModel: MusicPlayerViewModel?
): SettingsPickerModel = when (key) {
    MusicSettingsPickerKey.CROSSFADE -> {
        val currentSec = musicState?.crossfadeSeconds ?: settings.musicCrossfadeSeconds
        SettingsPickerModel(
            title = context.getString(R.string.music_setting_crossfade),
            options = MusicCrossfadeOptions.map { if (it <= 0) "Off" else "${it}s" },
            selectedIndex = MusicCrossfadeOptions.indexOf(currentSec).coerceAtLeast(0)
        ) { idx ->
            val value = MusicCrossfadeOptions[idx]
            musicViewModel?.setCrossfadeSeconds(value)
            viewModel.updateMusicCrossfadeSeconds(value)
        }
    }

    MusicSettingsPickerKey.AUDIO_QUALITY -> {
        val modes = listOf(DspQualityMode.HIGH_PRECISION, DspQualityMode.SMOOTH_LOW_END)
        val currentMode = musicState?.dspQualityMode ?: DspQualityMode.HIGH_PRECISION
        SettingsPickerModel(
            title = context.getString(R.string.music_setting_quality),
            options = listOf(
                context.getString(R.string.music_setting_quality_studio),
                context.getString(R.string.music_setting_quality_balanced)
            ),
            selectedIndex = modes.indexOf(currentMode).coerceAtLeast(0)
        ) { idx -> musicViewModel?.setDspQualityMode(modes[idx]) }
    }

    MusicSettingsPickerKey.SLIDER_THICKNESS -> {
        val currentDp = musicState?.sliderThicknessDp ?: 6f
        val idx = MusicSliderThicknessOptions.indices.minByOrNull {
            kotlin.math.abs(MusicSliderThicknessOptions[it] - currentDp)
        } ?: 1
        SettingsPickerModel(
            title = context.getString(R.string.music_setting_slider_thickness),
            options = MusicSliderThicknessOptions.map(::formatSliderThicknessLabel),
            selectedIndex = idx
        ) { picked -> musicViewModel?.setSliderThickness(MusicSliderThicknessOptions[picked]) }
    }

    MusicSettingsPickerKey.SEEK_STEP -> {
        val currentSec = musicState?.seekStepSeconds ?: 3
        SettingsPickerModel(
            title = context.getString(R.string.music_setting_seek_step),
            options = MusicSeekStepOptions.map { "${it}s" },
            selectedIndex = MusicSeekStepOptions.indexOf(currentSec).coerceAtLeast(1)
        ) { picked -> musicViewModel?.setSeekStepSeconds(MusicSeekStepOptions[picked]) }
    }

    MusicSettingsPickerKey.PITCH_STEP -> {
        val currentStep = musicState?.pitchStepSemitones ?: 0.10f
        val idx = MusicPitchStepOptions.indices.minByOrNull {
            kotlin.math.abs(MusicPitchStepOptions[it] - currentStep)
        } ?: 1
        SettingsPickerModel(
            title = context.getString(R.string.music_setting_pitch_step),
            options = MusicPitchStepOptions.map(::formatPitchStepLabel),
            selectedIndex = idx
        ) { picked -> musicViewModel?.setPitchStepSemitones(MusicPitchStepOptions[picked]) }
    }

    MusicSettingsPickerKey.MIN_DURATION -> {
        val currentSec = musicState?.minTrackDurationSec ?: 1
        SettingsPickerModel(
            title = context.getString(R.string.music_setting_min_duration),
            options = MusicMinDurationOptions.map(::formatMinDurationLabel),
            selectedIndex = MusicMinDurationOptions.indexOf(currentSec).coerceAtLeast(1)
        ) { picked -> musicViewModel?.setMinTrackDurationSec(MusicMinDurationOptions[picked]) }
    }
}
