package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.FolderViewSize
import com.example.player.PlayerHudLayout
import com.example.player.ResumeMode
import com.example.player.SleepTimerAction
import com.example.player.SortOrder
import com.example.player.SubtitleFont
import com.example.player.VideoOrientationMode
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kinox_prefs")

data class VaultLockoutState(
    val failedAttempts: Int = 0,
    val recoveryFailedAttempts: Int = 0,
    val lockoutUntilWallMs: Long = 0L,
    val lockoutUntilElapsedMs: Long = 0L,
    val lockoutLevel: Int = 0
)

data class PlayerSettings(
    val themeMode: ThemeMode = ThemeMode.ADAPTIVE,
    val accentPreset: AccentPreset = AccentPreset.INDIGO,
    val appLockEnabled: Boolean = false,
    val hasAppLockPin: Boolean = false,
    val vaultBiometricEnabled: Boolean = false,
    val hasRecoverySecret: Boolean = false,
    val pipAutoEnabled: Boolean = false,
    val pipPermissionPromptHandled: Boolean = false,
    val vaultSortOrder: SortOrder = SortOrder.DATE_DESC,
    val homeShowAllVideos: Boolean = false,
    val detailedVideoBadges: Boolean = false,
    val showRemainingTime: Boolean = true,
    val backgroundAudio: Boolean = false,
    val pauseOnUnplug: Boolean = true,
    val sleepTimerDefault: SleepTimerAction = SleepTimerAction.PAUSE,
    val showSubtitlesEnabled: Boolean = true,
    val autoLoadSubtitles: Boolean = true,
    val preferredSubLang: String = "English",
    val subtitleEncoding: String = "UTF-8",
    val defaultDecoder: DecoderMode = DecoderMode.HW,
    val defaultAspectMode: AspectMode = AspectMode.FIT,
    val rememberAspectRatio: Boolean = false,
    val orientationMode: VideoOrientationMode = VideoOrientationMode.VIDEO_AUTO,
    val defaultSpeed: Float = 1.0f,
    val doubleTapSeekSeconds: Int = 10,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureSeekEnabled: Boolean = true,
    val gestureDoubleTapEnabled: Boolean = true,
    val gestureLongPress2xEnabled: Boolean = true,
    val gesturePinchZoomEnabled: Boolean = true,
    val volumeSwipeOnRight: Boolean = true,
    val volBrightSensitivity: Float = 1.0f,
    val swipeSeekSpanSeconds: Int = 120,
    val pinchZoomSensitivity: String = "NORMAL",
    val longPressFastSpeed: Float = 2.0f,
    val maxVolumeLimit: Int = 100, // 100, 125, 150, 175, 200
    val pauseOtherAudioApps: Boolean = true,
    val autoHideControlsMs: Long = 4000L,
    val resumeMode: ResumeMode = ResumeMode.ALWAYS,
    val autoPlayNextEnabled: Boolean = true,
    val subtitleFontSize: Int = 20,
    val subtitlePosition: Int = 95,
    val subtitleFont: SubtitleFont = SubtitleFont.ROBOTO,
    val subtitleColorHex: String = "#FFFFFFFF",
    val subtitleBold: Boolean = true,
    val subtitleDropShadow: Boolean = true,
    val subtitleBoxOpacity: Float = 0f,
    val subtitleOutlineDp: Float = 0f,
    val subtitleBottomMarginDp: Int = 24,
    val subtitleHudLiftGapDp: Int = 10,
    val subtitleOffsetXFrac: Float = 0.5f,
    val subtitleOffsetYFrac: Float = -1f,
    val keepScreenOn: Boolean = true,
    val rememberBrightness: Boolean = true,
    val savedBrightness: Float = -1f,
    val folderViewSize: FolderViewSize = FolderViewSize.LIST,
    val sortOrder: SortOrder = SortOrder.NAME_ASC,
    val audioPitchCorrection: Boolean = true,
    val showFileExtensions: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val safFolderUris: Set<String> = emptySet(),
    val hiddenVideoUris: Set<String> = emptySet(),
    val hasVaultPin: Boolean = false,
    val hasDecoyPin: Boolean = false,
    val hiddenFolderUris: Set<String> = emptySet(),
    val renamedTitles: Map<String, String> = emptyMap(),
    val dailyWatchMinutes: Map<String, Int> = emptyMap(),
    val hudLayout: PlayerHudLayout = PlayerHudLayout.DEFAULT,
    val eqEnabled: Boolean = false,
    val eqPreampDb: Float = 0f,
    val eqBandsDb: List<Float> = List(10) { 0f },
    val loudnessNormalization: Boolean = true,
    val nightMode: Boolean = false,
    val deinterlaceMode: String = "no",
    val softwareFallback: Boolean = true,
    val fastLavcDecode: Boolean = true,
    val exactSeek: Boolean = false,
    val storagePermissionRequestedOnce: Boolean = false,
    val picBrightness: Int = 0,
    val picContrast: Int = 0,
    val picSaturation: Int = 0,
    val picGamma: Int = 0,
    val picSharpness: Int = 0,
    val showMusicTab: Boolean = true,
    val musicSpeedChangerEnabled: Boolean = false,
    val musicPlayOverOtherMedia: Boolean = false,
    val musicCrossfadeSeconds: Int = 0,
    val showMeVideoStorage: Boolean = true,
    val showMeWeeklyWatchTime: Boolean = true,
    val showMeMusicListeningTime: Boolean = false
) {
    /** Single source of truth derived from [maxVolumeLimit]. */
    val volumeBoostEnabled: Boolean get() = maxVolumeLimit > 100
}

class PlayerPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode_v2")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset_v2")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val VAULT_BIO_ENABLED = booleanPreferencesKey("vault_bio_enabled")
        val VAULT_SORT_ORDER = stringPreferencesKey("vault_sort_order")
        val DETAILED_VIDEO_BADGES = booleanPreferencesKey("detailed_video_badges")
        val SHOW_REMAINING_TIME = booleanPreferencesKey("show_remaining_time")
        val BACKGROUND_AUDIO = booleanPreferencesKey("background_audio")
        val PAUSE_ON_UNPLUG = booleanPreferencesKey("pause_on_unplug")
        val SLEEP_TIMER_DEFAULT = stringPreferencesKey("sleep_timer_default")
        val SHOW_SUBTITLES = booleanPreferencesKey("show_subtitles")
        val AUTO_LOAD_SUBTITLES = booleanPreferencesKey("auto_load_subtitles")
        val PREFERRED_SUB_LANG = stringPreferencesKey("preferred_sub_lang")
        val SUBTITLE_ENCODING = stringPreferencesKey("subtitle_encoding")
        val DEFAULT_DECODER = stringPreferencesKey("default_decoder")
        val DEFAULT_ASPECT = stringPreferencesKey("default_aspect")
        val REMEMBER_ASPECT_RATIO = booleanPreferencesKey("remember_aspect_ratio")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val DOUBLE_TAP_SEEK_SEC = intPreferencesKey("double_tap_seek_sec")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val GESTURE_SEEK = booleanPreferencesKey("gesture_seek")
        val GESTURE_DOUBLE_TAP = booleanPreferencesKey("gesture_double_tap")
        val GESTURE_LONG_PRESS_2X = booleanPreferencesKey("gesture_long_press_2x")
        val GESTURE_PINCH_ZOOM = booleanPreferencesKey("gesture_pinch_zoom")
        val VOLUME_SWIPE_ON_RIGHT = booleanPreferencesKey("volume_swipe_on_right")
        val VOL_BRIGHT_SENSITIVITY = floatPreferencesKey("vol_bright_sensitivity")
        val SWIPE_SEEK_SPAN_SEC = intPreferencesKey("swipe_seek_span_sec")
        val PINCH_ZOOM_SENSITIVITY = stringPreferencesKey("pinch_zoom_sensitivity")
        val LONG_PRESS_FAST_SPEED = floatPreferencesKey("long_press_fast_speed")
        val MAX_VOLUME_LIMIT = intPreferencesKey("max_volume_limit")
        val PAUSE_OTHER_AUDIO = booleanPreferencesKey("pause_other_audio_apps")
        val AUTO_HIDE_MS = longPreferencesKey("auto_hide_ms_v2")
        val RESUME_MODE = stringPreferencesKey("resume_mode")
        val VOLUME_BOOST = booleanPreferencesKey("volume_boost")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val SUB_FONT_SIZE = intPreferencesKey("sub_font_size_sp")
        val SUB_POSITION = intPreferencesKey("sub_position")
        val SUB_FONT = stringPreferencesKey("sub_font")
        val SUB_COLOR = stringPreferencesKey("sub_color")
        val SUB_BOLD = booleanPreferencesKey("sub_bold")
        val SUB_DROP_SHADOW = booleanPreferencesKey("sub_drop_shadow")
        val SUB_BOX_OPACITY = floatPreferencesKey("sub_box_opacity")
        val SUB_OUTLINE_DP = floatPreferencesKey("sub_outline_dp")
        val SUB_BOTTOM_MARGIN_DP = intPreferencesKey("sub_bottom_margin_dp")
        val SUB_HUD_LIFT_GAP_DP = intPreferencesKey("sub_hud_lift_gap_dp")
        val SUB_OFFSET_X_FRAC = floatPreferencesKey("sub_offset_x_frac")
        val SUB_OFFSET_Y_FRAC = floatPreferencesKey("sub_offset_y_frac")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val REMEMBER_BRIGHTNESS = booleanPreferencesKey("remember_brightness")
        val SAVED_BRIGHTNESS = floatPreferencesKey("saved_brightness")
        val HOME_SHOW_ALL_VIDEOS = booleanPreferencesKey("home_show_all_videos")
        val FOLDER_VIEW_SIZE = stringPreferencesKey("folder_view_size_v2")
        val SORT_ORDER = stringPreferencesKey("sort_order_v2")
        val AUDIO_PITCH_CORRECTION = booleanPreferencesKey("audio_pitch_correction")
        val SHOW_FILE_EXTENSIONS = booleanPreferencesKey("show_file_extensions")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val SAF_FOLDER_URIS = stringSetPreferencesKey("saf_folder_uris")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val VAULT_PIN_ITERATIONS = intPreferencesKey("vault_pin_iterations")
        val VAULT_DECOY_PIN_HASH = stringPreferencesKey("vault_decoy_pin_hash")
        val VAULT_DECOY_PIN_SALT = stringPreferencesKey("vault_decoy_pin_salt")
        val VAULT_DECOY_PIN_ITERATIONS = intPreferencesKey("vault_decoy_pin_iterations")
        val VAULT_RECOVERY_HASH = stringPreferencesKey("vault_recovery_hash")
        val VAULT_RECOVERY_SALT = stringPreferencesKey("vault_recovery_salt")
        val VAULT_RECOVERY_ITERATIONS = intPreferencesKey("vault_recovery_iterations")
        val VAULT_WRAPPED_KEY = stringPreferencesKey("vault_wrapped_key")
        val VAULT_KEY_IV = stringPreferencesKey("vault_key_iv")
        val VAULT_FAILED_ATTEMPTS = intPreferencesKey("vault_failed_attempts")
        val VAULT_RECOVERY_FAILED_ATTEMPTS = intPreferencesKey("vault_recovery_failed_attempts")
        val VAULT_LOCKOUT_UNTIL_MS = longPreferencesKey("vault_lockout_until_ms")
        val VAULT_LOCKOUT_UNTIL_ELAPSED_MS = longPreferencesKey("vault_lockout_until_elapsed_ms")
        val VAULT_LOCKOUT_LEVEL = intPreferencesKey("vault_lockout_level")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val APP_LOCK_PIN_SALT = stringPreferencesKey("app_lock_pin_salt")
        val APP_LOCK_PIN_ITERATIONS = intPreferencesKey("app_lock_pin_iterations")
        val APP_LOCK_FAILED_ATTEMPTS = intPreferencesKey("app_lock_failed_attempts")
        val APP_LOCK_LOCKOUT_UNTIL_MS = longPreferencesKey("app_lock_lockout_until_ms")
        val APP_LOCK_LOCKOUT_UNTIL_ELAPSED_MS = longPreferencesKey("app_lock_lockout_until_elapsed_ms")
        val APP_LOCK_LOCKOUT_LEVEL = intPreferencesKey("app_lock_lockout_level")
        val PIP_AUTO_ENABLED = booleanPreferencesKey("pip_auto_enabled")
        val PIP_PERMISSION_PROMPT_HANDLED = booleanPreferencesKey("pip_permission_prompt_handled")
        val HIDDEN_VIDEO_URIS = stringSetPreferencesKey("hidden_video_uris")
        val HIDDEN_FOLDER_URIS = stringSetPreferencesKey("hidden_folder_uris")
        val RENAMED_TITLES_JSON = stringPreferencesKey("renamed_titles_json")
        val WATCH_TIME_JSON = stringPreferencesKey("daily_watch_time_json")
        val WATCH_SECONDS_REMAINDER = intPreferencesKey("watch_seconds_remainder")
        val VIDEO_AUDIO_TRACKS_JSON = stringPreferencesKey("video_audio_tracks_json")
        val VIDEO_SUB_TRACKS_JSON = stringPreferencesKey("video_sub_tracks_json")
        val PLAYER_HUD_LAYOUT_JSON = stringPreferencesKey("player_hud_layout_v5_json")
        val PLAYER_HUD_LAYOUT_JSON_V6 = stringPreferencesKey("player_hud_layout_v6_json")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PREAMP_DB = floatPreferencesKey("eq_preamp_db")
        val EQ_BANDS_JSON = stringPreferencesKey("eq_bands_json")
        val LOUDNESS_NORMALIZATION = booleanPreferencesKey("loudness_normalization")
        val NIGHT_MODE = booleanPreferencesKey("night_mode_enabled")
        val DEINTERLACE_MODE = stringPreferencesKey("deinterlace_mode")
        val SOFTWARE_FALLBACK = booleanPreferencesKey("decoder_software_fallback")
        val FAST_LAVC_DECODE = booleanPreferencesKey("decoder_fast_lavc")
        val EXACT_SEEK = booleanPreferencesKey("exact_seek")
        val STORAGE_PERMISSION_REQUESTED_ONCE = booleanPreferencesKey("storage_permission_requested_once")
        val PIC_BRIGHTNESS = intPreferencesKey("pic_brightness")
        val PIC_CONTRAST = intPreferencesKey("pic_contrast")
        val PIC_SATURATION = intPreferencesKey("pic_saturation")
        val PIC_GAMMA = intPreferencesKey("pic_gamma")
        val PIC_SHARPNESS = intPreferencesKey("pic_sharpness")
        val SHOW_MUSIC_TAB = booleanPreferencesKey("show_music_tab")
        val MUSIC_SPEED_CHANGER_ENABLED = booleanPreferencesKey("music_speed_changer_enabled")
        val MUSIC_PLAY_OVER_OTHER_MEDIA = booleanPreferencesKey("music_play_over_other_media")
        val MUSIC_CROSSFADE_SECONDS = intPreferencesKey("music_crossfade_seconds")
        val SHOW_ME_VIDEO_STORAGE = booleanPreferencesKey("show_me_video_storage")
        val SHOW_ME_WEEKLY_WATCH_TIME = booleanPreferencesKey("show_me_weekly_watch_time")
        val SHOW_ME_MUSIC_LISTENING_TIME = booleanPreferencesKey("show_me_music_listening_time")
    }

    val settingsFlow: Flow<PlayerSettings> = context.dataStore.data
        .catch { e ->
            if (e is CancellationException) throw e
            emit(emptyPreferences())
        }
        .map { prefs ->
        val sizePref = prefs[Keys.FOLDER_VIEW_SIZE]
            ?.let { runCatching { FolderViewSize.valueOf(it) }.getOrNull() }
            ?: FolderViewSize.LIST

        val savedAccent = prefs[Keys.ACCENT_PRESET]
        val accentPreset = savedAccent
            ?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() }
            ?: AccentPreset.INDIGO

        val themeMode = prefs[Keys.THEME_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.ADAPTIVE

        PlayerSettings(
            themeMode = themeMode,
            accentPreset = accentPreset,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            hasAppLockPin = !prefs[Keys.APP_LOCK_PIN_HASH].isNullOrBlank(),
            vaultBiometricEnabled = prefs[Keys.VAULT_BIO_ENABLED] ?: false,
            hasRecoverySecret = !prefs[Keys.VAULT_RECOVERY_HASH].isNullOrBlank(),
            pipAutoEnabled = prefs[Keys.PIP_AUTO_ENABLED] ?: false,
            pipPermissionPromptHandled = prefs[Keys.PIP_PERMISSION_PROMPT_HANDLED] ?: false,
            vaultSortOrder = prefs[Keys.VAULT_SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.DATE_DESC,
            homeShowAllVideos = prefs[Keys.HOME_SHOW_ALL_VIDEOS] ?: false,
            detailedVideoBadges = prefs[Keys.DETAILED_VIDEO_BADGES] ?: false,
            showRemainingTime = prefs[Keys.SHOW_REMAINING_TIME] ?: true,
            backgroundAudio = prefs[Keys.BACKGROUND_AUDIO] ?: false,
            pauseOnUnplug = prefs[Keys.PAUSE_ON_UNPLUG] ?: true,
            sleepTimerDefault = prefs[Keys.SLEEP_TIMER_DEFAULT]?.let {
                runCatching { SleepTimerAction.valueOf(it) }.getOrNull()
            } ?: SleepTimerAction.PAUSE,
            showSubtitlesEnabled = prefs[Keys.SHOW_SUBTITLES] ?: true,
            autoLoadSubtitles = prefs[Keys.AUTO_LOAD_SUBTITLES] ?: true,
            preferredSubLang = prefs[Keys.PREFERRED_SUB_LANG] ?: "English",
            subtitleEncoding = prefs[Keys.SUBTITLE_ENCODING] ?: "UTF-8",
            defaultDecoder = prefs[Keys.DEFAULT_DECODER]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() } ?: DecoderMode.HW,
            defaultAspectMode = prefs[Keys.DEFAULT_ASPECT]?.let { runCatching { AspectMode.valueOf(it) }.getOrNull() } ?: AspectMode.FIT,
            rememberAspectRatio = prefs[Keys.REMEMBER_ASPECT_RATIO] ?: false,
            orientationMode = prefs[Keys.ORIENTATION_MODE]?.let { runCatching { VideoOrientationMode.valueOf(it) }.getOrNull() } ?: VideoOrientationMode.VIDEO_AUTO,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK_SEC] ?: 10,
            gestureBrightnessEnabled = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
            gestureVolumeEnabled = prefs[Keys.GESTURE_VOLUME] ?: true,
            gestureSeekEnabled = prefs[Keys.GESTURE_SEEK] ?: true,
            gestureDoubleTapEnabled = prefs[Keys.GESTURE_DOUBLE_TAP] ?: true,
            gestureLongPress2xEnabled = prefs[Keys.GESTURE_LONG_PRESS_2X] ?: true,
            gesturePinchZoomEnabled = prefs[Keys.GESTURE_PINCH_ZOOM] ?: true,
            volumeSwipeOnRight = prefs[Keys.VOLUME_SWIPE_ON_RIGHT] ?: true,
            volBrightSensitivity = (prefs[Keys.VOL_BRIGHT_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 4.0f),
            swipeSeekSpanSeconds = (prefs[Keys.SWIPE_SEEK_SPAN_SEC] ?: 120).coerceIn(30, 600),
            pinchZoomSensitivity = prefs[Keys.PINCH_ZOOM_SENSITIVITY] ?: "NORMAL",
            longPressFastSpeed = (prefs[Keys.LONG_PRESS_FAST_SPEED] ?: 2.0f).coerceIn(1.25f, 4.0f),
            maxVolumeLimit = (prefs[Keys.MAX_VOLUME_LIMIT]
                ?: if (prefs[Keys.VOLUME_BOOST] == true) 200 else 100).coerceIn(100, 200),
            pauseOtherAudioApps = prefs[Keys.PAUSE_OTHER_AUDIO] ?: true,
            autoHideControlsMs = prefs[Keys.AUTO_HIDE_MS] ?: 4000L,
            resumeMode = prefs[Keys.RESUME_MODE]?.let { runCatching { ResumeMode.valueOf(it) }.getOrNull() } ?: ResumeMode.ALWAYS,
            autoPlayNextEnabled = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            subtitleFontSize = (prefs[Keys.SUB_FONT_SIZE] ?: 20).coerceIn(12, 56),
            subtitlePosition = prefs[Keys.SUB_POSITION] ?: 95,
            subtitleFont = prefs[Keys.SUB_FONT]?.let { runCatching { SubtitleFont.valueOf(it) }.getOrNull() } ?: SubtitleFont.ROBOTO,
            subtitleColorHex = prefs[Keys.SUB_COLOR] ?: "#FFFFFFFF",
            subtitleBold = prefs[Keys.SUB_BOLD] ?: true,
            subtitleDropShadow = prefs[Keys.SUB_DROP_SHADOW] ?: true,
            subtitleBoxOpacity = (prefs[Keys.SUB_BOX_OPACITY] ?: 0f).coerceIn(0f, 1f),
            subtitleOutlineDp = (prefs[Keys.SUB_OUTLINE_DP] ?: 0f).coerceIn(0f, 6f),
            subtitleBottomMarginDp = (prefs[Keys.SUB_BOTTOM_MARGIN_DP] ?: 24).coerceIn(0, 120),
            subtitleHudLiftGapDp = (prefs[Keys.SUB_HUD_LIFT_GAP_DP] ?: 10).coerceIn(0, 80),
            subtitleOffsetXFrac = (prefs[Keys.SUB_OFFSET_X_FRAC] ?: 0.5f).coerceIn(0.05f, 0.95f),
            subtitleOffsetYFrac = prefs[Keys.SUB_OFFSET_Y_FRAC] ?: -1f,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            rememberBrightness = prefs[Keys.REMEMBER_BRIGHTNESS] ?: true,
            savedBrightness = prefs[Keys.SAVED_BRIGHTNESS] ?: -1f,
            folderViewSize = sizePref,
            sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.NAME_ASC,
            audioPitchCorrection = prefs[Keys.AUDIO_PITCH_CORRECTION] ?: true,
            showFileExtensions = prefs[Keys.SHOW_FILE_EXTENSIONS] ?: true,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            safFolderUris = prefs[Keys.SAF_FOLDER_URIS] ?: emptySet(),
            hiddenVideoUris = prefs[Keys.HIDDEN_VIDEO_URIS] ?: emptySet(),
            hasVaultPin = !prefs[Keys.VAULT_PIN_HASH].isNullOrBlank(),
            hasDecoyPin = !prefs[Keys.VAULT_DECOY_PIN_HASH].isNullOrBlank(),
            hiddenFolderUris = prefs[Keys.HIDDEN_FOLDER_URIS] ?: emptySet(),
            renamedTitles = parseStringMap(prefs[Keys.RENAMED_TITLES_JSON]),
            dailyWatchMinutes = parseIntMap(prefs[Keys.WATCH_TIME_JSON]),
            hudLayout = run {
                val v6Json = prefs[Keys.PLAYER_HUD_LAYOUT_JSON_V6]
                if (!v6Json.isNullOrBlank()) {
                    PlayerHudLayout.fromJson(v6Json)
                } else {
                    val legacyV5 = PlayerHudLayout.fromJson(prefs[Keys.PLAYER_HUD_LAYOUT_JSON])
                    if (kotlin.math.abs(legacyV5.startOver.offsetYDp - 77f) < 0.5f) {
                        legacyV5.copy(startOver = legacyV5.startOver.copy(offsetYDp = 47f))
                    } else {
                        legacyV5
                    }
                }
            },
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPreampDb = (prefs[Keys.EQ_PREAMP_DB] ?: 0f).coerceIn(-20f, 20f),
            eqBandsDb = parseFloatList(prefs[Keys.EQ_BANDS_JSON], 10),
            loudnessNormalization = prefs[Keys.LOUDNESS_NORMALIZATION] ?: true,
            nightMode = prefs[Keys.NIGHT_MODE] ?: false,
            deinterlaceMode = prefs[Keys.DEINTERLACE_MODE]?.let {
                if (it.equals("off", ignoreCase = true)) "no" else it
            } ?: "no",
            softwareFallback = prefs[Keys.SOFTWARE_FALLBACK] ?: true,
            fastLavcDecode = prefs[Keys.FAST_LAVC_DECODE] ?: true,
            exactSeek = prefs[Keys.EXACT_SEEK] ?: false,
            storagePermissionRequestedOnce = prefs[Keys.STORAGE_PERMISSION_REQUESTED_ONCE] ?: false,
            picBrightness = (prefs[Keys.PIC_BRIGHTNESS] ?: 0).coerceIn(-100, 100),
            picContrast = (prefs[Keys.PIC_CONTRAST] ?: 0).coerceIn(-100, 100),
            picSaturation = (prefs[Keys.PIC_SATURATION] ?: 0).coerceIn(-100, 100),
            picGamma = (prefs[Keys.PIC_GAMMA] ?: 0).coerceIn(-100, 100),
            picSharpness = (prefs[Keys.PIC_SHARPNESS] ?: 0).coerceIn(0, 100),
            showMusicTab = prefs[Keys.SHOW_MUSIC_TAB] ?: true,
            musicSpeedChangerEnabled = prefs[Keys.MUSIC_SPEED_CHANGER_ENABLED] ?: false,
            musicPlayOverOtherMedia = prefs[Keys.MUSIC_PLAY_OVER_OTHER_MEDIA] ?: false,
            musicCrossfadeSeconds = (prefs[Keys.MUSIC_CROSSFADE_SECONDS] ?: 0).coerceIn(0, 10),
            showMeVideoStorage = prefs[Keys.SHOW_ME_VIDEO_STORAGE] ?: true,
            showMeWeeklyWatchTime = prefs[Keys.SHOW_ME_WEEKLY_WATCH_TIME] ?: true,
            showMeMusicListeningTime = prefs[Keys.SHOW_ME_MUSIC_LISTENING_TIME] ?: false
        )
    }.catch { e ->
        if (e is CancellationException) throw e
        emit(PlayerSettings())
    }

    suspend fun update(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun setThemeMode(mode: ThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setAccentPreset(preset: AccentPreset) = update { it[Keys.ACCENT_PRESET] = preset.name }
    suspend fun setAppLockEnabled(enabled: Boolean) = update { it[Keys.APP_LOCK_ENABLED] = enabled }
    suspend fun setVaultBiometricEnabled(enabled: Boolean) = update { it[Keys.VAULT_BIO_ENABLED] = enabled }
    suspend fun getVaultBiometricEnabled(): Boolean =
        context.dataStore.data.first()[Keys.VAULT_BIO_ENABLED] ?: false
    suspend fun setStoragePermissionRequestedOnce(requested: Boolean = true) = update {
        it[Keys.STORAGE_PERMISSION_REQUESTED_ONCE] = requested
    }
    suspend fun setSoftwareFallback(enabled: Boolean) = update { it[Keys.SOFTWARE_FALLBACK] = enabled }
    suspend fun setFastLavcDecode(enabled: Boolean) = update { it[Keys.FAST_LAVC_DECODE] = enabled }
    suspend fun setPipAutoEnabled(enabled: Boolean) = update { it[Keys.PIP_AUTO_ENABLED] = enabled }
    suspend fun setPipPermissionPromptHandled(handled: Boolean) = update {
        it[Keys.PIP_PERMISSION_PROMPT_HANDLED] = handled
    }
    suspend fun setVaultSortOrder(order: SortOrder) = update { it[Keys.VAULT_SORT_ORDER] = order.name }
    suspend fun setDetailedVideoBadges(enabled: Boolean) = update { it[Keys.DETAILED_VIDEO_BADGES] = enabled }
    suspend fun setShowRemainingTime(show: Boolean) = update { it[Keys.SHOW_REMAINING_TIME] = show }
    suspend fun setBackgroundAudio(enabled: Boolean) = update { it[Keys.BACKGROUND_AUDIO] = enabled }
    suspend fun setPauseOnUnplug(enabled: Boolean) = update { it[Keys.PAUSE_ON_UNPLUG] = enabled }
    suspend fun setSleepTimerDefault(action: SleepTimerAction) = update { it[Keys.SLEEP_TIMER_DEFAULT] = action.name }
    suspend fun setShowSubtitles(enabled: Boolean) = update { it[Keys.SHOW_SUBTITLES] = enabled }
    suspend fun setAutoLoadSubtitles(enabled: Boolean) = update { it[Keys.AUTO_LOAD_SUBTITLES] = enabled }
    suspend fun setPreferredSubLang(lang: String) = update { it[Keys.PREFERRED_SUB_LANG] = lang }
    suspend fun setSubtitleEncoding(encoding: String) = update { it[Keys.SUBTITLE_ENCODING] = encoding }
    suspend fun setDefaultDecoder(mode: DecoderMode) = update { it[Keys.DEFAULT_DECODER] = mode.name }
    suspend fun setDefaultAspectMode(mode: AspectMode) = update { it[Keys.DEFAULT_ASPECT] = mode.name }
    suspend fun setRememberAspectRatio(remember: Boolean) = update { it[Keys.REMEMBER_ASPECT_RATIO] = remember }
    suspend fun setOrientationMode(mode: VideoOrientationMode) = update { it[Keys.ORIENTATION_MODE] = mode.name }
    suspend fun setDefaultSpeed(speed: Float) = update { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    suspend fun setDoubleTapSeekSeconds(sec: Int) = update { it[Keys.DOUBLE_TAP_SEEK_SEC] = sec }
    suspend fun setGestureBrightness(enabled: Boolean) = update { it[Keys.GESTURE_BRIGHTNESS] = enabled }
    suspend fun setGestureVolume(enabled: Boolean) = update { it[Keys.GESTURE_VOLUME] = enabled }
    suspend fun setGestureSeek(enabled: Boolean) = update { it[Keys.GESTURE_SEEK] = enabled }
    suspend fun setGestureDoubleTap(enabled: Boolean) = update { it[Keys.GESTURE_DOUBLE_TAP] = enabled }
    suspend fun setGestureLongPress2x(enabled: Boolean) = update { it[Keys.GESTURE_LONG_PRESS_2X] = enabled }
    suspend fun setGesturePinchZoom(enabled: Boolean) = update { it[Keys.GESTURE_PINCH_ZOOM] = enabled }
    suspend fun setVolumeSwipeOnRight(onRight: Boolean) = update { it[Keys.VOLUME_SWIPE_ON_RIGHT] = onRight }
    suspend fun setVolBrightSensitivity(sensitivity: Float) = update {
        it[Keys.VOL_BRIGHT_SENSITIVITY] = sensitivity.coerceIn(0.5f, 4.0f)
    }
    suspend fun setSwipeSeekSpanSeconds(seconds: Int) = update { it[Keys.SWIPE_SEEK_SPAN_SEC] = seconds.coerceIn(30, 600) }
    suspend fun setPinchZoomSensitivity(sensitivity: String) = update { it[Keys.PINCH_ZOOM_SENSITIVITY] = sensitivity }
    suspend fun setLongPressFastSpeed(speed: Float) = update { it[Keys.LONG_PRESS_FAST_SPEED] = speed.coerceIn(1.25f, 4.0f) }
    suspend fun setMaxVolumeLimit(limit: Int) = update {
        val clamped = limit.coerceIn(100, 200)
        it[Keys.MAX_VOLUME_LIMIT] = clamped
        it.remove(Keys.VOLUME_BOOST)
    }
    suspend fun setPauseOtherAudioApps(enabled: Boolean) = update { it[Keys.PAUSE_OTHER_AUDIO] = enabled }
    suspend fun setAutoHideControlsMs(ms: Long) = update { it[Keys.AUTO_HIDE_MS] = ms }
    suspend fun setResumeMode(mode: ResumeMode) = update { it[Keys.RESUME_MODE] = mode.name }
    suspend fun setVolumeBoost(enabled: Boolean) = update {
        it[Keys.MAX_VOLUME_LIMIT] = if (enabled) 200 else 100
        it.remove(Keys.VOLUME_BOOST)
    }
    suspend fun setAutoPlayNext(enabled: Boolean) = update { it[Keys.AUTO_PLAY_NEXT] = enabled }
    suspend fun setSubtitleFontSize(size: Int) = update { it[Keys.SUB_FONT_SIZE] = size.coerceIn(12, 56) }
    suspend fun setSubtitlePosition(pos: Int) = update { it[Keys.SUB_POSITION] = pos }
    suspend fun setSubtitleFont(font: SubtitleFont) = update { it[Keys.SUB_FONT] = font.name }
    suspend fun setSubtitleColorHex(hex: String) = update { it[Keys.SUB_COLOR] = hex }
    suspend fun setSubtitleBold(bold: Boolean) = update { it[Keys.SUB_BOLD] = bold }
    suspend fun setSubtitleDropShadow(enabled: Boolean) = update { it[Keys.SUB_DROP_SHADOW] = enabled }
    suspend fun setSubtitleBoxOpacity(opacity: Float) = update { it[Keys.SUB_BOX_OPACITY] = opacity.coerceIn(0f, 1f) }
    suspend fun setSubtitleOutlineDp(widthDp: Float) = update { it[Keys.SUB_OUTLINE_DP] = widthDp.coerceIn(0f, 6f) }
    suspend fun setSubtitleBottomMarginDp(marginDp: Int) = update { it[Keys.SUB_BOTTOM_MARGIN_DP] = marginDp.coerceIn(0, 120) }
    suspend fun setSubtitleHudLiftGapDp(gapDp: Int) = update { it[Keys.SUB_HUD_LIFT_GAP_DP] = gapDp.coerceIn(0, 80) }
    suspend fun setSubtitleOffset(xFrac: Float, yFrac: Float) = update {
        it[Keys.SUB_OFFSET_X_FRAC] = xFrac.coerceIn(0.05f, 0.95f)
        it[Keys.SUB_OFFSET_Y_FRAC] = if (yFrac < 0f) -1f else yFrac.coerceIn(0.05f, 0.96f)
    }
    suspend fun resetSubtitlePosition() = setSubtitleOffset(0.5f, -1f)
    suspend fun setHudLayout(layout: PlayerHudLayout) = update {
        it[Keys.PLAYER_HUD_LAYOUT_JSON_V6] = layout.toJson()
    }
    suspend fun resetHudLayout() = update {
        it[Keys.PLAYER_HUD_LAYOUT_JSON_V6] = PlayerHudLayout.DEFAULT.toJson()
    }
    suspend fun setKeepScreenOn(keep: Boolean) = update { it[Keys.KEEP_SCREEN_ON] = keep }
    suspend fun setRememberBrightness(remember: Boolean) = update { it[Keys.REMEMBER_BRIGHTNESS] = remember }
    suspend fun setSavedBrightness(brightness: Float) = update { it[Keys.SAVED_BRIGHTNESS] = brightness }
    suspend fun setHomeShowAllVideos(showAll: Boolean) = update { it[Keys.HOME_SHOW_ALL_VIDEOS] = showAll }
    suspend fun setFolderViewSize(size: FolderViewSize) = update { it[Keys.FOLDER_VIEW_SIZE] = size.name }
    suspend fun setSortOrder(order: SortOrder) = update { it[Keys.SORT_ORDER] = order.name }
    suspend fun setAudioPitchCorrection(enabled: Boolean) = update { it[Keys.AUDIO_PITCH_CORRECTION] = enabled }
    suspend fun setShowFileExtensions(show: Boolean) = update { it[Keys.SHOW_FILE_EXTENSIONS] = show }
    suspend fun setShowHiddenFiles(show: Boolean) = update { it[Keys.SHOW_HIDDEN_FILES] = show }

    suspend fun getShowHiddenFiles(): Boolean {
        return context.dataStore.data.first()[Keys.SHOW_HIDDEN_FILES] ?: false
    }

    suspend fun addSafFolderUri(uri: String) = update {
        val current = it[Keys.SAF_FOLDER_URIS] ?: emptySet()
        it[Keys.SAF_FOLDER_URIS] = current + uri
    }

    suspend fun removeSafFolderUri(uri: String) = update {
        val current = it[Keys.SAF_FOLDER_URIS] ?: emptySet()
        it[Keys.SAF_FOLDER_URIS] = current - uri
    }

    suspend fun clearWatchHistoryPrefs() = update {
        it[Keys.WATCH_TIME_JSON] = "{}"
        it[Keys.WATCH_SECONDS_REMAINDER] = 0
    }

    suspend fun setEqSettings(enabled: Boolean, preampDb: Float, bandsDb: List<Float>) = update {
        it[Keys.EQ_ENABLED] = enabled
        it[Keys.EQ_PREAMP_DB] = preampDb.coerceIn(-20f, 20f)
        it[Keys.EQ_BANDS_JSON] = encodeFloatList(bandsDb.take(10))
    }

    suspend fun setLoudnessNormalization(enabled: Boolean) = update {
        it[Keys.LOUDNESS_NORMALIZATION] = enabled
    }
    suspend fun setExactSeek(enabled: Boolean) = update {
        it[Keys.EXACT_SEEK] = enabled
    }
    suspend fun setNightMode(enabled: Boolean) = update { it[Keys.NIGHT_MODE] = enabled }
    suspend fun setShowMusicTab(enabled: Boolean) = update { it[Keys.SHOW_MUSIC_TAB] = enabled }
    suspend fun setMusicSpeedChangerEnabled(enabled: Boolean) = update { it[Keys.MUSIC_SPEED_CHANGER_ENABLED] = enabled }
    suspend fun setMusicPlayOverOtherMedia(enabled: Boolean) = update { it[Keys.MUSIC_PLAY_OVER_OTHER_MEDIA] = enabled }
    suspend fun setMusicCrossfadeSeconds(seconds: Int) = update { it[Keys.MUSIC_CROSSFADE_SECONDS] = seconds.coerceIn(0, 10) }
    suspend fun setShowMeVideoStorage(enabled: Boolean) = update { it[Keys.SHOW_ME_VIDEO_STORAGE] = enabled }
    suspend fun setShowMeWeeklyWatchTime(enabled: Boolean) = update { it[Keys.SHOW_ME_WEEKLY_WATCH_TIME] = enabled }
    suspend fun setShowMeMusicListeningTime(enabled: Boolean) = update { it[Keys.SHOW_ME_MUSIC_LISTENING_TIME] = enabled }
    suspend fun setDeinterlaceMode(mode: String) = update { it[Keys.DEINTERLACE_MODE] = mode }
    suspend fun setPictureFilters(
        brightness: Int,
        contrast: Int,
        saturation: Int,
        gamma: Int,
        sharpness: Int
    ) = update {
        it[Keys.PIC_BRIGHTNESS] = brightness.coerceIn(-100, 100)
        it[Keys.PIC_CONTRAST] = contrast.coerceIn(-100, 100)
        it[Keys.PIC_SATURATION] = saturation.coerceIn(-100, 100)
        it[Keys.PIC_GAMMA] = gamma.coerceIn(-100, 100)
        it[Keys.PIC_SHARPNESS] = sharpness.coerceIn(0, 100)
    }

    // Hide / Rename helpers
    suspend fun addHiddenFolderUri(uri: String) = update {
        val current = it[Keys.HIDDEN_FOLDER_URIS] ?: emptySet()
        it[Keys.HIDDEN_FOLDER_URIS] = current + uri
    }

    suspend fun addHiddenVideoUris(uris: Collection<String>) = update {
        val current = it[Keys.HIDDEN_VIDEO_URIS] ?: emptySet()
        it[Keys.HIDDEN_VIDEO_URIS] = current + uris
    }

    suspend fun removeHiddenFolderUri(uri: String) = update {
        val current = it[Keys.HIDDEN_FOLDER_URIS] ?: emptySet()
        it[Keys.HIDDEN_FOLDER_URIS] = current - uri
    }

    suspend fun clearAllHidden() = update {
        it[Keys.HIDDEN_FOLDER_URIS] = emptySet()
        it[Keys.HIDDEN_VIDEO_URIS] = emptySet()
    }

    suspend fun setRenamedTitle(uriKey: String, newTitle: String) = update {
        val map = parseStringMap(it[Keys.RENAMED_TITLES_JSON]).toMutableMap()
        if (newTitle.isBlank()) map.remove(uriKey) else map[uriKey] = newTitle.trim()
        it[Keys.RENAMED_TITLES_JSON] = encodeStringMap(map)
    }

    // Watch time tracking (per day key yyyy-MM-dd)
    suspend fun addWatchMinutes(minutes: Int) {
        if (minutes <= 0) return
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        update {
            val map = parseIntMap(it[Keys.WATCH_TIME_JSON]).toMutableMap()
            map[dayKey] = (map[dayKey] ?: 0) + minutes
            if (map.size > 28) {
                val keep = map.keys.sorted().takeLast(28).toSet()
                map.keys.retainAll(keep)
            }
            it[Keys.WATCH_TIME_JSON] = encodeIntMap(map)
        }
    }

    suspend fun addWatchSeconds(seconds: Int) {
        if (seconds <= 0) return
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        update {
            val totalSec = (it[Keys.WATCH_SECONDS_REMAINDER] ?: 0) + seconds
            val fullMinutes = totalSec / 60
            it[Keys.WATCH_SECONDS_REMAINDER] = totalSec % 60
            if (fullMinutes > 0) {
                val map = parseIntMap(it[Keys.WATCH_TIME_JSON]).toMutableMap()
                map[dayKey] = (map[dayKey] ?: 0) + fullMinutes
                if (map.size > 28) {
                    val keep = map.keys.sorted().takeLast(28).toSet()
                    map.keys.retainAll(keep)
                }
                it[Keys.WATCH_TIME_JSON] = encodeIntMap(map)
            }
        }
    }

    suspend fun renameSavedUriKeys(oldUri: String, newUri: String) =
        migrateUriKeysMap(mapOf(oldUri to newUri))

    suspend fun migrateUriKeysMap(uriChanges: Map<String, String>) = update {
        if (uriChanges.isEmpty()) return@update
        val audioMap = parseIntMap(it[Keys.VIDEO_AUDIO_TRACKS_JSON]).toMutableMap()
        var audioChanged = false
        uriChanges.forEach { (oldUri, newUri) ->
            if (oldUri != newUri) {
                audioMap.remove(oldUri)?.let { saved ->
                    audioMap[newUri] = saved
                    audioChanged = true
                }
            }
        }
        if (audioChanged) it[Keys.VIDEO_AUDIO_TRACKS_JSON] = encodeIntMap(audioMap)

        val subMap = parseIntMap(it[Keys.VIDEO_SUB_TRACKS_JSON]).toMutableMap()
        var subChanged = false
        uriChanges.forEach { (oldUri, newUri) ->
            if (oldUri != newUri) {
                subMap.remove(oldUri)?.let { saved ->
                    subMap[newUri] = saved
                    subChanged = true
                }
            }
        }
        if (subChanged) it[Keys.VIDEO_SUB_TRACKS_JSON] = encodeIntMap(subMap)

        val renameMap = parseStringMap(it[Keys.RENAMED_TITLES_JSON]).toMutableMap()
        var renameChanged = false
        uriChanges.forEach { (oldUri, newUri) ->
            if (oldUri != newUri) {
                renameMap.remove(oldUri)?.let { saved ->
                    renameMap[newUri] = saved
                    renameChanged = true
                }
            }
        }
        if (renameChanged) it[Keys.RENAMED_TITLES_JSON] = encodeStringMap(renameMap)
    }

    suspend fun pruneStaleEntries(activeVideoUris: Set<String>, activeFolderUris: Set<String>) = update {
        val audioMap = parseIntMap(it[Keys.VIDEO_AUDIO_TRACKS_JSON]).toMutableMap()
        if (audioMap.keys.retainAll(activeVideoUris)) {
            it[Keys.VIDEO_AUDIO_TRACKS_JSON] = encodeIntMap(audioMap)
        }
        val subMap = parseIntMap(it[Keys.VIDEO_SUB_TRACKS_JSON]).toMutableMap()
        if (subMap.keys.retainAll(activeVideoUris)) {
            it[Keys.VIDEO_SUB_TRACKS_JSON] = encodeIntMap(subMap)
        }
        val renameMap = parseStringMap(it[Keys.RENAMED_TITLES_JSON]).toMutableMap()
        val keepRename = activeVideoUris + activeFolderUris
        if (renameMap.keys.retainAll(keepRename)) {
            it[Keys.RENAMED_TITLES_JSON] = encodeStringMap(renameMap)
        }
    }

    // Per-video track persistence
    suspend fun getSavedAudioTrackId(videoUri: String): Int? {
        val prefs = context.dataStore.data.first()
        return parseIntMap(prefs[Keys.VIDEO_AUDIO_TRACKS_JSON])[videoUri]
    }

    suspend fun saveAudioTrackId(videoUri: String, trackId: Int) = update {
        val map = parseIntMap(it[Keys.VIDEO_AUDIO_TRACKS_JSON]).toMutableMap()
        map[videoUri] = trackId
        it[Keys.VIDEO_AUDIO_TRACKS_JSON] = encodeIntMap(map)
    }

    suspend fun getSavedSubtitleTrackId(videoUri: String): Int? {
        val prefs = context.dataStore.data.first()
        return parseIntMap(prefs[Keys.VIDEO_SUB_TRACKS_JSON])[videoUri]
    }

    suspend fun saveSubtitleTrackId(videoUri: String, trackId: Int) = update {
        val map = parseIntMap(it[Keys.VIDEO_SUB_TRACKS_JSON]).toMutableMap()
        map[videoUri] = trackId
        it[Keys.VIDEO_SUB_TRACKS_JSON] = encodeIntMap(map)
    }

    suspend fun resetUiPreferencesToDefaults() = update {
        it[Keys.THEME_MODE] = ThemeMode.ADAPTIVE.name
        it[Keys.ACCENT_PRESET] = AccentPreset.INDIGO.name
        it[Keys.DETAILED_VIDEO_BADGES] = false
        it[Keys.SHOW_REMAINING_TIME] = true
        it[Keys.BACKGROUND_AUDIO] = false
        it[Keys.PIP_AUTO_ENABLED] = false
        it[Keys.PAUSE_ON_UNPLUG] = true
        it[Keys.SLEEP_TIMER_DEFAULT] = SleepTimerAction.PAUSE.name
        it[Keys.SHOW_SUBTITLES] = true
        it[Keys.AUTO_LOAD_SUBTITLES] = true
        it[Keys.PREFERRED_SUB_LANG] = "English"
        it[Keys.SUBTITLE_ENCODING] = "UTF-8"
        it[Keys.DEFAULT_DECODER] = DecoderMode.HW.name
        it[Keys.DEFAULT_ASPECT] = AspectMode.FIT.name
        it[Keys.REMEMBER_ASPECT_RATIO] = false
        it[Keys.ORIENTATION_MODE] = VideoOrientationMode.VIDEO_AUTO.name
        it[Keys.DEFAULT_SPEED] = 1.0f
        it[Keys.DOUBLE_TAP_SEEK_SEC] = 10
        it[Keys.GESTURE_BRIGHTNESS] = true
        it[Keys.GESTURE_VOLUME] = true
        it[Keys.GESTURE_SEEK] = true
        it[Keys.GESTURE_DOUBLE_TAP] = true
        it[Keys.GESTURE_LONG_PRESS_2X] = true
        it[Keys.GESTURE_PINCH_ZOOM] = true
        it[Keys.VOLUME_SWIPE_ON_RIGHT] = true
        it[Keys.VOL_BRIGHT_SENSITIVITY] = 1.0f
        it[Keys.SWIPE_SEEK_SPAN_SEC] = 120
        it[Keys.PINCH_ZOOM_SENSITIVITY] = "NORMAL"
        it[Keys.LONG_PRESS_FAST_SPEED] = 2.0f
        it[Keys.MAX_VOLUME_LIMIT] = 100
        it.remove(Keys.VOLUME_BOOST)
        it[Keys.PAUSE_OTHER_AUDIO] = true
        it[Keys.AUTO_HIDE_MS] = 4000L
        it[Keys.RESUME_MODE] = ResumeMode.ALWAYS.name
        it[Keys.AUTO_PLAY_NEXT] = true
        it[Keys.AUDIO_PITCH_CORRECTION] = true
        it[Keys.KEEP_SCREEN_ON] = true
        it[Keys.REMEMBER_BRIGHTNESS] = true
        it[Keys.SHOW_FILE_EXTENSIONS] = true
        it[Keys.SHOW_HIDDEN_FILES] = false
        it[Keys.SUB_FONT_SIZE] = 20
        it[Keys.SUB_FONT] = SubtitleFont.ROBOTO.name
        it[Keys.SUB_COLOR] = "#FFFFFFFF"
        it[Keys.SUB_BOLD] = true
        it[Keys.SUB_DROP_SHADOW] = true
        it[Keys.SUB_BOX_OPACITY] = 0f
        it[Keys.SUB_OUTLINE_DP] = 0f
        it[Keys.SUB_BOTTOM_MARGIN_DP] = 24
        it[Keys.SUB_HUD_LIFT_GAP_DP] = 10
        it[Keys.SUB_OFFSET_X_FRAC] = 0.5f
        it[Keys.SUB_OFFSET_Y_FRAC] = -1f
        it[Keys.PLAYER_HUD_LAYOUT_JSON_V6] = PlayerHudLayout.DEFAULT.toJson()
        it[Keys.EQ_ENABLED] = false
        it[Keys.EQ_PREAMP_DB] = 0f
        it[Keys.EQ_BANDS_JSON] = encodeFloatList(List(10) { 0f })
        it[Keys.LOUDNESS_NORMALIZATION] = true
        it[Keys.NIGHT_MODE] = false
        it[Keys.DEINTERLACE_MODE] = "no"
        it[Keys.SOFTWARE_FALLBACK] = true
        it[Keys.FAST_LAVC_DECODE] = true
        it[Keys.EXACT_SEEK] = false
        it[Keys.PIC_BRIGHTNESS] = 0
        it[Keys.PIC_CONTRAST] = 0
        it[Keys.PIC_SATURATION] = 0
        it[Keys.PIC_GAMMA] = 0
        it[Keys.PIC_SHARPNESS] = 0
        it[Keys.SHOW_MUSIC_TAB] = true
        it[Keys.MUSIC_SPEED_CHANGER_ENABLED] = false
        it[Keys.MUSIC_PLAY_OVER_OTHER_MEDIA] = false
        it[Keys.MUSIC_CROSSFADE_SECONDS] = 0
        it[Keys.SHOW_ME_VIDEO_STORAGE] = true
        it[Keys.SHOW_ME_WEEKLY_WATCH_TIME] = true
        it[Keys.SHOW_ME_MUSIC_LISTENING_TIME] = false
    }

    suspend fun getVaultCredentials(): Triple<String, String, Pair<String, String>> {
        val prefs = context.dataStore.data.first()
        return Triple(
            prefs[Keys.VAULT_PIN_HASH].orEmpty(),
            prefs[Keys.VAULT_PIN_SALT].orEmpty(),
            (prefs[Keys.VAULT_WRAPPED_KEY].orEmpty() to prefs[Keys.VAULT_KEY_IV].orEmpty())
        )
    }

    suspend fun getVaultPinIterations(): Int {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.VAULT_PIN_ITERATIONS] ?: 100_000
    }

    suspend fun saveVaultPinHash(hashBase64: String, saltBase64: String, iterations: Int = 100_000) = update {
        it[Keys.VAULT_PIN_HASH] = hashBase64
        it[Keys.VAULT_PIN_SALT] = saltBase64
        it[Keys.VAULT_PIN_ITERATIONS] = iterations
    }

    suspend fun getVaultDecoyCredentials(): Pair<String, String> {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.VAULT_DECOY_PIN_HASH].orEmpty() to prefs[Keys.VAULT_DECOY_PIN_SALT].orEmpty()
    }

    suspend fun getVaultDecoyPinIterations(): Int {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.VAULT_DECOY_PIN_ITERATIONS] ?: 65_536
    }

    suspend fun saveVaultDecoyPinHash(hashBase64: String, saltBase64: String, iterations: Int = 100_000) = update {
        it[Keys.VAULT_DECOY_PIN_HASH] = hashBase64
        it[Keys.VAULT_DECOY_PIN_SALT] = saltBase64
        it[Keys.VAULT_DECOY_PIN_ITERATIONS] = iterations
    }

    suspend fun clearVaultDecoyPin() = update {
        it.remove(Keys.VAULT_DECOY_PIN_HASH)
        it.remove(Keys.VAULT_DECOY_PIN_SALT)
        it.remove(Keys.VAULT_DECOY_PIN_ITERATIONS)
    }

    suspend fun getVaultRecoveryCredentials(): Pair<String, String> {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.VAULT_RECOVERY_HASH].orEmpty() to prefs[Keys.VAULT_RECOVERY_SALT].orEmpty()
    }

    suspend fun getVaultRecoveryIterations(): Int {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.VAULT_RECOVERY_ITERATIONS] ?: 65_536
    }

    suspend fun saveVaultRecoveryHash(hashBase64: String, saltBase64: String, iterations: Int = 100_000) = update {
        it[Keys.VAULT_RECOVERY_HASH] = hashBase64
        it[Keys.VAULT_RECOVERY_SALT] = saltBase64
        it[Keys.VAULT_RECOVERY_ITERATIONS] = iterations
    }

    suspend fun saveVaultWrappedKey(wrappedKeyBase64: String, ivBase64: String) = update {
        it[Keys.VAULT_WRAPPED_KEY] = wrappedKeyBase64
        it[Keys.VAULT_KEY_IV] = ivBase64
    }

    suspend fun getVaultLockoutState(): VaultLockoutState {
        val prefs = context.dataStore.data.first()
        return VaultLockoutState(
            failedAttempts = prefs[Keys.VAULT_FAILED_ATTEMPTS] ?: 0,
            recoveryFailedAttempts = prefs[Keys.VAULT_RECOVERY_FAILED_ATTEMPTS] ?: 0,
            lockoutUntilWallMs = prefs[Keys.VAULT_LOCKOUT_UNTIL_MS] ?: 0L,
            lockoutUntilElapsedMs = prefs[Keys.VAULT_LOCKOUT_UNTIL_ELAPSED_MS] ?: 0L,
            lockoutLevel = prefs[Keys.VAULT_LOCKOUT_LEVEL] ?: 0
        )
    }

    suspend fun saveVaultLockoutState(
        attempts: Int,
        lockoutUntilWallMs: Long,
        lockoutUntilElapsedMs: Long,
        recoveryAttempts: Int = 0,
        lockoutLevel: Int = 0
    ) = update {
        it[Keys.VAULT_FAILED_ATTEMPTS] = attempts
        it[Keys.VAULT_RECOVERY_FAILED_ATTEMPTS] = recoveryAttempts
        it[Keys.VAULT_LOCKOUT_UNTIL_MS] = lockoutUntilWallMs
        it[Keys.VAULT_LOCKOUT_UNTIL_ELAPSED_MS] = lockoutUntilElapsedMs
        it[Keys.VAULT_LOCKOUT_LEVEL] = lockoutLevel.coerceAtLeast(0)
    }

    suspend fun getAppLockCredentials(): Pair<String, String> {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.APP_LOCK_PIN_HASH].orEmpty() to prefs[Keys.APP_LOCK_PIN_SALT].orEmpty()
    }

    suspend fun getAppLockPinIterations(): Int {
        val prefs = context.dataStore.data.first()
        return prefs[Keys.APP_LOCK_PIN_ITERATIONS] ?: 65_536
    }

    suspend fun saveAppLockPinHash(hashBase64: String, saltBase64: String, iterations: Int = 65_536) = update {
        it[Keys.APP_LOCK_PIN_HASH] = hashBase64
        it[Keys.APP_LOCK_PIN_SALT] = saltBase64
        it[Keys.APP_LOCK_PIN_ITERATIONS] = iterations
    }

    suspend fun getAppLockLockoutState(): VaultLockoutState {
        val prefs = context.dataStore.data.first()
        return VaultLockoutState(
            failedAttempts = prefs[Keys.APP_LOCK_FAILED_ATTEMPTS] ?: 0,
            lockoutUntilWallMs = prefs[Keys.APP_LOCK_LOCKOUT_UNTIL_MS] ?: 0L,
            lockoutUntilElapsedMs = prefs[Keys.APP_LOCK_LOCKOUT_UNTIL_ELAPSED_MS] ?: 0L,
            lockoutLevel = prefs[Keys.APP_LOCK_LOCKOUT_LEVEL] ?: 0
        )
    }

    suspend fun saveAppLockLockoutState(
        attempts: Int,
        lockoutUntilWallMs: Long,
        lockoutUntilElapsedMs: Long,
        lockoutLevel: Int = 0
    ) = update {
        it[Keys.APP_LOCK_FAILED_ATTEMPTS] = attempts
        it[Keys.APP_LOCK_LOCKOUT_UNTIL_MS] = lockoutUntilWallMs
        it[Keys.APP_LOCK_LOCKOUT_UNTIL_ELAPSED_MS] = lockoutUntilElapsedMs
        it[Keys.APP_LOCK_LOCKOUT_LEVEL] = lockoutLevel.coerceAtLeast(0)
    }

    suspend fun getHiddenVideoUris(): Set<String> {
        return context.dataStore.data.first()[Keys.HIDDEN_VIDEO_URIS] ?: emptySet()
    }

    suspend fun addHiddenVideoUri(uri: String) = update {
        val current = it[Keys.HIDDEN_VIDEO_URIS] ?: emptySet()
        it[Keys.HIDDEN_VIDEO_URIS] = current + uri
    }

    suspend fun clearHiddenVideoUris() = update {
        it[Keys.HIDDEN_VIDEO_URIS] = emptySet()
    }

    private fun parseStringMap(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val map = LinkedHashMap<String, String>()
            obj.keys().forEach { k -> map[k] = obj.optString(k) }
            map
        }.getOrDefault(emptyMap())
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun parseIntMap(json: String?): Map<String, Int> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val map = LinkedHashMap<String, Int>()
            obj.keys().forEach { k -> map[k] = obj.optInt(k) }
            map
        }.getOrDefault(emptyMap())
    }

    private fun encodeIntMap(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun parseFloatList(json: String?, size: Int): List<Float> {
        if (json.isNullOrBlank()) return List(size) { 0f }
        return runCatching {
            val arr = org.json.JSONArray(json)
            List(size) { idx -> arr.optDouble(idx, 0.0).toFloat().coerceIn(-20f, 20f) }
        }.getOrElse { List(size) { 0f } }
    }

    private fun encodeFloatList(list: List<Float>): String {
        val arr = org.json.JSONArray()
        list.forEach { arr.put(it.toDouble()) }
        return arr.toString()
    }
}
