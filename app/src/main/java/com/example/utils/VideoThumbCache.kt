package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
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
 * plus a single-threaded headless libmpv (FFmpeg) software fallback extractor.
 */
object VideoThumbCache {
    private const val CACHE_DIR_NAME = "video_thumbs_fallback"
    private const val TMP_OUT_PREFIX = "mpv_thumb_"
    private const val MAX_EXTRACT_WAIT_MS = 9_000L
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
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return false
        val target = getCachedFile(context, uri)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        val saved = runCatching {
            FileOutputStream(tmp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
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
     * Headless single-frame software extractor powered by libmpv/FFmpeg (`vo=image`, `frames=1`).
     * Runs strictly one extraction at a time to stay light on memory and CPU.
     */
    suspend fun extractViaMpv(
        context: Context,
        uri: Uri,
        maxWidth: Int,
        maxHeight: Int
    ): Bitmap? = mpvExtractSemaphore.withPermit {
        if (VaultContentProvider.isVaultUri(uri, context.packageName)) return@withPermit null
        // Double-check cache in case another request populated it while waiting on the semaphore
        readCached(context, uri)?.let { return@withPermit it }

        val appCtx = context.applicationContext
        val outDir = File(appCtx.cacheDir, "$TMP_OUT_PREFIX${System.nanoTime()}").apply { mkdirs() }
        var pfd: ParcelFileDescriptor? = null
        var mpv: MPV? = null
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
            val startCandidates = listOf("10%", "0")
            var extracted: Bitmap? = null
            for (startPos in startCandidates) {
                outDir.listFiles()?.forEach { runCatching { it.delete() } }
                val instance = MPV(appCtx, configDir, mpvCacheDir)
                mpv = instance
                instance.setOptionString("vo", "image")
                instance.setOptionString("vo-image-outdir", outDir.absolutePath)
                instance.setOptionString("vo-image-format", "jpg")
                instance.setOptionString("vo-image-jpeg-quality", "86")
                instance.setOptionString("frames", "1")
                instance.setOptionString("hwdec", "no")
                instance.setOptionString("ao", "null")
                instance.setOptionString("aid", "no")
                instance.setOptionString("sid", "no")
                instance.setOptionString("sub-auto", "no")
                instance.setOptionString("load-scripts", "no")
                instance.setOptionString("vd-lavc-threads", "2")
                instance.setOptionString("cache", "no")
                instance.setOptionString("demuxer-readahead-secs", "2")
                instance.setOptionString("demuxer-max-bytes", "4194304")
                instance.setOptionString("msg-level", "all=no")
                instance.setOptionString("keep-open", "no")
                instance.setOptionString("start", startPos)
                instance.setPropertyBoolean("pause", false)

                instance.command("loadfile", sourcePath)

                val deadline = SystemClock.elapsedRealtime() + MAX_EXTRACT_WAIT_MS
                var frameFile: File? = null
                var voVerified = false
                while (SystemClock.elapsedRealtime() < deadline) {
                    val candidate = outDir.listFiles()
                        ?.firstOrNull { it.isFile && it.name.endsWith(".jpg", ignoreCase = true) && it.length() > 512L }
                    if (candidate != null) {
                        Thread.sleep(40L)
                        frameFile = candidate
                        break
                    }
                    if (!voVerified) {
                        val activeVo = runCatching { instance.getPropertyString("current-vo") }.getOrNull()
                        if (!activeVo.isNullOrBlank()) {
                            voVerified = true
                            if (activeVo != "image") {
                                break
                            }
                        }
                    }
                    val eof = runCatching { instance.getPropertyBoolean("eof-reached") }.getOrNull() == true
                    val idle = runCatching { instance.getPropertyBoolean("core-idle") }.getOrNull() == true
                    val pathProp = runCatching { instance.getPropertyString("path") }.getOrNull()
                    if (eof || (idle && pathProp.isNullOrBlank())) {
                        Thread.sleep(60L)
                        frameFile = outDir.listFiles()
                            ?.firstOrNull { it.isFile && it.name.endsWith(".jpg", ignoreCase = true) && it.length() > 512L }
                        break
                    }
                    Thread.sleep(POLL_INTERVAL_MS)
                }

                runCatching { instance.close() }
                mpv = null

                if (frameFile != null) {
                    val decoded = decodeSampledFile(frameFile, maxWidth, maxHeight)
                    if (decoded != null) {
                        if (!isMostlyDarkFrame(decoded) || startPos == "0") {
                            extracted = decoded
                            break
                        } else {
                            extracted = decoded
                        }
                    }
                }
            }

            if (extracted != null) {
                saveCached(appCtx, uri, extracted, notifyUi = false)
            }
            extracted
        } catch (_: Throwable) {
            null
        } finally {
            mpv?.let { runCatching { it.close() } }
            runCatching { pfd?.close() }
            runCatching { outDir.deleteRecursively() }
        }
    }

    private fun decodeSampledFile(file: File, maxWidth: Int, maxHeight: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            val reqW = maxWidth.coerceAtLeast(160)
            val reqH = maxHeight.coerceAtLeast(90)
            while ((bounds.outWidth / (sample * 2)) >= reqW && (bounds.outHeight / (sample * 2)) >= reqH) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            if (raw.width > reqW * 2 || raw.height > reqH * 2) {
                val scale = minOf(reqW.toFloat() / raw.width, reqH.toFloat() / raw.height)
                val dstW = (raw.width * scale).toInt().coerceAtLeast(1)
                val dstH = (raw.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(raw, dstW, dstH, true)
                if (scaled !== raw) raw.recycle()
                scaled
            } else {
                raw
            }
        }.getOrNull()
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
