package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.preferences.PlayerSettings
import com.example.data.vault.BiometricHelper
import com.example.data.vault.VaultAuthResult
import com.example.music.ui.MusicPlayerViewModel
import com.example.player.ResumeMode
import com.example.player.SleepTimerAction
import com.example.player.SubtitleFont
import com.example.player.VideoOrientationMode
import com.example.ui.KinoXViewModel
import com.example.ui.screens.player.hasOsPipPermission
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaBackChevronIcon
import com.example.ui.theme.NexaSearchIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.ThemeMode
import com.example.utils.formatLockoutSeconds
import kotlin.math.abs

private enum class SettingsPickerKey {
    DOUBLE_TAP_SEEK,
    RESUME_PLAYBACK,
    DEFAULT_SPEED,
    APP_THEME,
    ACCENT_COLOR,
    SCREEN_ORIENTATION,
    PREFERRED_SUB_LANG,
    SUBTITLE_FONT,
    SUBTITLE_COLOR,
    SUBTITLE_BG_BOX,
    SUBTITLE_ENCODING,
    MAX_VOLUME_LIMIT,
    SLEEP_TIMER_DEFAULT,
    SWIPE_SEEK_SPAN,
    SWIPE_SIDES,
    VOL_BRIGHT_SENSITIVITY,
    PINCH_ZOOM_SENSITIVITY,
    LONG_PRESS_SPEED
}

private enum class SettingsInfoSheet {
    NONE,
    SAF_FOLDERS,
    PRIVACY_POLICY,
    OFFLINE_ENGINE
}

private enum class AppLockPinDialogMode {
    NONE,
    SET_NEW_FOR_ENABLE,
    VERIFY_FOR_DISABLE,
    VERIFY_FOR_CHANGE,
    SET_OR_CHANGE_BACKUP
}

private val SubtitleColorHtmlPresets = listOf(
    "White" to "#FFFFFFFF",
    "Coral" to "#FFFF6B4A",
    "Yellow" to "#FFFFD166",
    "Cyan" to "#FF90E0EF",
    "Silver" to "#FFC7C7CC"
)

private val SubtitleBgBoxPresets = listOf(
    "Off" to 0f,
    "Light" to 0.25f,
    "Medium" to 0.55f,
    "Strong" to 0.85f
)

private val DoubleTapOptions = listOf(5, 10, 15, 30)
private val SpeedOptions = listOf(0.75f to "0.75x", 1.0f to "1.0x (Default)", 1.25f to "1.25x", 1.5f to "1.5x", 2.0f to "2.0x")
private val SubLangOptions = listOf("English", "Urdu", "Hindi", "Arabic", "Spanish", "French", "Off")
private val SubEncodingOptions = listOf("UTF-8", "ISO-8859-1", "Windows-1256")
private val MaxVolumeOptions = listOf(100, 125, 150, 175, 200)
private val SwipeSeekOptions = listOf(60, 120, 180, 300, 600)
private val VolBrightSensOptions = listOf(1.0f to "Normal (1x)", 2.5f to "High (2.5x)", 3.5f to "Ultra (3.5x)")
private val PinchSensOptions = listOf("LOW" to "Low (1x)", "NORMAL" to "Normal (1.6x)", "HIGH" to "High (2.4x)", "ULTRA" to "Ultra (3.5x)")
private val LongPressSpeedOptions = listOf(1.5f to "1.5x", 2.0f to "2.0x", 3.5f to "3.5x")

