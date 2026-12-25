package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import com.example.data.vault.VaultContentProvider
import `is`.xyz.mpv.MPV
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Persistent JPEG disk cache for video thumbnails that Android's system MediaStore /
 * MediaMetadataRetriever cannot decode (e.g., 10-bit HEVC, HDR/Dolby Vision, large MKVs),
 * plus a single-threaded offscreen libmpv (FFmpeg software) fallback extractor.
 */
object VideoThumbCache {
    private const val TAG = "VideoThumbCache"
    private const val CACHE_DIR_NAME = "video_thumbs_fallback"
    private const val MAX_LOAD_WAIT_MS = 10_000L
    private const val MAX_SEEK_WAIT_MS = 3_500L
    private const val POLL_INTERVAL_MS = 80L

    private val mpvExtractSemaphore = Semaphore(1)

    private val _updatedUris = MutableStateFlow<Map<String, Int>>(emptyMap())
    val updatedUris: StateFlow<Map<String, Int>> = _updatedUris.asStateFlow()

    fun cacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }

    fun clear(context: Context) {
        runCatching { File(context.applicationContext.cacheDir, CACHE_DIR_NAME).deleteRecursively() }
        _updatedUris.value = emptyMap()
    }

    fun getCachedFile(context: Context, uri: Uri): File =
        File(cacheDir(context), "${hashKey(uri.toString())}.jpg")

    fun hasCached(context: Context, uri: Uri): Boolean {
        if (VaultContentProvider.isVaultUri(uri, context.packageName)) return false
        val file = getCachedFile(context, uri)
        return file.exists() && file.length() > 256L
    }

    fun readCached(context: Context, uri: Uri): Bitmap? {
        if (VaultContentProvider.isVaultUri(uri, context.packageName)) return null
        val file = getCachedFile(context, uri)
        if (!file.exists() || file.length() <= 256L) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            ?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
    }

    fun saveCached(context: Context, uri: Uri, bitmap: Bitmap, notifyUi: Boolean = false): Boolean {
        if (VaultContentProvider.isVaultUri(uri, context.packageName)) return false
        val safeBmp = toSoftwareCopyIfNeeded(bitmap) ?: return false
        val target = getCachedFile(context, uri)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        val saved = runCatching {
            FileOutputStream(tmp).use { out ->
                safeBmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
                out.flush()
            }
            if (tmp.exists() && tmp.length() > 256L) {
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            } else {
                tmp.delete()
                false
            }
        }.getOrDefault(false)
        if (safeBmp !== bitmap) runCatching { safeBmp.recycle() }
        if (!saved) runCatching { tmp.delete() }
        if (saved && notifyUi) {
            val key = uri.toString()
            _updatedUris.update { current ->
                current + (key to ((current[key] ?: 0) + 1))
            }
        }
        return saved
    }

    fun isMostlyDarkFrame(bmp: Bitmap): Boolean {
        if (bmp.isRecycled || bmp.width < 8 || bmp.height < 8) return true
        return runCatching {
            var totalLuma = 0L
            var samples = 0
            val cols = 5
            val rows = 5
            for (r in 1..rows) {
                val y = (bmp.height * r) / (rows + 1)
                for (c in 1..cols) {
                    val x = (bmp.width * c) / (cols + 1)
                    val pixel = bmp.getPixel(x, y)
                    val red = (pixel shr 16) and 0xFF
                    val green = (pixel shr 8) and 0xFF
                    val blue = pixel and 0xFF
                    totalLuma += (red * 299L + green * 587L + blue * 114L) / 1000L
                    samples++
                }
            }
            samples > 0 && (totalLuma / samples) < 12L
        }.getOrDefault(false)
    }

    /**
     * Single-threaded offscreen libmpv (FFmpeg software) extractor using an offscreen
     * SurfaceTexture + `vo=gpu` + `hwdec=no` + `grabThumbnail()`.
     * Works reliably for 10-bit HEVC, HDR/Dolby Vision, AV1, and large MKVs where Android's
     * system MediaMetadataRetriever returns null.
     */
    suspend fun extractViaMpv(
        context: Context,
        uri: Uri,
        maxWidth: Int,
        maxHeight: Int
    ): Bitmap? = mpvExtractSemaphore.withPermit {
        if (VaultContentProvider.isVaultUri(uri, context.packageName)) return@withPermit null
        readCached(context, uri)?.let { return@withPermit it }

        val appCtx = context.applicationContext
        val maxDim = maxOf(maxWidth, maxHeight).coerceIn(240, 420)
        val surfW = maxWidth.coerceIn(160, 420)
        val surfH = maxHeight.coerceIn(90, 280)

        var pfd: ParcelFileDescriptor? = null
        var surfaceTexture: SurfaceTexture? = null
        var surface: Surface? = null
        var mpv: MPV? = null
        var bestFrame: Bitmap? = null

        return@withPermit try {
            val sourcePath = when (uri.scheme.orEmpty().lowercase()) {
                "file" -> uri.path?.takeIf { File(it).exists() } ?: return@withPermit null
                "content" -> {
                    pfd = appCtx.contentResolver.openFileDescriptor(uri, "r") ?: return@withPermit null
                    "fd://${pfd.fd}"
                }
                else -> return@withPermit null
            }

            val configDir = File(appCtx.filesDir, "mpv_thumb_cfg").apply { mkdirs() }.absolutePath
            val mpvCacheDir = File(appCtx.cacheDir, "mpv_thumb_cache").apply { mkdirs() }.absolutePath

            val st = SurfaceTexture(0).apply {
                setDefaultBufferSize(surfW, surfH)
            }
            surfaceTexture = st
            val surf = Surface(st)
            surface = surf

            val instance = MPV(appCtx, configDir, mpvCacheDir)
            mpv = instance

            // Apply runtime properties (safe after MPV constructor calls nativeInit)
            instance.setPropertyString("vo", "gpu")
            instance.setPropertyString("gpu-context", "android")
            instance.setPropertyString("gpu-api", "opengl")
            instance.setPropertyString("opengl-es", "yes")
            instance.setPropertyString("gpu-sw", "yes")
            instance.setPropertyString("gpu-debug", "no")
            instance.setPropertyString("hwdec", "no")
            instance.setPropertyString("ao", "null")
            instance.setPropertyString("aid", "no")
            instance.setPropertyString("sid", "no")
            instance.setPropertyString("sub-auto", "no")
            instance.setPropertyString("load-scripts", "no")
            instance.setPropertyString("vd-lavc-threads", "2")
            instance.setPropertyString("hr-seek", "no")
            instance.setPropertyString("cache", "no")
            instance.setPropertyString("demuxer-readahead-secs", "2")
            instance.setPropertyString("demuxer-max-bytes", "4194304")
            instance.setPropertyString("msg-level", "all=no")
            instance.setPropertyString("keep-open", "yes")
            instance.setPropertyBoolean("mute", true)
            instance.setPropertyString("start", "10%")
            instance.attachSurface(surf)
            instance.setPropertyBoolean("pause", false)

            instance.command("loadfile", sourcePath)

            // Wait until libmpv actually opens the file and decodes a video frame (never abort on initial core-idle!)
            val loaded = waitForDecodedVideoFrame(instance, MAX_LOAD_WAIT_MS)
            if (loaded) {
                instance.setPropertyBoolean("pause", true)
                Thread.sleep(100L)
                bestFrame = grabSoftwareThumbnail(instance, maxDim)

                // If the grabbed frame is missing or mostly black, seek forward once or twice and retry
                val retryPercents = listOf("22", "4", "0")
                for (pct in retryPercents) {
                    val current = bestFrame
                    if (current != null && !isMostlyDarkFrame(current)) break

                    val prevPos = runCatching { instance.getPropertyDouble("time-pos") }.getOrNull() ?: -1.0
                    instance.command("seek", pct, "absolute-percent+keyframes")
                    instance.setPropertyBoolean("pause", false)
                    waitAfterSeek(instance, prevPos, MAX_SEEK_WAIT_MS)
                    instance.setPropertyBoolean("pause", true)
                    Thread.sleep(90L)

                    val retryBmp = grabSoftwareThumbnail(instance, maxDim)
                    if (retryBmp != null) {
                        val replace = current == null || !isMostlyDarkFrame(retryBmp)
                        if (replace) {
                            if (current != null && current !== retryBmp) runCatching { current.recycle() }
                            bestFrame = retryBmp
                        } else {
                            runCatching { retryBmp.recycle() }
                        }
                    }
                }
            } else {
                Log.w(TAG, "libmpv timed out waiting for decoded frame: $uri")
            }

            if (bestFrame != null) {
                saveCached(appCtx, uri, bestFrame, notifyUi = false)
            }
            bestFrame
        } catch (t: Throwable) {
            Log.w(TAG, "libmpv fallback thumbnail failed for $uri", t)
            bestFrame?.let { runCatching { it.recycle() } }
            null
        } finally {
            // Strictly detach & close MPV BEFORE releasing the backing Surface/SurfaceTexture
            mpv?.let { instance ->
                runCatching { instance.setPropertyString("vo", "null") }
                runCatching { instance.detachSurface() }
                runCatching { instance.close() }
            }
            runCatching { surface?.release() }
            runCatching { surfaceTexture?.release() }
            runCatching { pfd?.close() }
        }
    }

    private fun waitForDecodedVideoFrame(instance: MPV, timeoutMs: Long): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        var sawMediaPath = false
        while (SystemClock.elapsedRealtime() < deadline) {
            val activePath = runCatching { instance.getPropertyString("path") }.getOrNull()
            if (!activePath.isNullOrBlank()) {
                sawMediaPath = true
            }
            val videoW = runCatching { instance.getPropertyInt("video-params/w") }.getOrNull() ?: 0
            val voConfigured = runCatching { instance.getPropertyBoolean("vo-configured") }.getOrNull() == true
            val timePos = runCatching { instance.getPropertyDouble("time-pos") }.getOrNull()
            if (videoW > 0 && voConfigured && timePos != null && timePos >= 0.0) {
                return true
            }
            if (sawMediaPath) {
                val eof = runCatching { instance.getPropertyBoolean("eof-reached") }.getOrNull() == true
                val idle = runCatching { instance.getPropertyBoolean("core-idle") }.getOrNull() == true
                if (eof) return videoW > 0
                if (idle && activePath.isNullOrBlank()) return false
            }
            Thread.sleep(POLL_INTERVAL_MS)
        }
        return (runCatching { instance.getPropertyInt("video-params/w") }.getOrNull() ?: 0) > 0
    }

    private fun waitAfterSeek(instance: MPV, previousPosSec: Double, timeoutMs: Long) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        Thread.sleep(100L)
        while (SystemClock.elapsedRealtime() < deadline) {
            val seeking = runCatching { instance.getPropertyBoolean("seeking") }.getOrNull() == true
            val pos = runCatching { instance.getPropertyDouble("time-pos") }.getOrNull() ?: previousPosSec
            if (!seeking && (previousPosSec < 0.0 || kotlin.math.abs(pos - previousPosSec) > 0.2)) {
                Thread.sleep(80L)
                return
            }
            Thread.sleep(POLL_INTERVAL_MS)
        }
    }

    private fun grabSoftwareThumbnail(instance: MPV, maxDim: Int): Bitmap? {
        val raw = runCatching { instance.grabThumbnail(maxDim) }.getOrNull() ?: return null
        if (raw.isRecycled || raw.width <= 0 || raw.height <= 0) return null
        return toSoftwareCopyIfNeeded(raw)
    }

    private fun toSoftwareCopyIfNeeded(bmp: Bitmap): Bitmap? {
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
            runCatching {
                bmp.copy(Bitmap.Config.ARGB_8888, false)
            }.getOrNull()
        } else {
            bmp
        }
    }

    private fun hashKey(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return buildString(24) {
            for (i in 0 until 12) {
                append(String.format("%02x", digest[i]))
            }
        }
    }
}
