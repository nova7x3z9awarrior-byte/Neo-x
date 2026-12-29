package com.example.music.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.core.net.toUri
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Unique request key per audio track so two tracks in the same folder or with
 * missing/shared album metadata never share or display unrelated artwork.
 */
data class TrackArtworkRequest(
    val trackUri: String?,
    val maxSizePx: Int = 280
)

/**
 * Two-tone ambient gradient extracted strictly from a track's own embedded artwork.
 */
data class ArtworkAmbientPalette(
    val topColor: Color,
    val bottomColor: Color
)

/**
 * Dual-density blurred artwork pair derived from the track's own cover art:
 * - [medium]: aspect-preserving soft blur for seamless sharp-to-glass transition
 * - [heavy]: deep luminous liquid frosted glass backdrop filling the entire player
 */
data class PlayerGlassBackdrops(
    val medium: ImageBitmap,
    val heavy: ImageBitmap
)

object TrackArtworkLoader {
    @Volatile
    private var cachedLoader: ImageLoader? = null
    private val missingArtworkCache = LruCache<String, Boolean>(192)
    private val ambientPaletteCache = LruCache<String, ArtworkAmbientPalette>(64)
    private val blurredBackdropCache = LruCache<String, PlayerGlassBackdrops>(12)
    private val firstArtworkCache = LruCache<String, String>(256)

    internal fun isKnownMissing(uriKey: String): Boolean = synchronized(missingArtworkCache) {
        missingArtworkCache.get(uriKey) == true
    }

    internal fun markMissing(uriKey: String) {
        synchronized(missingArtworkCache) {
            missingArtworkCache.put(uriKey, true)
        }
    }

    internal fun clearMissing(uriKey: String) {
        synchronized(missingArtworkCache) {
            missingArtworkCache.remove(uriKey)
        }
    }

    internal fun getCachedPalette(uriKey: String): ArtworkAmbientPalette? =
        synchronized(ambientPaletteCache) { ambientPaletteCache.get(uriKey) }

    internal fun putCachedPalette(uriKey: String, palette: ArtworkAmbientPalette) {
        synchronized(ambientPaletteCache) { ambientPaletteCache.put(uriKey, palette) }
    }

    fun clearAllCaches() {
        synchronized(missingArtworkCache) {
            missingArtworkCache.evictAll()
        }
        synchronized(ambientPaletteCache) {
            ambientPaletteCache.evictAll()
        }
        synchronized(blurredBackdropCache) {
            blurredBackdropCache.evictAll()
        }
        synchronized(firstArtworkCache) {
            firstArtworkCache.evictAll()
        }
        cachedLoader?.memoryCache?.clear()
    }

