package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.FolderEntity
import com.example.data.local.KinoXDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistVideoCrossRef
import com.example.data.local.PlaylistWithCount
import com.example.data.local.StreamEntity
import com.example.data.local.VaultVideoEntity
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerPreferencesRepository
import com.example.data.vault.PrivateVaultManager
import com.example.ui.theme.FolderPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MediaRepository(
    private val context: Context,
    private val dao: KinoXDao,
    private val preferences: PlayerPreferencesRepository,
    private val vaultManager: PrivateVaultManager
) {
    private val demoSeedMutex = Mutex()
    val foldersFlow: Flow<List<FolderEntity>> = dao.observeFolders()
    val videosFlow: Flow<List<VideoEntity>> = dao.observeAllVideos()
    val lastPlayedVideoFlow: Flow<VideoEntity?> = dao.observeLastPlayedVideo()
    val streamsFlow: Flow<List<StreamEntity>> = dao.observeStreams()
    val playlistsFlow: Flow<List<PlaylistWithCount>> = dao.observePlaylistsWithCounts()
    val vaultVideosFlow: Flow<List<VaultVideoEntity>> = dao.observeVaultVideos()
    val vaultCountFlow: Flow<Int> = dao.observeVaultCount()

    fun observeVideosInFolder(folderUri: String): Flow<List<VideoEntity>> =
        dao.observeVideosInFolder(folderUri)

    fun observeVideosForPlaylist(playlistId: Long): Flow<List<VideoEntity>> =
        dao.observeVideosForPlaylist(playlistId)

    suspend fun getVideoByUri(uri: String): VideoEntity? = withContext(Dispatchers.IO) {
        dao.getVideoByUri(uri)
    }

    suspend fun scanDeviceMediaStore(): Int = withContext(Dispatchers.IO) {
        val existingVideosByUri = dao.getAllVideosOnce().associateBy { it.uri }
        val existingFoldersByUri = dao.getFoldersOnce().associateBy { it.treeUri }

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
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()
                    val rawName = if (nameCol >= 0) cursor.getString(nameCol) else null
                    val cleanTitle = (rawName ?: "Video $id").substringBeforeLast('.').ifBlank { rawName ?: "Video $id" }
                    val durationMs = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val width = if (wCol >= 0) cursor.getInt(wCol).coerceAtLeast(0) else 0
                    val height = if (hCol >= 0) cursor.getInt(hCol).coerceAtLeast(0) else 0
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "video/*" else "video/*"
                    val addedAt = if (addedCol >= 0) cursor.getLong(addedCol) * 1000L else System.currentTimeMillis()
                    val bucketId = if (bucketIdCol >= 0) cursor.getString(bucketIdCol) ?: "internal" else "internal"
                    val bucketName = if (bucketNameCol >= 0) {
                        cursor.getString(bucketNameCol)?.takeIf { it.isNotBlank() } ?: "Device Videos"
                    } else {
                        "Device Videos"
                    }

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

        if (scannedVideos.isNotEmpty()) {
            dao.upsertVideos(scannedVideos)
            dao.deleteStaleMediaStoreVideos(scannedVideos.map { it.uri })
        } else {
            dao.deleteAllMediaStoreVideos()
        }

        if (folderBuckets.isNotEmpty()) {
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
                    addedAt = existing?.addedAt ?: System.currentTimeMillis()
                )
            }
            dao.upsertFolders(folders)
            dao.deleteStaleMediaStoreFolders(folders.map { it.treeUri })
        } else {
            dao.deleteAllMediaStoreFolders()
        }

        scannedVideos.size
    }

    suspend fun ensureDemoVideosSeeded(force: Boolean = false) = withContext(Dispatchers.IO) {
        demoSeedMutex.withLock {
            val existingFolders = dao.getFoldersOnce().associateBy { it.treeUri }
            val existingVideos = dao.getAllVideosOnce().associateBy { it.uri }
            val hasDemoInDb = existingFolders.keys.any { it.startsWith("demo://") }
            val dismissed = if (force) false else preferences.isDemoDismissed()
            if (!force && (hasDemoInDb || dismissed)) {
                return@withLock
            }

            val demoDir = File(context.filesDir, "demo").apply { mkdirs() }
            if (force) {
                preferences.setDemoDismissed(false)
            }

            data class DemoSpec(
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

            if (seededFolders.isNotEmpty()) {
                dao.upsertFolders(seededFolders)
            }
            if (seededVideos.isNotEmpty()) {
                dao.upsertVideos(seededVideos)
            }
        }
    }

    suspend fun rescanFolder(folder: FolderEntity) = withContext(Dispatchers.IO) {
        if (folder.treeUri.startsWith("mediastore://")) {
            scanDeviceMediaStore()
            return@withContext
        }
        if (folder.treeUri.startsWith("demo://")) {
            ensureDemoVideosSeeded(force = true)
            return@withContext
        }
        if (folder.treeUri.startsWith("vault://")) {
            return@withContext
        }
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
        if (treeUri.startsWith("demo://")) {
            preferences.setDemoDismissed(true)
        }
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
        dao.removeVideoFromAllPlaylists(uri)
        dao.deleteVideo(uri)
    }

    // Playlists
    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        val clean = name.trim().ifBlank { "Untitled Playlist" }
        dao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.clearPlaylistVideos(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addVideoToPlaylist(playlistId: Long, videoUri: String) = withContext(Dispatchers.IO) {
        dao.addVideoToPlaylist(PlaylistVideoCrossRef(playlistId = playlistId, videoUri = videoUri))
    }

    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUri: String) = withContext(Dispatchers.IO) {
        dao.removeVideoFromPlaylist(playlistId, videoUri)
    }

    // Private Vault
    suspend fun moveVideoToVault(video: VideoEntity): Boolean = withContext(Dispatchers.IO) {
        val uri = Uri.parse(video.uri)
        val encrypted = vaultManager.encryptVideoIntoVault(
            sourceUri = uri,
            title = video.title,
            durationMs = video.durationMs,
            sizeBytes = video.sizeBytes,
            width = video.width,
            height = video.height
        ) ?: return@withContext false

        dao.upsertVaultVideo(encrypted)
        dao.removeVideoFromAllPlaylists(video.uri)
        dao.deleteVideo(video.uri)

        video.folderUri?.let { fUri ->
            refreshFolderCount(fUri)
        }
        true
    }

    suspend fun importUrisToVault(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (uri in uris) {
            val meta = extractVideoMetadata(uri, folderUri = null)
            val encrypted = vaultManager.encryptVideoIntoVault(
                sourceUri = uri,
                title = meta.title,
                durationMs = meta.durationMs,
                sizeBytes = meta.sizeBytes,
                width = meta.width,
                height = meta.height
            )
            if (encrypted != null) {
                dao.upsertVaultVideo(encrypted)
                count++
            }
        }
        count
    }

    suspend fun restoreVaultVideo(item: VaultVideoEntity): Boolean = withContext(Dispatchers.IO) {
        val restoredFile = vaultManager.restoreFromVault(item) ?: return@withContext false
        val restoredFolderUri = "vault://restored"
        val restoredUri = Uri.fromFile(restoredFile).toString()
        val video = VideoEntity(
            uri = restoredUri,
            folderUri = restoredFolderUri,
            title = item.title,
            mimeType = "video/mp4",
            durationMs = item.durationMs,
            sizeBytes = restoredFile.length(),
            width = item.width,
            height = item.height,
            addedAt = System.currentTimeMillis()
        )
        dao.upsertVideo(video)
        dao.deleteVaultVideo(item.id)
        refreshFolderCount(restoredFolderUri, fallbackName = "Restored Videos")
        true
    }

    suspend fun deleteVaultVideo(item: VaultVideoEntity) = withContext(Dispatchers.IO) {
        vaultManager.deleteVaultItemFiles(item)
        dao.deleteVaultVideo(item.id)
    }

    private suspend fun refreshFolderCount(folderUri: String, fallbackName: String? = null) {
        val allInFolder = dao.getAllVideosOnce().filter { it.folderUri == folderUri }
        val existing = dao.getFoldersOnce().firstOrNull { it.treeUri == folderUri }
        if (allInFolder.isEmpty()) {
            if (existing != null && folderUri == "vault://restored") {
                dao.deleteFolder(folderUri)
            } else if (existing != null) {
                dao.upsertFolder(existing.copy(videoCount = 0, totalDurationMs = 0L))
            }
        } else {
            dao.upsertFolder(
                FolderEntity(
                    treeUri = folderUri,
                    name = existing?.name ?: fallbackName ?: "Videos",
                    colorIndex = existing?.colorIndex ?: 1,
                    videoCount = allInFolder.size,
                    totalDurationMs = allInFolder.sumOf { it.durationMs },
                    addedAt = existing?.addedAt ?: System.currentTimeMillis()
                )
            )
        }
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
        if (scheme == "file" && !uri.path.isNullOrBlank()) {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(uri.path)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            }
            runCatching { retriever.release() }
        } else if (scheme == "content") {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, uri)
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
