package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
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
 * Reliable video thumbnail fetcher using Android's OS-cached MediaStore.loadThumbnail on API 29+
 * with automatic fallback to MediaMetadataRetriever frame extraction for short/SAF/file videos.
 */
class VideoThumbnailFetcher(
    private val context: Context,
    private val uri: Uri,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? = THUMB_SEMAPHORE.withPermit {
        withContext(Dispatchers.IO) {
            val widthPx = (options.size.width as? Dimension.Pixels)?.px?.coerceIn(240, 640) ?: 360
            val heightPx = (options.size.height as? Dimension.Pixels)?.px?.coerceIn(135, 360) ?: 240

            // 1. Check persistent fallback cache first (instant load for previously decoded 10-bit/HDR/MKV files)
            VideoThumbCache.readCached(context, uri)?.let { cached ->
                return@withContext DrawableResult(
                    drawable = cached.toDrawable(context.resources),
                    isSampled = true,
                    dataSource = DataSource.DISK
                )
            }

            // 2. Try fast OS-cached MediaStore thumbnail
            val fromMediaStore = loadViaMediaStore(widthPx, heightPx)
            val fromRetriever = if (fromMediaStore == null) {
                loadViaRetriever(widthPx, heightPx, useFileDescriptor = false)
                    ?: (if (uri.scheme.equals("content", ignoreCase = true)) {
                        loadViaRetriever(widthPx, heightPx, useFileDescriptor = true)
                    } else null)
            } else null

            // 3. Fallback to headless libmpv/FFmpeg software decoder for 10-bit HEVC, HDR, Dolby Vision & heavy MKVs
            val raw = fromMediaStore
                ?: fromRetriever
                ?: VideoThumbCache.extractViaMpv(context, uri, widthPx, heightPx)
                ?: return@withContext null

            val bitmap = ensureSoftwareBitmap(raw) ?: return@withContext null

            // Persist non-MediaStore frames so heavy videos never re-decode on future launches
            if (fromMediaStore == null && fromRetriever != null) {
                VideoThumbCache.saveCached(context, uri, bitmap, notifyUi = false)
            }

            DrawableResult(
                drawable = bitmap.toDrawable(context.resources),
                isSampled = true,
                dataSource = DataSource.DISK
            )
        }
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
        val targetSizes = listOf(
            Size(maxOf(widthPx, 360), maxOf(heightPx, 240)),
            Size(512, 384)
        )
        for (size in targetSizes) {
            val bmp = runCatching {
                context.contentResolver.loadThumbnail(uri, size, null)
            }.getOrNull()
            if (bmp != null && !bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
                return bmp
            }
        }
        return null
    }

    private fun loadViaRetriever(
        widthPx: Int,
        heightPx: Int,
        useFileDescriptor: Boolean
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        var pfd: android.os.ParcelFileDescriptor? = null
        return try {
            val scheme = uri.scheme.orEmpty().lowercase()
            when {
                scheme == "file" && !uri.path.isNullOrBlank() -> {
                    retriever.setDataSource(uri.path)
                }
                scheme == "content" && useFileDescriptor -> {
                    pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
                    retriever.setDataSource(pfd.fileDescriptor)
                }
                scheme == "content" -> {
                    retriever.setDataSource(context, uri)
                }
                else -> return null
            }

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val preferredTimeUs = when {
                durationMs > 3_000L -> minOf(2_000L, durationMs / 5L) * 1_000L
                durationMs > 500L -> (durationMs / 3L) * 1_000L
                else -> 0L
            }
            val candidateTimesUs = linkedSetOf(preferredTimeUs, 1_000_000L, 0L, -1L)

            for (timeUs in candidateTimesUs) {
                val frame = extractFrame(retriever, timeUs, widthPx, heightPx)
                if (frame != null) return frame
            }
            runCatching { retriever.frameAtTime }.getOrNull()?.let { raw ->
                scaleBitmapDown(raw, widthPx, heightPx)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { pfd?.close() }
        }
    }

    private fun extractFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        widthPx: Int,
        heightPx: Int
    ): Bitmap? {
        val syncOptions = intArrayOf(
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            MediaMetadataRetriever.OPTION_PREVIOUS_SYNC,
            MediaMetadataRetriever.OPTION_NEXT_SYNC
        )
        // First try scaled extraction (API 27+) across sync modes
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            for (option in syncOptions) {
                val scaled = try {
                    retriever.getScaledFrameAtTime(timeUs, option, widthPx, heightPx)
                } catch (_: Throwable) {
                    null
                }
                if (scaled != null && !scaled.isRecycled && scaled.width > 0 && scaled.height > 0) {
                    return scaled
                }
            }
        }
        // Fallback: unscaled decode + safe software downscale (fixes OEM failures on 1080p/4K/HEVC)
        val fallbackOptions = intArrayOf(
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            MediaMetadataRetriever.OPTION_PREVIOUS_SYNC,
            MediaMetadataRetriever.OPTION_CLOSEST
        )
        for (option in fallbackOptions) {
            val raw = try {
                retriever.getFrameAtTime(timeUs, option)
            } catch (_: OutOfMemoryError) {
                System.gc()
                null
            } catch (_: Throwable) {
                null
            }
            if (raw != null && !raw.isRecycled && raw.width > 0 && raw.height > 0) {
                return scaleBitmapDown(raw, widthPx, heightPx)
            }
        }
        return null
    }

    private fun scaleBitmapDown(raw: Bitmap, widthPx: Int, heightPx: Int): Bitmap? {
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
            } catch (_: OutOfMemoryError) {
                raw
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
