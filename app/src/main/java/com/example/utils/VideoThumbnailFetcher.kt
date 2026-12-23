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
            val widthPx = (options.size.width as? Dimension.Pixels)?.px?.coerceIn(160, 640) ?: 320
            val heightPx = (options.size.height as? Dimension.Pixels)?.px?.coerceIn(90, 360) ?: 180

            val bitmap = loadViaMediaStore(widthPx, heightPx)
                ?: loadViaRetriever(widthPx, heightPx)
                ?: return@withContext null

            DrawableResult(
                drawable = bitmap.toDrawable(context.resources),
                isSampled = true,
                dataSource = DataSource.DISK
            )
        }
    }

    private fun loadViaMediaStore(widthPx: Int, heightPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (!uri.scheme.equals("content", ignoreCase = true)) return null
        if (!uri.authority.equals(MediaStore.AUTHORITY, ignoreCase = true)) return null
        return runCatching {
            context.contentResolver.loadThumbnail(uri, Size(widthPx, heightPx), null)
        }.getOrNull()
    }

    private fun loadViaRetriever(widthPx: Int, heightPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val scheme = uri.scheme.orEmpty().lowercase()
            when {
                scheme == "file" && !uri.path.isNullOrBlank() -> retriever.setDataSource(uri.path)
                scheme == "content" -> retriever.setDataSource(context, uri)
                else -> return null
            }

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val preferredTimeUs = when {
                durationMs > 3_000L -> minOf(2_000L, durationMs / 5L) * 1_000L
                durationMs > 500L -> (durationMs / 3L) * 1_000L
                else -> 0L
            }

            extractFrame(retriever, preferredTimeUs, widthPx, heightPx)
                ?: extractFrame(retriever, 0L, widthPx, heightPx)
                ?: extractFrame(retriever, -1L, widthPx, heightPx)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        widthPx: Int,
        heightPx: Int
    ): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    widthPx,
                    heightPx
                )
            } else {
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: return@runCatching null
                val maxW = widthPx.coerceAtLeast(1)
                val maxH = heightPx.coerceAtLeast(1)
                if (raw.width > maxW || raw.height > maxH) {
                    val scale = minOf(maxW.toFloat() / raw.width, maxH.toFloat() / raw.height)
                    val dstW = (raw.width * scale).toInt().coerceAtLeast(1)
                    val dstH = (raw.height * scale).toInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(raw, dstW, dstH, true)
                    if (scaled !== raw) raw.recycle()
                    scaled
                } else {
                    raw
                }
            }
        }.getOrNull()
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
            "ts", "m2ts", "3gp", "mpg", "mpeg", "ogv", "vob", "rmvb"
        )
    }
}
