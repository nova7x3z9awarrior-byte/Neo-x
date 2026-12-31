package com.example.player

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.util.AttributeSet
import android.util.Log
import android.view.SurfaceHolder
import com.example.data.vault.VaultContentProvider
import `is`.xyz.mpv.BaseMPVView
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import `is`.xyz.mpv.Utils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.FileNotFoundException
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log2

class KinoXMpvView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : BaseMPVView(context, attrs), MPV.EventObserver {

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    // Dedicated position flow so playback ticks NEVER recompose sheets, gestures, or AndroidView
    private val _positionSec = MutableStateFlow(0.0)
    val positionSec: StateFlow<Double> = _positionSec.asStateFlow()

    // Dedicated subtitle text flow so cue updates NEVER recompose PlayerScreen or AndroidView
    private val _subtitleText = MutableStateFlow("")
    val subtitleText: StateFlow<String> = _subtitleText.asStateFlow()

    private val mpvLock = Any()
    private var activeVideoPfd: ParcelFileDescriptor? = null
    private var pendingClosePfd: ParcelFileDescriptor? = null
    private val externalSubPfds = mutableListOf<ParcelFileDescriptor>()
    private val externalAudioPfds = mutableListOf<ParcelFileDescriptor>()
    private var pendingStartSec: Double = 0.0
    private var initialDecoder: DecoderMode = DecoderMode.HW
    private var requestedDecoder: DecoderMode = DecoderMode.HW
    private var hasActivePictureFilters: Boolean = false
    @Volatile
    private var isHorizontalFlip: Boolean = false
    private val anyVideoFiltersActive: Boolean
        get() = hasActivePictureFilters || isHorizontalFlip
    private var lastLoudnessNormalization: Boolean = true
    private var initialSpeed: Float = 1.0f
    private var initialPitchCorrection: Boolean = true
    private var initialSubSize: Int = 48
    private var initialSubPos: Int = 95
    private var initialSubColor: String = "#FFFFFFFF"
    private var initialSubBold: Boolean = false
    private var initialShowSubtitles: Boolean = true
    private var initialPreferredSubLang: String = "English"
    private var initialSubtitleEncoding: String = "UTF-8"
    private var initialSoftwareFallback: Boolean = true
    private var initialFastLavcDecode: Boolean = true
    @Volatile
    private var exactSeekEnabled: Boolean = false
    @Volatile
    private var nativeSubtitleRendering: Boolean = false
    @Volatile
    private var isEngineInitialized: Boolean = false
    @Volatile
    private var isDestroyed: Boolean = false
    @Volatile
    private var subtitlesEnabled: Boolean = true
    @Volatile
    private var awaitLoadResultForCurrentFile: Boolean = false
    private var isSurfaceAttached: Boolean = false
    private var lastSurfaceWidth: Int = 0
    private var lastSurfaceHeight: Int = 0
    private var pendingFilePath: String? = null
    private var lastLoadScheme: String? = null

    // Throttle timestamps to prevent JNI & Compose recomposition storms during playback
    private var lastStatsRefreshMs: Long = 0L
    private var lastEmittedPosSec: Double = -1.0
    private var lastPreviewSeekMs: Long = 0L
    private var seekLockUntilMs: Long = 0L
    private var lastSeekTargetSec: Double? = null
    private var pendingResumeSeekSec: Double = 0.0

    fun setupAndInitialize(
        decoder: DecoderMode,
        speed: Float,
        pitchCorrection: Boolean,
        subSize: Int,
        subPos: Int,
        subColorHex: String,
        subBold: Boolean,
        autoLoadSubtitles: Boolean = true,
        preferredSubLang: String = "English",
        subtitleEncoding: String = "UTF-8",
        showSubtitles: Boolean = true,
        softwareFallback: Boolean = true,
        fastLavcDecode: Boolean = true,
        initialFiltersActive: Boolean = false,
        initialLoudnessNorm: Boolean = true,
        initialExactSeek: Boolean = false
    ) {
        if (isEngineInitialized) return
        initialDecoder = decoder
        requestedDecoder = decoder
        hasActivePictureFilters = initialFiltersActive
        lastLoudnessNormalization = initialLoudnessNorm
        initialSpeed = speed
        initialPitchCorrection = pitchCorrection
        initialSubSize = subSize
        initialSubPos = subPos
        initialSubColor = subColorHex
        initialSubBold = subBold
        initialShowSubtitles = showSubtitles
        initialPreferredSubLang = preferredSubLang
        initialSubtitleEncoding = subtitleEncoding
        initialSoftwareFallback = softwareFallback
        initialFastLavcDecode = fastLavcDecode
        exactSeekEnabled = initialExactSeek
        subtitlesEnabled = showSubtitles && !preferredSubLang.equals("Off", ignoreCase = true)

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

        val initOk = synchronized(mpvLock) {
            isDestroyed = false
            runCatching {
                initialize(configDir = configDir, cacheDir = cacheDir)
                mpv.addObserver(this)
                isEngineInitialized = true
            }.isSuccess
        }

        if (!initOk) {
            _playbackState.update {
                it.copy(
                    isInitialized = false,
                    isBuffering = false,
                    errorKind = PlaybackErrorKind.ENGINE_ERROR,
                    errorMessage = "Video engine failed to initialize on this device."
                )
            }
            return
        }

        _playbackState.update {
            it.copy(
                isInitialized = true,
                errorKind = PlaybackErrorKind.NONE,
                errorMessage = null,
                decoderMode = decoder,
                speed = speed,
                audioPitchCorrection = pitchCorrection,
                subFontSize = subSize,
                subPosition = subPos
            )
        }
    }

