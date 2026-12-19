package com.example.player

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.AttributeSet
import `is`.xyz.mpv.BaseMPVView
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import `is`.xyz.mpv.Utils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import kotlin.math.abs

class KinoXMpvView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : BaseMPVView(context, attrs), MPV.EventObserver {

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    // Dedicated position flow so playback ticks NEVER recompose sheets, gestures, or AndroidView
    private val _positionSec = MutableStateFlow(0.0)
    val positionSec: StateFlow<Double> = _positionSec.asStateFlow()

    private var activeVideoPfd: ParcelFileDescriptor? = null
    private val externalSubPfds = mutableListOf<ParcelFileDescriptor>()
    private var pendingStartSec: Double = 0.0
    private var initialDecoder: DecoderMode = DecoderMode.HW
    private var initialSpeed: Float = 1.0f
    private var initialPitchCorrection: Boolean = true
    private var initialSubSize: Int = 48
    private var initialSubPos: Int = 95
    private var initialSubColor: String = "#FFFFFFFF"
    private var initialSubBold: Boolean = false
    @Volatile
    private var isEngineInitialized: Boolean = false

    // Throttle timestamps to prevent JNI & Compose recomposition storms during playback
    private var lastStatsRefreshMs: Long = 0L
    private var lastEmittedPosSec: Double = -1.0
    private var lastPreviewSeekMs: Long = 0L
    private var seekLockUntilMs: Long = 0L

    fun setupAndInitialize(
        decoder: DecoderMode,
        speed: Float,
        pitchCorrection: Boolean,
        subSize: Int,
        subPos: Int,
        subColorHex: String,
        subBold: Boolean
    ) {
        if (isEngineInitialized) return
        initialDecoder = decoder
        initialSpeed = speed
        initialPitchCorrection = pitchCorrection
        initialSubSize = subSize
        initialSubPos = subPos
        initialSubColor = subColorHex
        initialSubBold = subBold

        if (!assetsCopied) {
            synchronized(this@KinoXMpvView::class.java) {
                if (!assetsCopied) {
                    if (runCatching { Utils.copyAssets(context.applicationContext) }.isSuccess) {
                        assetsCopied = true
                    }
                }
            }
        }

        val configDir = File(context.filesDir, "mpv_config").apply { mkdirs() }.absolutePath
        val cacheDir = File(context.cacheDir, "mpv_cache").apply { mkdirs() }.absolutePath

        initialize(configDir = configDir, cacheDir = cacheDir)
        mpv.addObserver(this)
        isEngineInitialized = true

        _playbackState.update {
            it.copy(
                isInitialized = true,
                decoderMode = decoder,
                speed = speed,
                audioPitchCorrection = pitchCorrection,
                subFontSize = subSize,
                subPosition = subPos
            )
        }
    }

