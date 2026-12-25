package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.example.data.vault.VaultContentProvider
import io.github.anilbeesetti.nextlib.mediainfo.MediaThumbnailRetriever
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Collections

/**
 * Persistent JPEG disk cache, bounded negative cache, and native FFmpeg CPU extractor
 * (via nextlib-mediainfo sharing mpv's FFmpeg 9 shared libraries) for video thumbnails
 * that Android's MediaStore / MediaMetadataRetriever cannot decode (10-bit HEVC, HDR/DV, MKV).
 */
object VideoThumbCache {
    private const val TAG = "VideoThumbCache"
    private const val CACHE_DIR_NAME = "video_thumbs_fallback"
    private const val MAX_FAILED_CACHE_ENTRIES = 256
    private const val FAILED_CACHE_TTL_MS = 10L * 60L * 1000L

    private val ffmpegExtractSemaphore = Semaphore(2)

    @Volatile
    private var nativeLibsLoaded = false

    private val failedUris: MutableMap<String, Long> = Collections.synchronizedMap(
        object : LinkedHashMap<String, Long>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
                size > MAX_FAILED_CACHE_ENTRIES
        }
    )

    private val _updatedUris = MutableStateFlow<Map<String, Int>>(emptyMap())
    val updatedUris: StateFlow<Map<String, Int>> = _updatedUris.asStateFlow()

    fun cacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }

    fun clear(context: Context) {
        runCatching { File(context.applicationContext.cacheDir, CACHE_DIR_NAME).deleteRecursively() }
        failedUris.clear()
        _updatedUris.value = emptyMap()
    }

    fun isFailed(uri: Uri): Boolean {
        val key = uri.toString()
        val recordedAt = failedUris[key] ?: return false
        val expired = SystemClock.elapsedRealtime() - recordedAt > FAILED_CACHE_TTL_MS
        if (expired) {
            failedUris.remove(key)
            return false
        }
        return true
    }

    fun markFailed(uri: Uri) {
        failedUris[uri.toString()] = SystemClock.elapsedRealtime()
    }

    fun clearFailed(uri: Uri) {
        failedUris.remove(uri.toString())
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
        clearFailed(uri)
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
     * Native FFmpeg CPU extractor via MediaThumbnailRetriever (libmediainfo.so backed by
     * libmpv's FFmpeg 9 shared libraries). Zero GL surface, zero MPV instance overhead.
     */
    suspend fun extractViaFfmpeg(
        context: Context,
        uri: Uri,
        maxWidth: Int,
        maxHeight: Int
    ): Bitmap? = ffmpegExtractSemaphore.withPermit {
        val isVault = VaultContentProvider.isVaultUri(uri, context.packageName)
        if (!isVault) {
            readCached(context, uri)?.let { return@withPermit it }
        }
        if (isFailed(uri)) return@withPermit null

        ensureNativeLibsLoaded()

        val appCtx = context.applicationContext
        val targetW = maxWidth.coerceIn(240, 480)
        val targetH = maxHeight.coerceIn(135, 320)

        var bestFrame: Bitmap? = null
        return@withPermit try {
            MediaThumbnailRetriever().use { retriever ->
                val scheme = uri.scheme.orEmpty().lowercase()
                when (scheme) {
                    "file" -> {
                        val path = uri.path?.takeIf { File(it).exists() } ?: return@withPermit null
                        retriever.setDataSource(path)
                    }
                    "content" -> {
                        retriever.setDataSource(appCtx, uri)
                    }
                    else -> return@withPermit null
                }

                val durationMs = runCatching { retriever.durationMillis }.getOrDefault(0L)
                val primaryTimeUs = when {
                    durationMs > 3_000L -> (durationMs / 10L).coerceIn(1_500L, 12_000L) * 1_000L
                    durationMs > 500L -> (durationMs / 3L) * 1_000L
                    else -> 0L
                }

                bestFrame = extractAndScale(retriever, targetW, targetH) {
                    getFrameAtTime(primaryTimeUs)
                }

                if (bestFrame == null || isMostlyDarkFrame(bestFrame)) {
                    val secondaryBmp = if (primaryTimeUs > 0L) {
                        extractAndScale(retriever, targetW, targetH) { getFrameAtTime(0L) }
                    } else {
                        null
                    } ?: extractAndScale(retriever, targetW, targetH) { getFrameAtIndex(0) }

                    if (secondaryBmp != null) {
                        if (bestFrame == null || !isMostlyDarkFrame(secondaryBmp)) {
                            bestFrame?.let { runCatching { it.recycle() } }
                            bestFrame = secondaryBmp
                        } else {
                            runCatching { secondaryBmp.recycle() }
                        }
                    }
                }
            }

            val result = bestFrame
            if (result != null && !isVault) {
                saveCached(appCtx, uri, result, notifyUi = false)
            } else if (result == null) {
                markFailed(uri)
            }
            result
        } catch (t: Throwable) {
            Log.w(TAG, "FFmpeg thumbnail extraction failed for $uri", t)
            bestFrame?.let { runCatching { it.recycle() } }
            markFailed(uri)
            null
        }
    }

    private inline fun extractAndScale(
        retriever: MediaThumbnailRetriever,
        targetW: Int,
        targetH: Int,
        block: MediaThumbnailRetriever.() -> Bitmap?
    ): Bitmap? {
        val raw = runCatching { retriever.block() }.getOrNull() ?: return null
        if (raw.isRecycled || raw.width <= 0 || raw.height <= 0) return null
        val soft = toSoftwareCopyIfNeeded(raw) ?: return null
        if (soft !== raw) runCatching { raw.recycle() }
        return scaleBitmapDown(soft, targetW, targetH)
    }

    private fun scaleBitmapDown(raw: Bitmap, maxW: Int, maxH: Int): Bitmap {
        if (raw.width <= maxW && raw.height <= maxH) return raw
        return try {
            val scale = minOf(maxW.toFloat() / raw.width, maxH.toFloat() / raw.height)
            val dstW = (raw.width * scale).toInt().coerceAtLeast(1)
            val dstH = (raw.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(raw, dstW, dstH, true)
            if (scaled !== raw) runCatching { raw.recycle() }
            scaled
        } catch (_: Throwable) {
            raw
        }
    }

    private fun ensureNativeLibsLoaded() {
        if (nativeLibsLoaded) return
        synchronized(this) {
            if (nativeLibsLoaded) return
            // Preload FFmpeg libraries in dependency order before libmediainfo.so loads
            val libs = arrayOf("avutil", "swresample", "avcodec", "avformat", "swscale")
            for (lib in libs) {
                runCatching { System.loadLibrary(lib) }
            }
            nativeLibsLoaded = true
        }
    }

    private fun toSoftwareCopyIfNeeded(bmp: Bitmap): Bitmap? {
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
            runCatching { bmp.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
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