    override fun initOptions() {
        // Apply base performance profile first so explicit options below take precedence
        mpv.setOptionString("profile", "fast")
        // OpenGL ES GPU backend tuned for smooth playback & broad Android/emulator compatibility
        setVo("gpu")
        mpv.setOptionString("gpu-context", "android")
        mpv.setOptionString("gpu-api", "opengl")
        mpv.setOptionString("opengl-es", "yes")
        mpv.setOptionString("gpu-sw", "yes")
        mpv.setOptionString("gpu-debug", "no")
        mpv.setOptionString("opengl-pbo", "no")
        mpv.setOptionString("interpolation", "no")
        mpv.setOptionString("scale", "bilinear")
        mpv.setOptionString("cscale", "bilinear")
        mpv.setOptionString("dscale", "bilinear")
        mpv.setOptionString("framedrop", "vo")
        mpv.setOptionString("video-sync", "audio")
        mpv.setOptionString("autosync", "30")
        mpv.setOptionString("correct-pts", "yes")
        // Fast hardware/software decoding & exact seek recovery
        mpv.setOptionString("hwdec", resolveEffectiveHwdec(initialDecoder, anyVideoFiltersActive))
        mpv.setOptionString("hwdec-codecs", "all")
        mpv.setOptionString("hwdec-software-fallback", if (initialSoftwareFallback) "yes" else "no")
        mpv.setOptionString("vd-lavc-threads", "0")
        mpv.setOptionString("vd-lavc-fast", if (initialFastLavcDecode) "yes" else "no")
        mpv.setOptionString("vd-lavc-framedrop", "nonref")
        mpv.setOptionString("hr-seek", if (exactSeekEnabled) "yes" else "no")
        mpv.setOptionString("hr-seek-framedrop", "yes")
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
        // Manual loader in PlayerScreen avoids duplicate tracks across file:// and MediaStore URIs
        mpv.setOptionString("sub-auto", "no")
        val subCodepage = when (initialSubtitleEncoding.uppercase()) {
            "WINDOWS-1256" -> "cp1256"
            "ISO-8859-1" -> "iso-8859-1"
            else -> "utf-8"
        }
        mpv.setOptionString("sub-codepage", subCodepage)
        val slangCode = when (initialPreferredSubLang.lowercase()) {
            "english" -> "eng,en"
            "urdu" -> "urd,ur"
            "hindi" -> "hin,hi"
            "arabic" -> "ara,ar"
            "spanish" -> "spa,es"
            "french" -> "fre,fra,fr"
            else -> null
        }
        if (!initialShowSubtitles || initialPreferredSubLang.equals("Off", ignoreCase = true)) {
            mpv.setOptionString("sid", "no")
        } else if (slangCode != null) {
            mpv.setOptionString("slang", slangCode)
        }
        mpv.setOptionString("blend-subtitles", "no")
        mpv.setOptionString("sub-visibility", "yes")
        mpv.setOptionString("sub-ass-override", "strip")
        mpv.setOptionString("sub-font-size", initialSubSize.toString())
        mpv.setOptionString("sub-pos", initialSubPos.toString())
        mpv.setOptionString("sub-color", "#00000000")
        mpv.setOptionString("sub-border-color", "#00000000")
        mpv.setOptionString("sub-shadow-color", "#00000000")
        mpv.setOptionString("sub-back-color", "#00000000")
        mpv.setOptionString("sub-bold", if (initialSubBold) "yes" else "no")
        mpv.setOptionString("sub-border-size", "0")
        mpv.setOptionString("sub-shadow-offset", "0")
        mpv.setOptionString("tls-verify", "yes")
        mpv.setOptionString("load-scripts", "no")
        mpv.setOptionString("force-window", "no")
    }

    override fun postInitOptions() {
        mpv.setPropertyDouble("speed", initialSpeed.toDouble())
        // Keep sub-visibility enabled so libmpv emits sub-text cues for Compose SubtitleOverlay,
        // while keeping native libmpv subtitle colors fully transparent so there is never duplicate rendering.
        mpv.setPropertyString("sub-visibility", "yes")
        mpv.setPropertyString("sub-ass-override", "strip")
        mpv.setPropertyString("sub-color", "#00000000")
        mpv.setPropertyString("sub-border-color", "#00000000")
        mpv.setPropertyString("sub-shadow-color", "#00000000")
        mpv.setPropertyString("sub-back-color", "#00000000")
        mpv.setPropertyString("sub-bold", if (initialSubBold) "yes" else "no")
        mpv.setPropertyInt("sub-font-size", initialSubSize.coerceIn(16, 80))
        mpv.setPropertyInt("sub-pos", initialSubPos.coerceIn(10, 100))
        mpv.setPropertyString("sub-border-size", "0")
        mpv.setPropertyString("sub-shadow-offset", "0")
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        if (!isEngineInitialized || isDestroyed) return
        val frame = holder.surfaceFrame
        if (frame != null && frame.width() > 0 && frame.height() > 0 && holder.surface.isValid) {
            attachSurfaceWithSize(holder, frame.width(), frame.height())
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (!isEngineInitialized || isDestroyed || width <= 0 || height <= 0 || !holder.surface.isValid) return
        if (!isSurfaceAttached) {
            lastSurfaceWidth = width
            lastSurfaceHeight = height
            attachSurfaceWithSize(holder, width, height)
        } else if (width != lastSurfaceWidth || height != lastSurfaceHeight) {
            lastSurfaceWidth = width
            lastSurfaceHeight = height
            // Post off the immediate rotation layout pass so WindowManager animation never stalls
            post {
                if (!isEngineInitialized || isDestroyed || !isSurfaceAttached) return@post
                withMpv { mpv.setPropertyString("android-surface-size", "${lastSurfaceWidth}x${lastSurfaceHeight}") }
            }
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        detachSurfaceSafely()
    }

    private fun attachSurfaceWithSize(holder: SurfaceHolder, width: Int, height: Int) {
        synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed || isSurfaceAttached) return
            val surface = holder.surface
            if (!surface.isValid) return
            runCatching {
                mpv.attachSurface(surface)
                // Provide real non-zero surface dimensions BEFORE enabling vo=gpu/EGL context creation
                mpv.setPropertyString("android-surface-size", "${width}x${height}")
                mpv.setOptionString("force-window", "yes")
                mpv.setPropertyString("vo", "gpu")
                isSurfaceAttached = true
                val queuedPath = pendingFilePath
                pendingFilePath = null
                if (queuedPath != null) {
                    val startOpt = if (pendingStartSec > 0.5) {
                        String.format(Locale.US, "%.2f", pendingStartSec)
                    } else {
                        "none"
                    }
                    mpv.setPropertyString("start", startOpt)
                    mpv.command("loadfile", queuedPath)
                    mpv.setPropertyBoolean("pause", false)
                }
            }
        }
    }

    private fun detachSurfaceSafely() {
        synchronized(mpvLock) {
            if (!isSurfaceAttached) return
            isSurfaceAttached = false
            if (!isEngineInitialized || isDestroyed) return
            runCatching {
                mpv.setPropertyString("vo", "null")
                mpv.setPropertyString("force-window", "no")
                mpv.detachSurface()
            }
        }
    }