    override fun initOptions() {
        // Lightweight GPU rendering tuned for smooth playback & rapid seeks
        mpv.setOptionString("vo", "gpu")
        mpv.setOptionString("gpu-context", "android")
        mpv.setOptionString("opengl-es", "yes")
        mpv.setOptionString("gpu-dumb-mode", "yes")
        mpv.setOptionString("interpolation", "no")
        mpv.setOptionString("scale", "bilinear")
        mpv.setOptionString("cscale", "bilinear")
        mpv.setOptionString("dscale", "bilinear")
        mpv.setOptionString("framedrop", "vo")
        mpv.setOptionString("video-sync", "audio")
        mpv.setOptionString("autosync", "30")
        mpv.setOptionString("correct-pts", "yes")
        // Fast hardware/software decoding & instant seek recovery
        mpv.setOptionString("hwdec", initialDecoder.mpvValue)
        mpv.setOptionString("hwdec-codecs", "all")
        mpv.setOptionString("hwdec-software-fallback", "yes")
        mpv.setOptionString("vd-lavc-threads", "0")
        mpv.setOptionString("vd-lavc-fast", "yes")
        mpv.setOptionString("vd-lavc-framedrop", "nonref")
        mpv.setOptionString("vd-lavc-skiploopfilter", "nonref")
        mpv.setOptionString("hr-seek", "no")
        mpv.setOptionString("hr-seek-framedrop", "yes")
        mpv.setOptionString("profile", "fast")
        // Audio low-latency output
        mpv.setOptionString("ao", "audiotrack,opensles")
        mpv.setOptionString("audio-buffer", "0.15")
        mpv.setOptionString("audio-pitch-correction", if (initialPitchCorrection) "yes" else "no")
        mpv.setOptionString("volume-max", "200")
        // Generous forward & backward seekable cache for 0ms scrub reversals
        mpv.setOptionString("cache", "yes")
        mpv.setOptionString("demuxer-seekable-cache", "yes")
        mpv.setOptionString("demuxer-readahead-secs", "25")
        mpv.setOptionString("demuxer-max-bytes", "41943040")
        mpv.setOptionString("demuxer-max-back-bytes", "25165824")
        // Subtitles & misc
        mpv.setOptionString("keep-open", "yes")
        mpv.setOptionString("save-position-on-quit", "no")
        mpv.setOptionString("sub-auto", "fuzzy")
        mpv.setOptionString("blend-subtitles", "no")
        mpv.setOptionString("sub-font-size", initialSubSize.toString())
        mpv.setOptionString("sub-pos", initialSubPos.toString())
        mpv.setOptionString("sub-color", initialSubColor)
        mpv.setOptionString("sub-bold", if (initialSubBold) "yes" else "no")
        mpv.setOptionString("sub-border-size", "3")
        mpv.setOptionString("sub-shadow-offset", "1")
        mpv.setOptionString("tls-verify", "no")
        mpv.setOptionString("force-window", "yes")
        mpv.setOptionString("android-surface-size", "0x0")
    }

    override fun postInitOptions() {
        mpv.setPropertyDouble("speed", initialSpeed.toDouble())
    }

