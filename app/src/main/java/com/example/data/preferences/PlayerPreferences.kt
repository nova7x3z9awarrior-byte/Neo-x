package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.FolderViewSize
import com.example.player.ResumeMode
import com.example.player.SortOrder
import com.example.player.VideoOrientationMode
import com.example.ui.theme.AccentPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kinox_prefs")

data class PlayerSettings(
    val accentPreset: AccentPreset = AccentPreset.VOLT_LIME,
    val defaultDecoder: DecoderMode = DecoderMode.HW,
    val defaultAspectMode: AspectMode = AspectMode.FIT,
    val orientationMode: VideoOrientationMode = VideoOrientationMode.VIDEO_AUTO,
    val defaultSpeed: Float = 1.0f,
    val doubleTapSeekSeconds: Int = 10,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureSeekEnabled: Boolean = true,
    val gestureDoubleTapEnabled: Boolean = true,
    val gestureLongPress2xEnabled: Boolean = true,
    val gesturePinchZoomEnabled: Boolean = true,
    val autoHideControlsMs: Long = 3500L,
    val resumeMode: ResumeMode = ResumeMode.ALWAYS,
    val volumeBoostEnabled: Boolean = true,
    val autoPlayNextEnabled: Boolean = true,
    val subtitleFontSize: Int = 48,
    val subtitlePosition: Int = 95,
    val subtitleColorHex: String = "#FFFFFFFF",
    val subtitleBold: Boolean = false,
    val keepScreenOn: Boolean = true,
    val rememberBrightness: Boolean = true,
    val savedBrightness: Float = -1f,
    val folderViewSize: FolderViewSize = FolderViewSize.LIST,
    val sortOrder: SortOrder = SortOrder.DATE_DESC,
    val audioPitchCorrection: Boolean = true,
    val hasVaultPin: Boolean = false
)

class PlayerPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val DEFAULT_DECODER = stringPreferencesKey("default_decoder")
        val DEFAULT_ASPECT = stringPreferencesKey("default_aspect")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val DOUBLE_TAP_SEEK_SEC = intPreferencesKey("double_tap_seek_sec")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val GESTURE_SEEK = booleanPreferencesKey("gesture_seek")
        val GESTURE_DOUBLE_TAP = booleanPreferencesKey("gesture_double_tap")
        val GESTURE_LONG_PRESS_2X = booleanPreferencesKey("gesture_long_press_2x")
        val GESTURE_PINCH_ZOOM = booleanPreferencesKey("gesture_pinch_zoom")
        val AUTO_HIDE_MS = longPreferencesKey("auto_hide_ms")
        val RESUME_MODE = stringPreferencesKey("resume_mode")
        val VOLUME_BOOST = booleanPreferencesKey("volume_boost")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val SUB_FONT_SIZE = intPreferencesKey("sub_font_size")
        val SUB_POSITION = intPreferencesKey("sub_position")
        val SUB_COLOR = stringPreferencesKey("sub_color")
        val SUB_BOLD = booleanPreferencesKey("sub_bold")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val REMEMBER_BRIGHTNESS = booleanPreferencesKey("remember_brightness")
        val SAVED_BRIGHTNESS = floatPreferencesKey("saved_brightness")
        val FOLDER_VIEW_SIZE = stringPreferencesKey("folder_view_size_v2")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val AUDIO_PITCH_CORRECTION = booleanPreferencesKey("audio_pitch_correction")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val VAULT_WRAPPED_KEY = stringPreferencesKey("vault_wrapped_key")
        val VAULT_KEY_IV = stringPreferencesKey("vault_key_iv")
        val VAULT_FAILED_ATTEMPTS = intPreferencesKey("vault_failed_attempts")
        val VAULT_LOCKOUT_UNTIL_MS = longPreferencesKey("vault_lockout_until_ms")
        val HIDDEN_VIDEO_URIS = stringSetPreferencesKey("hidden_video_uris")
        val DEMO_DISMISSED = booleanPreferencesKey("demo_dismissed")
    }

    val settingsFlow: Flow<PlayerSettings> = context.dataStore.data.map { prefs ->
        val sizePref = prefs[Keys.FOLDER_VIEW_SIZE]
            ?.let { runCatching { FolderViewSize.valueOf(it) }.getOrNull() }
            ?: FolderViewSize.LIST

        PlayerSettings(
            accentPreset = prefs[Keys.ACCENT_PRESET]?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() } ?: AccentPreset.VOLT_LIME,
            defaultDecoder = prefs[Keys.DEFAULT_DECODER]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() } ?: DecoderMode.HW,
            defaultAspectMode = prefs[Keys.DEFAULT_ASPECT]?.let { runCatching { AspectMode.valueOf(it) }.getOrNull() } ?: AspectMode.FIT,
            orientationMode = prefs[Keys.ORIENTATION_MODE]?.let { runCatching { VideoOrientationMode.valueOf(it) }.getOrNull() } ?: VideoOrientationMode.VIDEO_AUTO,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK_SEC] ?: 10,
            gestureBrightnessEnabled = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
            gestureVolumeEnabled = prefs[Keys.GESTURE_VOLUME] ?: true,
            gestureSeekEnabled = prefs[Keys.GESTURE_SEEK] ?: true,
            gestureDoubleTapEnabled = prefs[Keys.GESTURE_DOUBLE_TAP] ?: true,
            gestureLongPress2xEnabled = prefs[Keys.GESTURE_LONG_PRESS_2X] ?: true,
            gesturePinchZoomEnabled = prefs[Keys.GESTURE_PINCH_ZOOM] ?: true,
            autoHideControlsMs = prefs[Keys.AUTO_HIDE_MS] ?: 3500L,
            resumeMode = prefs[Keys.RESUME_MODE]?.let { runCatching { ResumeMode.valueOf(it) }.getOrNull() } ?: ResumeMode.ALWAYS,
            volumeBoostEnabled = prefs[Keys.VOLUME_BOOST] ?: true,
            autoPlayNextEnabled = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            subtitleFontSize = prefs[Keys.SUB_FONT_SIZE] ?: 48,
            subtitlePosition = prefs[Keys.SUB_POSITION] ?: 95,
            subtitleColorHex = prefs[Keys.SUB_COLOR] ?: "#FFFFFFFF",
            subtitleBold = prefs[Keys.SUB_BOLD] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            rememberBrightness = prefs[Keys.REMEMBER_BRIGHTNESS] ?: true,
            savedBrightness = prefs[Keys.SAVED_BRIGHTNESS] ?: -1f,
            folderViewSize = sizePref,
            sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.DATE_DESC,
            audioPitchCorrection = prefs[Keys.AUDIO_PITCH_CORRECTION] ?: true,
            hasVaultPin = !prefs[Keys.VAULT_PIN_HASH].isNullOrBlank()
        )
    }

    suspend fun update(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun setAccentPreset(preset: AccentPreset) = update { it[Keys.ACCENT_PRESET] = preset.name }
    suspend fun setDefaultDecoder(mode: DecoderMode) = update { it[Keys.DEFAULT_DECODER] = mode.name }
    suspend fun setDefaultAspectMode(mode: AspectMode) = update { it[Keys.DEFAULT_ASPECT] = mode.name }
    suspend fun setOrientationMode(mode: VideoOrientationMode) = update { it[Keys.ORIENTATION_MODE] = mode.name }
    suspend fun setDefaultSpeed(speed: Float) = update { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    suspend fun setDoubleTapSeekSeconds(sec: Int) = update { it[Keys.DOUBLE_TAP_SEEK_SEC] = sec }
    suspend fun setGestureBrightness(enabled: Boolean) = update { it[Keys.GESTURE_BRIGHTNESS] = enabled }
    suspend fun setGestureVolume(enabled: Boolean) = update { it[Keys.GESTURE_VOLUME] = enabled }
    suspend fun setGestureSeek(enabled: Boolean) = update { it[Keys.GESTURE_SEEK] = enabled }
    suspend fun setGestureDoubleTap(enabled: Boolean) = update { it[Keys.GESTURE_DOUBLE_TAP] = enabled }
    suspend fun setGestureLongPress2x(enabled: Boolean) = update { it[Keys.GESTURE_LONG_PRESS_2X] = enabled }
    suspend fun setGesturePinchZoom(enabled: Boolean) = update { it[Keys.GESTURE_PINCH_ZOOM] = enabled }
    suspend fun setAutoHideControlsMs(ms: Long) = update { it[Keys.AUTO_HIDE_MS] = ms }
    suspend fun setResumeMode(mode: ResumeMode) = update { it[Keys.RESUME_MODE] = mode.name }
    suspend fun setVolumeBoost(enabled: Boolean) = update { it[Keys.VOLUME_BOOST] = enabled }
    suspend fun setAutoPlayNext(enabled: Boolean) = update { it[Keys.AUTO_PLAY_NEXT] = enabled }
    suspend fun setSubtitleFontSize(size: Int) = update { it[Keys.SUB_FONT_SIZE] = size }
    suspend fun setSubtitlePosition(pos: Int) = update { it[Keys.SUB_POSITION] = pos }
    suspend fun setSubtitleColorHex(hex: String) = update { it[Keys.SUB_COLOR] = hex }
    suspend fun setSubtitleBold(bold: Boolean) = update { it[Keys.SUB_BOLD] = bold }
    suspend fun setKeepScreenOn(keep: Boolean) = update { it[Keys.KEEP_SCREEN_ON] = keep }
    suspend fun setRememberBrightness(remember: Boolean) = update { it[Keys.REMEMBER_BRIGHTNESS] = remember }
    suspend fun setSavedBrightness(brightness: Float) = update { it[Keys.SAVED_BRIGHTNESS] = brightness }
    suspend fun setFolderViewSize(size: FolderViewSize) = update { it[Keys.FOLDER_VIEW_SIZE] = size.name }
    suspend fun setSortOrder(order: SortOrder) = update { it[Keys.SORT_ORDER] = order.name }
    suspend fun setAudioPitchCorrection(enabled: Boolean) = update { it[Keys.AUDIO_PITCH_CORRECTION] = enabled }

    suspend fun getVaultCredentials(): Triple<String, String, Pair<String, String>> {
        val prefs = context.dataStore.data.first()
        return Triple(
            prefs[Keys.VAULT_PIN_HASH].orEmpty(),
            prefs[Keys.VAULT_PIN_SALT].orEmpty(),
            (prefs[Keys.VAULT_WRAPPED_KEY].orEmpty() to prefs[Keys.VAULT_KEY_IV].orEmpty())
        )
    }

    suspend fun saveVaultPinHash(hashBase64: String, saltBase64: String) = update {
        it[Keys.VAULT_PIN_HASH] = hashBase64
        it[Keys.VAULT_PIN_SALT] = saltBase64
    }

    suspend fun saveVaultWrappedKey(wrappedKeyBase64: String, ivBase64: String) = update {
        it[Keys.VAULT_WRAPPED_KEY] = wrappedKeyBase64
        it[Keys.VAULT_KEY_IV] = ivBase64
    }

    suspend fun getVaultLockoutState(): Pair<Int, Long> {
        val prefs = context.dataStore.data.first()
        return (prefs[Keys.VAULT_FAILED_ATTEMPTS] ?: 0) to (prefs[Keys.VAULT_LOCKOUT_UNTIL_MS] ?: 0L)
    }

    suspend fun saveVaultLockoutState(attempts: Int, lockoutUntilMs: Long) = update {
        it[Keys.VAULT_FAILED_ATTEMPTS] = attempts
        it[Keys.VAULT_LOCKOUT_UNTIL_MS] = lockoutUntilMs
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

    suspend fun isDemoDismissed(): Boolean {
        return context.dataStore.data.first()[Keys.DEMO_DISMISSED] ?: false
    }

    suspend fun setDemoDismissed(dismissed: Boolean) = update {
        it[Keys.DEMO_DISMISSED] = dismissed
    }
}
