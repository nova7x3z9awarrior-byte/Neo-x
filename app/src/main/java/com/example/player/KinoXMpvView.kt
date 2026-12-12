package com.example.player

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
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

class KinoXMpvView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : BaseMPVView(context, attrs), MPV.EventObserver {

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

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
    private var isEngineInitialized: Boolean = false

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

        runCatching { Utils.copyAssets(context) }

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
        mpv.setOptionString("vo", "gpu")
        mpv.setOptionString("gpu-context", "android")
        mpv.setOptionString("opengl-es", "yes")
        mpv.setOptionString("ao", "audiotrack,opensles")
        mpv.setOptionString("hwdec", initialDecoder.mpvValue)
        mpv.setOptionString("hwdec-codecs", "all")
        mpv.setOptionString("profile", "fast")
        mpv.setOptionString("keep-open", "yes")
        mpv.setOptionString("save-position-on-quit", "no")
        mpv.setOptionString("sub-auto", "fuzzy")
        mpv.setOptionString("sub-font-size", initialSubSize.toString())
        mpv.setOptionString("sub-pos", initialSubPos.toString())
        mpv.setOptionString("sub-color", initialSubColor)
        mpv.setOptionString("sub-bold", if (initialSubBold) "yes" else "no")
        mpv.setOptionString("sub-border-size", "3")
        mpv.setOptionString("sub-shadow-offset", "1")
        mpv.setOptionString("audio-pitch-correction", if (initialPitchCorrection) "yes" else "no")
        mpv.setOptionString("volume-max", "200")
        mpv.setOptionString("cache", "yes")
        mpv.setOptionString("demuxer-max-bytes", "67108864")
        mpv.setOptionString("demuxer-max-back-bytes", "33554432")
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
        mpv.observeProperty("estimated-vf-fps", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("demuxer-cache-duration", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
    }

    fun loadMedia(uriString: String, startPositionSec: Double = 0.0) {
        if (!isEngineInitialized) return
        closeActivePfd()
        closeExternalSubPfds()
        pendingStartSec = startPositionSec

        _playbackState.update {
            it.copy(
                isFileLoaded = false,
                isCompleted = false,
                isBuffering = true,
                positionSec = startPositionSec,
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

        playFile(targetPath)
        mpv.setPropertyBoolean("pause", false)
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
        mpv.setPropertyBoolean("pause", paused)
    }

    fun seekTo(seconds: Double) {
        if (!isEngineInitialized) return
        val clamped = seconds.coerceAtLeast(0.0)
        mpv.command("seek", clamped.toString(), "absolute+exact")
        _playbackState.update { it.copy(positionSec = clamped, isCompleted = false) }
    }

    fun seekBy(deltaSeconds: Double) {
        if (!isEngineInitialized) return
        val target = (_playbackState.value.positionSec + deltaSeconds).coerceAtLeast(0.0)
        mpv.command("seek", deltaSeconds.toString(), "relative")
        _playbackState.update { it.copy(positionSec = target, isCompleted = false) }
    }

    fun setSpeed(speed: Float) {
        if (!isEngineInitialized) return
        val clamped = speed.coerceIn(0.25f, 4.0f)
        mpv.setPropertyDouble("speed", clamped.toDouble())
        _playbackState.update { it.copy(speed = clamped) }
    }

    fun setPitchCorrection(enabled: Boolean) {
        if (!isEngineInitialized) return
        mpv.setPropertyString("audio-pitch-correction", if (enabled) "yes" else "no")
        _playbackState.update { it.copy(audioPitchCorrection = enabled) }
    }

    fun setDecoderMode(mode: DecoderMode) {
        if (!isEngineInitialized) return
        mpv.setPropertyString("hwdec", mode.mpvValue)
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
        mpv.setPropertyInt("volume", clamped)
        _playbackState.update { it.copy(mpvVolume = clamped) }
    }

    fun selectAudioTrack(trackId: Int) {
        if (!isEngineInitialized) return
        if (trackId <= 0) {
            mpv.setPropertyString("aid", "no")
        } else {
            mpv.setPropertyInt("aid", trackId)
        }
        refreshTracksAndStats()
    }

    fun selectSubtitleTrack(trackId: Int) {
        if (!isEngineInitialized) return
        if (trackId <= 0) {
            mpv.setPropertyString("sid", "no")
        } else {
            mpv.setPropertyInt("sid", trackId)
        }
        refreshTracksAndStats()
    }

    fun addExternalSubtitle(uri: Uri): Boolean {
        if (!isEngineInitialized) return false
        val pfd = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")
        }.getOrNull() ?: return false
        externalSubPfds.add(pfd)
        mpv.command("sub-add", "fd://${pfd.fd}", "select")
        refreshTracksAndStats()
        return true
    }

    fun setAudioDelay(seconds: Double) {
        if (!isEngineInitialized) return
        val clamped = seconds.coerceIn(-10.0, 10.0)
        mpv.setPropertyDouble("audio-delay", clamped)
        _playbackState.update { it.copy(audioDelaySec = clamped) }
    }

    fun setSubtitleDelay(seconds: Double) {
        if (!isEngineInitialized) return
        val clamped = seconds.coerceIn(-30.0, 30.0)
        mpv.setPropertyDouble("sub-delay", clamped)
        _playbackState.update { it.copy(subDelaySec = clamped) }
    }

    fun setSubtitleStyling(fontSize: Int, position: Int, colorHex: String, bold: Boolean) {
        if (!isEngineInitialized) return
        mpv.setPropertyInt("sub-font-size", fontSize.coerceIn(24, 80))
        mpv.setPropertyInt("sub-pos", position.coerceIn(0, 100))
        mpv.setPropertyString("sub-color", colorHex)
        mpv.setPropertyString("sub-bold", if (bold) "yes" else "no")
        _playbackState.update { it.copy(subFontSize = fontSize, subPosition = position) }
    }

    fun setLoopMode(mode: LoopMode) {
        if (!isEngineInitialized) return
        mpv.setPropertyString("loop-file", if (mode == LoopMode.ONE) "inf" else "no")
        _playbackState.update { it.copy(loopMode = mode) }
    }

    fun toggleABRepeatPoint() {
        if (!isEngineInitialized) return
        val state = _playbackState.value
        val pos = state.positionSec
        when {
            state.abRepeatA == null -> {
                mpv.setPropertyDouble("ab-loop-a", pos)
                _playbackState.update { it.copy(abRepeatA = pos, abRepeatB = null) }
            }
            state.abRepeatB == null -> {
                val a = state.abRepeatA
                val b = maxOf(pos, a + 0.5)
                mpv.setPropertyDouble("ab-loop-b", b)
                _playbackState.update { it.copy(abRepeatB = b) }
            }
            else -> clearABRepeat()
        }
    }

    fun clearABRepeat() {
        if (!isEngineInitialized) return
        mpv.setPropertyString("ab-loop-a", "no")
        mpv.setPropertyString("ab-loop-b", "no")
        _playbackState.update { it.copy(abRepeatA = null, abRepeatB = null) }
    }

    fun captureFrame(maxDimension: Int = 1080): Bitmap? {
        if (!isEngineInitialized) return null
        return runCatching { mpv.grabThumbnail(maxDimension) }.getOrNull()
    }

    fun refreshTracksAndStats() {
        if (!isEngineInitialized) return
        val tracks = parseTrackList(mpv.getPropertyNode("track-list"))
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
                tracks = tracks,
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

    private fun parseTrackList(node: MPVNode?): List<TrackItem> {
        val arr = node?.asArray() ?: return emptyList()
        return arr.mapNotNull { entry ->
            val id = entry["id"]?.asInt()?.toInt() ?: return@mapNotNull null
            val type = entry["type"]?.asString() ?: return@mapNotNull null
            val title = entry["title"]?.asString().orEmpty()
            val lang = entry["lang"]?.asString().orEmpty()
            val codec = entry["codec"]?.asString().orEmpty()
            val selected = entry["selected"]?.asBoolean() ?: false
            val external = entry["external"]?.asBoolean() ?: false
            val displayLabel = buildString {
                if (title.isNotBlank()) append(title)
                if (lang.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(lang.uppercase())
                }
                if (isEmpty()) append("Track #$id")
                if (codec.isNotBlank()) append(" ($codec)")
            }
            TrackItem(
                id = id,
                type = type,
                title = displayLabel,
                lang = lang,
                codec = codec,
                isSelected = selected,
                isExternal = external
            )
        }
    }

    override fun eventProperty(property: String) {
        if (property == "track-list") {
            refreshTracksAndStats()
        }
    }

    override fun eventProperty(property: String, value: Long) {
        when (property) {
            "volume" -> _playbackState.update { it.copy(mpvVolume = value.toInt()) }
            "video-params/w", "video-params/h" -> refreshTracksAndStats()
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        when (property) {
            "pause" -> _playbackState.update { it.copy(isPaused = value) }
            "paused-for-cache" -> _playbackState.update { it.copy(isBuffering = value) }
            "eof-reached" -> if (value) {
                _playbackState.update { it.copy(isCompleted = true, isPaused = true) }
            }
        }
    }

    override fun eventProperty(property: String, value: String) {
        if (property == "hwdec-current" || property == "video-codec" || property == "audio-codec-name") {
            refreshTracksAndStats()
        }
    }

    override fun eventProperty(property: String, value: Double) {
        when (property) {
            "time-pos" -> _playbackState.update { it.copy(positionSec = value) }
            "duration" -> _playbackState.update { it.copy(durationSec = value) }
            "speed" -> _playbackState.update { it.copy(speed = value.toFloat()) }
            "audio-delay" -> _playbackState.update { it.copy(audioDelaySec = value) }
            "sub-delay" -> _playbackState.update { it.copy(subDelaySec = value) }
            "estimated-vf-fps", "demuxer-cache-duration" -> refreshTracksAndStats()
        }
    }

    override fun eventProperty(property: String, value: MPVNode) {
        if (property == "track-list") {
            refreshTracksAndStats()
        }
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
                refreshTracksAndStats()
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
}