    private inline fun withMpv(label: String = "mpv", block: () -> Unit): Boolean {
        synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return false
            return runCatching(block)
                .onFailure { err -> Log.w(TAG, "Native mpv call failed [$label]", err) }
                .isSuccess
        }
    }

    override fun observeProperties() {
        mpv.observeProperty("time-pos", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("duration", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("pause", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("mute", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("paused-for-cache", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("eof-reached", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("speed", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("volume", MPV.mpvFormat.MPV_FORMAT_INT64)
        mpv.observeProperty("audio-delay", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("sub-delay", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("sub-speed", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("sub-text", MPV.mpvFormat.MPV_FORMAT_STRING)
        mpv.observeProperty("hwdec-current", MPV.mpvFormat.MPV_FORMAT_STRING)
        mpv.observeProperty("track-list", MPV.mpvFormat.MPV_FORMAT_NONE)
        mpv.observeProperty("video-codec", MPV.mpvFormat.MPV_FORMAT_STRING)
        mpv.observeProperty("audio-codec-name", MPV.mpvFormat.MPV_FORMAT_STRING)
        mpv.observeProperty("video-params/w", MPV.mpvFormat.MPV_FORMAT_INT64)
        mpv.observeProperty("video-params/h", MPV.mpvFormat.MPV_FORMAT_INT64)
    }

    fun prepareMediaSwitch(nextUri: String) {
        _subtitleText.value = ""
        awaitLoadResultForCurrentFile = false
        withMpv("reset-zoom-switch") {
            mpv.setPropertyDouble("video-zoom", 0.0)
            mpv.setPropertyDouble("video-pan-x", 0.0)
            mpv.setPropertyDouble("video-pan-y", 0.0)
        }
        _playbackState.update {
            it.copy(
                activeMediaUri = nextUri,
                isFileLoaded = false,
                isCompleted = false,
                isBuffering = true,
                errorKind = PlaybackErrorKind.NONE,
                errorMessage = null,
                stats = MediaStats()
            )
        }
    }

    fun setSubtitlesGlobalEnabled(enabled: Boolean) {
        initialShowSubtitles = enabled
        if (!isEngineInitialized || isDestroyed) {
            subtitlesEnabled = enabled
            if (!enabled) _subtitleText.value = ""
            return
        }
        if (!enabled) {
            subtitlesEnabled = false
            _subtitleText.value = ""
            withMpv { mpv.setPropertyString("sid", "no") }
            refreshTracks()
        } else {
            subtitlesEnabled = true
            synchronized(mpvLock) {
                if (!isEngineInitialized || isDestroyed) return
                val currentSid = runCatching { mpv.getPropertyString("sid") }.getOrNull()
                if (currentSid.isNullOrBlank() || currentSid == "no") {
                    runCatching { mpv.setPropertyString("sid", "auto") }
                }
            }
            refreshTracks()
        }
    }

    fun loadMedia(
        uriString: String,
        startPositionSec: Double = 0.0,
        startDetachedAudio: Boolean = false
    ) {
        if (!isEngineInitialized || isDestroyed) return
        _subtitleText.value = ""
        awaitLoadResultForCurrentFile = false
        subtitlesEnabled = initialShowSubtitles && !initialPreferredSubLang.equals("Off", ignoreCase = true)
        lastLoadScheme = runCatching { Uri.parse(uriString).scheme?.lowercase() }.getOrNull()

        if (uriString.isBlank()) {
            _playbackState.update {
                it.copy(
                    activeMediaUri = uriString,
                    isBuffering = false,
                    errorKind = PlaybackErrorKind.FILE_NOT_FOUND,
                    errorMessage = "Invalid or empty video path."
                )
            }
            return
        }
        // Keep previous video PFD alive until the new file starts loading to avoid mid-switch EOF errors
        closePendingClosePfd()
        pendingClosePfd = activeVideoPfd
        activeVideoPfd = null
        closeExternalSubPfds()
        pendingStartSec = startPositionSec
        pendingResumeSeekSec = 0.0
        lastEmittedPosSec = -1.0
        lastStatsRefreshMs = 0L
        lastPreviewSeekMs = 0L
        seekLockUntilMs = 0L
        lastSeekTargetSec = null
        _positionSec.value = startPositionSec

        val hadAbLoop = _playbackState.value.abRepeatA != null || _playbackState.value.abRepeatB != null
        _playbackState.update {
            it.copy(
                activeMediaUri = uriString,
                isFileLoaded = false,
                isCompleted = false,
                isBuffering = true,
                errorKind = PlaybackErrorKind.NONE,
                errorMessage = null,
                abRepeatA = null,
                abRepeatB = null,
                stats = MediaStats()
            )
        }
        if (hadAbLoop) clearABRepeat()

        val resolved = resolvePlayablePath(uriString)
        val targetPath = when (resolved) {
            is ResolvedSource.Ready -> resolved.path
            is ResolvedSource.Failed -> {
                closePendingClosePfd()
                _playbackState.update {
                    it.copy(
                        isBuffering = false,
                        errorKind = resolved.kind,
                        errorMessage = resolved.message
                    )
                }
                return
            }
        }

        val loadOk = synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return@synchronized false
            runCatching {
                if (isSurfaceAttached || startDetachedAudio) {
                    if (!isSurfaceAttached) {
                        mpv.setPropertyString("vo", "null")
                        mpv.setOptionString("force-window", "no")
                    }
                    val startOpt = if (pendingStartSec > 0.5) {
                        String.format(Locale.US, "%.2f", pendingStartSec)
                    } else {
                        "none"
                    }
                    mpv.setPropertyString("start", startOpt)
                    mpv.setPropertyDouble("video-zoom", 0.0)
                    mpv.setPropertyDouble("video-pan-x", 0.0)
                    mpv.setPropertyDouble("video-pan-y", 0.0)
                    mpv.command("loadfile", targetPath)
                    mpv.setPropertyBoolean("pause", false)
                    pendingFilePath = null
                } else {
                    pendingFilePath = targetPath
                }
            }.isSuccess
        }
        if (!loadOk) {
            closeActivePfd()
            closePendingClosePfd()
            _playbackState.update { st ->
                st.copy(
                    isBuffering = false,
                    errorKind = PlaybackErrorKind.ENGINE_ERROR,
                    errorMessage = "Playback failed to start for this video."
                )
            }
        }
    }

    private sealed class ResolvedSource {
        data class Ready(val path: String) : ResolvedSource()
        data class Failed(val kind: PlaybackErrorKind, val message: String) : ResolvedSource()
    }

    @Suppress("DEPRECATION")
    private fun resolvePlayablePath(uriString: String): ResolvedSource {
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase()

        if (scheme == null || scheme == "file") {
            val filePath = if (scheme == "file") parsed.path else uriString
            if (filePath.isNullOrBlank()) {
                return ResolvedSource.Failed(
                    PlaybackErrorKind.FILE_NOT_FOUND,
                    "Video file was not found."
                )
            }
            val file = File(filePath)
            if (!file.exists()) {
                return ResolvedSource.Failed(
                    PlaybackErrorKind.FILE_NOT_FOUND,
                    "Video file was not found. It may have been moved or deleted."
                )
            }
            if (!file.canRead()) {
                return ResolvedSource.Failed(
                    PlaybackErrorKind.PERMISSION_DENIED,
                    "Storage permission is required to read this video file."
                )
            }
            if (file.length() == 0L) {
                return ResolvedSource.Failed(
                    PlaybackErrorKind.CORRUPT_OR_UNSUPPORTED,
                    "This video file is empty or corrupted."
                )
            }
            return ResolvedSource.Ready(filePath)
        }

        if (scheme == "http") {
            return ResolvedSource.Failed(
                PlaybackErrorKind.ENGINE_ERROR,
                "Unencrypted HTTP streams are blocked. Please use HTTPS, RTSP, or RTMP."
            )
        }

        if (scheme in setOf("https", "rtsp", "rtmp")) {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val hasInternet = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                val net = cm?.activeNetwork
                val caps = net?.let { cm.getNetworkCapabilities(it) }
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            } else {
                @Suppress("DEPRECATION")
                cm?.activeNetworkInfo?.isConnected == true
            }
            if (!hasInternet) {
                return ResolvedSource.Failed(
                    PlaybackErrorKind.ENGINE_ERROR,
                    "No internet connection to stream this video."
                )
            }
            return ResolvedSource.Ready(uriString)
        }

        if (scheme != "content") {
            return ResolvedSource.Ready(uriString)
        }

        val isVault = VaultContentProvider.isVaultUri(parsed, context.packageName)
        var openError: Throwable? = null
        val pfd = try {
            context.contentResolver.openFileDescriptor(parsed, "r")
        } catch (t: Throwable) {
            openError = t
            null
        }
        if (pfd != null) {
            if (pfd.statSize == 0L) {
                runCatching { pfd.close() }
                return ResolvedSource.Failed(
                    PlaybackErrorKind.CORRUPT_OR_UNSUPPORTED,
                    "This video file is empty or corrupted."
                )
            }
            activeVideoPfd = pfd
            return ResolvedSource.Ready("fd://${pfd.fd}")
        }

        if (isVault) {
            return if (openError is SecurityException) {
                ResolvedSource.Failed(
                    PlaybackErrorKind.VAULT_LOCKED,
                    "Private Vault is locked. Unlock it to play this video."
                )
            } else {
                ResolvedSource.Failed(
                    PlaybackErrorKind.FILE_NOT_FOUND,
                    "Vault video file could not be opened."
                )
            }
        }

        // Fallback for Android 10 (legacy storage) / Android 11+ (All Files Access):
        // resolve real disk path via MediaStore _DATA if openFileDescriptor failed.
        if (parsed.authority == MediaStore.AUTHORITY) {
            val diskPath = runCatching {
                context.contentResolver.query(
                    parsed,
                    arrayOf(MediaStore.Video.Media.DATA),
                    null,
                    null,
                    null
                )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull()

            if (!diskPath.isNullOrBlank()) {
                val diskFile = File(diskPath)
                if (!diskFile.exists()) {
                    return ResolvedSource.Failed(
                        PlaybackErrorKind.FILE_NOT_FOUND,
                        "Video file was not found. It may have been moved or deleted."
                    )
                }
                if (diskFile.length() == 0L) {
                    return ResolvedSource.Failed(
                        PlaybackErrorKind.CORRUPT_OR_UNSUPPORTED,
                        "This video file is empty or corrupted."
                    )
                }
                val directPfd = runCatching {
                    ParcelFileDescriptor.open(diskFile, ParcelFileDescriptor.MODE_READ_ONLY)
                }.getOrNull()
                if (directPfd != null) {
                    activeVideoPfd = directPfd
                    return ResolvedSource.Ready("fd://${directPfd.fd}")
                }
                if (diskFile.canRead()) {
                    return ResolvedSource.Ready(diskPath)
                }
            } else {
                val rowExists = runCatching {
                    context.contentResolver.query(
                        parsed,
                        arrayOf(MediaStore.Video.Media._ID),
                        null,
                        null,
                        null
                    )?.use { it.moveToFirst() } ?: false
                }.getOrDefault(false)
                if (!rowExists) {
                    return ResolvedSource.Failed(
                        PlaybackErrorKind.FILE_NOT_FOUND,
                        "Video file was not found. It may have been moved or deleted."
                    )
                }
            }
        }

        return when {
            openError is SecurityException && parsed.authority != MediaStore.AUTHORITY -> {
                ResolvedSource.Failed(
                    PlaybackErrorKind.PERMISSION_DENIED,
                    "Permission expired for this external file. Re-open it from its original app."
                )
            }
            openError is SecurityException -> {
                ResolvedSource.Failed(
                    PlaybackErrorKind.PERMISSION_DENIED,
                    "Storage permission is required to play this video."
                )
            }
            openError is FileNotFoundException -> {
                ResolvedSource.Failed(
                    PlaybackErrorKind.FILE_NOT_FOUND,
                    "Video file was not found. It may have been moved or deleted."
                )
            }
            else -> {
                ResolvedSource.Failed(
                    PlaybackErrorKind.PERMISSION_DENIED,
                    "Unable to access this video file on device storage."
                )
            }
        }
    }

    fun togglePlayPause() {
        if (!isEngineInitialized || isDestroyed) return
        val currentlyPaused = _playbackState.value.isPaused
        if (_playbackState.value.isCompleted && currentlyPaused) {
            seekTo(0.0)
            withMpv { mpv.setPropertyBoolean("pause", false) }
            _playbackState.update { it.copy(isCompleted = false) }
        } else {
            withMpv { mpv.setPropertyBoolean("pause", !currentlyPaused) }
        }
    }

    fun setPaused(paused: Boolean) {
        withMpv { mpv.setPropertyBoolean("pause", paused) }
    }

    /**
     * Throttled keyframe preview during active seekbar/swipe scrubbing so frames update live with zero queue buildup.
     */
    fun seekPreview(seconds: Double) {
        if (!isEngineInitialized || isDestroyed) return
        val now = SystemClock.elapsedRealtime()
        if ((now - lastPreviewSeekMs) < SEEK_PREVIEW_THROTTLE_MS) return
        lastPreviewSeekMs = now
        val clamped = seconds.coerceAtLeast(0.0)
        lastEmittedPosSec = clamped
        lastSeekTargetSec = clamped
        seekLockUntilMs = now + SEEK_LOCK_WINDOW_MS
        _positionSec.value = clamped
        withMpv { mpv.command("seek", clamped.toString(), "absolute+keyframes") }
    }

    fun setExactSeek(enabled: Boolean) {
        exactSeekEnabled = enabled
        if (!isEngineInitialized || isDestroyed) return
        withMpv("hr-seek") { mpv.setPropertyString("hr-seek", if (enabled) "yes" else "no") }
    }

    fun seekTo(seconds: Double) {
        if (!isEngineInitialized || isDestroyed) return
        pendingResumeSeekSec = 0.0
        val now = SystemClock.elapsedRealtime()
        val clamped = seconds.coerceAtLeast(0.0)
        val exact = exactSeekEnabled
        lastPreviewSeekMs = 0L
        lastEmittedPosSec = clamped
        lastSeekTargetSec = clamped
        seekLockUntilMs = now + if (exact) EXACT_SEEK_LOCK_WINDOW_MS else SEEK_LOCK_WINDOW_MS
        _positionSec.value = clamped
        withMpv {
            mpv.command("seek", clamped.toString(), if (exact) "absolute+exact" else "absolute+keyframes")
        }
        if (_playbackState.value.isCompleted) {
            _playbackState.update { it.copy(isCompleted = false) }
        }
    }

    fun seekBy(deltaSeconds: Double) {
        if (!isEngineInitialized || isDestroyed) return
        val now = SystemClock.elapsedRealtime()
        val duration = _playbackState.value.durationSec
        val target = (_positionSec.value + deltaSeconds).let {
            if (duration > 0.0) it.coerceIn(0.0, duration) else it.coerceAtLeast(0.0)
        }
        val exact = exactSeekEnabled
        lastEmittedPosSec = target
        lastSeekTargetSec = target
        seekLockUntilMs = now + if (exact) EXACT_SEEK_LOCK_WINDOW_MS else SEEK_LOCK_WINDOW_MS
        _positionSec.value = target
        withMpv {
            mpv.command("seek", deltaSeconds.toString(), if (exact) "relative+exact" else "relative+keyframes")
        }
        if (_playbackState.value.isCompleted) {
            _playbackState.update { it.copy(isCompleted = false) }
        }
    }

    fun setSpeed(speed: Float) {
        if (!isEngineInitialized || isDestroyed) return
        val clamped = speed.coerceIn(0.25f, 4.0f)
        if (abs(_playbackState.value.speed - clamped) < 0.005f) return
        if (withMpv("speed") { mpv.setPropertyDouble("speed", clamped.toDouble()) }) {
            _playbackState.update { it.copy(speed = clamped) }
        }
    }

    fun setPitchCorrection(enabled: Boolean) {
        if (!isEngineInitialized || isDestroyed || _playbackState.value.audioPitchCorrection == enabled) return
        if (withMpv("audio-pitch-correction") { mpv.setPropertyString("audio-pitch-correction", if (enabled) "yes" else "no") }) {
            _playbackState.update { it.copy(audioPitchCorrection = enabled) }
        }
    }

    private fun resolveEffectiveHwdec(mode: DecoderMode, filtersActive: Boolean): String {
        return if (filtersActive && (mode == DecoderMode.HW || mode == DecoderMode.AUTO)) {
            DecoderMode.HW_PLUS.mpvValue
        } else {
            mode.mpvValue
        }
    }

    private fun reloadVideoDecoderLocked(resumePos: Double) {
        val reloaded = runCatching { mpv.command("video-reload") }.isSuccess
        if (!reloaded) {
            val activeVid = runCatching { mpv.getPropertyString("vid") }.getOrNull()
                ?.takeIf { it.isNotBlank() && it != "no" } ?: "auto"
            runCatching {
                mpv.setPropertyString("vid", "no")
                mpv.setPropertyString("vid", activeVid)
                if (resumePos > 0.5) {
                    val seekMode = if (exactSeekEnabled) "absolute+exact" else "absolute+keyframes"
                    mpv.command("seek", resumePos.toString(), seekMode)
                }
            }
        } else if (resumePos > 0.5) {
            pendingResumeSeekSec = resumePos
        }
    }

    fun setDecoderMode(mode: DecoderMode) {
        if (!isEngineInitialized || isDestroyed || _playbackState.value.decoderMode == mode) return
        requestedDecoder = mode
        val effectiveHwdec = resolveEffectiveHwdec(mode, anyVideoFiltersActive)
        val wasLoaded = _playbackState.value.isFileLoaded
        val resumePos = _positionSec.value.coerceAtLeast(0.0)
        synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return
            runCatching { mpv.setPropertyString("hwdec", effectiveHwdec) }
            if (wasLoaded) {
                reloadVideoDecoderLocked(resumePos)
            }
        }
        _playbackState.update { it.copy(decoderMode = mode) }
        if (wasLoaded) {
            postDelayed({ refreshStats(force = true) }, 450L)
        }
    }

    fun cycleDecoderMode(): DecoderMode {
        val modes = DecoderMode.entries
        val next = modes[(_playbackState.value.decoderMode.ordinal + 1) % modes.size]
        setDecoderMode(next)
        return next
    }

    fun setAspectMode(mode: AspectMode) {
        if (!isEngineInitialized || isDestroyed) return
        withMpv {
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
            mpv.setPropertyDouble("video-zoom", 0.0)
            mpv.setPropertyDouble("video-pan-x", 0.0)
            mpv.setPropertyDouble("video-pan-y", 0.0)
        }
        _playbackState.update { it.copy(aspectMode = mode) }
    }

    fun setVideoZoomAndPan(scale: Float, panXFrac: Float, panYFrac: Float) {
        if (!isEngineInitialized || isDestroyed) return
        val clampedScale = scale.coerceIn(0.5f, 4.0f)
        val zoomLog2 = log2(clampedScale.toDouble())
        val clampedPanX = panXFrac.toDouble().coerceIn(-1.5, 1.5)
        val clampedPanY = panYFrac.toDouble().coerceIn(-1.5, 1.5)
        withMpv("video-zoom-pan") {
            mpv.setPropertyDouble("video-zoom", zoomLog2)
            mpv.setPropertyDouble("video-pan-x", clampedPanX)
            mpv.setPropertyDouble("video-pan-y", clampedPanY)
        }
    }

    fun cycleAspectMode(): AspectMode {
        val modes = AspectMode.entries
        val next = modes[(_playbackState.value.aspectMode.ordinal + 1) % modes.size]
        setAspectMode(next)
        return next
    }

    fun setMpvVolume(percent: Int) {
        if (!isEngineInitialized || isDestroyed) return
        val clamped = percent.coerceIn(0, 200)
        if (_playbackState.value.mpvVolume == clamped) return
        if (withMpv("volume") { mpv.setPropertyInt("volume", clamped) }) {
            _playbackState.update { it.copy(mpvVolume = clamped) }
        }
    }

    fun selectAudioTrack(trackId: Int) {
        if (!isEngineInitialized || isDestroyed) return
        withMpv {
            if (trackId <= 0) mpv.setPropertyString("aid", "no")
            else mpv.setPropertyInt("aid", trackId)
        }
        refreshTracks()
    }

    fun selectSubtitleTrack(trackId: Int) {
        if (!isEngineInitialized || isDestroyed) return
        if (trackId <= 0) {
            subtitlesEnabled = false
            _subtitleText.value = ""
        } else {
            subtitlesEnabled = true
        }
        withMpv {
            if (trackId <= 0) mpv.setPropertyString("sid", "no")
            else mpv.setPropertyInt("sid", trackId)
        }
        refreshTracks()
    }

    private fun openReadFd(uri: Uri): ParcelFileDescriptor? {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path
            if (!path.isNullOrBlank()) {
                runCatching {
                    ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
                }.getOrNull()?.let { return it }
            }
        }
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")
        }.getOrNull()
    }

    fun addExternalSubtitle(uri: Uri, select: Boolean = true): Boolean {
        if (!isEngineInitialized || isDestroyed) return false
        val pfd = openReadFd(uri) ?: return false
        val ok = synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return@synchronized false
            runCatching { mpv.command("sub-add", "fd://${pfd.fd}", if (select) "select" else "cached") }.isSuccess
        }
        if (ok) {
            if (select) subtitlesEnabled = true
            externalSubPfds.add(pfd)
            refreshTracks()
        } else {
            runCatching { pfd.close() }
        }
        return ok
    }

    fun addExternalAudio(uri: Uri): Boolean {
        if (!isEngineInitialized || isDestroyed) return false
        val pfd = openReadFd(uri) ?: return false
        val ok = synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return@synchronized false
            runCatching { mpv.command("audio-add", "fd://${pfd.fd}", "select") }.isSuccess
        }
        if (ok) {
            externalAudioPfds.add(pfd)
            refreshTracks()
        } else {
            runCatching { pfd.close() }
        }
        return ok
    }

    fun setAudioDelay(seconds: Double) {
        if (!isEngineInitialized || isDestroyed) return
        val clamped = seconds.coerceIn(-10.0, 10.0)
        if (abs(_playbackState.value.audioDelaySec - clamped) < 0.005) return
        if (withMpv("audio-delay") { mpv.setPropertyDouble("audio-delay", clamped) }) {
            _playbackState.update { it.copy(audioDelaySec = clamped) }
        }
    }

    fun setSubtitleDelay(seconds: Double) {
        if (!isEngineInitialized || isDestroyed) return
        val clamped = seconds.coerceIn(-30.0, 30.0)
        if (abs(_playbackState.value.subDelaySec - clamped) < 0.005) return
        if (withMpv("sub-delay") { mpv.setPropertyDouble("sub-delay", clamped) }) {
            _playbackState.update { it.copy(subDelaySec = clamped) }
        }
    }

    fun setMuted(muted: Boolean) {
        if (!isEngineInitialized || isDestroyed) return
        if (withMpv("mute") { mpv.setPropertyBoolean("mute", muted) }) {
            _playbackState.update { it.copy(isMuted = muted) }
        }
    }

    fun toggleMute(): Boolean {
        val next = !_playbackState.value.isMuted
        setMuted(next)
        return next
    }

    fun setSubtitleSpeedPercent(percent: Int) {
        if (!isEngineInitialized || isDestroyed) return
        val clamped = percent.coerceIn(50, 200)
        if (withMpv("sub-speed") { mpv.setPropertyDouble("sub-speed", clamped / 100.0) }) {
            _playbackState.update { it.copy(subSpeedPercent = clamped) }
        }
    }

    fun setSubtitleStyling(fontSize: Int, position: Int, colorHex: String, bold: Boolean) {
        if (!isEngineInitialized || isDestroyed) return
        val clampedSize = fontSize.coerceIn(16, 80)
        val clampedPos = position.coerceIn(10, 100)
        withMpv {
            mpv.setPropertyInt("sub-font-size", clampedSize)
            mpv.setPropertyInt("sub-pos", clampedPos)
            mpv.setPropertyString("sub-bold", if (bold) "yes" else "no")
            if (nativeSubtitleRendering) {
                mpv.setPropertyString("sub-color", colorHex)
            } else {
                // Keep native libmpv captions invisible while Compose SubtitleOverlay draws them
                mpv.setPropertyString("sub-color", "#00000000")
                mpv.setPropertyString("sub-border-color", "#00000000")
                mpv.setPropertyString("sub-shadow-color", "#00000000")
                mpv.setPropertyString("sub-back-color", "#00000000")
                mpv.setPropertyDouble("sub-border-size", 0.0)
                mpv.setPropertyDouble("sub-shadow-offset", 0.0)
            }
        }
        _playbackState.update { it.copy(subFontSize = clampedSize, subPosition = clampedPos) }
    }

    fun setSubtitleStyle(
        fontSizeSp: Int,
        positionPercent: Int,
        colorHex: String,
        bold: Boolean,
        outlineDp: Float,
        dropShadow: Boolean,
        boxOpacity: Float,
        bottomMarginDp: Int,
        assOverride: Boolean = false
    ) {
        if (!isEngineInitialized || isDestroyed) return
        val mpvFontSize = (fontSizeSp * 2.1f).toInt().coerceIn(20, 100)
        val pos = positionPercent.coerceIn(10, 100)
        val backAlpha = (boxOpacity.coerceIn(0f, 1f) * 255f).toInt()
        val backHex = String.format(Locale.US, "#%02X000000", backAlpha)
        val borderSize = (outlineDp * 1.4f).coerceIn(0f, 8f).toDouble()
        val shadowOffset = if (dropShadow) 1.5 else 0.0
        val marginY = (bottomMarginDp * 0.9f).toInt().coerceIn(0, 120)
        withMpv {
            mpv.setPropertyInt("sub-font-size", mpvFontSize)
            mpv.setPropertyInt("sub-pos", pos)
            mpv.setPropertyString("sub-bold", if (bold) "yes" else "no")
            mpv.setPropertyInt("sub-margin-y", marginY)
            if (nativeSubtitleRendering) {
                mpv.setPropertyString("sub-ass-override", if (assOverride) "force" else "no")
                mpv.setPropertyString("sub-color", colorHex)
                mpv.setPropertyString("sub-back-color", backHex)
                mpv.setPropertyDouble("sub-border-size", borderSize)
                mpv.setPropertyString("sub-border-color", if (borderSize > 0.05) "#FF000000" else "#00000000")
                mpv.setPropertyDouble("sub-shadow-offset", shadowOffset)
            } else {
                // Keep native libmpv captions invisible while Compose SubtitleOverlay draws them
                mpv.setPropertyString("sub-ass-override", "strip")
                mpv.setPropertyString("sub-color", "#00000000")
                mpv.setPropertyString("sub-border-color", "#00000000")
                mpv.setPropertyString("sub-shadow-color", "#00000000")
                mpv.setPropertyString("sub-back-color", "#00000000")
                mpv.setPropertyDouble("sub-border-size", 0.0)
                mpv.setPropertyDouble("sub-shadow-offset", 0.0)
            }
        }
        _playbackState.update { it.copy(subFontSize = mpvFontSize, subPosition = pos) }
    }

    fun setVideoRotate(degrees: Int) {
        if (!isEngineInitialized || isDestroyed) return
        val normalized = ((degrees % 360) + 360) % 360
        withMpv {
            mpv.setPropertyInt("video-rotate", normalized)
        }
    }

    fun setHorizontalFlip(enabled: Boolean) {
        if (!isEngineInitialized || isDestroyed) {
            isHorizontalFlip = enabled
            return
        }
        if (isHorizontalFlip == enabled) return
        val prevHwdec = resolveEffectiveHwdec(requestedDecoder, anyVideoFiltersActive)
        isHorizontalFlip = enabled
        val nextHwdec = resolveEffectiveHwdec(requestedDecoder, anyVideoFiltersActive)
        val shouldSwitchHwdec = prevHwdec != nextHwdec
        val wasLoaded = _playbackState.value.isFileLoaded
        val resumePos = _positionSec.value.coerceAtLeast(0.0)

        synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return
            if (shouldSwitchHwdec) {
                runCatching { mpv.setPropertyString("hwdec", nextHwdec) }
            }
            runCatching {
                val current = runCatching { mpv.getPropertyString("vf") }.getOrNull().orEmpty()
                val filters = current.split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.equals("hflip", ignoreCase = true) }
                    .toMutableList()
                if (enabled) filters.add("hflip")
                mpv.setPropertyString("vf", filters.joinToString(","))
            }
            if (shouldSwitchHwdec && wasLoaded) {
                reloadVideoDecoderLocked(resumePos)
            }
        }
        if (shouldSwitchHwdec && wasLoaded) {
            postDelayed({ refreshStats(force = true) }, 450L)
        }
    }

    fun setVideoOutputEnabled(enabled: Boolean) {
        if (!isEngineInitialized || isDestroyed) return
        synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return
            runCatching {
                if (enabled && isSurfaceAttached) {
                    mpv.setPropertyString("vo", "gpu")
                } else {
                    mpv.setPropertyString("vo", "null")
                }
            }
        }
    }

    fun setSoftwareFallback(enabled: Boolean) {
        withMpv { mpv.setPropertyString("hwdec-software-fallback", if (enabled) "yes" else "no") }
    }

    fun setFastLavcDecode(enabled: Boolean) {
        withMpv { mpv.setPropertyString("vd-lavc-fast", if (enabled) "yes" else "no") }
    }

    fun setPictureFilters(
        brightness: Int,
        contrast: Int,
        saturation: Int,
        gamma: Int,
        sharpness: Int
    ) {
        val clampedBrightness = brightness.coerceIn(-100, 100)
        val clampedContrast = contrast.coerceIn(-100, 100)
        val clampedSaturation = saturation.coerceIn(-100, 100)
        val clampedGamma = gamma.coerceIn(-100, 100)
        val clampedSharpness = sharpness.coerceIn(0, 100)
        val anyActive = clampedBrightness != 0 ||
            clampedContrast != 0 ||
            clampedSaturation != 0 ||
            clampedGamma != 0 ||
            clampedSharpness != 0
        val prevHwdec = resolveEffectiveHwdec(requestedDecoder, anyVideoFiltersActive)
        hasActivePictureFilters = anyActive
        val nextHwdec = resolveEffectiveHwdec(requestedDecoder, anyVideoFiltersActive)
        val shouldSwitchHwdec = prevHwdec != nextHwdec
        val wasLoaded = _playbackState.value.isFileLoaded
        val resumePos = _positionSec.value.coerceAtLeast(0.0)

        synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return
            if (shouldSwitchHwdec) {
                runCatching { mpv.setPropertyString("hwdec", nextHwdec) }
            }
            runCatching {
                mpv.setPropertyInt("brightness", clampedBrightness)
                mpv.setPropertyInt("contrast", clampedContrast)
                mpv.setPropertyInt("saturation", clampedSaturation)
                mpv.setPropertyInt("gamma", clampedGamma)
                mpv.setPropertyDouble("sharpen", (clampedSharpness / 25.0))
            }
            if (shouldSwitchHwdec && wasLoaded) {
                reloadVideoDecoderLocked(resumePos)
            }
        }
        if (shouldSwitchHwdec && wasLoaded) {
            postDelayed({ refreshStats(force = true) }, 450L)
        }
    }

    fun setDeinterlace(mode: String) {
        val safe = if (mode in setOf("no", "yes", "auto")) mode else "no"
        withMpv { mpv.setPropertyString("deinterlace", safe) }
    }

    fun setEqualizer(enabled: Boolean, preampDb: Float, bandsDb: List<Float>) {
        setAudioFilters(enabled, preampDb, bandsDb, loudnessNormalization = lastLoudnessNormalization)
    }

    fun setAudioFilters(
        eqEnabled: Boolean,
        preampDb: Float,
        bandsDb: List<Float>,
        loudnessNormalization: Boolean
    ) {
        lastLoudnessNormalization = loudnessNormalization
        withMpv {
            val freqs = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
            val filters = buildList {
                if (loudnessNormalization) {
                    add("dynaudnorm=f=150:g=15:p=0.9")
                }
                if (eqEnabled) {
                    if (abs(preampDb) >= 0.1f) {
                        add(String.format(java.util.Locale.US, "volume=%.1fdB", preampDb.coerceIn(-20f, 20f)))
                    }
                    bandsDb.take(10).forEachIndexed { idx, gain ->
                        if (abs(gain) >= 0.1f) {
                            add(
                                String.format(
                                    java.util.Locale.US,
                                    "equalizer=f=%d:width_type=o:width=1:g=%.1f",
                                    freqs[idx],
                                    gain.coerceIn(-20f, 20f)
                                )
                            )
                        }
                    }
                }
            }
            val chain = if (filters.isEmpty()) "" else "lavfi=[${filters.joinToString(",")}]"
            mpv.setPropertyString("af", chain)
        }
    }

    fun setLoopMode(mode: LoopMode) {
        if (!isEngineInitialized || isDestroyed || _playbackState.value.loopMode == mode) return
        if (withMpv("loop-file") { mpv.setPropertyString("loop-file", if (mode == LoopMode.ONE) "inf" else "no") }) {
            _playbackState.update { it.copy(loopMode = mode) }
        }
    }

    fun toggleABRepeatPoint() {
        if (!isEngineInitialized || isDestroyed) return
        val state = _playbackState.value
        val pos = _positionSec.value
        when {
            state.abRepeatA == null -> {
                withMpv { mpv.setPropertyDouble("ab-loop-a", pos) }
                _playbackState.update { it.copy(abRepeatA = pos, abRepeatB = null) }
            }
            state.abRepeatB == null -> {
                val b = maxOf(pos, state.abRepeatA + 0.5)
                withMpv { mpv.setPropertyDouble("ab-loop-b", b) }
                _playbackState.update { it.copy(abRepeatB = b) }
            }
            else -> clearABRepeat()
        }
    }

    fun setABRepeatA() {
        if (!isEngineInitialized || isDestroyed) return
        val pos = _positionSec.value
        val prevB = _playbackState.value.abRepeatB
        val keepB = prevB?.takeIf { it > pos + 0.5 }
        withMpv {
            mpv.setPropertyDouble("ab-loop-a", pos)
            if (keepB == null && prevB != null) {
                mpv.setPropertyString("ab-loop-b", "no")
            }
        }
        _playbackState.update { state ->
            state.copy(abRepeatA = pos, abRepeatB = keepB)
        }
    }

    fun setABRepeatB() {
        if (!isEngineInitialized || isDestroyed) return
        val pos = _positionSec.value
        val state = _playbackState.value
        val a = state.abRepeatA ?: 0.0
        val b = maxOf(pos, a + 0.5)
        if (state.abRepeatA == null) {
            withMpv { mpv.setPropertyDouble("ab-loop-a", a) }
        }
        withMpv { mpv.setPropertyDouble("ab-loop-b", b) }
        _playbackState.update { it.copy(abRepeatA = a, abRepeatB = b) }
    }

    fun clearABRepeat() {
        if (!isEngineInitialized || isDestroyed) return
        withMpv {
            mpv.setPropertyString("ab-loop-a", "no")
            mpv.setPropertyString("ab-loop-b", "no")
        }
        _playbackState.update { it.copy(abRepeatA = null, abRepeatB = null) }
    }

    fun captureFrame(maxDimension: Int = 1080): Bitmap? {
        synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return null
            return runCatching { mpv.grabThumbnail(maxDimension) }.getOrNull()
        }
    }

    /**
     * Heavy JNI call — invoked ONLY when tracks actually change or a file finishes loading.
     */
    private fun refreshTracks() {
        val tracks = synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return
            runCatching { parseMpvTrackList(mpv.getPropertyNode("track-list")) }
                .getOrDefault(emptyList())
        }
        val subTracks = tracks.filter { it.type == "sub" }
        if (subTracks.isNotEmpty()) {
            val hasSelectedSub = subTracks.any { it.isSelected }
            subtitlesEnabled = hasSelectedSub
            if (!hasSelectedSub && _subtitleText.value.isNotEmpty()) {
                _subtitleText.value = ""
            }
        }
        _playbackState.update { it.copy(tracks = tracks) }
    }

    fun refreshTelemetry() = refreshStats(force = true)

    /**
     * Lightweight scalar telemetry refresh — throttled so stats queries never stutter UI.
     */
    private fun refreshStats(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && (now - lastStatsRefreshMs) < STATS_THROTTLE_MS) return
        lastStatsRefreshMs = now

        val stats = synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return
            runCatching {
                val videoCodec = mpv.getPropertyString("video-codec").orEmpty().ifBlank { "—" }
                val audioCodec = mpv.getPropertyString("audio-codec-name").orEmpty().ifBlank { "—" }
                val rawW = mpv.getPropertyInt("video-params/w") ?: 0
                val rawH = mpv.getPropertyInt("video-params/h") ?: 0
                val rotate = ((mpv.getPropertyInt("video-params/rotate") ?: 0) % 360 + 360) % 360
                val w = if (rotate == 90 || rotate == 270) rawH else rawW
                val h = if (rotate == 90 || rotate == 270) rawW else rawH
                val fps = mpv.getPropertyDouble("estimated-vf-fps") ?: 0.0
                val hwdec = mpv.getPropertyString("hwdec-current").orEmpty().ifBlank { "sw" }
                val channels = mpv.getPropertyString("audio-params/channel-count").orEmpty().ifBlank { "—" }
                val cache = mpv.getPropertyDouble("demuxer-cache-duration") ?: 0.0
                val bitrate = ((mpv.getPropertyDouble("video-bitrate") ?: 0.0) / 1000.0).toLong()

                MediaStats(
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
            }.getOrNull()
        } ?: return
        _playbackState.update { it.copy(stats = stats) }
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
            "video-params/w", "video-params/h" -> {
                if (_playbackState.value.isFileLoaded) refreshStats(force = false)
            }
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        when (property) {
            "pause" -> if (_playbackState.value.isPaused != value) {
                _playbackState.update { it.copy(isPaused = value) }
            }
            "mute" -> if (_playbackState.value.isMuted != value) {
                _playbackState.update { it.copy(isMuted = value) }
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
        when (property) {
            "sub-text" -> {
                val nextText = if (subtitlesEnabled) value else ""
                if (_subtitleText.value != nextText) {
                    _subtitleText.value = nextText
                }
            }
            "hwdec-current", "video-codec", "audio-codec-name" -> {
                if (_playbackState.value.isFileLoaded) refreshStats(force = false)
            }
        }
    }

    override fun eventProperty(property: String, value: Double) {
        when (property) {
            "time-pos" -> {
                val now = SystemClock.elapsedRealtime()
                if (now < seekLockUntilMs) {
                    val target = lastSeekTargetSec
                    val tolerance = if (exactSeekEnabled) 0.5 else 2.5
                    if (target == null || abs(value - target) > tolerance) {
                        return
                    }
                    seekLockUntilMs = 0L
                    lastSeekTargetSec = null
                } else if (lastSeekTargetSec != null) {
                    lastSeekTargetSec = null
                }
                if (pendingStartSec > 0.5 && !_playbackState.value.isFileLoaded && value < (pendingStartSec - 2.0)) {
                    return
                }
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
            "sub-speed" -> {
                val pct = (value * 100.0).toInt().coerceIn(50, 200)
                if (_playbackState.value.subSpeedPercent != pct) {
                    _playbackState.update { it.copy(subSpeedPercent = pct) }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: MPVNode) {
        if (property == "track-list") refreshTracks()
    }

    override fun event(eventId: Int, data: MPVNode) {
        if (isDestroyed || !isEngineInitialized) return
        when (eventId) {
            MPV.mpvEvent.MPV_EVENT_START_FILE -> {
                closePendingClosePfd()
                awaitLoadResultForCurrentFile = true
                _subtitleText.value = ""
                _playbackState.update {
                    it.copy(
                        isBuffering = true,
                        isCompleted = false,
                        errorKind = PlaybackErrorKind.NONE,
                        errorMessage = null
                    )
                }
            }
            MPV.mpvEvent.MPV_EVENT_FILE_LOADED -> {
                awaitLoadResultForCurrentFile = false
                _playbackState.update {
                    it.copy(
                        isFileLoaded = true,
                        isBuffering = false,
                        isCompleted = false,
                        errorKind = PlaybackErrorKind.NONE,
                        errorMessage = null
                    )
                }
                val startAt = pendingStartSec
                pendingStartSec = 0.0
                withMpv { mpv.setPropertyString("start", "none") }
                if (startAt > 0.5) {
                    val actualPos = synchronized(mpvLock) {
                        if (!isEngineInitialized || isDestroyed) null
                        else runCatching { mpv.getPropertyDouble("time-pos") }.getOrNull()
                    }
                    if (actualPos == null || abs(actualPos - startAt) > 2.0) {
                        seekTo(startAt)
                        pendingResumeSeekSec = startAt
                    } else {
                        pendingResumeSeekSec = 0.0
                        lastEmittedPosSec = actualPos
                        _positionSec.value = actualPos
                    }
                }
                refreshTracks()
                refreshStats(force = true)
            }
            MPV.mpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                _playbackState.update { it.copy(isBuffering = false) }
                val verifySec = pendingResumeSeekSec
                if (verifySec > 0.5) {
                    pendingResumeSeekSec = 0.0
                    val actualPos = synchronized(mpvLock) {
                        if (!isEngineInitialized || isDestroyed) null
                        else runCatching { mpv.getPropertyDouble("time-pos") }.getOrNull()
                    }
                    if (actualPos == null || abs(actualPos - verifySec) > 3.0) {
                        seekTo(verifySec)
                    }
                }
            }
            MPV.mpvEvent.MPV_EVENT_END_FILE -> {
                _subtitleText.value = ""
                // MPV end-file reason: 0=EOF, 2=STOP, 3=QUIT, 4=ERROR, 5=REDIRECT
                val endReason = runCatching {
                    data["reason"]?.asInt()?.toInt()
                        ?: data["reason"]?.asString()?.lowercase()?.let {
                            when (it) {
                                "eof" -> 0
                                "stop" -> 2
                                "quit" -> 3
                                "error" -> 4
                                "redirect" -> 5
                                else -> null
                            }
                        }
                }.getOrNull()
                val isStopOrRedirect = endReason == 2 || endReason == 3 || endReason == 5
                val failedBeforeLoad = !isStopOrRedirect &&
                    awaitLoadResultForCurrentFile &&
                    !_playbackState.value.isFileLoaded &&
                    _playbackState.value.errorMessage == null
                if (!isStopOrRedirect) {
                    awaitLoadResultForCurrentFile = false
                }
                if (failedBeforeLoad) {
                    val isNetworkStream = lastLoadScheme in setOf("http", "https", "rtsp", "rtmp")
                    _playbackState.update {
                        it.copy(
                            isBuffering = false,
                            errorKind = if (isNetworkStream) PlaybackErrorKind.ENGINE_ERROR else PlaybackErrorKind.CORRUPT_OR_UNSUPPORTED,
                            errorMessage = if (isNetworkStream) {
                                "Unable to connect or stream this online video."
                            } else {
                                "This video appears to be corrupted or uses an unsupported format."
                            }
                        )
                    }
                } else {
                    _playbackState.update { it.copy(isBuffering = false) }
                }
            }
        }
    }

    fun releaseEngine() {
        val shouldDestroy = synchronized(mpvLock) {
            if (!isEngineInitialized || isDestroyed) return
            isDestroyed = true
            pendingFilePath = null
            if (isSurfaceAttached) {
                isSurfaceAttached = false
                runCatching {
                    mpv.setPropertyString("vo", "null")
                    mpv.setPropertyString("force-window", "no")
                    mpv.detachSurface()
                }
            }
            isEngineInitialized = false
            runCatching { mpv.removeObserver(this) }
            true
        }
        if (!shouldDestroy) return
        closeActivePfd()
        closePendingClosePfd()
        closeExternalSubPfds()
        // Destroy outside mpvLock so the native event thread cannot deadlock waiting on mpvLock
        runCatching { destroy() }
    }

    private fun closeActivePfd() {
        runCatching { activeVideoPfd?.close() }
        activeVideoPfd = null
    }

    private fun closePendingClosePfd() {
        runCatching { pendingClosePfd?.close() }
        pendingClosePfd = null
    }

    private fun closeExternalSubPfds() {
        externalSubPfds.forEach { pfd -> runCatching { pfd.close() } }
        externalSubPfds.clear()
        externalAudioPfds.forEach { pfd -> runCatching { pfd.close() } }
        externalAudioPfds.clear()
    }

    companion object {
        private const val TAG = "KinoXMpvView"
        @Volatile
        private var assetsCopied: Boolean = false
        private const val STATS_THROTTLE_MS = 800L
        private const val POS_UPDATE_DELTA_SEC = 0.20
        private const val SEEK_PREVIEW_THROTTLE_MS = 85L
        private const val SEEK_LOCK_WINDOW_MS = 350L
        private const val EXACT_SEEK_LOCK_WINDOW_MS = 850L

        fun prewarmAssets(context: Context) {
            if (assetsCopied) return
            val appCtx = context.applicationContext
            Thread {
                if (!assetsCopied) {
                    synchronized(KinoXMpvView::class.java) {
                        if (!assetsCopied) {
                            if (runCatching { Utils.copyAssets(appCtx) }.isSuccess) {
                                assetsCopied = true
                            }
                        }
                    }
                }
            }.apply {
                name = "kinox-mpv-assets"
                isDaemon = true
                start()
            }
        }
    }
}
