package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Size
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import coil.size.Dimension
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * 3-Tier Video Thumbnail Pipeline:
 * - Tier 1 (Zero wait, no semaphore): Disk fallback cache & Android MediaStore OS thumbnail cache
 *   (dark/blank frames rejected so 10-bit HEVC or black-intro thumbnails auto-upgrade to Tier 3).
 * - Tier 2 (Fast system lane, 3 permits, max 2 keyframe tries): Hardware MediaMetadataRetriever
 *   seeking 5-10 min into long videos and rejecting black/blank frames.
 * - Tier 3 (Dedicated FFmpeg CPU lane, 2 permits, outside Tier 2): Native FFmpeg extraction
 *   for 10-bit HEVC, HDR/Dolby Vision, AV1, and large MKV files.
 */
class VideoThumbnailFetcher(
    private val context: Context,
    private val uri: Uri,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val widthPx = (options.size.width as? Dimension.Pixels)?.px?.coerceIn(240, 640) ?: 360
        val heightPx = (options.size.height as? Dimension.Pixels)?.px?.coerceIn(135, 360) ?: 240

        // Tier 1: Instant disk cache or negative cache (no semaphore contention)
        VideoThumbCache.readCached(context, uri)?.let { cached ->
            ensureSoftwareBitmap(cached)?.let { safe ->
                return@withContext DrawableResult(
                    drawable = safe.toDrawable(context.resources),
                    isSampled = true,
                    dataSource = DataSource.DISK
                )
            }
        }
        if (VideoThumbCache.isFailed(uri)) return@withContext null

        // Tier 1b: Instant OS MediaStore cache on API 29+ (reject dark/blank OS frames!)
        loadViaMediaStore(widthPx, heightPx)?.let { mediaStoreBmp ->
            ensureSoftwareBitmap(mediaStoreBmp)?.let { safe ->
                if (!VideoThumbCache.isMostlyDarkFrame(safe)) {
                    return@withContext DrawableResult(
                        drawable = safe.toDrawable(context.resources),
                        isSampled = true,
                        dataSource = DataSource.DISK
                    )
                } else {
                    runCatching { safe.recycle() }
                }
            }
        }

        // Tier 2: Fast MediaMetadataRetriever (max 2 keyframe attempts, rejecting black frames)
        val fastBitmap = THUMB_SEMAPHORE.withPermit {
            VideoThumbCache.readCached(context, uri)?.let { cached ->
                ensureSoftwareBitmap(cached)?.let { return@withPermit it }
            }
            val retrieved = loadViaRetrieverFast(widthPx, heightPx) ?: return@withPermit null
            val safe = ensureSoftwareBitmap(retrieved) ?: return@withPermit null
            if (VideoThumbCache.isMostlyDarkFrame(safe)) {
                runCatching { safe.recycle() }
                return@withPermit null
            }
            VideoThumbCache.saveCached(context, uri, safe, notifyUi = false)
            safe
        }

        // Tier 3: Dedicated native FFmpeg CPU lane (runs outside THUMB_SEMAPHORE)
        val bitmap = fastBitmap
            ?: VideoThumbCache.extractViaFfmpeg(context, uri, widthPx, heightPx)
                ?.let { ensureSoftwareBitmap(it) }
                ?.takeIf { bmp ->
                    if (VideoThumbCache.isMostlyDarkFrame(bmp)) {
                        runCatching { bmp.recycle() }
                        false
                    } else {
                        true
                    }
                }
            ?: run {
                VideoThumbCache.markFailed(uri)
                return@withContext null
            }

        DrawableResult(
            drawable = bitmap.toDrawable(context.resources),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    private fun ensureSoftwareBitmap(bmp: Bitmap): Bitmap? {
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
            runCatching {
                val copy = bmp.copy(Bitmap.Config.ARGB_8888, false)
                if (copy != null && copy !== bmp) bmp.recycle()
                copy
            }.getOrNull()
        } else {
            bmp
        }
    }

    private fun loadViaMediaStore(widthPx: Int, heightPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (!uri.scheme.equals("content", ignoreCase = true)) return null
        if (!uri.authority.equals(MediaStore.AUTHORITY, ignoreCase = true)) return null
        val targetSize = Size(maxOf(widthPx, 360), maxOf(heightPx, 240))
        val bmp = runCatching {
            context.contentResolver.loadThumbnail(uri, targetSize, null)
        }.getOrNull()
        return bmp?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
    }

    private fun loadViaRetrieverFast(widthPx: Int, heightPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        var pfd: ParcelFileDescriptor? = null
        return try {
            val scheme = uri.scheme.orEmpty().lowercase()
            when (scheme) {
                "file" -> {
                    val path = uri.path?.takeIf { it.isNotBlank() } ?: return null
                    retriever.setDataSource(path)
                }
                "content" -> {
                    try {
                        retriever.setDataSource(context, uri)
                    } catch (_: Throwable) {
                        pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
                        retriever.setDataSource(pfd.fileDescriptor)
                    }
                }
                else -> return null
            }

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val candidatesMs = VideoThumbCache.pickCandidateTimesMs(durationMs).take(2)

            for (timeMs in candidatesMs) {
                val frame = extractKeyframeFast(retriever, timeMs * 1_000L, widthPx, heightPx)
                    ?: continue
                val soft = ensureSoftwareBitmap(frame) ?: continue
                if (!VideoThumbCache.isMostlyDarkFrame(soft)) {
                    return soft
                } else {
                    runCatching { soft.recycle() }
                }
            }
            null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { pfd?.close() }
        }
    }

    private fun extractKeyframeFast(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        widthPx: Int,
        heightPx: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val scaled = runCatching {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    widthPx,
                    heightPx
                )
            }.getOrNull()
            if (scaled != null && !scaled.isRecycled && scaled.width > 0 && scaled.height > 0) {
                return scaled
            }
        }
        val raw = runCatching {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull()
        if (raw != null && !raw.isRecycled && raw.width > 0 && raw.height > 0) {
            return scaleBitmapDown(raw, widthPx, heightPx)
        }
        return null
    }

    private fun scaleBitmapDown(raw: Bitmap, widthPx: Int, heightPx: Int): Bitmap {
        val maxW = widthPx.coerceAtLeast(1)
        val maxH = heightPx.coerceAtLeast(1)
        return if (raw.width > maxW || raw.height > maxH) {
            try {
                val scale = minOf(maxW.toFloat() / raw.width, maxH.toFloat() / raw.height)
                val dstW = (raw.width * scale).toInt().coerceAtLeast(1)
                val dstH = (raw.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(raw, dstW, dstH, true)
                if (scaled !== raw) raw.recycle()
                scaled
            } catch (_: Throwable) {
                raw
            }
        } else {
            raw
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val scheme = data.scheme.orEmpty().lowercase()
            if (scheme != "content" && scheme != "file") return null

            val isMediaStoreVideo = scheme == "content" &&
                data.authority.equals(MediaStore.AUTHORITY, ignoreCase = true) &&
                data.path.orEmpty().contains("/video/")
            val ext = data.lastPathSegment.orEmpty().substringAfterLast('.', "").lowercase()
            val isVideoExt = ext in VIDEO_EXTENSIONS
            val mime = if (scheme == "content" && !isMediaStoreVideo && !isVideoExt) {
                runCatching { context.contentResolver.getType(data) }.getOrNull().orEmpty().lowercase()
            } else ""
            val isVideoMime = mime.startsWith("video/")

            return if (isMediaStoreVideo || isVideoExt || isVideoMime) {
                VideoThumbnailFetcher(context, data, options)
            } else {
                null
            }
        }
    }

    companion object {
        private val THUMB_SEMAPHORE = Semaphore(3)
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v",
            "ts", "m2ts", "mts", "3gp", "3g2", "mpg", "mpeg", "ogv",
            "vob", "rmvb", "asf", "divx", "f4v"
        )
    }
}