    override fun observeProperties() {
        mpv.observeProperty("time-pos", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("duration", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("pause", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("paused-for-cache", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("eof-reached", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("speed", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("volume", MPV.mpvFormat.MPV_FORMAT_INT64)
        mpv.observeProperty("audio-delay", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("sub-delay", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("hwdec-current", MPV.mpvFormat.MPV_FORMAT_STRING)
        mpv.observeProperty("track-list", MPV.mpvFormat.MPV_FORMAT_NONE)
        mpv.observeProperty("video-codec", MPV.mpvFormat.MPV_FORMAT_STRING)
        mpv.observeProperty("audio-codec-name", MPV.mpvFormat.MPV_FORMAT_STRING)
        mpv.observeProperty("video-params/w", MPV.mpvFormat.MPV_FORMAT_INT64)
        mpv.observeProperty("video-params/h", MPV.mpvFormat.MPV_FORMAT_INT64)
    }

    fun loadMedia(uriString: String, startPositionSec: Double = 0.0) {
        if (!isEngineInitialized) return
        closeActivePfd()
        closeExternalSubPfds()
        pendingStartSec = startPositionSec
        lastEmittedPosSec = -1.0
        lastStatsRefreshMs = 0L
        lastPreviewSeekMs = 0L
        seekLockUntilMs = 0L
        _positionSec.value = startPositionSec

        _playbackState.update {
            it.copy(
                isFileLoaded = false,
                isCompleted = false,
                isBuffering = true,
                errorMessage = null,
                abRepeatA = null,
                abRepeatB = null
            )
        }
        clearABRepeat()

        val targetPath = when {
            uriString.startsWith("content://") -> {
                val pfd = runCatching {
                    context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
                }.getOrNull()
                if (pfd != null) {
                    activeVideoPfd = pfd
                    "fd://${pfd.fd}"
                } else {
                    _playbackState.update {
                        it.copy(isBuffering = false, errorMessage = "Unable to access file URI.")
                    }
                    return
                }
            }
            uriString.startsWith("file://") -> Uri.parse(uriString).path ?: uriString
            else -> uriString
        }

        runCatching {
            playFile(targetPath)
            mpv.setPropertyBoolean("pause", false)
        }.onFailure {
            _playbackState.update { st ->
                st.copy(isBuffering = false, errorMessage = "Playback failed to start.")
            }
        }
    }

    fun togglePlayPause() {
        if (!isEngineInitialized) return
        val currentlyPaused = _playbackState.value.isPaused
        if (_playbackState.value.isCompleted && currentlyPaused) {
            seekTo(0.0)
            mpv.setPropertyBoolean("pause", false)
            _playbackState.update { it.copy(isCompleted = false) }
        } else {
            mpv.setPropertyBoolean("pause", !currentlyPaused)
        }
    }

    fun setPaused(paused: Boolean) {
        if (!isEngineInitialized) return
        runCatching { mpv.setPropertyBoolean("pause", paused) }
    }

    /**
     * Throttled keyframe preview during active seekbar/swipe scrubbing so frames update live with zero queue buildup.
     */
    fun seekPreview(seconds: Double) {
        if (!isEngineInitialized) return
        val now = SystemClock.elapsedRealtime()
        if ((now - lastPreviewSeekMs) < SEEK_PREVIEW_THROTTLE_MS) return
        lastPreviewSeekMs = now
        val clamped = seconds.coerceAtLeast(0.0)
        lastEmittedPosSec = clamped
        seekLockUntilMs = now + SEEK_LOCK_WINDOW_MS
        _positionSec.value = clamped
        runCatching { mpv.command("seek", clamped.toString(), "absolute+keyframes") }
    }

    fun seekTo(seconds: Double) {
        if (!isEngineInitialized) return
        val now = SystemClock.elapsedRealtime()
        val clamped = seconds.coerceAtLeast(0.0)
        lastPreviewSeekMs = 0L
        lastEmittedPosSec = clamped
        seekLockUntilMs = now + SEEK_LOCK_WINDOW_MS
        _positionSec.value = clamped
        runCatching { mpv.command("seek", clamped.toString(), "absolute+keyframes") }
        if (_playbackState.value.isCompleted) {
            _playbackState.update { it.copy(isCompleted = false) }
        }
    }

    fun seekBy(deltaSeconds: Double) {
        if (!isEngineInitialized) return
        val now = SystemClock.elapsedRealtime()
        val duration = _playbackState.value.durationSec
        val target = (_positionSec.value + deltaSeconds).let {
            if (duration > 0.0) it.coerceIn(0.0, duration) else it.coerceAtLeast(0.0)
        }
        lastEmittedPosSec = target
        seekLockUntilMs = now + SEEK_LOCK_WINDOW_MS
        _positionSec.value = target
        runCatching { mpv.command("seek", deltaSeconds.toString(), "relative+keyframes") }
        if (_playbackState.value.isCompleted) {
            _playbackState.update { it.copy(isCompleted = false) }
        }
    }

    fun setSpeed(speed: Float) {
        if (!isEngineInitialized) return
        val clamped = speed.coerceIn(0.25f, 4.0f)
        if (abs(_playbackState.value.speed - clamped) < 0.005f) return
        runCatching { mpv.setPropertyDouble("speed", clamped.toDouble()) }
        _playbackState.update { it.copy(speed = clamped) }
    }

    fun setPitchCorrection(enabled: Boolean) {
        if (!isEngineInitialized || _playbackState.value.audioPitchCorrection == enabled) return
        runCatching { mpv.setPropertyString("audio-pitch-correction", if (enabled) "yes" else "no") }
        _playbackState.update { it.copy(audioPitchCorrection = enabled) }
    }

    fun setDecoderMode(mode: DecoderMode) {
        if (!isEngineInitialized || _playbackState.value.decoderMode == mode) return
        runCatching { mpv.setPropertyString("hwdec", mode.mpvValue) }
        _playbackState.update { it.copy(decoderMode = mode) }
    }

    fun cycleDecoderMode(): DecoderMode {
        val modes = DecoderMode.entries
        val next = modes[(_playbackState.value.decoderMode.ordinal + 1) % modes.size]
        setDecoderMode(next)
        return next
    }

    fun setAspectMode(mode: AspectMode) {
        if (!isEngineInitialized) return
        runCatching {
            when (mode) {
                AspectMode.FIT -> {
                    mpv.setPropertyString("video-unscaled", "no")
                    mpv.setPropertyString("keepaspect", "yes")
                    mpv.setPropertyDouble("panscan", 0.0)
                    mpv.setPropertyString("video-aspect-override", "-1")
                }
                AspectMode.FILL -> {
                    mpv.setPropertyString("video-unscaled", "no")
                    mpv.setPropertyString("keepaspect", "no")
                    mpv.setPropertyDouble("panscan", 0.0)
                    mpv.setPropertyString("video-aspect-override", "-1")
                }
                AspectMode.CROP -> {
                    mpv.setPropertyString("video-unscaled", "no")
                    mpv.setPropertyString("keepaspect", "yes")
                    mpv.setPropertyDouble("panscan", 1.0)
                    mpv.setPropertyString("video-aspect-override", "-1")
                }
                AspectMode.RATIO_16_9 -> {
                    mpv.setPropertyString("video-unscaled", "no")
                    mpv.setPropertyString("keepaspect", "yes")
                    mpv.setPropertyDouble("panscan", 0.0)
                    mpv.setPropertyString("video-aspect-override", "16:9")
                }
                AspectMode.RATIO_4_3 -> {
                    mpv.setPropertyString("video-unscaled", "no")
                    mpv.setPropertyString("keepaspect", "yes")
                    mpv.setPropertyDouble("panscan", 0.0)
                    mpv.setPropertyString("video-aspect-override", "4:3")
                }
                AspectMode.ORIGINAL -> {
                    mpv.setPropertyString("keepaspect", "yes")
                    mpv.setPropertyDouble("panscan", 0.0)
                    mpv.setPropertyString("video-aspect-override", "-1")
                    mpv.setPropertyString("video-unscaled", "yes")
                }
            }
        }
        _playbackState.update { it.copy(aspectMode = mode) }
    }

    fun cycleAspectMode(): AspectMode {
        val modes = AspectMode.entries
        val next = modes[(_playbackState.value.aspectMode.ordinal + 1) % modes.size]
        setAspectMode(next)
        return next
    }

    fun setMpvVolume(percent: Int) {
        if (!isEngineInitialized) return
        val clamped = percent.coerceIn(0, 200)
        if (_playbackState.value.mpvVolume == clamped) return
        runCatching { mpv.setPropertyInt("volume", clamped) }
        _playbackState.update { it.copy(mpvVolume = clamped) }
    }

    fun selectAudioTrack(trackId: Int) {
        if (!isEngineInitialized) return
        runCatching {
            if (trackId <= 0) mpv.setPropertyString("aid", "no")
            else mpv.setPropertyInt("aid", trackId)
        }
        refreshTracks()
    }

    fun selectSubtitleTrack(trackId: Int) {
        if (!isEngineInitialized) return
        runCatching {
            if (trackId <= 0) mpv.setPropertyString("sid", "no")
            else mpv.setPropertyInt("sid", trackId)
        }
        refreshTracks()
    }

    fun addExternalSubtitle(uri: Uri): Boolean {
        if (!isEngineInitialized) return false
        val pfd = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")
        }.getOrNull() ?: return false
        externalSubPfds.add(pfd)
        runCatching { mpv.command("sub-add", "fd://${pfd.fd}", "select") }
        refreshTracks()
        return true
    }

    fun setAudioDelay(seconds: Double) {
        if (!isEngineInitialized) return
        val clamped = seconds.coerceIn(-10.0, 10.0)
        if (abs(_playbackState.value.audioDelaySec - clamped) < 0.005) return
        runCatching { mpv.setPropertyDouble("audio-delay", clamped) }
        _playbackState.update { it.copy(audioDelaySec = clamped) }
    }

    fun setSubtitleDelay(seconds: Double) {
        if (!isEngineInitialized) return
        val clamped = seconds.coerceIn(-30.0, 30.0)
        if (abs(_playbackState.value.subDelaySec - clamped) < 0.005) return
        runCatching { mpv.setPropertyDouble("sub-delay", clamped) }
        _playbackState.update { it.copy(subDelaySec = clamped) }
    }

    fun setSubtitleStyling(fontSize: Int, position: Int, colorHex: String, bold: Boolean) {
        if (!isEngineInitialized) return
        runCatching {
            mpv.setPropertyInt("sub-font-size", fontSize.coerceIn(24, 80))
            mpv.setPropertyInt("sub-pos", position.coerceIn(0, 100))
            mpv.setPropertyString("sub-color", colorHex)
            mpv.setPropertyString("sub-bold", if (bold) "yes" else "no")
        }
        _playbackState.update { it.copy(subFontSize = fontSize, subPosition = position) }
    }

    fun setLoopMode(mode: LoopMode) {
        if (!isEngineInitialized || _playbackState.value.loopMode == mode) return
        runCatching { mpv.setPropertyString("loop-file", if (mode == LoopMode.ONE) "inf" else "no") }
        _playbackState.update { it.copy(loopMode = mode) }
    }

    fun toggleABRepeatPoint() {
        if (!isEngineInitialized) return
        val state = _playbackState.value
        val pos = _positionSec.value
        when {
            state.abRepeatA == null -> {
                runCatching { mpv.setPropertyDouble("ab-loop-a", pos) }
                _playbackState.update { it.copy(abRepeatA = pos, abRepeatB = null) }
            }
            state.abRepeatB == null -> {
                val b = maxOf(pos, state.abRepeatA + 0.5)
                runCatching { mpv.setPropertyDouble("ab-loop-b", b) }
                _playbackState.update { it.copy(abRepeatB = b) }
            }
            else -> clearABRepeat()
        }
    }

    fun clearABRepeat() {
        if (!isEngineInitialized) return
        runCatching {
            mpv.setPropertyString("ab-loop-a", "no")
            mpv.setPropertyString("ab-loop-b", "no")
        }
        _playbackState.update { it.copy(abRepeatA = null, abRepeatB = null) }
    }

    fun captureFrame(maxDimension: Int = 1080): Bitmap? {
        if (!isEngineInitialized) return null
        return runCatching { mpv.grabThumbnail(maxDimension) }.getOrNull()
    }

    /**
     * Heavy JNI call — invoked ONLY when tracks actually change or a file finishes loading.
     */
    private fun refreshTracks() {
        if (!isEngineInitialized) return
        val tracks = runCatching { parseMpvTrackList(mpv.getPropertyNode("track-list")) }
            .getOrDefault(emptyList())
        _playbackState.update { it.copy(tracks = tracks) }
    }

    fun refreshTelemetry() = refreshStats(force = true)

    /**
     * Lightweight scalar telemetry refresh — throttled so stats queries never stutter UI.
     */
    private fun refreshStats(force: Boolean = false) {
        if (!isEngineInitialized) return
        val now = SystemClock.elapsedRealtime()
        if (!force && (now - lastStatsRefreshMs) < STATS_THROTTLE_MS) return
        lastStatsRefreshMs = now

        runCatching {
            val videoCodec = mpv.getPropertyString("video-codec").orEmpty().ifBlank { "—" }
            val audioCodec = mpv.getPropertyString("audio-codec-name").orEmpty().ifBlank { "—" }
            val w = mpv.getPropertyInt("video-params/w") ?: 0
            val h = mpv.getPropertyInt("video-params/h") ?: 0
            val fps = mpv.getPropertyDouble("estimated-vf-fps") ?: 0.0
            val hwdec = mpv.getPropertyString("hwdec-current").orEmpty().ifBlank { "sw" }
            val channels = mpv.getPropertyString("audio-params/channel-count").orEmpty().ifBlank { "—" }
            val cache = mpv.getPropertyDouble("demuxer-cache-duration") ?: 0.0
            val bitrate = ((mpv.getPropertyDouble("video-bitrate") ?: 0.0) / 1000.0).toLong()

            _playbackState.update {
                it.copy(
                    stats = MediaStats(
                        videoCodec = videoCodec,
                        width = w,
                        height = h,
                        fps = fps,
                        audioCodec = audioCodec,
                        audioChannels = if (channels == "—") "—" else "${channels}ch",
                        hwdecCurrent = hwdec,
                        cacheSeconds = cache,
                        videoBitrateKbps = bitrate
                    )
                )
            }
        }
    }

    override fun eventProperty(property: String) {
        if (property == "track-list") refreshTracks()
    }

    override fun eventProperty(property: String, value: Long) {
        when (property) {
            "volume" -> {
                val vol = value.toInt()
                if (_playbackState.value.mpvVolume != vol) {
                    _playbackState.update { it.copy(mpvVolume = vol) }
                }
            }
            "video-params/w", "video-params/h" -> refreshStats(force = true)
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        when (property) {
            "pause" -> if (_playbackState.value.isPaused != value) {
                _playbackState.update { it.copy(isPaused = value) }
            }
            "paused-for-cache" -> if (_playbackState.value.isBuffering != value) {
                _playbackState.update { it.copy(isBuffering = value) }
            }
            "eof-reached" -> if (value && !_playbackState.value.isCompleted) {
                _playbackState.update { it.copy(isCompleted = true, isPaused = true) }
            }
        }
    }

    override fun eventProperty(property: String, value: String) {
        if (property == "hwdec-current" || property == "video-codec" || property == "audio-codec-name") {
            refreshStats(force = true)
        }
    }

    override fun eventProperty(property: String, value: Double) {
        when (property) {
            "time-pos" -> {
                val now = SystemClock.elapsedRealtime()
                if (now < seekLockUntilMs) return
                if (lastEmittedPosSec < 0.0 || abs(value - lastEmittedPosSec) >= POS_UPDATE_DELTA_SEC) {
                    lastEmittedPosSec = value
                    _positionSec.value = value
                }
            }
            "duration" -> if (abs(_playbackState.value.durationSec - value) >= 0.1) {
                _playbackState.update { it.copy(durationSec = value) }
            }
            "speed" -> {
                val spd = value.toFloat()
                if (abs(_playbackState.value.speed - spd) >= 0.01f) {
                    _playbackState.update { it.copy(speed = spd) }
                }
            }
            "audio-delay" -> if (abs(_playbackState.value.audioDelaySec - value) >= 0.005) {
                _playbackState.update { it.copy(audioDelaySec = value) }
            }
            "sub-delay" -> if (abs(_playbackState.value.subDelaySec - value) >= 0.005) {
                _playbackState.update { it.copy(subDelaySec = value) }
            }
        }
    }

    override fun eventProperty(property: String, value: MPVNode) {
        if (property == "track-list") refreshTracks()
    }

    override fun event(eventId: Int, data: MPVNode) {
        when (eventId) {
            MPV.mpvEvent.MPV_EVENT_START_FILE -> {
                _playbackState.update { it.copy(isBuffering = true, isCompleted = false, errorMessage = null) }
            }
            MPV.mpvEvent.MPV_EVENT_FILE_LOADED -> {
                _playbackState.update { it.copy(isFileLoaded = true, isBuffering = false, isCompleted = false) }
                if (pendingStartSec > 1.0) {
                    val startAt = pendingStartSec
                    pendingStartSec = 0.0
                    seekTo(startAt)
                }
                refreshTracks()
                refreshStats(force = true)
            }
            MPV.mpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                _playbackState.update { it.copy(isBuffering = false) }
            }
            MPV.mpvEvent.MPV_EVENT_END_FILE -> {
                _playbackState.update { it.copy(isBuffering = false) }
            }
        }
    }

    fun releaseEngine() {
        if (!isEngineInitialized) return
        isEngineInitialized = false
        runCatching { mpv.removeObserver(this) }
        closeActivePfd()
        closeExternalSubPfds()
        runCatching { destroy() }
    }

    private fun closeActivePfd() {
        runCatching { activeVideoPfd?.close() }
        activeVideoPfd = null
    }

    private fun closeExternalSubPfds() {
        externalSubPfds.forEach { pfd -> runCatching { pfd.close() } }
        externalSubPfds.clear()
    }

    companion object {
        @Volatile
        private var assetsCopied: Boolean = false
        private const val STATS_THROTTLE_MS = 800L
        private const val POS_UPDATE_DELTA_SEC = 0.20
        private const val SEEK_PREVIEW_THROTTLE_MS = 85L
        private const val SEEK_LOCK_WINDOW_MS = 220L
    }
}
