package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import java.io.File
import com.example.data.local.FolderEntity
import com.example.data.local.VideoEntity
import com.example.ui.theme.FolderPalette

/**
 * Pure IO helper for scanning device MediaStore, SAF document trees,
 * and extracting video metadata.
 */
internal class MediaScanner(private val context: Context) {

    data class ScanResult(
        val videos: List<VideoEntity>,
        val folders: List<FolderEntity>
    )

    fun scanDeviceMediaStore(
        existingVideosByUri: Map<String, VideoEntity>,
        existingFoldersByUri: Map<String, FolderEntity>,
        hiddenUris: Set<String> = emptySet(),
        showHiddenFiles: Boolean = false
    ): ScanResult {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        @Suppress("DEPRECATION")
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.ORIENTATION)
                add(MediaStore.MediaColumns.VOLUME_NAME)
                add(MediaStore.MediaColumns.IS_PENDING)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.MediaColumns.IS_TRASHED)
            }
        }.toTypedArray()

        val canVerifyDirectFiles = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> Environment.isExternalStorageLegacy()
            else -> true
        }
        val scannedVideos = mutableListOf<VideoEntity>()
        val folderBuckets = linkedMapOf<String, MutableList<VideoEntity>>()
        val folderNames = mutableMapOf<String, String>()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val wCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val bucketIdCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val orientationCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.ORIENTATION)
                } else -1
                val volumeCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)
                } else -1
                val isPendingCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.IS_PENDING)
                } else -1
                val isTrashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                } else -1

                while (cursor.moveToNext()) {
                    runCatching {
                        if (cursor.isNull(idCol)) return@runCatching
                        if (isPendingCol >= 0 && !cursor.isNull(isPendingCol) && cursor.getInt(isPendingCol) == 1) {
                            return@runCatching
                        }
                        if (isTrashedCol >= 0 && !cursor.isNull(isTrashedCol) && cursor.getInt(isTrashedCol) == 1) {
                            return@runCatching
                        }
                        if (canVerifyDirectFiles && dataCol >= 0 && !cursor.isNull(dataCol)) {
                            val diskPath = cursor.getString(dataCol)
                            if (!diskPath.isNullOrBlank() && diskPath.startsWith("/") && !File(diskPath).exists()) {
                                return@runCatching
                            }
                        }
                        val id = cursor.getLong(idCol)
                        val baseCollectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                            volumeCol >= 0 && !cursor.isNull(volumeCol)
                        ) {
                            val vol = cursor.getString(volumeCol)
                            if (!vol.isNullOrBlank()) {
                                runCatching { MediaStore.Video.Media.getContentUri(vol) }
                                    .getOrDefault(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                            } else {
                                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                            }
                        } else {
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        }
                        val contentUri = ContentUris.withAppendedId(baseCollectionUri, id).toString()
                        if (contentUri in hiddenUris) return@runCatching
                        val rawName = if (nameCol >= 0 && !cursor.isNull(nameCol)) cursor.getString(nameCol) else null
                        val bucketName = if (bucketNameCol >= 0 && !cursor.isNull(bucketNameCol)) {
                            cursor.getString(bucketNameCol)?.takeIf { it.isNotBlank() } ?: "Device Videos"
                        } else {
                            "Device Videos"
                        }
                        if (!showHiddenFiles && (rawName?.startsWith(".") == true || bucketName.startsWith("."))) {
                            return@runCatching
                        }
                        // Preserve original extension so display toggling never guesses wrongly
                        val cleanTitle = rawName?.takeIf { it.isNotBlank() } ?: "Video $id"
                        val durationMs = if (durCol >= 0 && !cursor.isNull(durCol)) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                        val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                        var width = if (wCol >= 0 && !cursor.isNull(wCol)) cursor.getInt(wCol).coerceAtLeast(0) else 0
                        var height = if (hCol >= 0 && !cursor.isNull(hCol)) cursor.getInt(hCol).coerceAtLeast(0) else 0
                        val rotation = if (orientationCol >= 0 && !cursor.isNull(orientationCol)) cursor.getInt(orientationCol) else 0
                        if (rotation == 90 || rotation == 270) {
                            val tmp = width; width = height; height = tmp
                        }
                        val mime = if (mimeCol >= 0 && !cursor.isNull(mimeCol)) cursor.getString(mimeCol) ?: "video/*" else "video/*"
                        val addedAt = if (addedCol >= 0 && !cursor.isNull(addedCol)) cursor.getLong(addedCol) * 1000L else System.currentTimeMillis()
                        val bucketId = if (bucketIdCol >= 0 && !cursor.isNull(bucketIdCol)) cursor.getString(bucketIdCol) ?: "internal" else "internal"

                        val folderKey = "mediastore://$bucketId"
                        val previous = existingVideosByUri[contentUri]
                        val video = VideoEntity(
                            uri = contentUri,
                            folderUri = folderKey,
                            title = cleanTitle,
                            mimeType = mime,
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            width = width,
                            height = height,
                            lastPositionMs = previous?.lastPositionMs ?: 0L,
                            lastPlayedAt = previous?.lastPlayedAt ?: 0L,
                            addedAt = if (addedAt > 0L) addedAt else (previous?.addedAt ?: System.currentTimeMillis()),
                            isFavorite = previous?.isFavorite ?: false
                        )
                        scannedVideos.add(video)
                        folderNames[folderKey] = bucketName
                        folderBuckets.getOrPut(folderKey) { mutableListOf() }.add(video)
                    }
                }
            }
        }

        var nextColorIdx = existingFoldersByUri.size
        val folders = folderBuckets.entries.map { (folderKey, vids) ->
            val existing = existingFoldersByUri[folderKey]
            val colorIdx = existing?.colorIndex ?: (nextColorIdx++ % FolderPalette.size)
            FolderEntity(
                treeUri = folderKey,
                name = folderNames[folderKey] ?: "Videos",
                colorIndex = colorIdx,
                videoCount = vids.size,
                totalDurationMs = vids.sumOf { it.durationMs },
                addedAt = vids.maxOfOrNull { it.addedAt } ?: existing?.addedAt ?: System.currentTimeMillis()
            )
        }
        return ScanResult(videos = scannedVideos, folders = folders)
    }

    fun scanDocumentTree(
        dir: DocumentFile,
        rootTreeUri: String,
        showHiddenFiles: Boolean = false,
        maxDepth: Int = MAX_SAF_SCAN_DEPTH,
        currentDepth: Int = 0,
        visitedDirUris: MutableSet<String> = mutableSetOf(),
        shouldContinue: () -> Boolean = { true }
    ): List<VideoEntity> {
        if (currentDepth > maxDepth || !shouldContinue()) return emptyList()
        val dirKey = dir.uri.toString()
        if (!visitedDirUris.add(dirKey)) return emptyList()

        val result = mutableListOf<VideoEntity>()
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return result
        for (doc in children) {
            if (!shouldContinue()) break
            val docName = doc.name.orEmpty()
            if (!showHiddenFiles && docName.startsWith(".")) continue
            if (doc.isDirectory) {
                result.addAll(
                    scanDocumentTree(
                        dir = doc,
                        rootTreeUri = rootTreeUri,
                        showHiddenFiles = showHiddenFiles,
                        maxDepth = maxDepth,
                        currentDepth = currentDepth + 1,
                        visitedDirUris = visitedDirUris,
                        shouldContinue = shouldContinue
                    )
                )
            } else if (doc.isFile && isVideoFile(doc)) {
                result.add(
                    extractVideoMetadata(
                        uri = doc.uri,
                        folderUri = rootTreeUri,
                        titleOverride = doc.name,
                        sizeOverride = doc.length(),
                        mimeOverride = doc.type
                    )
                )
            }
        }
        return result
    }

    fun extractVideoMetadata(
        uri: Uri,
        folderUri: String?,
        titleOverride: String? = null,
        sizeOverride: Long = 0L,
        mimeOverride: String? = null
    ): VideoEntity {
        var displayName = titleOverride
        var sizeBytes = sizeOverride
        if (uri.scheme == "content" && (displayName.isNullOrBlank() || sizeBytes <= 0L)) {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (displayName.isNullOrBlank() && nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeBytes <= 0L && sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            }
        }

        val scheme = uri.scheme.orEmpty().lowercase()
        var durationMs = 0L
        var width = 0
        var height = 0
        if (scheme == "file" || scheme == "content") {
            val retriever = MediaMetadataRetriever()
            runCatching {
                if (scheme == "file" && !uri.path.isNullOrBlank()) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(context, uri)
                }
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (rotation == 90 || rotation == 270) {
                    val tmp = width; width = height; height = tmp
                }
            }
            runCatching { retriever.release() }
        }

        // Keep the original filename (including extension) so toggling extensions stays exact
        val cleanTitle = (displayName
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Video")
            .ifBlank { "Video" }

        val resolvedMime = mimeOverride
            ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()
            ?: "video/*"

        return VideoEntity(
            uri = uri.toString(),
            folderUri = folderUri,
            title = cleanTitle,
            mimeType = resolvedMime,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            width = width,
            height = height
        )
    }

    private fun isVideoFile(doc: DocumentFile): Boolean {
        val mime = doc.type.orEmpty().lowercase()
        if (mime.startsWith("video/")) return true
        val ext = doc.name.orEmpty().substringAfterLast('.', "").lowercase()
        return ext in VIDEO_EXTENSIONS
    }

    companion object {
        private const val MAX_SAF_SCAN_DEPTH = 16
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v",
            "ts", "m2ts", "3gp", "mpg", "mpeg", "ogv", "vob", "rmvb"
        )
    }
}
