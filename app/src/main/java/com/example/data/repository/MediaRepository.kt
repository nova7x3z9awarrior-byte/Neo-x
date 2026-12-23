package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.BookmarkEntity
import com.example.data.local.FolderEntity
import com.example.data.local.KinoXDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistVideoCrossRef
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VaultVideoEntity
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerPreferencesRepository
import com.example.data.vault.PrivateVaultManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class MediaRepository(
    private val context: Context,
    private val dao: KinoXDao,
    private val preferences: PlayerPreferencesRepository,
    private val vaultManager: PrivateVaultManager
) {
    private val scanner = MediaScanner(context)
    private val scanMutex = Mutex()
    private val pendingDeleteFolderDirs = java.util.concurrent.ConcurrentHashMap<String, List<java.io.File>>()

    val foldersFlow: Flow<List<FolderEntity>> = dao.observeFolders()
    val videosFlow: Flow<List<VideoEntity>> = dao.observeAllVideos()
    val playlistsFlow: Flow<List<PlaylistWithCount>> = dao.observePlaylistsWithCounts()
    val vaultVideosFlow: Flow<List<VaultVideoEntity>> = dao.observeVaultVideos()
    val vaultCountFlow: Flow<Int> = dao.observeVaultCount()

    fun observeVideosForPlaylist(playlistId: Long): Flow<List<VideoEntity>> =
        dao.observeVideosForPlaylist(playlistId)

    suspend fun scanDeviceMediaStore(): Int = withContext(Dispatchers.IO) {
        scanMutex.withLock {
            val existingVideosByUri = dao.getAllVideosOnce().associateBy { it.uri }
            val existingFoldersByUri = dao.getFoldersOnce().associateBy { it.treeUri }
            val hiddenUris = preferences.getHiddenVideoUris()
            val showHidden = preferences.getShowHiddenFiles()
            val result = scanner.scanDeviceMediaStore(
                existingVideosByUri = existingVideosByUri,
                existingFoldersByUri = existingFoldersByUri,
                hiddenUris = hiddenUris,
                showHiddenFiles = showHidden
            )
            val prevMediaVideos = existingVideosByUri.values
                .filter { it.folderUri?.startsWith("mediastore://") == true }
                .sortedBy { it.uri }
            val nextMediaVideos = result.videos.sortedBy { it.uri }
            val prevMediaFolders = existingFoldersByUri.values
                .filter { it.treeUri.startsWith("mediastore://") }
                .sortedBy { it.treeUri }
            val nextMediaFolders = result.folders.sortedBy { it.treeUri }
            if (prevMediaVideos != nextMediaVideos || prevMediaFolders != nextMediaFolders) {
                dao.replaceMediaStoreSnapshot(result.videos, result.folders)
                val allVideosNow = dao.getAllVideosOnce().mapTo(HashSet()) { it.uri }
                val allFoldersNow = dao.getFoldersOnce().mapTo(HashSet()) { it.treeUri }
                runCatching { preferences.pruneStaleEntries(allVideosNow, allFoldersNow) }
            }
            result.videos.size
        }
    }

    suspend fun clearLegacyDemoEntries() = withContext(Dispatchers.IO) {
        runCatching { dao.deleteLegacyDemoData() }
        runCatching { java.io.File(context.filesDir, "demo").deleteRecursively() }
    }

    suspend fun rescanFolder(folder: FolderEntity) = withContext(Dispatchers.IO) {
        when {
            folder.treeUri.startsWith("mediastore://") -> scanDeviceMediaStore()
            folder.treeUri.startsWith("vault://") -> Unit
            else -> {
                val treeUri = Uri.parse(folder.treeUri)
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext
                val showHidden = preferences.getShowHiddenFiles()
                val scanned = scanner.scanDocumentTree(rootDoc, folder.treeUri, showHidden)
                val scannedUris = scanned.mapTo(HashSet()) { it.uri }
                dao.getAllVideosOnce()
                    .filter { it.folderUri == folder.treeUri && it.uri !in scannedUris }
                    .forEach { stale ->
                        dao.removeVideoFromAllPlaylists(stale.uri)
                        dao.deleteVideo(stale.uri)
                    }
                dao.insertVideosIgnore(scanned)
                dao.upsertFolder(
                    folder.copy(
                        name = rootDoc.name ?: folder.name,
                        videoCount = scanned.size,
                        totalDurationMs = scanned.sumOf { it.durationMs }
                    )
                )
            }
        }
    }

    suspend fun addSafFolder(treeUri: Uri): FolderEntity? = withContext(Dispatchers.IO) {
        runCatching {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.onFailure {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val uriStr = treeUri.toString()
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext null
            val showHidden = preferences.getShowHiddenFiles()
            val scanned = scanner.scanDocumentTree(rootDoc, uriStr, showHidden)
            val existing = dao.getFoldersOnce()
            val existingFolder = existing.firstOrNull { it.treeUri == uriStr }
            val folder = FolderEntity(
                treeUri = uriStr,
                name = rootDoc.name?.takeIf { it.isNotBlank() } ?: "Custom Folder",
                colorIndex = existingFolder?.colorIndex ?: (existing.size % com.example.ui.theme.FolderPalette.size),
                videoCount = scanned.size,
                totalDurationMs = scanned.sumOf { it.durationMs },
                addedAt = existingFolder?.addedAt ?: System.currentTimeMillis()
            )
            dao.upsertFolder(folder)
            if (scanned.isNotEmpty()) {
                dao.insertVideosIgnore(scanned)
            }
            preferences.addSafFolderUri(uriStr)
            folder
        }.getOrNull()
    }

    suspend fun removeSafFolder(treeUri: String) = withContext(Dispatchers.IO) {
        preferences.removeSafFolderUri(treeUri)
        dao.deleteVideosInFolder(treeUri)
        dao.deleteFolder(treeUri)
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    suspend fun removeFolder(treeUri: String) = withContext(Dispatchers.IO) {
        dao.deleteVideosInFolder(treeUri)
        dao.deleteFolder(treeUri)
    }

    suspend fun addPickedVideos(uris: List<Uri>): List<VideoEntity> = withContext(Dispatchers.IO) {
        val added = mutableListOf<VideoEntity>()
        for (uri in uris) {
            runCatching {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val entity = scanner.extractVideoMetadata(uri, folderUri = null)
                dao.insertVideosIgnore(listOf(entity))
                added.add(dao.getVideoByUri(uri.toString()) ?: entity)
            }
        }
        added
    }

    suspend fun ensureExternalUriTracked(uri: Uri, titleOverride: String? = null): VideoEntity? =
        withContext(Dispatchers.IO) {
            runCatching {
                val existing = dao.getVideoByUri(uri.toString())
                if (existing != null) return@runCatching existing
                val scheme = uri.scheme?.lowercase()
                val isLocalOrMediaStore = scheme == "file" ||
                    uri.authority == android.provider.MediaStore.AUTHORITY ||
                    com.example.data.vault.VaultContentProvider.isVaultUri(uri, context.packageName)
                var canPersist = isLocalOrMediaStore
                if (!canPersist && scheme == "content") {
                    canPersist = runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                        true
                    }.getOrDefault(false)
                }
                val entity = scanner.extractVideoMetadata(uri, folderUri = null, titleOverride = titleOverride)
                if (canPersist) {
                    dao.insertVideosIgnore(listOf(entity))
                    dao.getVideoByUri(uri.toString()) ?: entity
                } else {
                    // External temporary grant (e.g. WhatsApp/File Manager): play immediately without leaving stale broken links in History
                    entity
                }
            }.getOrNull()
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
        if (com.example.data.vault.VaultContentProvider.isVaultUri(uri, context.packageName)) return@withContext
        dao.updateFavorite(uri, favorite)
    }

    suspend fun removeVideo(uri: String) = withContext(Dispatchers.IO) {
        val folderUri = dao.getVideoByUri(uri)?.folderUri
        if (uri.startsWith("content://")) {
            preferences.addHiddenVideoUri(uri)
        }
        dao.removeVideoFromAllPlaylists(uri)
        dao.deleteVideo(uri)
        folderUri?.let { refreshFolderCount(it) }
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
        if (com.example.data.vault.VaultContentProvider.isVaultUri(videoUri, context.packageName)) return@withContext
        dao.addVideoToPlaylist(PlaylistVideoCrossRef(playlistId = playlistId, videoUri = videoUri))
    }

    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUri: String) = withContext(Dispatchers.IO) {
        dao.removeVideoFromPlaylist(playlistId, videoUri)
    }

    // Bookmarks
    fun observeBookmarksForVideo(videoUri: String): Flow<List<BookmarkEntity>> =
        dao.observeBookmarksForVideo(videoUri)

    suspend fun addBookmark(videoUri: String, positionMs: Long, label: String = ""): Long =
        withContext(Dispatchers.IO) {
            if (com.example.data.vault.VaultContentProvider.isVaultUri(videoUri, context.packageName)) return@withContext -1L
            dao.insertBookmark(
                BookmarkEntity(
                    videoUri = videoUri,
                    positionMs = positionMs.coerceAtLeast(0L),
                    label = label.trim()
                )
            )
        }

    suspend fun deleteBookmark(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteBookmark(id)
    }

    // Private Vault
    sealed class VaultMoveOutcome {
        data class Success(val vaultItem: VaultVideoEntity, val originalDeleted: Boolean) : VaultMoveOutcome()
        data class PendingDelete(
            val intentSender: android.content.IntentSender,
            val vaultItem: VaultVideoEntity,
            val originalVideo: VideoEntity
        ) : VaultMoveOutcome()
        data object Failed : VaultMoveOutcome()
    }

    sealed class VaultBatchMoveOutcome {
        data class Success(
            val movedCount: Int,
            val deletedOriginalsCount: Int,
            val remainingOriginalsCount: Int
        ) : VaultBatchMoveOutcome() {
            val originalDeleted: Boolean get() = remainingOriginalsCount == 0
        }
        data class PendingDelete(
            val intentSender: android.content.IntentSender,
            val vaultItems: List<VaultVideoEntity>,
            val originalVideos: List<VideoEntity>
        ) : VaultBatchMoveOutcome()
        data object Failed : VaultBatchMoveOutcome()
    }

    sealed class PermanentDeleteOutcome {
        data class Deleted(val count: Int) : PermanentDeleteOutcome()
        data class PendingPermission(
            val intentSender: android.content.IntentSender,
            val videoUris: List<String>,
            val folderTreeUris: List<String>
        ) : PermanentDeleteOutcome()
        data object Failed : PermanentDeleteOutcome()
    }

    suspend fun permanentlyDeleteVideos(videos: List<VideoEntity>): PermanentDeleteOutcome =
        withContext(Dispatchers.IO) {
            if (videos.isEmpty()) return@withContext PermanentDeleteOutcome.Deleted(0)
            val videoUris = videos.map { it.uri }
            val parsedUris = videoUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
            when (val res = vaultManager.deletePermanentRequestOrExecute(parsedUris)) {
                is com.example.data.vault.DeleteOriginalResult.Deleted -> {
                    finalizePermanentDeleteDb(videoUris, emptyList())
                    PermanentDeleteOutcome.Deleted(videoUris.size)
                }
                is com.example.data.vault.DeleteOriginalResult.PendingPermission -> {
                    PermanentDeleteOutcome.PendingPermission(res.intentSender, videoUris, emptyList())
                }
                is com.example.data.vault.DeleteOriginalResult.Unavailable -> {
                    PermanentDeleteOutcome.Failed
                }
            }
        }

    suspend fun permanentlyDeleteFolders(folders: List<FolderEntity>): PermanentDeleteOutcome =
        withContext(Dispatchers.IO) {
            if (folders.isEmpty()) return@withContext PermanentDeleteOutcome.Deleted(0)
            val folderTreeUris = folders.map { it.treeUri }
            val allVideos = dao.getAllVideosOnce().filter { it.folderUri in folderTreeUris }
            for (folder in folders) {
                if (folder.treeUri.startsWith("mediastore://")) {
                    val dirs = resolveFolderDiskDirectories(
                        allVideos.filter { it.folderUri == folder.treeUri }
                    )
                    if (dirs.isNotEmpty()) {
                        pendingDeleteFolderDirs[folder.treeUri] = dirs
                    }
                }
            }
            val videoUris = allVideos.map { it.uri }
            val parsedUris = videoUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
            when (val res = vaultManager.deletePermanentRequestOrExecute(parsedUris)) {
                is com.example.data.vault.DeleteOriginalResult.Deleted -> {
                    finalizePermanentDeleteDb(videoUris, folderTreeUris)
                    PermanentDeleteOutcome.Deleted(videoUris.size)
                }
                is com.example.data.vault.DeleteOriginalResult.PendingPermission -> {
                    PermanentDeleteOutcome.PendingPermission(res.intentSender, videoUris, folderTreeUris)
                }
                is com.example.data.vault.DeleteOriginalResult.Unavailable -> {
                    folderTreeUris.forEach { pendingDeleteFolderDirs.remove(it) }
                    PermanentDeleteOutcome.Failed
                }
            }
        }

    suspend fun finalizeApprovedPermanentDelete(
        videoUris: List<String>,
        folderTreeUris: List<String>
    ) = withContext(Dispatchers.IO) {
        val parsedUris = videoUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
        vaultManager.finalizePermanentLocalDeletes(parsedUris, alreadyApprovedViaMediaStore = true)
        finalizePermanentDeleteDb(videoUris, folderTreeUris)
    }

    @Suppress("DEPRECATION")
    private fun resolveFolderDiskDirectories(videos: List<VideoEntity>): List<java.io.File> {
        val dirs = LinkedHashSet<java.io.File>()
        for (video in videos) {
            val uri = runCatching { Uri.parse(video.uri) }.getOrNull() ?: continue
            val path = when (uri.scheme?.lowercase()) {
                "file" -> uri.path
                "content" -> if (uri.authority == android.provider.MediaStore.AUTHORITY) {
                    runCatching {
                        context.contentResolver.query(
                            uri,
                            arrayOf(android.provider.MediaStore.Video.Media.DATA),
                            null,
                            null,
                            null
                        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    }.getOrNull()
                } else null
                else -> null
            }
            if (!path.isNullOrBlank()) {
                java.io.File(path).parentFile?.let { dirs.add(it) }
            }
        }
        return dirs.toList()
    }

    private suspend fun finalizePermanentDeleteDb(
        videoUris: List<String>,
        folderTreeUris: List<String>
    ) {
        val affectedFolders = mutableSetOf<String>()
        videoUris.forEach { uri ->
            dao.getVideoByUri(uri)?.folderUri?.let { affectedFolders.add(it) }
            dao.removeVideoFromAllPlaylists(uri)
            dao.deleteVideo(uri)
        }
        folderTreeUris.forEach { treeUri ->
            when {
                treeUri.startsWith("mediastore://") -> {
                    val dirs = pendingDeleteFolderDirs.remove(treeUri).orEmpty()
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R &&
                        android.os.Environment.isExternalStorageManager()
                    ) {
                        for (dir in dirs) {
                            if (dir.exists() && dir.isDirectory && (dir.listFiles()?.isEmpty() == true)) {
                                if (runCatching { dir.delete() }.getOrDefault(false)) {
                                    runCatching {
                                        android.media.MediaScannerConnection.scanFile(
                                            context,
                                            arrayOf(dir.absolutePath),
                                            null,
                                            null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                !treeUri.startsWith("vault://") -> {
                    val parsedTree = runCatching { Uri.parse(treeUri) }.getOrNull()
                    if (parsedTree != null) {
                        runCatching {
                            val doc = DocumentFile.fromTreeUri(context, parsedTree)
                            if (doc != null && doc.exists() && doc.listFiles().isEmpty()) {
                                doc.delete()
                            }
                        }
                        runCatching {
                            context.contentResolver.releasePersistableUriPermission(
                                parsedTree,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                    }
                    preferences.removeSafFolderUri(treeUri)
                }
            }
            dao.deleteVideosInFolder(treeUri)
            dao.deleteFolder(treeUri)
            affectedFolders.remove(treeUri)
        }
        affectedFolders.forEach { refreshFolderCount(it) }
        val allVideosNow = dao.getAllVideosOnce().mapTo(HashSet()) { it.uri }
        val allFoldersNow = dao.getFoldersOnce().mapTo(HashSet()) { it.treeUri }
        runCatching { preferences.pruneStaleEntries(allVideosNow, allFoldersNow) }
    }

    suspend fun clearWatchHistory() = withContext(Dispatchers.IO) {
        dao.clearAllPlaybackProgress()
        preferences.clearWatchHistoryPrefs()
    }

    suspend fun hideFolder(treeUri: String) = withContext(Dispatchers.IO) {
        preferences.addHiddenFolderUri(treeUri)
    }

    suspend fun hideVideos(uris: List<String>) = withContext(Dispatchers.IO) {
        if (uris.isNotEmpty()) {
            preferences.addHiddenVideoUris(uris)
        }
    }

    suspend fun renameTitle(uriKey: String, newTitle: String) = withContext(Dispatchers.IO) {
        preferences.setRenamedTitle(uriKey, newTitle)
    }

    /**
     * Renames the actual video file on disk when storage permissions allow,
     * falling back to display-only rename if the underlying provider rejects renaming.
     */
    suspend fun renameVideoOnDisk(video: VideoEntity, requestedBaseName: String): Boolean = withContext(Dispatchers.IO) {
        val sanitized = requestedBaseName.trim()
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .trim()
        if (sanitized.isEmpty()) return@withContext false

        val oldUriStr = video.uri
        val oldUri = runCatching { Uri.parse(oldUriStr) }.getOrNull()
        val currentDot = video.title.lastIndexOf('.')
        val ext = if (currentDot in 1 until video.title.length - 1) {
            video.title.substring(currentDot)
        } else ""
        val targetFileName = if (ext.isNotEmpty() && !sanitized.endsWith(ext, ignoreCase = true)) {
            "$sanitized$ext"
        } else {
            sanitized
        }

        var renamedOnDisk = false
        var newUriStr = oldUriStr

        if (oldUri != null) {
            when (oldUri.scheme?.lowercase()) {
                "file" -> {
                    val srcPath = oldUri.path
                    if (!srcPath.isNullOrBlank()) {
                        val srcFile = java.io.File(srcPath)
                        val dstFile = java.io.File(srcFile.parentFile ?: srcFile, targetFileName)
                        if (srcFile.exists() && !dstFile.exists() && runCatching { srcFile.renameTo(dstFile) }.getOrDefault(false)) {
                            renamedOnDisk = true
                            newUriStr = Uri.fromFile(dstFile).toString()
                            runCatching {
                                android.media.MediaScannerConnection.scanFile(
                                    context,
                                    arrayOf(srcFile.absolutePath, dstFile.absolutePath),
                                    null,
                                    null
                                )
                            }
                        }
                    }
                }
                "content" -> {
                    if (oldUri.authority == android.provider.MediaStore.AUTHORITY) {
                        // Try updating MediaStore DISPLAY_NAME (works directly with All Files Access or app-owned files)
                        val updatedRows = runCatching {
                            val values = android.content.ContentValues().apply {
                                put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, targetFileName)
                            }
                            context.contentResolver.update(oldUri, values, null, null)
                        }.getOrDefault(0)
                        if (updatedRows > 0) {
                            renamedOnDisk = true
                        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R &&
                            android.os.Environment.isExternalStorageManager()
                        ) {
                            // Direct filesystem rename fallback under All Files Access
                            val dataPath = runCatching {
                                context.contentResolver.query(
                                    oldUri,
                                    arrayOf(android.provider.MediaStore.Video.Media.DATA),
                                    null, null, null
                                )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                            }.getOrNull()
                            if (!dataPath.isNullOrBlank()) {
                                val srcFile = java.io.File(dataPath)
                                val dstFile = java.io.File(srcFile.parentFile ?: srcFile, targetFileName)
                                if (srcFile.exists() && !dstFile.exists() && runCatching { srcFile.renameTo(dstFile) }.getOrDefault(false)) {
                                    renamedOnDisk = true
                                    runCatching {
                                        android.media.MediaScannerConnection.scanFile(
                                            context,
                                            arrayOf(srcFile.absolutePath, dstFile.absolutePath),
                                            null,
                                            null
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val docRenamed = runCatching {
                            android.provider.DocumentsContract.renameDocument(context.contentResolver, oldUri, targetFileName)
                        }.getOrNull()
                        if (docRenamed != null) {
                            renamedOnDisk = true
                            newUriStr = docRenamed.toString()
                        }
                    }
                }
            }
        }

        if (renamedOnDisk) {
            if (newUriStr != oldUriStr) {
                dao.deleteVideo(oldUriStr)
                dao.upsertVideo(video.copy(uri = newUriStr, title = targetFileName))
                preferences.renameSavedUriKeys(oldUriStr, newUriStr)
            } else {
                dao.upsertVideo(video.copy(title = targetFileName))
            }
            preferences.setRenamedTitle(oldUriStr, "")
            preferences.setRenamedTitle(newUriStr, "")
        } else {
            preferences.setRenamedTitle(oldUriStr, sanitized)
        }
        renamedOnDisk
    }

    suspend fun renameFolderOnDisk(folder: FolderEntity, newName: String): Boolean = withContext(Dispatchers.IO) {
        val sanitized = newName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_").trim()
        if (sanitized.isEmpty()) return@withContext false

        var renamedOnDisk = false
        if (folder.treeUri.startsWith("content://") && !folder.treeUri.startsWith("mediastore://")) {
            val docUri = runCatching { Uri.parse(folder.treeUri) }.getOrNull()
            if (docUri != null) {
                renamedOnDisk = runCatching {
                    val doc = DocumentFile.fromTreeUri(context, docUri)
                    doc?.renameTo(sanitized) == true
                }.getOrDefault(false)
            }
        } else if (folder.treeUri.startsWith("mediastore://") &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R &&
            android.os.Environment.isExternalStorageManager()
        ) {
            // Find the folder's real filesystem path from any video inside it
            val sampleVideo = dao.getAllVideosOnce().firstOrNull { it.folderUri == folder.treeUri }
            val samplePath = sampleVideo?.let { v ->
                runCatching {
                    context.contentResolver.query(
                        Uri.parse(v.uri),
                        arrayOf(android.provider.MediaStore.Video.Media.DATA),
                        null, null, null
                    )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull()
            }
            val srcDir = samplePath?.let { java.io.File(it).parentFile }
            if (srcDir != null && srcDir.exists() && srcDir.isDirectory) {
                val dstDir = java.io.File(srcDir.parentFile ?: srcDir, sanitized)
                if (!dstDir.exists() && runCatching { srcDir.renameTo(dstDir) }.getOrDefault(false)) {
                    renamedOnDisk = true
                    runCatching {
                        android.media.MediaScannerConnection.scanFile(
                            context,
                            arrayOf(srcDir.absolutePath, dstDir.absolutePath),
                            null,
                            null
                        )
                    }
                    scanDeviceMediaStore()
                }
            }
        }

        if (renamedOnDisk) {
            preferences.setRenamedTitle(folder.treeUri, "")
            if (folder.treeUri.startsWith("content://")) {
                dao.upsertFolder(folder.copy(name = sanitized))
            }
        } else {
            preferences.setRenamedTitle(folder.treeUri, sanitized)
        }
        renamedOnDisk
    }

    suspend fun moveVideoToVaultDetailed(video: VideoEntity): VaultMoveOutcome = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(video.uri)
            val encrypted = vaultManager.encryptVideoIntoVault(
                sourceUri = uri,
                title = video.title,
                durationMs = video.durationMs,
                sizeBytes = video.sizeBytes,
                width = video.width,
                height = video.height,
                allowWhenLocked = true
            ) ?: return@runCatching VaultMoveOutcome.Failed

            when (val del = vaultManager.deleteOriginalAfterVaultMove(uri)) {
                is com.example.data.vault.DeleteOriginalResult.Deleted -> {
                    dao.upsertVaultVideo(encrypted)
                    dao.removeVideoFromAllPlaylists(video.uri)
                    dao.deleteVideo(video.uri)
                    video.folderUri?.let { refreshFolderCount(it) }
                    VaultMoveOutcome.Success(encrypted, originalDeleted = true)
                }
                is com.example.data.vault.DeleteOriginalResult.PendingPermission -> {
                    VaultMoveOutcome.PendingDelete(del.intentSender, encrypted, video)
                }
                is com.example.data.vault.DeleteOriginalResult.Unavailable -> {
                    // Keep the original video visible in the library because it could not be removed from storage.
                    dao.upsertVaultVideo(encrypted)
                    VaultMoveOutcome.Success(encrypted, originalDeleted = false)
                }
            }
        }.getOrDefault(VaultMoveOutcome.Failed)
    }

    suspend fun moveVideosToVaultBatch(videos: List<VideoEntity>): VaultBatchMoveOutcome =
        withContext(Dispatchers.IO) {
            if (videos.isEmpty()) return@withContext VaultBatchMoveOutcome.Failed
            val encryptedItems = mutableListOf<VaultVideoEntity>()
            val succeededVideos = mutableListOf<VideoEntity>()
            for (video in videos) {
                val uri = runCatching { Uri.parse(video.uri) }.getOrNull() ?: continue
                val encrypted = runCatching {
                    vaultManager.encryptVideoIntoVault(
                        sourceUri = uri,
                        title = video.title,
                        durationMs = video.durationMs,
                        sizeBytes = video.sizeBytes,
                        width = video.width,
                        height = video.height,
                        allowWhenLocked = true
                    )
                }.getOrNull()
                if (encrypted != null) {
                    encryptedItems.add(encrypted)
                    succeededVideos.add(video)
                }
            }
            if (encryptedItems.isEmpty()) return@withContext VaultBatchMoveOutcome.Failed

            val uris = succeededVideos.map { Uri.parse(it.uri) }
            val del = vaultManager.deleteOriginalsBatchDetailed(uris)
            val sender = del.pendingPermission
            if (sender != null) {
                VaultBatchMoveOutcome.PendingDelete(sender, encryptedItems, succeededVideos)
            } else {
                removeDeletedOriginalsAndPersistVault(
                    vaultItems = encryptedItems,
                    originalVideos = succeededVideos,
                    deletedUris = del.deletedUris
                )
            }
        }

    suspend fun finalizePendingVaultMove(vaultItem: VaultVideoEntity, originalVideo: VideoEntity) =
        finalizePendingBatchVaultMove(listOf(vaultItem), listOf(originalVideo))

    suspend fun finalizePendingBatchVaultMove(
        vaultItems: List<VaultVideoEntity>,
        originalVideos: List<VideoEntity>
    ): VaultBatchMoveOutcome.Success = withContext(Dispatchers.IO) {
        val uris = originalVideos.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
        val del = vaultManager.finalizeOriginalsAfterPrompt(uris)
        removeDeletedOriginalsAndPersistVault(
            vaultItems = vaultItems,
            originalVideos = originalVideos,
            deletedUris = del.deletedUris
        )
    }

    private suspend fun removeDeletedOriginalsAndPersistVault(
        vaultItems: List<VaultVideoEntity>,
        originalVideos: List<VideoEntity>,
        deletedUris: Set<String>
    ): VaultBatchMoveOutcome.Success {
        val affectedFolders = mutableSetOf<String>()
        vaultItems.forEach { dao.upsertVaultVideo(it) }
        var deletedCount = 0
        originalVideos.forEach { video ->
            if (video.uri in deletedUris) {
                deletedCount++
                dao.removeVideoFromAllPlaylists(video.uri)
                dao.deleteVideo(video.uri)
                video.folderUri?.let { affectedFolders.add(it) }
            }
        }
        affectedFolders.forEach { refreshFolderCount(it) }
        val remainingCount = (originalVideos.size - deletedCount).coerceAtLeast(0)
        return VaultBatchMoveOutcome.Success(
            movedCount = vaultItems.size,
            deletedOriginalsCount = deletedCount,
            remainingOriginalsCount = remainingCount
        )
    }

    suspend fun rollbackPendingVaultMove(vaultItem: VaultVideoEntity) =
        rollbackPendingBatchVaultMove(listOf(vaultItem))

    suspend fun rollbackPendingBatchVaultMove(vaultItems: List<VaultVideoEntity>) =
        withContext(Dispatchers.IO) {
            vaultItems.forEach { item ->
                vaultManager.deleteVaultItemFiles(item)
                dao.deleteVaultVideo(item.id)
            }
        }

    suspend fun importUrisToVault(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (uri in uris) {
            runCatching {
                val meta = scanner.extractVideoMetadata(uri, folderUri = null)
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
        }
        count
    }

    suspend fun restoreVaultVideo(item: VaultVideoEntity): com.example.data.vault.VaultRestoreResult =
        withContext(Dispatchers.IO) {
            val result = vaultManager.restoreFromVaultDetailed(item)
            if (!result.success) return@withContext result
            dao.deleteVaultVideo(item.id)
            if (result.restoredUri.startsWith("file://")) {
                val restoredFolderUri = "vault://restored"
                val file = java.io.File(Uri.parse(result.restoredUri).path.orEmpty())
                val video = VideoEntity(
                    uri = result.restoredUri,
                    folderUri = restoredFolderUri,
                    title = item.title,
                    mimeType = "video/mp4",
                    durationMs = item.durationMs,
                    sizeBytes = if (file.exists()) file.length() else item.sizeBytes,
                    width = item.width,
                    height = item.height,
                    addedAt = System.currentTimeMillis()
                )
                dao.upsertVideo(video)
                refreshFolderCount(restoredFolderUri, fallbackName = "KinoX Vault")
            }
            result
        }

    suspend fun deleteVaultVideo(item: VaultVideoEntity) = withContext(Dispatchers.IO) {
        vaultManager.deleteVaultItemFiles(item)
        dao.deleteVaultVideo(item.id)
    }

    suspend fun updateVaultThumbPath(id: String, thumbPath: String) = withContext(Dispatchers.IO) {
        dao.updateVaultThumbPath(id, thumbPath)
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
}