    /**
     * Resolves the first candidate track URI that actually contains embedded artwork,
     * caching both hits and misses ("") by [cacheKey] so scrolling album/artist/playlist
     * lists stays smooth and falls back cleanly to icons when none have artwork.
     */
    suspend fun findFirstArtworkUri(
        context: Context,
        cacheKey: String,
        candidateUris: List<String>
    ): String? {
        if (candidateUris.isEmpty()) return null
        val normalizedKey = "$cacheKey|${candidateUris.firstOrNull().orEmpty()}|${candidateUris.size}"
        synchronized(firstArtworkCache) {
            val cached = firstArtworkCache.get(normalizedKey)
            if (cached != null) return cached.ifEmpty { null }
        }
        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            val found = candidateUris.take(10).firstOrNull { uri ->
                uri.isNotBlank() &&
                    !isKnownMissing(uri) &&
                    extractEmbeddedPictureBytes(appContext, uri) != null
            }
            synchronized(firstArtworkCache) {
                firstArtworkCache.put(normalizedKey, found.orEmpty())
            }
            found
        }
    }

    suspend fun extractAmbientPalette(
        context: Context,
        trackUri: String?
    ): ArtworkAmbientPalette? {
        val key = trackUri?.takeIf { it.isNotBlank() } ?: return null
        getCachedPalette(key)?.let { return it }
        if (isKnownMissing(key)) return null

        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            try {
                val pic = extractEmbeddedPictureBytes(appContext, key) ?: return@withContext null
                val tiny = decodeDownsampledBitmap(pic, targetMaxPx = 24) ?: return@withContext null
                val palette = computeAmbientPalette(tiny)
                tiny.recycle()
                putCachedPalette(key, palette)
                palette
            } catch (_: Throwable) {
                null
            }
        }
    }

    suspend fun extractPlayerGlassBackdrops(
        context: Context,
        trackUri: String?
    ): PlayerGlassBackdrops? {
        val key = trackUri?.takeIf { it.isNotBlank() } ?: return null
        synchronized(blurredBackdropCache) {
            blurredBackdropCache.get(key)?.let { return it }
        }
        if (isKnownMissing(key)) return null

        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            try {
                val pic = extractEmbeddedPictureBytes(appContext, key) ?: return@withContext null
                val decoded = decodeDownsampledBitmap(pic, targetMaxPx = 220) ?: return@withContext null

                // 1. Medium blur preserving exact artwork aspect ratio for zero-shift progressive edge fade
                val medMax = 168f
                val medScale = (medMax / max(decoded.width, decoded.height).coerceAtLeast(1)).coerceAtMost(1f)
                val medW = (decoded.width * medScale).toInt().coerceAtLeast(24)
                val medH = (decoded.height * medScale).toInt().coerceAtLeast(24)
                val medScaled = Bitmap.createScaledBitmap(decoded, medW, medH, true)
                val medBlurred = fastGaussianBlurBitmap(medScaled, radius = 14, passes = 3)
                if (medBlurred !== medScaled) medScaled.recycle()

                // 2. Ultra-heavy liquid frosted glass for full-screen lower & ambient backdrop
                val hvyMax = 68f
                val hvyScale = (hvyMax / max(decoded.width, decoded.height).coerceAtLeast(1)).coerceAtMost(1f)
                val hvyW = (decoded.width * hvyScale).toInt().coerceAtLeast(18)
                val hvyH = (decoded.height * hvyScale).toInt().coerceAtLeast(18)
                val hvyScaled = Bitmap.createScaledBitmap(decoded, hvyW, hvyH, true)
                decoded.recycle()
                val hvyBlurred = fastGaussianBlurBitmap(hvyScaled, radius = 18, passes = 4)
                if (hvyBlurred !== hvyScaled) hvyScaled.recycle()

                val vibrantHeavy = Bitmap.createBitmap(hvyBlurred.width, hvyBlurred.height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(vibrantHeavy)
                val satMatrix = android.graphics.ColorMatrix().apply { setSaturation(1.28f) }
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    colorFilter = android.graphics.ColorMatrixColorFilter(satMatrix)
                }
                canvas.drawBitmap(hvyBlurred, 0f, 0f, paint)
                hvyBlurred.recycle()

                val pair = PlayerGlassBackdrops(
                    medium = medBlurred.asImageBitmap(),
                    heavy = vibrantHeavy.asImageBitmap()
                )
                synchronized(blurredBackdropCache) {
                    blurredBackdropCache.put(key, pair)
                }
                pair
            } catch (_: Throwable) {
                null
            }
        }
    }

    /**
     * Extracts embedded artwork bytes only after verifying via lightweight container/tag
     * header inspection that an embedded image actually exists, preventing repeated native
     * MediaMetadataRetrieverJNI error logs on artwork-less audio tracks.
     */
    fun extractEmbeddedPictureBytes(context: Context, uriStr: String): ByteArray? {
        if (uriStr.isBlank() || isKnownMissing(uriStr)) return null
        val appContext = context.applicationContext
        val uri = uriStr.toUri()
        if (!hasLikelyEmbeddedArtwork(appContext, uri)) {
            markMissing(uriStr)
            return null
        }

        val retriever = MediaMetadataRetriever()
        return try {
            if (uri.scheme == "file" && uri.path != null) {
                val file = File(uri.path!!)
                if (!file.exists() || !file.canRead()) {
                    markMissing(uriStr)
                    return null
                }
                retriever.setDataSource(file.absolutePath)
            } else {
                retriever.setDataSource(appContext, uri)
            }
            val pic = retriever.embeddedPicture
            if (pic == null || pic.isEmpty()) {
                markMissing(uriStr)
                null
            } else {
                clearMissing(uriStr)
                pic
            }
        } catch (_: Throwable) {
            markMissing(uriStr)
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun hasLikelyEmbeddedArtwork(context: Context, uri: android.net.Uri): Boolean {
        val stream = try {
            if (uri.scheme == "file" && uri.path != null) {
                val f = File(uri.path!!)
                if (!f.exists() || !f.canRead()) return false
                f.inputStream()
            } else {
                context.contentResolver.openInputStream(uri) ?: return false
            }
        } catch (_: Throwable) {
            return false
        }

        return stream.use { input ->
            try {
                val header = ByteArray(12)
                val n = readAtMost(input, header, 12)
                if (n < 4) return@use false

                // 1. MP3 / ID3v2
                if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() && n >= 10) {
                    val version = header[3].toInt() and 0xFF
                    val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
                        ((header[7].toInt() and 0x7F) shl 14) or
                        ((header[8].toInt() and 0x7F) shl 7) or
                        (header[9].toInt() and 0x7F)
                    if (tagSize <= 0) return@use false
                    val scanLen = tagSize.coerceAtMost(1024 * 1024)
                    val tagBuf = ByteArray(scanLen)
                    val readTag = readAtMost(input, tagBuf, scanLen)
                    return@use scanId3ForPicture(tagBuf, readTag, version)
                }

                // 2. Raw MPEG/ADTS sync (no ID3v2 header -> no embedded picture)
                if ((header[0].toInt() and 0xFF) == 0xFF && (header[1].toInt() and 0xE0) == 0xE0) {
                    return@use false
                }

                // 3. FLAC
                if (header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
                    header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte()
                ) {
                    var offset = 4
                    val firstTail = header.copyOfRange(4, n)
                    val blockBuf = ByteArray(4)
                    var posInTail = 0
                    fun nextBlockHeader(): Boolean {
                        var filled = 0
                        while (filled < 4 && posInTail < firstTail.size) {
                            blockBuf[filled++] = firstTail[posInTail++]
                        }
                        while (filled < 4) {
                            val b = input.read()
                            if (b < 0) return false
                            blockBuf[filled++] = b.toByte()
                        }
                        return true
                    }
                    var guard = 0
                    while (guard++ < 128 && nextBlockHeader()) {
                        val b0 = blockBuf[0].toInt() and 0xFF
                        val isLast = (b0 and 0x80) != 0
                        val blockType = b0 and 0x7F
                        if (blockType == 6) return@use true // PICTURE block
                        val len = ((blockBuf[1].toInt() and 0xFF) shl 16) or
                            ((blockBuf[2].toInt() and 0xFF) shl 8) or
                            (blockBuf[3].toInt() and 0xFF)
                        if (isLast || len < 0) return@use false
                        val toSkip = len.toLong()
                        var skipped = 0L
                        while (skipped < toSkip) {
                            if (posInTail < firstTail.size) {
                                val avail = (firstTail.size - posInTail).toLong().coerceAtMost(toSkip - skipped).toInt()
                                posInTail += avail
                                skipped += avail
                            } else {
                                val s = input.skip(toSkip - skipped)
                                if (s > 0L) {
                                    skipped += s
                                } else {
                                    val ch = input.read()
                                    if (ch < 0) return@use false
                                    skipped++
                                }
                            }
                        }
                        offset += 4 + len
                    }
                    return@use false
                }

                // 4. MP4 / M4A container (ftyp box)
                if (n >= 8 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
                    header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
                ) {
                    return@use scanMp4ForCovr(header, n, input)
                }

                // 5. OGG Vorbis / Opus
                if (header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() &&
                    header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte()
                ) {
                    val buf = ByteArray(65536)
                    System.arraycopy(header, 0, buf, 0, n)
                    val extra = readAtMost(input, buf, buf.size - n, offset = n)
                    val total = n + extra
                    return@use containsAscii(buf, total, "METADATA_BLOCK_PICTURE") ||
                        containsAscii(buf, total, "COVERART")
                }

                // 6. RIFF / WAVE
                if (n >= 12 && header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                    header[8] == 'W'.code.toByte() && header[9] == 'A'.code.toByte() &&
                    header[10] == 'V'.code.toByte() && header[11] == 'E'.code.toByte()
                ) {
                    return@use false
                }

                true
            } catch (_: Throwable) {
                true
            }
        }
    }

    private fun readAtMost(
        input: java.io.InputStream,
        buf: ByteArray,
        maxBytes: Int,
        offset: Int = 0
    ): Int {
        var total = 0
        while (total < maxBytes) {
            val r = input.read(buf, offset + total, maxBytes - total)
            if (r <= 0) break
            total += r
        }
        return total
    }

    private fun skipBytes(input: java.io.InputStream, count: Long): Boolean {
        var remaining = count
        while (remaining > 0L) {
            val s = input.skip(remaining)
            if (s > 0L) {
                remaining -= s
            } else {
                if (input.read() < 0) return false
                remaining--
            }
        }
        return true
    }

    private fun scanId3ForPicture(buf: ByteArray, len: Int, version: Int): Boolean {
        var idx = 0
        if (version == 2) {
            while (idx + 6 <= len) {
                val b0 = buf[idx].toInt() and 0xFF
                if (b0 == 0) return false
                if (buf[idx] == 'P'.code.toByte() && buf[idx + 1] == 'I'.code.toByte() && buf[idx + 2] == 'C'.code.toByte()) {
                    return true
                }
                val frameSize = ((buf[idx + 3].toInt() and 0xFF) shl 16) or
                    ((buf[idx + 4].toInt() and 0xFF) shl 8) or
                    (buf[idx + 5].toInt() and 0xFF)
                if (frameSize <= 0) return false
                idx += 6 + frameSize
            }
            return false
        }

        while (idx + 10 <= len) {
            val b0 = buf[idx].toInt() and 0xFF
            if (b0 == 0) return false
            if (buf[idx] == 'A'.code.toByte() && buf[idx + 1] == 'P'.code.toByte() &&
                buf[idx + 2] == 'I'.code.toByte() && buf[idx + 3] == 'C'.code.toByte()
            ) {
                return true
            }
            val sizeBe = ((buf[idx + 4].toInt() and 0xFF) shl 24) or
                ((buf[idx + 5].toInt() and 0xFF) shl 16) or
                ((buf[idx + 6].toInt() and 0xFF) shl 8) or
                (buf[idx + 7].toInt() and 0xFF)
            val sizeSync = ((buf[idx + 4].toInt() and 0x7F) shl 21) or
                ((buf[idx + 5].toInt() and 0x7F) shl 14) or
                ((buf[idx + 6].toInt() and 0x7F) shl 7) or
                (buf[idx + 7].toInt() and 0x7F)
            val frameSize = if (version >= 4) sizeSync else sizeBe
            if (frameSize <= 0 || idx + 10 + frameSize > len) {
                return containsAscii(buf, len, "APIC")
            }
            idx += 10 + frameSize
        }
        return false
    }

    private fun scanMp4ForCovr(header: ByteArray, headerLen: Int, input: java.io.InputStream): Boolean {
        val ftypSize = ((header[0].toInt() and 0xFF) shl 24) or
            ((header[1].toInt() and 0xFF) shl 16) or
            ((header[2].toInt() and 0xFF) shl 8) or
            (header[3].toInt() and 0xFF)
        if (ftypSize < 8 || ftypSize > 4096) return true
        val remainingFtyp = ftypSize - headerLen
        if (remainingFtyp > 0 && !skipBytes(input, remainingFtyp.toLong())) return false

        val boxHdr = ByteArray(8)
        var boxes = 0
        while (boxes++ < 64) {
            if (readAtMost(input, boxHdr, 8) < 8) return false
            var boxSize = ((boxHdr[0].toLong() and 0xFFL) shl 24) or
                ((boxHdr[1].toLong() and 0xFFL) shl 16) or
                ((boxHdr[2].toLong() and 0xFFL) shl 8) or
                (boxHdr[3].toLong() and 0xFFL)
            val isMoov = boxHdr[4] == 'm'.code.toByte() && boxHdr[5] == 'o'.code.toByte() &&
                boxHdr[6] == 'o'.code.toByte() && boxHdr[7] == 'v'.code.toByte()
            var hdrBytes = 8L
            if (boxSize == 1L) {
                val ext = ByteArray(8)
                if (readAtMost(input, ext, 8) < 8) return false
                boxSize = 0L
                for (i in 0 until 8) {
                    boxSize = (boxSize shl 8) or (ext[i].toLong() and 0xFFL)
                }
                hdrBytes = 16L
            } else if (boxSize == 0L) {
                return false
            }
            val payloadSize = boxSize - hdrBytes
            if (payloadSize < 0L) return false
            if (isMoov) {
                if (payloadSize > 4L * 1024L * 1024L) return true
                val moovBuf = ByteArray(payloadSize.toInt())
                val got = readAtMost(input, moovBuf, moovBuf.size)
                return containsAscii(moovBuf, got, "covr")
            }
            if (!skipBytes(input, payloadSize)) return false
        }
        return false
    }

    private fun containsAscii(buf: ByteArray, len: Int, needle: String): Boolean {
        val target = needle.toByteArray(Charsets.US_ASCII)
        if (target.isEmpty() || len < target.size) return false
        val limit = len - target.size
        outer@ for (i in 0..limit) {
            for (j in target.indices) {
                if (buf[i + j] != target[j]) continue@outer
            }
            return true
        }
        return false
    }

    private fun computeAmbientPalette(bitmap: Bitmap): ArtworkAmbientPalette {
        val w = bitmap.width
        val h = bitmap.height
        var topR = 0L; var topG = 0L; var topB = 0L; var topW = 0L
        var botR = 0L; var botG = 0L; var botB = 0L; var botW = 0L

        val midY = h / 2
        for (y in 0 until h) {
            for (x in 0 until w) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val sat = maxC - minC
                // Favor rich chromatic pixels over pure black/white borders
                val weight = 1L + (sat * 2L) / 255L + (if (maxC in 28..235) 1L else 0L)
                if (y < midY) {
                    topR += r * weight; topG += g * weight; topB += b * weight; topW += weight
                } else {
                    botR += r * weight; botG += g * weight; botB += b * weight; botW += weight
                }
            }
        }

        val c1 = toneDownForDarkBackdrop(
            r = if (topW > 0) (topR / topW).toInt() else 44,
            g = if (topW > 0) (topG / topW).toInt() else 44,
            b = if (topW > 0) (topB / topW).toInt() else 48,
            targetMin = 0.24f,
            targetMax = 0.74f,
            boostSat = 1.38f,
            maxSat = 0.90f
        )
        val c2 = toneDownForDarkBackdrop(
            r = if (botW > 0) (botR / botW).toInt() else 26,
            g = if (botW > 0) (botG / botW).toInt() else 26,
            b = if (botW > 0) (botB / botW).toInt() else 30,
            targetMin = 0.18f,
            targetMax = 0.58f,
            boostSat = 1.28f,
            maxSat = 0.85f
        )
        return ArtworkAmbientPalette(topColor = c1, bottomColor = c2)
    }

    private fun toneDownForDarkBackdrop(
        r: Int,
        g: Int,
        b: Int,
        targetMin: Float,
        targetMax: Float,
        boostSat: Float,
        maxSat: Float
    ): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        hsv[1] = (hsv[1] * boostSat).coerceIn(0f, maxSat)
        hsv[2] = hsv[2].coerceIn(targetMin, targetMax)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    internal fun decodeDownsampledBitmap(bytes: ByteArray, targetMaxPx: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var inSampleSize = 1
        val maxDim = maxOf(rawW, rawH)
        while (maxDim / (inSampleSize * 2) >= targetMaxPx) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun fastGaussianBlurBitmap(src: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= 2 || h <= 2 || radius < 1) return src
        var pixels = IntArray(w * h)
        var tmp = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val div = radius * 2 + 1

        repeat(passes) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                var sumR = 0; var sumG = 0; var sumB = 0
                for (dx in -radius..radius) {
                    val c = pixels[rowOff + dx.coerceIn(0, w - 1)]
                    sumR += (c shr 16) and 0xFF
                    sumG += (c shr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (x in 0 until w) {
                    tmp[rowOff + x] = (0xFF shl 24) or ((sumR / div) shl 16) or ((sumG / div) shl 8) or (sumB / div)
                    val outIdx = rowOff + (x - radius).coerceIn(0, w - 1)
                    val inIdx = rowOff + (x + radius + 1).coerceIn(0, w - 1)
                    val cOut = pixels[outIdx]
                    val cIn = pixels[inIdx]
                    sumR += ((cIn shr 16) and 0xFF) - ((cOut shr 16) and 0xFF)
                    sumG += ((cIn shr 8) and 0xFF) - ((cOut shr 8) and 0xFF)
                    sumB += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var sumR = 0; var sumG = 0; var sumB = 0
                for (dy in -radius..radius) {
                    val c = tmp[dy.coerceIn(0, h - 1) * w + x]
                    sumR += (c shr 16) and 0xFF
                    sumG += (c shr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (y in 0 until h) {
                    pixels[y * w + x] = (0xFF shl 24) or ((sumR / div) shl 16) or ((sumG / div) shl 8) or (sumB / div)
                    val outIdx = (y - radius).coerceIn(0, h - 1) * w + x
                    val inIdx = (y + radius + 1).coerceIn(0, h - 1) * w + x
                    val cOut = tmp[outIdx]
                    val cIn = tmp[inIdx]
                    sumR += ((cIn shr 16) and 0xFF) - ((cOut shr 16) and 0xFF)
                    sumG += ((cIn shr 8) and 0xFF) - ((cOut shr 8) and 0xFF)
                    sumB += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun get(context: Context): ImageLoader {
        val existing = cachedLoader
        if (existing != null) return existing
        val appContext = context.applicationContext
        return synchronized(this) {
            cachedLoader ?: ImageLoader.Builder(appContext)
                .crossfade(true)
                .fetcherDispatcher(Dispatchers.IO.limitedParallelism(3))
                .decoderDispatcher(Dispatchers.Default.limitedParallelism(2))
                .memoryCache {
                    MemoryCache.Builder(appContext)
                        .maxSizePercent(0.18)
                        .build()
                }
                .components {
                    add(TrackArtworkKeyer())
                    add(TrackArtworkFetcher.Factory(appContext))
                }
                .build()
                .also { cachedLoader = it }
        }
    }
}

private class TrackArtworkKeyer : Keyer<TrackArtworkRequest> {
    override fun key(data: TrackArtworkRequest, options: Options): String? {
        val trackKey = data.trackUri?.takeIf { it.isNotBlank() } ?: return null
        val bucket = if (data.maxSizePx > 320) "hd" else "sm"
        return "track_art:$bucket:$trackKey"
    }
}

private class TrackArtworkFetcher(
    private val context: Context,
    private val data: TrackArtworkRequest
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val trackUriStr = data.trackUri?.takeIf { it.isNotBlank() } ?: return null
        if (TrackArtworkLoader.isKnownMissing(trackUriStr)) return null
        val pic = TrackArtworkLoader.extractEmbeddedPictureBytes(context, trackUriStr) ?: return null
        val bitmap = TrackArtworkLoader.decodeDownsampledBitmap(pic, targetMaxPx = data.maxSizePx)
            ?: return null
        return DrawableResult(
            drawable = bitmap.toDrawable(context.resources),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<TrackArtworkRequest> {
        override fun create(
            data: TrackArtworkRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher? {
            if (data.trackUri.isNullOrBlank()) return null
            return TrackArtworkFetcher(context, data)
        }
    }
}
