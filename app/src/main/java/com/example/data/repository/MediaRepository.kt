package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.FolderEntity
import com.example.data.local.KinoXDao
import com.example.data.local.StreamEntity
import com.example.data.local.VideoEntity
import com.example.ui.theme.FolderPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class MediaRepository(
    private val context: Context,
    private val dao: KinoXDao
) {
    val foldersFlow: Flow<List<FolderEntity>> = dao.observeFolders()
    val videosFlow: Flow<List<VideoEntity>> = dao.observeAllVideos()
    val lastPlayedVideoFlow: Flow<VideoEntity?> = dao.observeLastPlayedVideo()
    val streamsFlow: Flow<List<StreamEntity>> = dao.observeStreams()

    fun observeVideosInFolder(folderUri: String): Flow<List<VideoEntity>> =
        dao.observeVideosInFolder(folderUri)

    suspend fun getVideoByUri(uri: String): VideoEntity? = withContext(Dispatchers.IO) {
        dao.getVideoByUri(uri)
    }

    suspend fun addFolderTree(treeUri: Uri): FolderEntity? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext null
        val folderName = rootDoc.name?.takeIf { it.isNotBlank() } ?: "Video Folder"
        val existingFolders = dao.getFoldersOnce()
        val colorIndex = existingFolders.size % FolderPalette.size

        val scanned = scanDocumentTree(rootDoc, treeUri.toString())
        val totalDuration = scanned.sumOf { it.durationMs }

        val folder = FolderEntity(
            treeUri = treeUri.toString(),
            name = folderName,
            colorIndex = colorIndex,
            videoCount = scanned.size,
            totalDurationMs = totalDuration
        )
        dao.upsertFolder(folder)
        if (scanned.isNotEmpty()) {
            dao.insertVideosIgnore(scanned)
        }
        folder
    }

    suspend fun rescanFolder(folder: FolderEntity) = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(folder.treeUri)
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext
        val scanned = scanDocumentTree(rootDoc, folder.treeUri)
        dao.insertVideosIgnore(scanned)
        val updated = folder.copy(
            name = rootDoc.name ?: folder.name,
            videoCount = scanned.size,
            totalDurationMs = scanned.sumOf { it.durationMs }
        )
        dao.upsertFolder(updated)
    }

    suspend fun removeFolder(treeUri: String) = withContext(Dispatchers.IO) {
        dao.deleteVideosInFolder(treeUri)
        dao.deleteFolder(treeUri)
    }

    suspend fun addPickedVideos(uris: List<Uri>): List<VideoEntity> = withContext(Dispatchers.IO) {
        val added = mutableListOf<VideoEntity>()
        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val entity = extractVideoMetadata(uri, folderUri = null)
            dao.insertVideosIgnore(listOf(entity))
            added.add(dao.getVideoByUri(uri.toString()) ?: entity)
        }
        added
    }

    suspend fun ensureExternalUriTracked(uri: Uri, titleOverride: String? = null): VideoEntity =
        withContext(Dispatchers.IO) {
            val existing = dao.getVideoByUri(uri.toString())
            if (existing != null) return@withContext existing
            val entity = extractVideoMetadata(uri, folderUri = null, titleOverride = titleOverride)
            dao.insertVideosIgnore(listOf(entity))
            dao.getVideoByUri(uri.toString()) ?: entity
        }

    suspend fun saveProgress(uri: String, positionMs: Long, durationMs: Long) =
        withContext(Dispatchers.IO) {
            dao.updatePlaybackProgress(
                uri = uri,
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                playedAt = System.currentTimeMillis()
            )
        }

    suspend fun toggleFavorite(uri: String, favorite: Boolean) = withContext(Dispatchers.IO) {
        dao.updateFavorite(uri, favorite)
    }

    suspend fun removeVideo(uri: String) = withContext(Dispatchers.IO) {
        dao.deleteVideo(uri)
    }

    suspend fun addOrUpdateStream(title: String, url: String): StreamEntity =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.ifBlank { url.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" } }
            val stream = StreamEntity(
                title = cleanTitle,
                url = url.trim(),
                lastPlayedAt = System.currentTimeMillis()
            )
            val id = dao.upsertStream(stream)
            stream.copy(id = id)
        }

    suspend fun removeStream(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteStream(id)
    }

    private fun scanDocumentTree(dir: DocumentFile, rootTreeUri: String): List<VideoEntity> {
        val result = mutableListOf<VideoEntity>()
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return result
        for (doc in children) {
            if (doc.isDirectory) {
                result.addAll(scanDocumentTree(doc, rootTreeUri))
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

    private fun isVideoFile(doc: DocumentFile): Boolean {
        val mime = doc.type.orEmpty().lowercase()
        if (mime.startsWith("video/")) return true
        val ext = doc.name.orEmpty().substringAfterLast('.', "").lowercase()
        return ext in VIDEO_EXTENSIONS
    }

    private fun extractVideoMetadata(
        uri: Uri,
        folderUri: String?,
        titleOverride: String? = null,
        sizeOverride: Long = 0L,
        mimeOverride: String? = null
    ): VideoEntity {
        var displayName = titleOverride
        var sizeBytes = sizeOverride
        if (displayName.isNullOrBlank() || sizeBytes <= 0L) {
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
                        if (displayName.isNullOrBlank() && nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeBytes <= 0L && sizeIdx >= 0) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }
        }

        val scheme = uri.scheme.orEmpty().lowercase()
        var durationMs = 0L
        var width = 0
        var height = 0
        if (scheme == "content" || scheme == "file") {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
            }
            runCatching { retriever.release() }
        }

        val cleanTitle = (displayName
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Video")
            .substringBeforeLast('.')
            .ifBlank { displayName ?: "Video" }

        return VideoEntity(
            uri = uri.toString(),
            folderUri = folderUri,
            title = cleanTitle,
            mimeType = mimeOverride ?: context.contentResolver.getType(uri) ?: "video/*",
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            width = width,
            height = height
        )
    }

    companion object {
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v",
            "ts", "m2ts", "3gp", "mpg", "mpeg", "ogv", "vob", "rmvb"
        )
    }
}
