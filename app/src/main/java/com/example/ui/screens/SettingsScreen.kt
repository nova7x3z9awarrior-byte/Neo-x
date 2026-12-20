package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.data.preferences.PlayerSettings
import com.example.data.vault.BiometricHelper
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.ResumeMode
import com.example.player.SubtitleFont
import com.example.player.VideoOrientationMode
import com.example.ui.KinoXViewModel
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaPillSwitch
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.ThemeMode
import kotlin.math.roundToInt

private enum class SettingsChoiceKind {
    THEME,
    ACCENT,
    DECODER,
    ASPECT,
    ORIENTATION,
    SPEED,
    DOUBLE_TAP_SEEK,
    AUTO_HIDE,
    RESUME,
    SUB_FONT,
    SUB_COLOR
}

private val SubtitleColorPresets = listOf(
    "White" to "#FFFFFFFF",
    "Yellow" to "#FFFFE066",
    "Cyan" to "#FF67E8F9",
    "Green" to "#FF86EFAC",
    "Orange" to "#FFFFB38A"
)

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
    val palette = NexaTheme.colors
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricAvailable = remember(context) { BiometricHelper.canUseBiometricWeak(context) }

    var searchQuery by remember { mutableStateOf("") }
    var activeChoice by remember { mutableStateOf<SettingsChoiceKind?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var bioStatusMsg by remember { mutableStateOf<String?>(null) }

    fun matches(vararg terms: String): Boolean {
        val q = searchQuery.trim()
        if (q.isEmpty()) return true
        return terms.any { it.contains(q, ignoreCase = true) }
    }

    fun toggleProtectedBiometric(
        currentlyEnabled: Boolean,
        title: String,
        subtitle: String,
        onCommit: (Boolean) -> Unit
    ) {
        bioStatusMsg = null
        if (!biometricAvailable) {
            bioStatusMsg = "No biometric enrolled on this device."
            return
        }
        if (currentlyEnabled) {
            if (activity == null) {
                bioStatusMsg = "Unable to open biometric prompt."
                return
            }
            BiometricHelper.promptBiometric(
                activity = activity,
                title = title,
                subtitle = subtitle,
                negativeButtonText = "Cancel",
                onSuccess = { onCommit(false) },
                onCancelOrError = { err -> if (err != null) bioStatusMsg = err }
            )
        } else {
            onCommit(true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.inkPrimary
                    )
                }
            }
            Text(
                text = "Settings",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = palette.inkPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (onBack == null) 10.dp else 2.dp)
            )
            TextButton(
                onClick = { showResetDialog = true },
                modifier = Modifier.testTag("settings_reset_button")
            ) {
                Text(
                    text = "Reset",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = accentColor
                )
            }
        }

        HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.pillBg)
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search settings",
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search settings...",
                                fontFamily = InterFamily,
                                fontSize = 13.5.sp,
                                color = palette.inkSecondary
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            cursorBrush = SolidColor(accentColor),
                            textStyle = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 13.5.sp,
                                color = palette.inkPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!bioStatusMsg.isNullOrBlank()) {
                item {
                    Text(
                        text = bioStatusMsg!!,
                        fontFamily = InterFamily,
                        fontSize = 12.sp,
                        color = palette.danger,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                    )
                }
            }

            val showAppearance = matches("appearance", "theme", "dark", "light", "system", "accent", "color")
            if (showAppearance) {
                item { SettingsSectionHeader("APPEARANCE") }
                if (matches("app theme", "theme", "adaptive", "system", "light", "dark")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Contrast,
                            title = "App theme",
                            subtitle = "Applies to library, Me, Settings & Vault (player stays dark)",
                            value = settings.themeMode.label,
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.THEME },
                            testTag = "setting_theme_mode"
                        )
                    }
                }
                if (matches("accent color", "accent", "color", "orange", "lime", "blue", "cyan", "violet", "rose")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.ColorLens,
                            title = "Accent Color",
                            subtitle = "Choose highlight color across menus, badges & switches",
                            value = settings.accentPreset.label,
                            accentColor = accentColor,
                            swatchColor = settings.accentPreset.color,
                            onClick = { activeChoice = SettingsChoiceKind.ACCENT },
                            testTag = "setting_accent_color"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 62.dp, end = 16.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AccentPreset.entries.forEach { preset ->
                                val selected = preset == settings.accentPreset
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(preset.color)
                                        .border(
                                            width = if (selected) 2.5.dp else 0.dp,
                                            color = if (selected) palette.inkPrimary else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { viewModel.updateAccent(preset) }
                                        .testTag("accent_swatch_${preset.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            val showSecurity = matches("security", "biometric", "fingerprint", "lock", "vault", "privacy")
            if (showSecurity) {
                item {
                    SettingsDivider()
                    SettingsSectionHeader("SECURITY & PRIVACY")
                }
                if (matches("app lock", "biometric app lock", "fingerprint", "lock")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = "Biometric App Lock",
                            subtitle = if (biometricAvailable) "Require fingerprint or face when opening app" else "Set up biometric in device settings first",
                            checked = settings.appLockEnabled,
                            accentColor = accentColor,
                            enabled = biometricAvailable || settings.appLockEnabled,
                            onCheckedChange = { wantOn ->
                                if (wantOn) {
                                    toggleProtectedBiometric(false, "", "") { viewModel.updateAppLockEnabled(true) }
                                } else {
                                    toggleProtectedBiometric(
                                        currentlyEnabled = true,
                                        title = "Disable App Lock",
                                        subtitle = "Confirm biometric to turn off App Lock"
                                    ) { viewModel.updateAppLockEnabled(false) }
                                }
                            },
                            testTag = "setting_app_lock_toggle"
                        )
                    }
                }
                if (matches("vault biometric", "vault", "fingerprint", "biometric")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Lock,
                            title = "Vault biometric unlock",
                            subtitle = "Allow biometric unlock & PIN recovery inside Private Vault",
                            checked = settings.vaultBiometricEnabled,
                            accentColor = accentColor,
                            enabled = biometricAvailable || settings.vaultBiometricEnabled,
                            onCheckedChange = { wantOn ->
                                if (wantOn) {
                                    toggleProtectedBiometric(false, "", "") { viewModel.updateVaultBiometricEnabled(true) }
                                } else {
                                    toggleProtectedBiometric(
                                        currentlyEnabled = true,
                                        title = "Disable Vault Biometric",
                                        subtitle = "Confirm biometric to turn off Vault biometric unlock"
                                    ) { viewModel.updateVaultBiometricEnabled(false) }
                                }
                            },
                            testTag = "setting_vault_bio_toggle"
                        )
                    }
                }
            }

            val showPlayback = matches("playback", "decoder", "aspect", "orientation", "speed", "resume", "auto play", "pitch", "volume boost", "screen on", "auto hide")
            if (showPlayback) {
                item {
                    SettingsDivider()
                    SettingsSectionHeader("PLAYBACK & DECODER")
                }
                if (matches("decoder", "hw", "sw", "hardware", "software")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Memory,
                            title = "Default decoder",
                            subtitle = "Video decoding mode for libmpv playback",
                            value = settings.defaultDecoder.label,
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.DECODER }
                        )
                    }
                }
                if (matches("aspect", "fit", "fill", "crop", "zoom")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.AspectRatio,
                            title = "Default aspect ratio",
                            subtitle = "Initial video scaling when playback starts",
                            value = settings.defaultAspectMode.label,
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.ASPECT }
                        )
                    }
                }
                if (matches("orientation", "rotate", "portrait", "landscape", "sensor")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.ScreenRotation,
                            title = "Player orientation",
                            subtitle = "How the screen rotates when opening a video",
                            value = settings.orientationMode.label,
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.ORIENTATION }
                        )
                    }
                }
                if (matches("speed", "playback speed")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Speed,
                            title = "Default speed",
                            subtitle = "Starting playback speed multiplier",
                            value = "${settings.defaultSpeed}x",
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.SPEED }
                        )
                    }
                }
                if (matches("resume", "continue")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Replay,
                            title = "Resume mode",
                            subtitle = "Continue from last saved playback position",
                            value = settings.resumeMode.label,
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.RESUME }
                        )
                    }
                }
                if (matches("auto hide", "controls", "timer", "hud")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Timer,
                            title = "Auto-hide controls",
                            subtitle = "Timeout before player HUD fades out",
                            value = "${(settings.autoHideControlsMs / 1000L)}s",
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.AUTO_HIDE }
                        )
                    }
                }
                if (matches("pitch", "audio pitch")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Audio pitch correction",
                            subtitle = "Keep voices natural at different playback speeds",
                            checked = settings.audioPitchCorrection,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updatePitchCorrection
                        )
                    }
                }
                if (matches("volume boost", "boost", "loud")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Volume boost (200%)",
                            subtitle = "Allow vertical volume gesture above 100%",
                            checked = settings.volumeBoostEnabled,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateVolumeBoost
                        )
                    }
                }
                if (matches("auto play", "next")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.SkipNext,
                            title = "Auto-play next video",
                            subtitle = "Automatically advance when a video ends",
                            checked = settings.autoPlayNextEnabled,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateAutoPlayNext
                        )
                    }
                }
                if (matches("keep screen on", "awake")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.StayCurrentPortrait,
                            title = "Keep screen on",
                            subtitle = "Prevent screen sleep during video playback",
                            checked = settings.keepScreenOn,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateKeepScreenOn
                        )
                    }
                }
                if (matches("brightness", "remember brightness")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Brightness6,
                            title = "Remember brightness",
                            subtitle = "Save custom gesture brightness between videos",
                            checked = settings.rememberBrightness,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateRememberBrightness
                        )
                    }
                }
            }

            val showGestures = matches("gesture", "seek", "double tap", "brightness", "volume", "pinch", "zoom", "2x", "long press")
            if (showGestures) {
                item {
                    SettingsDivider()
                    SettingsSectionHeader("GESTURES")
                }
                if (matches("double tap seek", "seek seconds")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.FastForward,
                            title = "Double-tap seek interval",
                            subtitle = "Seconds jumped per double-tap on left/right",
                            value = "${settings.doubleTapSeekSeconds}s",
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.DOUBLE_TAP_SEEK }
                        )
                    }
                }
                if (matches("brightness gesture", "brightness")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Brightness6,
                            title = "Brightness swipe (left)",
                            subtitle = "Swipe vertically on left edge to adjust brightness",
                            checked = settings.gestureBrightnessEnabled,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateGestureBrightness
                        )
                    }
                }
                if (matches("volume gesture", "volume")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Volume swipe (right)",
                            subtitle = "Swipe vertically on right edge to adjust volume",
                            checked = settings.gestureVolumeEnabled,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateGestureVolume
                        )
                    }
                }
                if (matches("horizontal seek", "seek")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.TouchApp,
                            title = "Horizontal swipe seek",
                            subtitle = "Drag left/right anywhere to scrub playback",
                            checked = settings.gestureSeekEnabled,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateGestureSeek
                        )
                    }
                }
                if (matches("double tap", "play pause")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.PlayCircleOutline,
                            title = "Double-tap to seek",
                            subtitle = "Double-tap edges to jump backward or forward",
                            checked = settings.gestureDoubleTapEnabled,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateGestureDoubleTap
                        )
                    }
                }
                if (matches("long press", "2x")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.FastForward,
                            title = "Long-press 2× speed",
                            subtitle = "Hold screen for temporary 2× playback speed",
                            checked = settings.gestureLongPress2xEnabled,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateGestureLongPress2x
                        )
                    }
                }
                if (matches("pinch", "zoom")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.ZoomIn,
                            title = "Pinch to zoom",
                            subtitle = "Two-finger pinch to zoom and pan video",
                            checked = settings.gesturePinchZoomEnabled,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateGesturePinchZoom
                        )
                    }
                }
            }

            val showSubtitles = matches("subtitle", "caption", "font", "color", "outline", "shadow", "bold", "opacity", "margin")
            if (showSubtitles) {
                item {
                    SettingsDivider()
                    SettingsSectionHeader("SUBTITLES")
                }
                if (matches("subtitle font", "font", "roboto", "outfit", "jakarta", "system")) {
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Subtitles,
                            title = "Font family",
                            subtitle = "Default font for subtitle overlay",
                            value = settings.subtitleFont.label,
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.SUB_FONT }
                        )
                    }
                }
                if (matches("subtitle color", "color")) {
                    val colorLabel = SubtitleColorPresets.firstOrNull { it.second.equals(settings.subtitleColorHex, true) }?.first ?: "Custom"
                    item {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.ColorLens,
                            title = "Text color",
                            subtitle = "Color of caption text",
                            value = colorLabel,
                            accentColor = accentColor,
                            onClick = { activeChoice = SettingsChoiceKind.SUB_COLOR }
                        )
                    }
                }
                if (matches("subtitle size", "font size")) {
                    item {
                        SettingsSliderRow(
                            title = "Font size",
                            valueLabel = "${settings.subtitleFontSize} sp",
                            value = settings.subtitleFontSize.toFloat(),
                            range = 12f..56f,
                            accentColor = accentColor,
                            onValueChange = { viewModel.updateSubtitleSize(it.roundToInt()) }
                        )
                    }
                }
                if (matches("outline", "stroke")) {
                    item {
                        SettingsSliderRow(
                            title = "Outline thickness",
                            valueLabel = "${String.format("%.1f", settings.subtitleOutlineDp)} dp",
                            value = settings.subtitleOutlineDp,
                            range = 0f..6f,
                            accentColor = accentColor,
                            onValueChange = { viewModel.updateSubtitleOutlineDp((it * 10f).roundToInt() / 10f) }
                        )
                    }
                }
                if (matches("box opacity", "background")) {
                    item {
                        SettingsSliderRow(
                            title = "Background box opacity",
                            valueLabel = "${(settings.subtitleBoxOpacity * 100).roundToInt()}%",
                            value = settings.subtitleBoxOpacity,
                            range = 0f..1f,
                            accentColor = accentColor,
                            onValueChange = { viewModel.updateSubtitleBoxOpacity(it) }
                        )
                    }
                }
                if (matches("bold")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Subtitles,
                            title = "Bold text",
                            subtitle = "Render subtitles in bold weight",
                            checked = settings.subtitleBold,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateSubtitleBold
                        )
                    }
                }
                if (matches("shadow", "drop shadow")) {
                    item {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Subtitles,
                            title = "Drop shadow",
                            subtitle = "Add subtle legibility shadow beneath captions",
                            checked = settings.subtitleDropShadow,
                            accentColor = accentColor,
                            onCheckedChange = viewModel::updateSubtitleDropShadow
                        )
                    }
                }
            }
        }
    }

    activeChoice?.let { kind ->
        val choice = when (kind) {
            SettingsChoiceKind.THEME -> SettingsChoiceData(
                "App theme",
                ThemeMode.entries.map { it.label },
                ThemeMode.entries.indexOf(settings.themeMode)
            ) { idx -> viewModel.updateThemeMode(ThemeMode.entries[idx]) }

            SettingsChoiceKind.ACCENT -> SettingsChoiceData(
                "Accent Color",
                AccentPreset.entries.map { it.label },
                AccentPreset.entries.indexOf(settings.accentPreset)
            ) { idx -> viewModel.updateAccent(AccentPreset.entries[idx]) }

            SettingsChoiceKind.DECODER -> SettingsChoiceData(
                "Default decoder",
                DecoderMode.entries.map { "${it.label} (${it.mpvValue})" },
                DecoderMode.entries.indexOf(settings.defaultDecoder)
            ) { idx -> viewModel.updateDecoder(DecoderMode.entries[idx]) }

            SettingsChoiceKind.ASPECT -> SettingsChoiceData(
                "Default aspect ratio",
                AspectMode.entries.map { it.label },
                AspectMode.entries.indexOf(settings.defaultAspectMode)
            ) { idx -> viewModel.updateAspectMode(AspectMode.entries[idx]) }

            SettingsChoiceKind.ORIENTATION -> SettingsChoiceData(
                "Player orientation",
                VideoOrientationMode.entries.map { it.label },
                VideoOrientationMode.entries.indexOf(settings.orientationMode)
            ) { idx -> viewModel.updateOrientationMode(VideoOrientationMode.entries[idx]) }

            SettingsChoiceKind.SPEED -> {
                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                SettingsChoiceData(
                    "Default playback speed",
                    speeds.map { "${it}x" },
                    speeds.indexOfFirst { it == settings.defaultSpeed }.coerceAtLeast(2)
                ) { idx -> viewModel.updateDefaultSpeed(speeds[idx]) }
            }

            SettingsChoiceKind.DOUBLE_TAP_SEEK -> {
                val secs = listOf(5, 10, 15, 20, 30)
                SettingsChoiceData(
                    "Double-tap seek interval",
                    secs.map { "${it} seconds" },
                    secs.indexOf(settings.doubleTapSeekSeconds).coerceAtLeast(1)
                ) { idx -> viewModel.updateDoubleTapSeek(secs[idx]) }
            }

            SettingsChoiceKind.AUTO_HIDE -> {
                val msList = listOf(2000L, 3500L, 5000L, 7000L)
                SettingsChoiceData(
                    "Auto-hide controls",
                    msList.map { "${it / 1000L} seconds" },
                    msList.indexOf(settings.autoHideControlsMs).coerceAtLeast(1)
                ) { idx -> viewModel.updateAutoHideMs(msList[idx]) }
            }

            SettingsChoiceKind.RESUME -> SettingsChoiceData(
                "Resume mode",
                ResumeMode.entries.map { it.label },
                ResumeMode.entries.indexOf(settings.resumeMode)
            ) { idx -> viewModel.updateResumeMode(ResumeMode.entries[idx]) }

            SettingsChoiceKind.SUB_FONT -> SettingsChoiceData(
                "Subtitle font",
                SubtitleFont.entries.map { it.label },
                SubtitleFont.entries.indexOf(settings.subtitleFont)
            ) { idx -> viewModel.updateSubtitleFont(SubtitleFont.entries[idx]) }

            SettingsChoiceKind.SUB_COLOR -> SettingsChoiceData(
                "Subtitle color",
                SubtitleColorPresets.map { it.first },
                SubtitleColorPresets.indexOfFirst { it.second.equals(settings.subtitleColorHex, true) }.coerceAtLeast(0)
            ) { idx -> viewModel.updateSubtitleColor(SubtitleColorPresets[idx].second) }
        }

        AlertDialog(
            onDismissRequest = { activeChoice = null },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    choice.title,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    choice.options.forEachIndexed { idx, label ->
                        val isSel = idx == choice.selectedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) palette.accentSoft else Color.Transparent)
                                .clickable {
                                    choice.onPick(idx)
                                    activeChoice = null
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .border(
                                        width = 2.dp,
                                        color = if (isSel) accentColor else palette.inkSecondary.copy(alpha = 0.6f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(accentColor)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                fontFamily = InterFamily,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.5.sp,
                                color = if (isSel) accentColor else palette.inkPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeChoice = null }) {
                    Text("Close", fontFamily = InterFamily, color = palette.inkSecondary)
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    "Reset Settings",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
            },
            text = {
                Text(
                    "Reset theme, accent color, playback, gestures, and subtitle preferences to defaults? Your Vault PIN and videos will remain untouched.",
                    fontFamily = InterFamily,
                    fontSize = 13.5.sp,
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetAllUiSettings()
                    showResetDialog = false
                }) {
                    Text("Reset", fontFamily = InterFamily, fontWeight = FontWeight.Bold, color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
                }
            }
        )
    }
}

private data class SettingsChoiceData(
    val title: String,
    val options: List<String>,
    val selectedIndex: Int,
    val onPick: (Int) -> Unit
)

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = NexaTheme.colors.lineSubtle,
        thickness = 0.8.dp,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        fontFamily = InterFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp,
        letterSpacing = 0.7.sp,
        color = NexaTheme.colors.inkSecondary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun SettingsChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    value: String,
    accentColor: Color,
    onClick: () -> Unit,
    swatchColor: Color? = null,
    testTag: String? = null
) {
    val palette = NexaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.pillBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = palette.inkPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = palette.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (swatchColor != null) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = value,
            fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            color = accentColor,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.inkSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    val palette = NexaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.pillBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (enabled) palette.inkPrimary else palette.inkSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = if (enabled) palette.inkPrimary else palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = palette.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        NexaPillSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            accentColor = accentColor,
            enabled = enabled,
            testTag = testTag
        )
    }
}

@Composable
private fun SettingsSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    val palette = NexaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = palette.inkPrimary
            )
            Text(
                text = valueLabel,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = accentColor
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = palette.pillBg
            )
        )
    }
}
