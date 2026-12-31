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

    fun trimMemory(level: Int) {
        @Suppress("DEPRECATION")
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        ) {
            failedUris.clear()
            Log.d(TAG, "Trimmed in-memory video thumbnail cache (level=$level)")
        }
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

    fun removeCached(context: Context, uri: Uri) {
        val file = getCachedFile(context, uri)
        if (file.exists()) {
            runCatching { file.delete() }
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        if (tmp.exists()) {
            runCatching { tmp.delete() }
        }
        clearFailed(uri)
        val key = uri.toString()
        _updatedUris.update { current -> current - key }
    }

    fun hasCached(context: Context, uri: Uri): Boolean {
        if (VaultContentProvider.isVaultUri(uri, context.packageName)) return false
        val file = getCachedFile(context, uri)
        return file.exists() && file.length() > 256L
    }

    fun readCached(context: Context, uri: Uri): Bitmap? {
        if (VaultContentProvider.isVaultUri(uri, context.packageName)) return null
        val file = getCachedFile(context, uri)
        if (!file.exists() || file.length() <= 256L) return null
        val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            ?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
            ?: return null
        if (isMostlyDarkFrame(decoded)) {
            runCatching { decoded.recycle() }
            runCatching { file.delete() }
            return null
        }
        return decoded
    }

    fun saveCached(context: Context, uri: Uri, bitmap: Bitmap, notifyUi: Boolean = false): Boolean {
        if (VaultContentProvider.isVaultUri(uri, context.packageName)) return false
        val safeBmp = toSoftwareCopyIfNeeded(bitmap) ?: return false
        if (isMostlyDarkFrame(safeBmp)) {
            if (safeBmp !== bitmap) runCatching { safeBmp.recycle() }
            return false
        }
        clearFailed(uri)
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

    /**
     * Evaluates the inner content region (ignoring top/bottom cinemascope letterbox bars)
     * so solid black frames, broken hardware decoder surfaces, and black intro credits are rejected.
     */
    fun isMostlyDarkFrame(bmp: Bitmap): Boolean {
        if (bmp.isRecycled || bmp.width < 8 || bmp.height < 8) return true
        return runCatching {
            var totalLuma = 0L
            var maxLuma = 0L
            var brightSamples = 0
            var samples = 0
            val cols = 6
            val rows = 6
            for (r in 0 until rows) {
                val yFrac = 0.18f + (0.64f * r / (rows - 1))
                val y = (bmp.height * yFrac).toInt().coerceIn(0, bmp.height - 1)
                for (c in 0 until cols) {
                    val xFrac = 0.15f + (0.70f * c / (cols - 1))
                    val x = (bmp.width * xFrac).toInt().coerceIn(0, bmp.width - 1)
                    val pixel = bmp.getPixel(x, y)
                    val red = (pixel shr 16) and 0xFF
                    val green = (pixel shr 8) and 0xFF
                    val blue = pixel and 0xFF
                    val luma = (red * 299L + green * 587L + blue * 114L) / 1000L
                    totalLuma += luma
                    if (luma > maxLuma) maxLuma = luma
                    if (luma >= 26L) brightSamples++
                    samples++
                }
            }
            if (samples == 0) return@runCatching true
            val avgLuma = totalLuma / samples
            (avgLuma < 12L && maxLuma < 32L) || (avgLuma < 8L && brightSamples <= 2)
        }.getOrDefault(false)
    }

    /**
     * Picks seek timestamps deep enough to skip black intros/studio logos:
     * ~6 to 9 minutes into long movies/episodes, scaling proportionally for shorter videos.
     */
    fun pickCandidateTimesMs(durationMs: Long): List<Long> {
        if (durationMs <= 0L) {
            return listOf(360_000L, 0L)
        }
        val maxValidMs = (durationMs - 1_000L).coerceAtLeast(0L)
        val rawCandidates = when {
            durationMs >= 25L * 60_000L -> listOf(
                360_000L,               // 6 minutes (skips 2-min black intros/credits)
                540_000L,               // 9 minutes
                (durationMs * 25L) / 100L
            )
            durationMs >= 12L * 60_000L -> listOf(
                minOf(300_000L, (durationMs * 30L) / 100L), // up to 5 minutes
                (durationMs * 45L) / 100L,
                (durationMs * 18L) / 100L
            )
            durationMs >= 3L * 60_000L -> listOf(
                maxOf(90_000L, (durationMs * 25L) / 100L),
                (durationMs * 48L) / 100L,
                (durationMs * 12L) / 100L
            )
            durationMs >= 15_000L -> listOf(
                (durationMs * 25L) / 100L,
                (durationMs * 50L) / 100L,
                2_000L
            )
            durationMs > 2_000L -> listOf(
                durationMs / 3L,
                (durationMs * 2L) / 3L,
                0L
            )
            else -> listOf(0L)
        }
        return rawCandidates
            .map { it.coerceIn(0L, maxValidMs) }
            .distinct()
    }

    /**
     * Native FFmpeg CPU extractor via MediaThumbnailRetriever (libmediainfo.so backed by
     * libmpv's FFmpeg 9 shared libraries). Zero GL surface, zero MPV instance overhead.
     */
    suspend fun extractViaFfmpeg(
        context: Context,
        uri: Uri,
        maxWidth: Int,
        maxHeight: Int,
        allowCache: Boolean = true
    ): Bitmap? = ffmpegExtractSemaphore.withPermit {
        val isVault = VaultContentProvider.isVaultUri(uri, context.packageName)
        val shouldUseCache = allowCache && !isVault
        if (shouldUseCache) {
            readCached(context, uri)?.let { return@withPermit it }
        }
        if (isFailed(uri)) return@withPermit null

        ensureNativeLibsLoaded()

        val appCtx = context.applicationContext
        val targetW = maxWidth.coerceIn(240, 480)
        val targetH = maxHeight.coerceIn(135, 320)

        var brightFrame: Bitmap? = null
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
                val candidatesMs = pickCandidateTimesMs(durationMs)

                for (timeMs in candidatesMs) {
                    val bmp = extractAndScale(retriever, targetW, targetH) {
                        getFrameAtTime(timeMs * 1_000L)
                    } ?: continue

                    if (!isMostlyDarkFrame(bmp)) {
                        brightFrame = bmp
                        break
                    } else {
                        runCatching { bmp.recycle() }
                    }
                }

                if (brightFrame == null && durationMs <= 0L) {
                    val idxBmp = extractAndScale(retriever, targetW, targetH) {
                        getFrameAtIndex(0)
                    }
                    if (idxBmp != null) {
                        if (!isMostlyDarkFrame(idxBmp)) {
                            brightFrame = idxBmp
                        } else {
                            runCatching { idxBmp.recycle() }
                        }
                    }
                }
            }

            val result = brightFrame
            if (result != null && shouldUseCache) {
                saveCached(appCtx, uri, result, notifyUi = false)
            } else if (result == null && allowCache) {
                markFailed(uri)
            }
            result
        } catch (t: Throwable) {
            Log.w(TAG, "FFmpeg thumbnail extraction failed for $uri", t)
            brightFrame?.let { runCatching { it.recycle() } }
            markFailed(uri)
            null
        }
    }

    /**
     * Direct FFmpeg frame extractor for private vault temp files without touching any plaintext disk cache.
     */
    suspend fun extractViaFfmpegFileNoCache(
        filePath: String,
        maxWidth: Int,
        maxHeight: Int
    ): Bitmap? = ffmpegExtractSemaphore.withPermit {
        val file = File(filePath)
        if (!file.exists() || !file.isFile) return@withPermit null
        ensureNativeLibsLoaded()
        val targetW = maxWidth.coerceIn(240, 480)
        val targetH = maxHeight.coerceIn(135, 320)
        var brightFrame: Bitmap? = null
        return@withPermit try {
            MediaThumbnailRetriever().use { retriever ->
                retriever.setDataSource(filePath)
                val durationMs = runCatching { retriever.durationMillis }.getOrDefault(0L)
                val candidatesMs = pickCandidateTimesMs(durationMs)
                for (timeMs in candidatesMs) {
                    val bmp = extractAndScale(retriever, targetW, targetH) {
                        getFrameAtTime(timeMs * 1_000L)
                    } ?: continue
                    if (!isMostlyDarkFrame(bmp)) {
                        brightFrame = bmp
                        break
                    } else {
                        runCatching { bmp.recycle() }
                    }
                }
                if (brightFrame == null) {
                    val idxBmp = extractAndScale(retriever, targetW, targetH) {
                        getFrameAtIndex(0)
                    }
                    if (idxBmp != null) {
                        brightFrame = idxBmp
                    }
                }
            }
            brightFrame
        } catch (t: Throwable) {
            Log.w(TAG, "FFmpeg vault thumbnail extraction failed", t)
            brightFrame?.let { runCatching { it.recycle() } }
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
        } catch (_: Exception) {
            raw
        }
    }

    private fun ensureNativeLibsLoaded() {
        if (nativeLibsLoaded) return
        synchronized(this) {
            if (nativeLibsLoaded) return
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
