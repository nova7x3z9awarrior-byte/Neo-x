package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.FolderEntity
import com.example.data.local.VideoEntity
import com.example.ui.theme.FolderPalette
import java.io.File
import java.io.FileOutputStream

/**
 * Pure IO helper for scanning device MediaStore, SAF document trees,
 * extracting video metadata, and materializing bundled demo videos.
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

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )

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

                while (cursor.moveToNext()) {
                    runCatching {
                        if (cursor.isNull(idCol)) return@runCatching
                        val id = cursor.getLong(idCol)
                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            id
                        ).toString()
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
                        val cleanTitle = (rawName ?: "Video $id")
                            .substringBeforeLast('.')
                            .ifBlank { rawName ?: "Video $id" }
                        val durationMs = if (durCol >= 0 && !cursor.isNull(durCol)) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                        val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                        val width = if (wCol >= 0 && !cursor.isNull(wCol)) cursor.getInt(wCol).coerceAtLeast(0) else 0
                        val height = if (hCol >= 0 && !cursor.isNull(hCol)) cursor.getInt(hCol).coerceAtLeast(0) else 0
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

    fun prepareDemoVideos(
        existingVideos: Map<String, VideoEntity>,
        existingFolders: Map<String, FolderEntity>
    ): ScanResult {
        val demoDir = File(context.filesDir, "demo").apply { mkdirs() }
        val specs = listOf(
            DemoSpec(
                assetName = "demo/kinox_landscape_demo.mp4",
                fileName = "KinoX_Landscape_Demo.mp4",
                folderUri = "demo://videos",
                folderName = "Demo Videos",
                colorIndex = 0,
                title = "KinoX Cinema Demo (Dual Audio & Subs)",
                fallbackDurationMs = 25_000L,
                fallbackWidth = 1280,
                fallbackHeight = 720
            ),
            DemoSpec(
                assetName = "demo/kinox_portrait_demo.mp4",
                fileName = "KinoX_Portrait_Demo.mp4",
                folderUri = "demo://shorts",
                folderName = "Demo Shorts",
                colorIndex = 2,
                title = "KinoX Vertical Reel Demo",
                fallbackDurationMs = 18_000L,
                fallbackWidth = 720,
                fallbackHeight = 1280
            )
        )

        val now = System.currentTimeMillis()
        val seededVideos = mutableListOf<VideoEntity>()
        val seededFolders = mutableListOf<FolderEntity>()

        for (spec in specs) {
            val outFile = File(demoDir, spec.fileName)
            if (!outFile.exists() || outFile.length() == 0L) {
                runCatching {
                    context.assets.open(spec.assetName).use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
            if (!outFile.exists() || outFile.length() == 0L) continue

            val fileUri = Uri.fromFile(outFile)
            val uriStr = fileUri.toString()
            val extracted = extractVideoMetadata(
                uri = fileUri,
                folderUri = spec.folderUri,
                titleOverride = spec.title,
                sizeOverride = outFile.length(),
                mimeOverride = "video/mp4"
            )
            val prevVideo = existingVideos[uriStr]
            val finalVideo = extracted.copy(
                title = spec.title,
                durationMs = if (extracted.durationMs > 0L) extracted.durationMs else spec.fallbackDurationMs,
                width = if (extracted.width > 0) extracted.width else spec.fallbackWidth,
                height = if (extracted.height > 0) extracted.height else spec.fallbackHeight,
                lastPositionMs = prevVideo?.lastPositionMs ?: 0L,
                lastPlayedAt = prevVideo?.lastPlayedAt ?: 0L,
                addedAt = prevVideo?.addedAt ?: now,
                isFavorite = prevVideo?.isFavorite ?: false
            )
            seededVideos.add(finalVideo)

            val prevFolder = existingFolders[spec.folderUri]
            seededFolders.add(
                FolderEntity(
                    treeUri = spec.folderUri,
                    name = spec.folderName,
                    colorIndex = prevFolder?.colorIndex ?: spec.colorIndex,
                    videoCount = 1,
                    totalDurationMs = finalVideo.durationMs,
                    addedAt = prevFolder?.addedAt ?: now
                )
            )
        }
        return ScanResult(videos = seededVideos, folders = seededFolders)
    }

    fun scanDocumentTree(
        dir: DocumentFile,
        rootTreeUri: String,
        showHiddenFiles: Boolean = false
    ): List<VideoEntity> {
        val result = mutableListOf<VideoEntity>()
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return result
        for (doc in children) {
            val docName = doc.name.orEmpty()
            if (!showHiddenFiles && docName.startsWith(".")) continue
            if (doc.isDirectory) {
                result.addAll(scanDocumentTree(doc, rootTreeUri, showHiddenFiles))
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
            }
            runCatching { retriever.release() }
        }

        val cleanTitle = (displayName
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Video")
            .substringBeforeLast('.')
            .ifBlank { displayName ?: "Video" }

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

    private data class DemoSpec(
        val assetName: String,
        val fileName: String,
        val folderUri: String,
        val folderName: String,
        val colorIndex: Int,
        val title: String,
        val fallbackDurationMs: Long,
        val fallbackWidth: Int,
        val fallbackHeight: Int
    )

    companion object {
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v",
            "ts", "m2ts", "3gp", "mpg", "mpeg", "ogv", "vob", "rmvb"
        )
    }
}