@Composable
fun SettingsScreen(
    settings: PlayerSettings,
    accentColor: Color,
    viewModel: KinoXViewModel,
    musicViewModel: MusicPlayerViewModel? = null,
    onClearThumbCaches: () -> Unit = {},
    onSuppressNextAutoLock: () -> Unit = {},
    musicOnly: Boolean = false,
    backEnabled: Boolean = true,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricAvailable = remember(context) { BiometricHelper.canUseBiometricWeak(context) }
    val musicState = musicViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val appVersionName = remember(context) {
        runCatching {
            val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pInfo.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
        }.getOrDefault("1.0")
    }

    var searchQuery by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var activePicker by remember { mutableStateOf<SettingsPickerKey?>(null) }
    var activeMusicPicker by remember { mutableStateOf<MusicSettingsPickerKey?>(null) }
    var activeInfoSheet by remember { mutableStateOf(SettingsInfoSheet.NONE) }
    var showResetDialog by remember { mutableStateOf(false) }
    var pendingVaultBioToggle by remember { mutableStateOf<Boolean?>(null) }
    var vaultBioPinInput by remember { mutableStateOf("") }
    var vaultBioPinError by remember { mutableStateOf<String?>(null) }
    var appLockPinDialogMode by remember { mutableStateOf(AppLockPinDialogMode.NONE) }
    var appLockPinInput by remember { mutableStateOf("") }
    var appLockConfirmPinInput by remember { mutableStateOf("") }
    var appLockPinError by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isStatusError by remember { mutableStateOf(false) }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.addSafFolder(treeUri)
            isStatusError = false
            statusMessage = "Custom SAF folder added"
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            isStatusError = true
            statusMessage = "Allow notifications in device Settings for background playback controls."
            Toast.makeText(context, "Notifications disabled · Allow in Settings for background controls", Toast.LENGTH_SHORT).show()
        }
    }

    if (backEnabled) {
        if (activePicker != null) {
            BackHandler { activePicker = null }
        } else if (activeMusicPicker != null) {
            BackHandler { activeMusicPicker = null }
        } else if (activeInfoSheet != SettingsInfoSheet.NONE) {
            BackHandler { activeInfoSheet = SettingsInfoSheet.NONE }
        } else if (onBack != null) {
            BackHandler { onBack() }
        }
    }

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
        statusMessage = null
        isStatusError = false
        if (!biometricAvailable) {
            if (currentlyEnabled) {
                onCommit(false)
            } else {
                statusMessage = "No biometric enrolled on this device."
                isStatusError = true
            }
            return
        }
        if (activity == null) {
            statusMessage = "Unable to open biometric prompt."
            isStatusError = true
            return
        }
        BiometricHelper.promptBiometric(
            activity = activity,
            title = title,
            subtitle = subtitle,
            negativeButtonText = "Cancel",
            onSuccess = { onCommit(!currentlyEnabled) },
            onCancelOrError = { err ->
                if (err != null) {
                    statusMessage = err
                    isStatusError = true
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
    ) {
        // Header + Search matching HTML #view-settings header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.bgPlain)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        NexaBackChevronIcon(
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(if (musicOnly) R.string.music_settings_title else R.string.settings_title),
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = palette.inkPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                )
                if (!musicOnly) {
                    TextButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.testTag("settings_reset_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_reset),
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = accentColor
                        )
                    }
                }
            }

            if (!musicOnly) {
                Spacer(modifier = Modifier.height(6.dp))

                val searchBorderColor by animateColorAsState(
                    targetValue = when {
                        searchFocused || searchQuery.isNotEmpty() -> accentColor.copy(alpha = 0.85f)
                        else -> palette.borderPopover.copy(alpha = 0.72f)
                    },
                    animationSpec = tween(160),
                    label = "settingsSearchBorder"
                )
                val searchBgColor by animateColorAsState(
                    targetValue = if (searchFocused) {
                        if (palette.isDark) palette.surfaceElevated else palette.cardBg
                    } else {
                        palette.pillBg
                    },
                    animationSpec = tween(160),
                    label = "settingsSearchBg"
                )
                val searchIconTint by animateColorAsState(
                    targetValue = if (searchFocused || searchQuery.isNotEmpty()) accentColor else palette.inkSecondary,
                    animationSpec = tween(160),
                    label = "settingsSearchIcon"
                )
                val searchShape = remember { RoundedCornerShape(12.dp) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(searchShape)
                        .background(searchBgColor)
                        .border(
                            width = if (searchFocused || searchQuery.isNotEmpty()) 1.25.dp else 1.dp,
                            color = searchBorderColor,
                            shape = searchShape
                        )
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexaSearchIcon(
                        tint = searchIconTint,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.settings_search_hint),
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Normal,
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
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp,
                                color = palette.inkPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { searchFocused = it.isFocused }
                                .testTag("settings_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceHover),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.settings_clear_search),
                                    tint = palette.inkSilver,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)

        var anySectionMatched = false

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            val currentStatus = statusMessage
            if (!currentStatus.isNullOrBlank()) {
                item {
                    Text(
                        text = currentStatus,
                        fontFamily = InterFamily,
                        fontSize = 12.sp,
                        color = if (isStatusError) palette.danger else accentColor,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }
            }

            if (musicOnly) {
                // Music-only view opened from Music library gear button
                musicSettingsItems(
                    context = context,
                    musicOnly = true,
                    settings = settings,
                    musicState = musicState,
                    accentColor = accentColor,
                    palette = palette,
                    viewModel = viewModel,
                    musicViewModel = musicViewModel,
                    matches = { terms -> matches(*terms) },
                    onOpenPicker = { activeMusicPicker = it },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                runCatching {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        }
                    },
                    onMatched = { anySectionMatched = true }
                )
            } else {
                // 1. DISPLAY & INTERFACE
                val showTheme = matches("display", "interface", "app theme", "theme", "adaptive", "light", "dark")
                val showAccent = matches("display", "interface", "accent", "color", "indigo", "lime", "orange", "blue", "cyan", "violet", "rose")
                val showOrient = matches("display", "interface", "screen orientation", "rotate", "portrait", "landscape", "sensor")
                val showAutoPip = matches("display", "interface", "picture-in-picture", "pip", "auto", "home")
                val showRemaining = matches("display", "interface", "show remaining time", "countdown", "duration")
                if (showTheme || showAccent || showOrient || showAutoPip || showRemaining) {
                    anySectionMatched = true
                    item { SettingsSectionHeader(context.getString(R.string.settings_section_display)) }
                    var hasRow = false
                    if (showTheme) {
                        hasRow = true
                        val themeLabel = when (settings.themeMode) {
                            ThemeMode.ADAPTIVE -> "Adaptive"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        }
                        item {
                            SettingsPickerRow(
                                icon = Icons.Rounded.DisplaySettings,
                                title = "App theme",
                                subtitle = "Switch overall appearance mode",
                                value = themeLabel,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.APP_THEME },
                                testTag = "setting_theme_mode"
                            )
                        }
                    }
                    if (showAccent) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.DisplaySettings,
                                title = "Accent color",
                                subtitle = "Highlight color across menus, player & switches",
                                value = settings.accentPreset.label,
                                accentColor = accentColor,
                                swatchColor = settings.accentPreset.color,
                                onClick = { activePicker = SettingsPickerKey.ACCENT_COLOR },
                                testTag = "setting_accent_color"
                            )
                        }
                    }
                    if (showOrient) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.DisplaySettings,
                                title = "Screen orientation",
                                subtitle = "Default player rotation behavior",
                                value = settings.orientationMode.label,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.SCREEN_ORIENTATION }
                            )
                        }
                    }
                    if (showAutoPip) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.DisplaySettings,
                                title = "Picture-in-Picture",
                                subtitle = "Allow floating PiP window & auto-PiP on Home",
                                checked = settings.pipAutoEnabled,
                                accentColor = accentColor,
                                onCheckedChange = { wantOn ->
                                    viewModel.updatePipAutoEnabled(wantOn)
                                    if (wantOn && !hasOsPipPermission(context)) {
                                        val pipIntent = Intent(
                                            "android.settings.PICTURE_IN_PICTURE_SETTINGS",
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        val fallbackIntent = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        runCatching { context.startActivity(pipIntent) }
                                            .onFailure {
                                                runCatching { context.startActivity(fallbackIntent) }
                                                    .onFailure {
                                                        statusMessage = "Enable Picture-in-Picture in device Settings."
                                                        isStatusError = true
                                                    }
                                            }
                                    }
                                },
                                testTag = "setting_auto_pip_toggle"
                            )
                        }
                    }
                    if (showRemaining) {
                        val needDiv = hasRow
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.DisplaySettings,
                                title = "Show remaining time",
                                subtitle = "Display countdown instead of total duration",
                                checked = settings.showRemainingTime,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateShowRemainingTime,
                                testTag = "setting_remaining_time_toggle"
                            )
                        }
                    }
                }

                // 2. PLAYBACK (Videos)
                val showResume = matches("playback", "resume playback", "start over", "ask")
                val showAutoNext = matches("playback", "auto-play next video", "next", "queue")
                val showBgAudio = matches("playback", "background audio", "minimized")
                val showDefSpeed = matches("playback", "default playback speed", "speed")
                val showPitch = matches("playback", "pitch preservation", "voice")
                val showRememberAspect = matches("playback", "remember aspect ratio", "aspect", "fit", "crop", "fill")
                val showDoubleTap = matches("playback", "double-tap to seek", "jump")
                val showExactSeek = matches("playback", "exact seek", "fast seek", "keyframe", "frame", "scrub")
                if (showResume || showAutoNext || showBgAudio || showDefSpeed || showPitch ||
                    showRememberAspect || showDoubleTap || showExactSeek
                ) {
                    anySectionMatched = true
                    item { SettingsSectionHeader(context.getString(R.string.settings_section_playback)) }
                    var hasRow = false
                    if (showResume) {
                        hasRow = true
                        val resumeLabel = when (settings.resumeMode) {
                            ResumeMode.ASK -> "Ask every time"
                            ResumeMode.ALWAYS -> "Always resume playback"
                            ResumeMode.NEVER -> "Always start over"
                        }
                        item {
                            SettingsPickerRow(
                                icon = Icons.Rounded.PlayCircleOutline,
                                title = "Resume playback",
                                subtitle = "Choose how partially watched videos open",
                                value = resumeLabel,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.RESUME_PLAYBACK }
                            )
                        }
                    }
                    if (showAutoNext) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.PlayCircleOutline,
                                title = "Auto-play next video",
                                subtitle = "Automatically queue the next clip in folder",
                                checked = settings.autoPlayNextEnabled,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateAutoPlayNext,
                                testTag = "setting_auto_play_next_toggle"
                            )
                        }
                    }
                    if (showBgAudio) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.MusicNote,
                                title = context.getString(R.string.settings_video_bg_audio),
                                subtitle = context.getString(R.string.settings_video_bg_audio_sub),
                                checked = settings.backgroundAudio,
                                accentColor = accentColor,
                                onCheckedChange = { wantOn ->
                                    viewModel.updateBackgroundAudio(wantOn)
                                    if (wantOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            runCatching {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                    }
                                },
                                testTag = "setting_background_audio"
                            )
                        }
                    }
                    if (showDefSpeed) {
                        val needDiv = hasRow
                        hasRow = true
                        val speedLabel = SpeedOptions.firstOrNull { abs(it.first - settings.defaultSpeed) < 0.05f }?.second
                            ?: "${settings.defaultSpeed}x"
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.Speed,
                                title = "Default playback speed",
                                subtitle = "Starting speed when opening a video",
                                value = speedLabel,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.DEFAULT_SPEED }
                            )
                        }
                    }
                    if (showPitch) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Speed,
                                title = "Pitch preservation",
                                subtitle = "Keep natural voice tone when changing speed",
                                checked = settings.audioPitchCorrection,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updatePitchCorrection
                            )
                        }
                    }
                    if (showRememberAspect) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.DisplaySettings,
                                title = "Remember aspect ratio",
                                subtitle = "Keep last used Fit/Fill/Crop mode across videos",
                                checked = settings.rememberAspectRatio,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateRememberAspectRatio,
                                testTag = "setting_remember_aspect_ratio_toggle"
                            )
                        }
                    }
                    if (showDoubleTap) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.PlayCircleOutline,
                                title = "Double-tap to seek",
                                subtitle = "Jump duration on left or right double tap",
                                value = "${settings.doubleTapSeekSeconds}s",
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.DOUBLE_TAP_SEEK }
                            )
                        }
                    }
                    if (showExactSeek) {
                        val needDiv = hasRow
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.FastForward,
                                title = "Exact seek",
                                subtitle = "Off uses fast keyframe seek; on seeks to the exact frame",
                                checked = settings.exactSeek,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateExactSeek,
                                testTag = "setting_exact_seek_toggle"
                            )
                        }
                    }
                }

                // 3. AUDIO (Videos)
                val showMaxVol = matches("audio", "maximum volume limit", "boost", "100%", "200%")
                val showLoudness = matches("audio", "loudness normalization", "loudness", "normalize", "dialogue", "equalizer", "volume")
                val showUnplug = matches("audio", "pause when headphones unplug", "unplug", "headphones")
                val showFocus = matches("audio", "pause other audio apps", "focus")
                val showSleep = matches("audio", "sleep timer default", "timer", "expires")
                if (showMaxVol || showLoudness || showUnplug || showFocus || showSleep) {
                    anySectionMatched = true
                    item { SettingsSectionHeader(context.getString(R.string.settings_section_audio_video)) }
                    var hasRow = false
                    if (showMaxVol) {
                        hasRow = true
                        val limitLabel = "${settings.maxVolumeLimit}%"
                        item {
                            SettingsPickerRow(
                                icon = Icons.Rounded.MusicNote,
                                title = "Maximum volume limit",
                                subtitle = "Allow software boost above 100%",
                                value = limitLabel,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.MAX_VOLUME_LIMIT },
                                testTag = "setting_max_volume_limit"
                            )
                        }
                    }
                    if (showLoudness) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.MusicNote,
                                title = "Loudness normalization",
                                subtitle = "Balance quiet dialogue and loud peaks (synced with Equalizer)",
                                checked = settings.loudnessNormalization,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateLoudnessNormalization,
                                testTag = "setting_loudness_normalization_toggle"
                            )
                        }
                    }
                    if (showUnplug) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.MusicNote,
                                title = context.getString(R.string.settings_video_unplug),
                                subtitle = "Prevent sudden speaker playback",
                                checked = settings.pauseOnUnplug,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updatePauseOnUnplug
                            )
                        }
                    }
                    if (showFocus) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.MusicNote,
                                title = context.getString(R.string.settings_video_focus),
                                subtitle = "Request audio focus on playback start",
                                checked = settings.pauseOtherAudioApps,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updatePauseOtherAudioApps,
                                testTag = "setting_pause_other_audio_toggle"
                            )
                        }
                    }
                    if (showSleep) {
                        val needDiv = hasRow
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.MusicNote,
                                title = "Sleep timer default",
                                subtitle = "Action taken when timer expires",
                                value = settings.sleepTimerDefault.label,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.SLEEP_TIMER_DEFAULT }
                            )
                        }
                    }
                }

                // 4. SUBTITLES
                val showSubToggle = matches("subtitles", "show subtitles", "captions", "enable")
                val showAutoSub = matches("subtitles", "auto-load", "srt", "ass")
                val showSubLang = matches("subtitles", "preferred subtitle language", "language", "english", "urdu")
                val showSubFont = matches("subtitles", "subtitle font", "typeface", "roboto", "outfit")
                val showSubColor = matches("subtitles", "subtitle color", "color", "white", "yellow")
                val showSubBox = matches("subtitles", "subtitle background box", "backdrop", "opacity")
                val showSubBold = matches("subtitles", "bold subtitle text", "bold")
                val showSubShadow = matches("subtitles", "subtitle drop shadow", "shadow")
                val showSubEnc = matches("subtitles", "subtitle encoding", "utf-8", "character")
                if (showSubToggle || showAutoSub || showSubLang || showSubFont || showSubColor ||
                    showSubBox || showSubBold || showSubShadow || showSubEnc
                ) {
                    anySectionMatched = true
                    item { SettingsSectionHeader(context.getString(R.string.settings_section_subtitles)) }
                    var hasRow = false
                    if (showSubToggle) {
                        hasRow = true
                        item {
                            SettingsToggleRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Show subtitles",
                                subtitle = "Display video captions during playback",
                                checked = settings.showSubtitlesEnabled,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateShowSubtitles,
                                testTag = "setting_show_subtitles_toggle"
                            )
                        }
                    }
                    if (showAutoSub) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Auto-load subtitles",
                                subtitle = "Automatically attach matching .srt / .ass files",
                                checked = settings.autoLoadSubtitles,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateAutoLoadSubtitles
                            )
                        }
                    }
                    if (showSubLang) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Preferred subtitle language",
                                subtitle = "Default track selected when available",
                                value = settings.preferredSubLang,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.PREFERRED_SUB_LANG }
                            )
                        }
                    }
                    if (showSubFont) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Subtitle font",
                                subtitle = "Typeface used for rendered captions",
                                value = settings.subtitleFont.label,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.SUBTITLE_FONT }
                            )
                        }
                    }
                    if (showSubColor) {
                        val needDiv = hasRow
                        hasRow = true
                        val colorLabel = SubtitleColorHtmlPresets.firstOrNull {
                            it.second.equals(settings.subtitleColorHex, true)
                        }?.first ?: "Custom"
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Subtitle color",
                                subtitle = "Primary caption text color",
                                value = colorLabel,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.SUBTITLE_COLOR }
                            )
                        }
                    }
                    if (showSubBox) {
                        val needDiv = hasRow
                        hasRow = true
                        val bgBoxLabel = SubtitleBgBoxPresets.minByOrNull {
                            abs(it.second - settings.subtitleBoxOpacity)
                        }?.first ?: "Off"
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Subtitle background box",
                                subtitle = "Contrast backdrop behind captions",
                                value = bgBoxLabel,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.SUBTITLE_BG_BOX }
                            )
                        }
                    }
                    if (showSubBold) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Bold subtitle text",
                                subtitle = "Improve legibility on small screens",
                                checked = settings.subtitleBold,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateSubtitleBold
                            )
                        }
                    }
                    if (showSubShadow) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Subtitle drop shadow",
                                subtitle = "Soft shadow for brighter video scenes",
                                checked = settings.subtitleDropShadow,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateSubtitleDropShadow
                            )
                        }
                    }
                    if (showSubEnc) {
                        val needDiv = hasRow
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Subtitle encoding",
                                subtitle = "Character set for external subtitle files",
                                value = settings.subtitleEncoding,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.SUBTITLE_ENCODING }
                            )
                        }
                    }
                }

                // 5. CONTROLS & GESTURES
                val showSwipeSides = matches("controls", "gestures", "swipe sides", "volume swipe side", "brightness swipe side", "edge", "left", "right")
                val showSeekSpan = matches("controls", "gestures", "swipe seek span", "seek")
                val showVolBrightSens = matches("controls", "gestures", "volume & brightness sensitivity", "sensitivity")
                val showRemBright = matches("controls", "gestures", "remember brightness", "brightness")
                val showPinchToggle = matches("controls", "gestures", "pinch to zoom", "zoom")
                val showPinchSens = matches("controls", "gestures", "pinch-to-zoom sensitivity", "zoom", "sensitivity")
                val showLongPressToggle = matches("controls", "gestures", "long-press fast speed enabled", "hold")
                val showLongPressSpeed = matches("controls", "gestures", "long-press fast speed", "speed")
                if (showSwipeSides || showSeekSpan || showVolBrightSens || showRemBright ||
                    showPinchToggle || showPinchSens || showLongPressToggle || showLongPressSpeed
                ) {
                    anySectionMatched = true
                    item { SettingsSectionHeader(context.getString(R.string.settings_section_gestures)) }
                    var hasRow = false
                    if (showSwipeSides) {
                        hasRow = true
                        item {
                            SettingsPickerRow(
                                icon = Icons.Rounded.TouchApp,
                                title = context.getString(R.string.settings_swipe_sides_title),
                                subtitle = context.getString(R.string.settings_swipe_sides_subtitle),
                                value = context.getString(
                                    if (settings.volumeSwipeOnRight) {
                                        R.string.settings_swipe_bright_left_vol_right
                                    } else {
                                        R.string.settings_swipe_vol_left_bright_right
                                    }
                                ),
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.SWIPE_SIDES },
                                testTag = "setting_swipe_sides"
                            )
                        }
                    }
                    if (showSeekSpan) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.TouchApp,
                                title = "Swipe seek span",
                                subtitle = "Total seconds across full screen width swipe",
                                value = "${settings.swipeSeekSpanSeconds}s",
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.SWIPE_SEEK_SPAN }
                            )
                        }
                    }
                    if (showVolBrightSens) {
                        val needDiv = hasRow
                        hasRow = true
                        val vbLabel = VolBrightSensOptions.minByOrNull {
                            abs(it.first - settings.volBrightSensitivity)
                        }?.second ?: "Normal (1x)"
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.TouchApp,
                                title = "Volume & brightness sensitivity",
                                subtitle = "Gesture response speed multiplier",
                                value = vbLabel,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.VOL_BRIGHT_SENSITIVITY }
                            )
                        }
                    }
                    if (showRemBright) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.DisplaySettings,
                                title = "Remember brightness",
                                subtitle = "Keep last player brightness level",
                                checked = settings.rememberBrightness,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateRememberBrightness,
                                testTag = "setting_remember_brightness_toggle"
                            )
                        }
                    }
                    if (showPinchToggle) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.TouchApp,
                                title = "Pinch to zoom",
                                subtitle = "Allow two-finger zoom on video canvas",
                                checked = settings.gesturePinchZoomEnabled,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateGesturePinchZoom
                            )
                        }
                    }
                    if (showPinchSens) {
                        val needDiv = hasRow
                        hasRow = true
                        val pzLabel = when (settings.pinchZoomSensitivity.uppercase()) {
                            "LOW", "SLOW" -> "Low (1x)"
                            "HIGH", "FAST" -> "High (2.4x)"
                            "ULTRA" -> "Ultra (3.5x)"
                            else -> "Normal (1.6x)"
                        }
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.TouchApp,
                                title = "Pinch-to-zoom sensitivity",
                                subtitle = "Scale responsiveness during video zoom",
                                value = pzLabel,
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.PINCH_ZOOM_SENSITIVITY }
                            )
                        }
                    }
                    if (showLongPressToggle) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Speed,
                                title = "Long-press fast speed enabled",
                                subtitle = "Enable hold gesture for speed boost",
                                checked = settings.gestureLongPress2xEnabled,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateGestureLongPress2x
                            )
                        }
                    }
                    if (showLongPressSpeed) {
                        val needDiv = hasRow
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsPickerRow(
                                icon = Icons.Rounded.Speed,
                                title = "Long-press fast speed",
                                subtitle = "Hold on screen to temporarily speed up",
                                value = "${settings.longPressFastSpeed}x",
                                accentColor = accentColor,
                                onClick = { activePicker = SettingsPickerKey.LONG_PRESS_SPEED }
                            )
                        }
                    }
                }

                // 6. MUSIC PLAYER SECTIONS (unified via MusicSettingsSection)
                musicSettingsItems(
                    context = context,
                    musicOnly = false,
                    settings = settings,
                    musicState = musicState,
                    accentColor = accentColor,
                    palette = palette,
                    viewModel = viewModel,
                    musicViewModel = musicViewModel,
                    matches = { terms -> matches(*terms) },
                    onOpenPicker = { activeMusicPicker = it },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                runCatching {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        }
                    },
                    onMatched = { anySectionMatched = true }
                )

                // 7. ME DASHBOARD
                val showMeVideoStorageSetting = matches("me", "dashboard", "stats", "video storage", "storage", "card")
                val showMeWatchTimeSetting = matches("me", "dashboard", "stats", "weekly watch time", "watch time", "chart", "card")
                val showMeMusicTimeSetting = matches("me", "dashboard", "stats", "music listening time", "listening", "music", "card")
                if (showMeVideoStorageSetting || showMeWatchTimeSetting || showMeMusicTimeSetting) {
                    anySectionMatched = true
                    item { SettingsSectionHeader(context.getString(R.string.settings_section_me_dashboard)) }
                    var hasRow = false
                    if (showMeVideoStorageSetting) {
                        hasRow = true
                        item {
                            SettingsToggleRow(
                                icon = Icons.Rounded.Folder,
                                title = "Video Storage card",
                                subtitle = "Show total video space and category breakdown on Me tab",
                                checked = settings.showMeVideoStorage,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateShowMeVideoStorage,
                                testTag = "setting_me_video_storage_toggle"
                            )
                        }
                    }
                    if (showMeWatchTimeSetting) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.PlayCircleOutline,
                                title = "Weekly Watch Time card",
                                subtitle = "Show 7-day video watch activity chart on Me tab",
                                checked = settings.showMeWeeklyWatchTime,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateShowMeWeeklyWatchTime,
                                testTag = "setting_me_weekly_watch_toggle"
                            )
                        }
                    }
                    if (showMeMusicTimeSetting) {
                        val needDiv = hasRow
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.MusicNote,
                                title = "Music Listening Time card",
                                subtitle = "Show 7-day music listening activity chart on Me tab",
                                checked = settings.showMeMusicListeningTime,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateShowMeMusicListeningTime,
                                testTag = "setting_me_music_listening_toggle"
                            )
                        }
                    }
                }

                // 8. STORAGE & FILES
                val showManageSaf = matches("storage", "files", "manage saf folders", "external", "saf")
                val showAddSaf = matches("storage", "files", "add custom folder", "saf", "sd card")
                val showExt = matches("storage", "files", "show file extensions", "mp4", "mkv", "mov")
                val showHiddenFiles = matches("storage", "files", "show hidden files", "dot")
                val showUnhide = matches("storage", "files", "unhide all hidden folders", "restore", "hidden")
                val showClearHist = matches("storage", "files", "clear watch history", "resume", "timestamps")
                val showClearThumbs = matches("storage", "files", "clear thumbnail caches", "preview", "cache")
                if (showManageSaf || showAddSaf || showExt || showHiddenFiles || showUnhide || showClearHist || showClearThumbs) {
                    anySectionMatched = true
                    item { SettingsSectionHeader(context.getString(R.string.settings_section_storage)) }
                    var hasRow = false
                    if (showManageSaf) {
                        hasRow = true
                        item {
                            SettingsActionRow(
                                icon = Icons.Rounded.Folder,
                                title = "Manage SAF folders",
                                subtitle = "View connected external storage folders",
                                actionLabel = "${settings.safFolderUris.size} added",
                                accentColor = accentColor,
                                onClick = { activeInfoSheet = SettingsInfoSheet.SAF_FOLDERS }
                            )
                        }
                    }
                    if (showAddSaf) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Folder,
                                title = "Add custom folder (SAF / SD card)",
                                subtitle = "Pick any folder or external storage directory",
                                actionLabel = "Add",
                                accentColor = accentColor,
                                onClick = {
                                    onSuppressNextAutoLock()
                                    runCatching { safFolderLauncher.launch(null) }
                                        .onFailure {
                                            isStatusError = true
                                            statusMessage = "Folder picker unavailable on this device"
                                        }
                                }
                            )
                        }
                    }
                    if (showExt) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Folder,
                                title = "Show file extensions",
                                subtitle = "Display .mp4, .mkv, .mov in titles",
                                checked = settings.showFileExtensions,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateShowFileExtensions
                            )
                        }
                    }
                    if (showHiddenFiles) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Folder,
                                title = "Show hidden files",
                                subtitle = "Include dot-prefixed folders & files",
                                checked = settings.showHiddenFiles,
                                accentColor = accentColor,
                                onCheckedChange = viewModel::updateShowHiddenFiles
                            )
                        }
                    }
                    if (showUnhide) {
                        val needDiv = hasRow
                        hasRow = true
                        val hiddenTotal = settings.hiddenFolderUris.size + settings.hiddenVideoUris.size
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Folder,
                                title = "Unhide all hidden folders & videos",
                                subtitle = "Restore excluded folders and videos",
                                actionLabel = if (hiddenTotal == 0) "Restore" else "Restore ($hiddenTotal)",
                                accentColor = accentColor,
                                onClick = {
                                    viewModel.unhideAllHiddenItems()
                                    isStatusError = false
                                    statusMessage = if (hiddenTotal == 0) "All hidden folders & videos restored" else "Restored $hiddenTotal hidden item(s)"
                                },
                                testTag = "setting_unhide_all"
                            )
                        }
                    }
                    if (showClearHist) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Info,
                                title = "Clear watch history",
                                subtitle = "Remove all resume timestamps",
                                actionLabel = "Clear",
                                accentColor = accentColor,
                                onClick = {
                                    viewModel.clearWatchHistory()
                                    isStatusError = false
                                    statusMessage = "Watch history cleared"
                                    Toast.makeText(context, "Watch history cleared", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                    if (showClearThumbs) {
                        val needDiv = hasRow
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Folder,
                                title = "Clear thumbnail caches",
                                subtitle = "Free temporary video preview images",
                                actionLabel = "Clear",
                                accentColor = accentColor,
                                onClick = {
                                    onClearThumbCaches()
                                    isStatusError = false
                                    statusMessage = "Thumbnail caches cleared"
                                    Toast.makeText(context, "Thumbnail caches cleared", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }

                // 9. PRIVACY & SECURITY
                val showAppLock = matches("privacy", "security", "app lock", "biometric", "fingerprint", "face", "pin")
                val showAppLockPin = matches("privacy", "security", "app lock", "backup pin", "pin")
                val showVaultBio = matches("privacy", "security", "vault biometric unlock", "vault")
                val showPolicy = matches("privacy", "security", "privacy policy", "offline", "tracking")
                if (showAppLock || (showAppLockPin && (settings.appLockEnabled || settings.hasAppLockPin)) || showVaultBio || showPolicy) {
                    anySectionMatched = true
                    item { SettingsSectionHeader(context.getString(R.string.settings_section_privacy_security)) }
                    var hasRow = false
                    if (showAppLock) {
                        hasRow = true
                        item {
                            SettingsToggleRow(
                                icon = Icons.Rounded.Lock,
                                title = "App lock",
                                subtitle = when {
                                    !settings.appLockEnabled -> "Require biometric or 4-digit PIN on launch"
                                    settings.hasAppLockPin -> "Protected with biometric & 4-digit backup PIN"
                                    else -> "Protected — set a backup PIN for biometric fallback"
                                },
                                checked = settings.appLockEnabled,
                                accentColor = accentColor,
                                onCheckedChange = { wantOn ->
                                    statusMessage = null
                                    isStatusError = false
                                    if (wantOn) {
                                        if (biometricAvailable && activity != null) {
                                            BiometricHelper.promptBiometric(
                                                activity = activity,
                                                title = "Enable App Lock",
                                                subtitle = "Confirm biometric to lock KinoX on launch",
                                                negativeButtonText = "Cancel",
                                                onSuccess = {
                                                    if (settings.hasAppLockPin) {
                                                        viewModel.updateAppLockEnabled(true)
                                                    } else {
                                                        appLockPinInput = ""
                                                        appLockConfirmPinInput = ""
                                                        appLockPinError = null
                                                        appLockPinDialogMode = AppLockPinDialogMode.SET_NEW_FOR_ENABLE
                                                    }
                                                },
                                                onCancelOrError = { err ->
                                                    if (err != null) {
                                                        statusMessage = err
                                                        isStatusError = true
                                                    }
                                                }
                                            )
                                        } else {
                                            appLockPinInput = ""
                                            appLockConfirmPinInput = ""
                                            appLockPinError = null
                                            appLockPinDialogMode = AppLockPinDialogMode.SET_NEW_FOR_ENABLE
                                        }
                                    } else {
                                        if (settings.hasAppLockPin || settings.hasVaultPin) {
                                            appLockPinInput = ""
                                            appLockConfirmPinInput = ""
                                            appLockPinError = null
                                            appLockPinDialogMode = AppLockPinDialogMode.VERIFY_FOR_DISABLE
                                        } else if (biometricAvailable && activity != null) {
                                            BiometricHelper.promptBiometric(
                                                activity = activity,
                                                title = "Disable App Lock",
                                                subtitle = "Confirm biometric to turn off App Lock",
                                                negativeButtonText = "Cancel",
                                                onSuccess = { viewModel.updateAppLockEnabled(false) },
                                                onCancelOrError = { err ->
                                                    if (err != null) {
                                                        statusMessage = err
                                                        isStatusError = true
                                                    }
                                                }
                                            )
                                        } else if (BiometricHelper.canUseDeviceCredential(context) && activity != null) {
                                            BiometricHelper.promptDeviceCredential(
                                                activity = activity,
                                                title = "Disable App Lock",
                                                subtitle = "Confirm device passcode to turn off App Lock",
                                                onSuccess = { viewModel.updateAppLockEnabled(false) },
                                                onCancelOrError = { err ->
                                                    if (err != null) {
                                                        statusMessage = err
                                                        isStatusError = true
                                                    }
                                                }
                                            )
                                        } else {
                                            viewModel.updateAppLockEnabled(false)
                                        }
                                    }
                                },
                                testTag = "setting_app_lock_toggle"
                            )
                        }
                    }
                    if (showAppLockPin && (settings.appLockEnabled || settings.hasAppLockPin)) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Lock,
                                title = if (settings.hasAppLockPin) "Change App Lock backup PIN" else "Set App Lock backup PIN",
                                subtitle = "Keeps App Lock active even if biometrics are removed",
                                actionLabel = if (settings.hasAppLockPin) "Change" else "Set",
                                accentColor = accentColor,
                                onClick = {
                                    statusMessage = null
                                    isStatusError = false
                                    fun openPinSetter() {
                                        appLockPinInput = ""
                                        appLockConfirmPinInput = ""
                                        appLockPinError = null
                                        appLockPinDialogMode = AppLockPinDialogMode.SET_OR_CHANGE_BACKUP
                                    }
                                    if (settings.hasAppLockPin || settings.hasVaultPin) {
                                        appLockPinInput = ""
                                        appLockConfirmPinInput = ""
                                        appLockPinError = null
                                        appLockPinDialogMode = AppLockPinDialogMode.VERIFY_FOR_CHANGE
                                    } else if (biometricAvailable && activity != null) {
                                        BiometricHelper.promptBiometric(
                                            activity = activity,
                                            title = "App Lock Backup PIN",
                                            subtitle = "Verify biometric to manage backup PIN",
                                            negativeButtonText = "Cancel",
                                            onSuccess = { openPinSetter() },
                                            onCancelOrError = { err ->
                                                if (err != null) {
                                                    statusMessage = err
                                                    isStatusError = true
                                                }
                                            }
                                        )
                                    } else {
                                        openPinSetter()
                                    }
                                },
                                testTag = "setting_app_lock_pin"
                            )
                        }
                    }
                    if (showVaultBio) {
                        val needDiv = hasRow
                        hasRow = true
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Lock,
                                title = "Vault biometric unlock",
                                subtitle = if (!settings.hasVaultPin) {
                                    "Set up a Private Vault PIN first"
                                } else {
                                    "Use biometrics to open Private Vault"
                                },
                                checked = settings.vaultBiometricEnabled,
                                accentColor = accentColor,
                                enabled = settings.hasVaultPin && (biometricAvailable || settings.vaultBiometricEnabled),
                                onCheckedChange = { wantOn ->
                                    vaultBioPinInput = ""
                                    vaultBioPinError = null
                                    pendingVaultBioToggle = wantOn
                                },
                                testTag = "setting_vault_bio_toggle"
                            )
                        }
                    }
                    if (showPolicy) {
                        val needDiv = hasRow
                        item {
                            if (needDiv) SettingsItemDivider()
                            SettingsActionRow(
                                icon = Icons.Rounded.Lock,
                                title = "Privacy policy",
                                subtitle = "100% local offline playback, zero tracking",
                                actionLabel = "View",
                                accentColor = accentColor,
                                onClick = { activeInfoSheet = SettingsInfoSheet.PRIVACY_POLICY }
                            )
                        }
                    }
                }

                // 10. ABOUT
                if (matches("about", "offline engine info", "ffmpeg", "decoder", "version")) {
                    anySectionMatched = true
                    item {
                        SettingsSectionHeader(context.getString(R.string.settings_section_about))
                        SettingsActionRow(
                            icon = Icons.Rounded.Info,
                            title = "Offline engine info",
                            subtitle = context.getString(R.string.settings_offline_engine_subtitle, appVersionName),
                            actionLabel = "Info",
                            accentColor = accentColor,
                            onClick = { activeInfoSheet = SettingsInfoSheet.OFFLINE_ENGINE }
                        )
                    }
                }
            }

            if (!anySectionMatched) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.settings_no_results),
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = palette.inkSilver
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_try_keyword),
                            fontFamily = InterFamily,
                            fontSize = 12.sp,
                            color = palette.inkSecondary
                        )
                    }
                }
            }
        }
    }

    // #settings-picker-sheet
    activePicker?.let { key ->
        val pickerModel = buildPickerModel(key, settings, viewModel, context)
        SettingsPickerBottomSheet(
            model = pickerModel,
            accentColor = accentColor,
            onDismiss = { activePicker = null }
        )
    }

    activeMusicPicker?.let { key ->
        val pickerModel = buildMusicPickerModel(context, key, settings, musicState, viewModel, musicViewModel)
        SettingsPickerBottomSheet(
            model = pickerModel,
            accentColor = accentColor,
            onDismiss = { activeMusicPicker = null }
        )
    }

    when (activeInfoSheet) {
        SettingsInfoSheet.NONE -> Unit
        SettingsInfoSheet.SAF_FOLDERS -> SafFoldersManageSheet(
            safUris = settings.safFolderUris,
            accentColor = accentColor,
            onAddFolder = {
                onSuppressNextAutoLock()
                runCatching { safFolderLauncher.launch(null) }
                    .onFailure {
                        isStatusError = true
                        statusMessage = "Folder picker unavailable on this device"
                    }
            },
            onRescanFolder = { uri ->
                viewModel.rescanSafFolder(uri)
                isStatusError = false
                statusMessage = "Rescanning SAF folder..."
            },
            onRemoveFolder = { uri ->
                viewModel.removeSafFolder(uri)
                isStatusError = false
                statusMessage = "SAF folder removed"
            },
            onDismiss = { activeInfoSheet = SettingsInfoSheet.NONE }
        )
        SettingsInfoSheet.PRIVACY_POLICY -> SettingsInfoBottomSheet(
            title = "Privacy Policy",
            bullets = listOf(
                "100% Local Offline Playback" to "KinoX processes all media files, playlists, watch history, and subtitles strictly on your device.",
                "Zero Analytics or Telemetry" to "No usage events, viewing history, or file names ever leave your device.",
                "AES Encrypted Private Vault" to "Vault videos and thumbnails are encrypted locally in app-private storage with Android Keystore protection."
            ),
            accentColor = accentColor,
            onDismiss = { activeInfoSheet = SettingsInfoSheet.NONE }
        )
        SettingsInfoSheet.OFFLINE_ENGINE -> SettingsInfoBottomSheet(
            title = "Offline Engine Info",
            bullets = listOf(
                "Playback Core" to "libmpv · FFmpeg HW+ hardware & multi-threaded software fallback",
                "Video Output" to "OpenGL ES GPU surface pipeline with 10-bit / HDR tone-mapping support",
                "Audio & Subtitles" to "AudioTrack / OpenSL ES low-latency output, 10-band EQ, external .srt / .ass / .vtt captions"
            ),
            accentColor = accentColor,
            onDismiss = { activeInfoSheet = SettingsInfoSheet.NONE }
        )
    }

    if (showResetDialog) {
        SettingsConfirmDialog(
            title = stringResource(R.string.settings_reset_dialog_title),
            body = stringResource(R.string.settings_reset_dialog_body),
            confirmLabel = stringResource(R.string.settings_reset),
            accentColor = accentColor,
            isDestructive = false,
            onConfirm = {
                viewModel.resetAllUiSettings()
                musicViewModel?.setIgnoreAudioFocus(false)
                musicViewModel?.setCrossfadeSeconds(0)
                isStatusError = false
                statusMessage = context.getString(R.string.settings_reset_done)
            },
            onDismiss = { showResetDialog = false }
        )
    }

    pendingVaultBioToggle?.let { wantOn ->
        AlertDialog(
            onDismissRequest = { pendingVaultBioToggle = null },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = if (wantOn) "Enable Vault Biometric" else "Disable Vault Biometric",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your 4-digit Private Vault PIN to continue.",
                        fontFamily = InterFamily,
                        fontSize = 13.sp,
                        color = palette.inkSecondary
                    )
                    OutlinedTextField(
                        value = vaultBioPinInput,
                        onValueChange = {
                            if (it.length <= 4 && it.all(Char::isDigit)) {
                                vaultBioPinInput = it
                                vaultBioPinError = null
                            }
                        },
                        label = { Text("Vault PIN", fontFamily = InterFamily) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = palette.borderPopover,
                            focusedTextColor = palette.inkPrimary,
                            unfocusedTextColor = palette.inkPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val currentVaultBioPinError = vaultBioPinError
                    if (!currentVaultBioPinError.isNullOrBlank()) {
                        Text(
                            text = currentVaultBioPinError,
                            fontFamily = InterFamily,
                            fontSize = 12.sp,
                            color = palette.danger
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (vaultBioPinInput.length != 4) {
                        vaultBioPinError = "Enter your 4-digit Vault PIN."
                    } else {
                        val pin = vaultBioPinInput
                        viewModel.verifyVaultPin(pin) { result ->
                            when (result) {
                                is VaultAuthResult.Success -> {
                                    pendingVaultBioToggle = null
                                    if (wantOn) {
                                        toggleProtectedBiometric(
                                            currentlyEnabled = false,
                                            title = "Enable Vault Biometric",
                                            subtitle = "Confirm biometric to turn on Vault biometric unlock"
                                        ) { viewModel.updateVaultBiometricEnabled(true) }
                                    } else {
                                        toggleProtectedBiometric(
                                            currentlyEnabled = true,
                                            title = "Disable Vault Biometric",
                                            subtitle = "Confirm biometric to turn off Vault biometric unlock"
                                        ) { viewModel.updateVaultBiometricEnabled(false) }
                                    }
                                }
                                is VaultAuthResult.LockedOut -> {
                                    vaultBioPinError = "Too many attempts. Try again in ${formatLockoutSeconds(result.remainingSeconds)}."
                                }
                                is VaultAuthResult.InvalidPin -> {
                                    vaultBioPinError = "Incorrect PIN (${result.attemptsRemaining} attempts left)."
                                }
                                is VaultAuthResult.KeystoreError -> {
                                    vaultBioPinError = "Unable to verify Vault PIN."
                                }
                            }
                        }
                    }
                }) {
                    Text("Verify", fontFamily = InterFamily, fontWeight = FontWeight.Bold, color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingVaultBioToggle = null }) {
                    Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
                }
            }
        )
    }

    if (appLockPinDialogMode != AppLockPinDialogMode.NONE) {
        val isVerifyStep = appLockPinDialogMode == AppLockPinDialogMode.VERIFY_FOR_DISABLE ||
            appLockPinDialogMode == AppLockPinDialogMode.VERIFY_FOR_CHANGE
        val isEnableFlow = appLockPinDialogMode == AppLockPinDialogMode.SET_NEW_FOR_ENABLE
        AlertDialog(
            onDismissRequest = { appLockPinDialogMode = AppLockPinDialogMode.NONE },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = when (appLockPinDialogMode) {
                        AppLockPinDialogMode.VERIFY_FOR_DISABLE -> "Disable App Lock"
                        AppLockPinDialogMode.VERIFY_FOR_CHANGE -> "Verify Current PIN"
                        AppLockPinDialogMode.SET_NEW_FOR_ENABLE -> "Set App Lock Backup PIN"
                        AppLockPinDialogMode.SET_OR_CHANGE_BACKUP ->
                            if (settings.hasAppLockPin) "Change App Lock Backup PIN" else "Set App Lock Backup PIN"
                        AppLockPinDialogMode.NONE -> ""
                    },
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when (appLockPinDialogMode) {
                            AppLockPinDialogMode.VERIFY_FOR_DISABLE -> "Enter your 4-digit App Lock PIN to turn off App Lock."
                            AppLockPinDialogMode.VERIFY_FOR_CHANGE -> "Enter your current 4-digit App Lock PIN (or Vault PIN) to continue."
                            else -> "Choose a 4-digit backup PIN so App Lock stays protected even if device biometrics are removed."
                        },
                        fontFamily = InterFamily,
                        fontSize = 13.sp,
                        color = palette.inkSecondary
                    )
                    OutlinedTextField(
                        value = appLockPinInput,
                        onValueChange = {
                            if (it.length <= 4 && it.all(Char::isDigit)) {
                                appLockPinInput = it
                                appLockPinError = null
                            }
                        },
                        label = {
                            Text(
                                if (isVerifyStep) "Current 4-digit PIN" else "4-digit PIN",
                                fontFamily = InterFamily
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = palette.borderPopover,
                            focusedTextColor = palette.inkPrimary,
                            unfocusedTextColor = palette.inkPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_app_lock_pin_input")
                    )
                    if (!isVerifyStep) {
                        OutlinedTextField(
                            value = appLockConfirmPinInput,
                            onValueChange = {
                                if (it.length <= 4 && it.all(Char::isDigit)) {
                                    appLockConfirmPinInput = it
                                    appLockPinError = null
                                }
                            },
                            label = { Text("Confirm 4-digit PIN", fontFamily = InterFamily) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = palette.borderPopover,
                                focusedTextColor = palette.inkPrimary,
                                unfocusedTextColor = palette.inkPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_app_lock_pin_confirm_input")
                        )
                    }
                    val currentAppLockPinError = appLockPinError
                    if (!currentAppLockPinError.isNullOrBlank()) {
                        Text(
                            text = currentAppLockPinError,
                            fontFamily = InterFamily,
                            fontSize = 12.sp,
                            color = palette.danger
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isVerifyStep) {
                            if (appLockPinInput.length != 4) {
                                appLockPinError = "Enter your 4-digit App Lock PIN."
                            } else {
                                val modeSnapshot = appLockPinDialogMode
                                viewModel.verifyAppLockPin(appLockPinInput) { res ->
                                    when (res) {
                                        is VaultAuthResult.Success -> {
                                            if (modeSnapshot == AppLockPinDialogMode.VERIFY_FOR_CHANGE) {
                                                appLockPinInput = ""
                                                appLockConfirmPinInput = ""
                                                appLockPinError = null
                                                appLockPinDialogMode = AppLockPinDialogMode.SET_OR_CHANGE_BACKUP
                                            } else {
                                                appLockPinDialogMode = AppLockPinDialogMode.NONE
                                                viewModel.updateAppLockEnabled(false)
                                                isStatusError = false
                                                statusMessage = "App Lock disabled"
                                            }
                                        }
                                        is VaultAuthResult.LockedOut -> {
                                            appLockPinError = "Too many attempts. Try again in ${formatLockoutSeconds(res.remainingSeconds)}."
                                        }
                                        is VaultAuthResult.InvalidPin -> {
                                            appLockPinError = "Incorrect PIN (${res.attemptsRemaining} attempts left)."
                                        }
                                        is VaultAuthResult.KeystoreError -> {
                                            appLockPinError = "Unable to verify PIN."
                                        }
                                    }
                                }
                            }
                        } else {
                            if (appLockPinInput.length != 4) {
                                appLockPinError = "Enter a 4-digit PIN."
                            } else if (appLockPinInput != appLockConfirmPinInput) {
                                appLockPinError = "PINs do not match."
                            } else {
                                val pin = appLockPinInput
                                viewModel.setAppLockPin(pin) { ok ->
                                    if (ok) {
                                        appLockPinDialogMode = AppLockPinDialogMode.NONE
                                        if (isEnableFlow) {
                                            viewModel.updateAppLockEnabled(true)
                                        }
                                        isStatusError = false
                                        statusMessage = if (isEnableFlow) "App Lock enabled with backup PIN" else "App Lock backup PIN saved"
                                    } else {
                                        appLockPinError = "Unable to save App Lock PIN."
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_app_lock_pin_confirm_button")
                ) {
                    Text(
                        text = when (appLockPinDialogMode) {
                            AppLockPinDialogMode.VERIFY_FOR_DISABLE -> "Verify & Disable"
                            AppLockPinDialogMode.VERIFY_FOR_CHANGE -> "Verify"
                            else -> "Save PIN"
                        },
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { appLockPinDialogMode = AppLockPinDialogMode.NONE }) {
                    Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
                }
            }
        )
    }
}

private fun buildPickerModel(
    key: SettingsPickerKey,
    settings: PlayerSettings,
    viewModel: KinoXViewModel,
    context: android.content.Context
): SettingsPickerModel = when (key) {
    SettingsPickerKey.DOUBLE_TAP_SEEK -> SettingsPickerModel(
        title = "Double-tap to seek",
        options = DoubleTapOptions.map { "${it}s" },
        selectedIndex = DoubleTapOptions.indexOf(settings.doubleTapSeekSeconds).coerceAtLeast(1)
    ) { idx -> viewModel.updateDoubleTapSeek(DoubleTapOptions[idx]) }

    SettingsPickerKey.RESUME_PLAYBACK -> {
        val modes = listOf(ResumeMode.ASK, ResumeMode.ALWAYS, ResumeMode.NEVER)
        SettingsPickerModel(
            title = "Resume playback",
            options = listOf("Ask every time", "Always resume playback", "Always start over"),
            selectedIndex = modes.indexOf(settings.resumeMode).coerceAtLeast(0)
        ) { idx -> viewModel.updateResumeMode(modes[idx]) }
    }

    SettingsPickerKey.DEFAULT_SPEED -> SettingsPickerModel(
        title = "Default playback speed",
        options = SpeedOptions.map { it.second },
        selectedIndex = SpeedOptions.indexOfFirst { abs(it.first - settings.defaultSpeed) < 0.05f }.coerceAtLeast(1)
    ) { idx -> viewModel.updateDefaultSpeed(SpeedOptions[idx].first) }

    SettingsPickerKey.APP_THEME -> {
        val modes = listOf(ThemeMode.ADAPTIVE, ThemeMode.LIGHT, ThemeMode.DARK)
        SettingsPickerModel(
            title = "App theme",
            options = listOf("Adaptive", "Light", "Dark"),
            selectedIndex = modes.indexOf(settings.themeMode).coerceAtLeast(0)
        ) { idx -> viewModel.updateThemeMode(modes[idx]) }
    }

    SettingsPickerKey.ACCENT_COLOR -> SettingsPickerModel(
        title = "Accent color",
        options = AccentPreset.entries.map { it.label },
        selectedIndex = AccentPreset.entries.indexOf(settings.accentPreset).coerceAtLeast(0),
        optionColors = AccentPreset.entries.map { it.color }
    ) { idx -> viewModel.updateAccent(AccentPreset.entries[idx]) }

    SettingsPickerKey.SCREEN_ORIENTATION -> SettingsPickerModel(
        title = "Screen orientation",
        options = VideoOrientationMode.entries.map { it.label },
        selectedIndex = VideoOrientationMode.entries.indexOf(settings.orientationMode).coerceAtLeast(0)
    ) { idx -> viewModel.updateOrientationMode(VideoOrientationMode.entries[idx]) }

    SettingsPickerKey.PREFERRED_SUB_LANG -> SettingsPickerModel(
        title = "Preferred subtitle language",
        options = SubLangOptions,
        selectedIndex = SubLangOptions.indexOfFirst { it.equals(settings.preferredSubLang, true) }.coerceAtLeast(0)
    ) { idx -> viewModel.updatePreferredSubLang(SubLangOptions[idx]) }

    SettingsPickerKey.SUBTITLE_FONT -> SettingsPickerModel(
        title = "Subtitle font",
        options = SubtitleFont.entries.map { it.label },
        selectedIndex = SubtitleFont.entries.indexOf(settings.subtitleFont).coerceAtLeast(0)
    ) { idx -> viewModel.updateSubtitleFont(SubtitleFont.entries[idx]) }

    SettingsPickerKey.SUBTITLE_COLOR -> SettingsPickerModel(
        title = "Subtitle color",
        options = SubtitleColorHtmlPresets.map { it.first },
        selectedIndex = SubtitleColorHtmlPresets.indexOfFirst {
            it.second.equals(settings.subtitleColorHex, true)
        }.coerceAtLeast(0)
    ) { idx -> viewModel.updateSubtitleColor(SubtitleColorHtmlPresets[idx].second) }

    SettingsPickerKey.SUBTITLE_BG_BOX -> {
        val currentIdx = SubtitleBgBoxPresets.indices.minByOrNull {
            abs(SubtitleBgBoxPresets[it].second - settings.subtitleBoxOpacity)
        } ?: 0
        SettingsPickerModel(
            title = "Subtitle background box",
            options = SubtitleBgBoxPresets.map { it.first },
            selectedIndex = currentIdx
        ) { idx -> viewModel.updateSubtitleBoxOpacity(SubtitleBgBoxPresets[idx].second) }
    }

    SettingsPickerKey.SUBTITLE_ENCODING -> SettingsPickerModel(
        title = "Subtitle encoding",
        options = SubEncodingOptions,
        selectedIndex = SubEncodingOptions.indexOfFirst { it.equals(settings.subtitleEncoding, true) }.coerceAtLeast(0)
    ) { idx -> viewModel.updateSubtitleEncoding(SubEncodingOptions[idx]) }

    SettingsPickerKey.MAX_VOLUME_LIMIT -> {
        val currentVal = settings.maxVolumeLimit
        SettingsPickerModel(
            title = "Maximum volume limit",
            options = MaxVolumeOptions.map { "$it%" },
            selectedIndex = MaxVolumeOptions.indexOf(currentVal).coerceAtLeast(0)
        ) { idx -> viewModel.updateMaxVolumeLimit(MaxVolumeOptions[idx]) }
    }

    SettingsPickerKey.SLEEP_TIMER_DEFAULT -> SettingsPickerModel(
        title = "Sleep timer default",
        options = SleepTimerAction.entries.map { it.label },
        selectedIndex = SleepTimerAction.entries.indexOf(settings.sleepTimerDefault).coerceAtLeast(0)
    ) { idx -> viewModel.updateSleepTimerDefault(SleepTimerAction.entries[idx]) }

    SettingsPickerKey.SWIPE_SEEK_SPAN -> SettingsPickerModel(
        title = "Swipe seek span",
        options = SwipeSeekOptions.map { "${it}s" },
        selectedIndex = SwipeSeekOptions.indexOf(settings.swipeSeekSpanSeconds).coerceAtLeast(1)
    ) { idx -> viewModel.updateSwipeSeekSpanSeconds(SwipeSeekOptions[idx]) }

    SettingsPickerKey.SWIPE_SIDES -> SettingsPickerModel(
        title = context.getString(R.string.settings_swipe_sides_title),
        options = listOf(
            context.getString(R.string.settings_swipe_bright_left_vol_right),
            context.getString(R.string.settings_swipe_vol_left_bright_right)
        ),
        selectedIndex = if (settings.volumeSwipeOnRight) 0 else 1
    ) { idx -> viewModel.updateVolumeSwipeOnRight(idx == 0) }

    SettingsPickerKey.VOL_BRIGHT_SENSITIVITY -> {
        val currentIdx = VolBrightSensOptions.indices.minByOrNull {
            abs(VolBrightSensOptions[it].first - settings.volBrightSensitivity)
        } ?: 0
        SettingsPickerModel(
            title = "Volume & brightness sensitivity",
            options = VolBrightSensOptions.map { it.second },
            selectedIndex = currentIdx
        ) { idx -> viewModel.updateVolBrightSensitivity(VolBrightSensOptions[idx].first) }
    }

    SettingsPickerKey.PINCH_ZOOM_SENSITIVITY -> {
        val normalized = when (settings.pinchZoomSensitivity.uppercase()) {
            "SLOW" -> "LOW"
            "FAST" -> "HIGH"
            else -> settings.pinchZoomSensitivity.uppercase()
        }
        val currentIdx = PinchSensOptions.indexOfFirst { it.first == normalized }.coerceAtLeast(1)
        SettingsPickerModel(
            title = "Pinch-to-zoom sensitivity",
            options = PinchSensOptions.map { it.second },
            selectedIndex = currentIdx
        ) { idx -> viewModel.updatePinchZoomSensitivity(PinchSensOptions[idx].first) }
    }

    SettingsPickerKey.LONG_PRESS_SPEED -> SettingsPickerModel(
        title = "Long-press fast speed",
        options = LongPressSpeedOptions.map { it.second },
        selectedIndex = LongPressSpeedOptions.indices.minByOrNull {
            abs(LongPressSpeedOptions[it].first - settings.longPressFastSpeed)
        } ?: 1
    ) { idx -> viewModel.updateLongPressFastSpeed(LongPressSpeedOptions[idx].first) }
}
