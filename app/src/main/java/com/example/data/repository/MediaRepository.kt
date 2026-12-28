package com.example.data.repository

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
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
import android.app.RecoverableSecurityException
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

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

    suspend fun hasLibraryEntries(): Boolean = withContext(Dispatchers.IO) {
        dao.getFoldersOnce().isNotEmpty() || dao.getAllVideosOnce().isNotEmpty()
    }

    suspend fun scanDeviceMediaStore(pruneStale: Boolean = true): Int = withContext(Dispatchers.IO) {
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
                if (pruneStale) {
                    val allVideosNow = dao.getAllVideosOnce().mapTo(HashSet()) { it.uri }
                    val allFoldersNow = dao.getFoldersOnce().mapTo(HashSet()) { it.treeUri }
                    runCatching { preferences.pruneStaleEntries(allVideosNow, allFoldersNow) }
                }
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
                val scanCtx = currentCoroutineContext()
                val scanned = scanner.scanDocumentTree(
                    dir = rootDoc,
                    rootTreeUri = folder.treeUri,
                    showHiddenFiles = showHidden,
                    shouldContinue = { scanCtx.isActive }
                )
                if (!scanCtx.isActive) return@withContext
                val scannedUris = scanned.mapTo(HashSet()) { it.uri }
                dao.getAllVideosOnce()
                    .filter { it.folderUri == folder.treeUri && it.uri !in scannedUris }
                    .forEach { stale ->
                        dao.removeVideoFromAllPlaylists(stale.uri)
                        dao.deleteBookmarksForVideo(stale.uri)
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
            val scanCtx = currentCoroutineContext()
            val scanned = scanner.scanDocumentTree(
                dir = rootDoc,
                rootTreeUri = uriStr,
                showHiddenFiles = showHidden,
                shouldContinue = { scanCtx.isActive }
            )
            if (!scanCtx.isActive) return@withContext null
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
        dao.removePlaylistRefsInFolder(treeUri)
        dao.deleteBookmarksInFolder(treeUri)
        dao.deleteVideosInFolder(treeUri)
        dao.deleteFolder(treeUri)
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    suspend fun removeFolder(treeUri: String) = withContext(Dispatchers.IO) {
        dao.removePlaylistRefsInFolder(treeUri)
        dao.deleteBookmarksInFolder(treeUri)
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
        dao.deleteBookmarksForVideo(uri)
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

    fun hasEnoughStorageForVault(videos: List<VideoEntity>): Boolean {
        val totalBytes = videos.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        return vaultManager.hasEnoughStorageForVault(totalBytes)
    }

    private fun hasDirectDiskWriteAccess(): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q ->
                Environment.isExternalStorageLegacy() &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
            else ->
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
        }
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
            val folderTreeUris: List<String>,
            val deletedSoFarCount: Int = 0
        ) : PermanentDeleteOutcome()
        data object Failed : PermanentDeleteOutcome()
    }

    suspend fun permanentlyDeleteVideos(videos: List<VideoEntity>): PermanentDeleteOutcome =
        withContext(Dispatchers.IO) {
            if (videos.isEmpty()) return@withContext PermanentDeleteOutcome.Deleted(0)
            val videoUris = videos.map { it.uri }
            val parsedUris = videoUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
            val res = vaultManager.deletePermanentRequestOrExecuteDetailed(parsedUris)
            if (res.deletedUris.isNotEmpty()) {
                finalizePermanentDeleteDb(res.deletedUris.toList(), emptyList())
            }
            val sender = res.pendingPermission
            if (sender != null) {
                val remaining = videoUris.filterNot { it in res.deletedUris || it in res.failedUris }
                if (remaining.isNotEmpty()) {
                    return@withContext PermanentDeleteOutcome.PendingPermission(
                        intentSender = sender,
                        videoUris = remaining,
                        folderTreeUris = emptyList(),
                        deletedSoFarCount = res.deletedUris.size
                    )
                }
            }
            if (res.failedUris.isNotEmpty() && res.deletedUris.isEmpty()) {
                PermanentDeleteOutcome.Failed
            } else {
                PermanentDeleteOutcome.Deleted(res.deletedUris.size.coerceAtLeast(videoUris.size - res.failedUris.size))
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
            val res = vaultManager.deletePermanentRequestOrExecuteDetailed(parsedUris)
            if (res.deletedUris.isNotEmpty()) {
                finalizePermanentDeleteDb(res.deletedUris.toList(), emptyList())
            }
            val sender = res.pendingPermission
            if (sender != null) {
                val remaining = videoUris.filterNot { it in res.deletedUris || it in res.failedUris }
                return@withContext PermanentDeleteOutcome.PendingPermission(
                    intentSender = sender,
                    videoUris = remaining,
                    folderTreeUris = folderTreeUris,
                    deletedSoFarCount = res.deletedUris.size
                )
            }
            if (res.failedUris.isEmpty()) {
                finalizePermanentDeleteDb(emptyList(), folderTreeUris)
                PermanentDeleteOutcome.Deleted(res.deletedUris.size)
            } else {
                folderTreeUris.forEach { pendingDeleteFolderDirs.remove(it) }
                PermanentDeleteOutcome.Failed
            }
        }

    suspend fun finalizeApprovedPermanentDelete(
        videoUris: List<String>,
        folderTreeUris: List<String>,
        deletedSoFarCount: Int = 0
    ): PermanentDeleteOutcome = withContext(Dispatchers.IO) {
        val parsedUris = videoUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
        val res = vaultManager.finalizePermanentLocalDeletesDetailed(parsedUris, alreadyApprovedViaMediaStore = true)
        if (res.deletedUris.isNotEmpty()) {
            finalizePermanentDeleteDb(res.deletedUris.toList(), emptyList())
        }
        val totalDeleted = deletedSoFarCount + res.deletedUris.size
        val sender = res.pendingPermission
        if (sender != null) {
            val remaining = videoUris.filterNot { it in res.deletedUris || it in res.failedUris }
            if (remaining.isNotEmpty()) {
                return@withContext PermanentDeleteOutcome.PendingPermission(
                    intentSender = sender,
                    videoUris = remaining,
                    folderTreeUris = folderTreeUris,
                    deletedSoFarCount = totalDeleted
                )
            }
        }
        if (res.failedUris.isEmpty() || folderTreeUris.isEmpty()) {
            if (res.failedUris.isEmpty()) {
                finalizePermanentDeleteDb(emptyList(), folderTreeUris)
            } else {
                folderTreeUris.forEach { pendingDeleteFolderDirs.remove(it) }
            }
            if (totalDeleted == 0 && res.failedUris.isNotEmpty()) {
                PermanentDeleteOutcome.Failed
            } else {
                PermanentDeleteOutcome.Deleted(totalDeleted)
            }
        } else {
            folderTreeUris.forEach { pendingDeleteFolderDirs.remove(it) }
            PermanentDeleteOutcome.Failed
        }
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
            dao.deleteBookmarksForVideo(uri)
            dao.deleteVideo(uri)
        }
        folderTreeUris.forEach { treeUri ->
            when {
                treeUri.startsWith("mediastore://") -> {
                    val dirs = pendingDeleteFolderDirs.remove(treeUri).orEmpty()
                    if (hasDirectDiskWriteAccess()) {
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
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            )
                        }
                    }
                    preferences.removeSafFolderUri(treeUri)
                }
            }
            dao.removePlaylistRefsInFolder(treeUri)
            dao.deleteBookmarksInFolder(treeUri)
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

    sealed class RenameVideoOutcome {
        data object RenamedOnDisk : RenameVideoOutcome()
        data object DisplayOnlyRenamed : RenameVideoOutcome()
        data class PendingPermission(
            val intentSender: IntentSender,
            val video: VideoEntity,
            val requestedBaseName: String,
            val targetFileName: String
        ) : RenameVideoOutcome()
        data object Failed : RenameVideoOutcome()
    }

    data class RenameFolderResult(
        val renamedOnDisk: Boolean,
        val updatedFolder: FolderEntity
    )

    /**
     * Renames the actual video file on disk when storage permissions allow,
     * requests OS write approval via MediaStore/RecoverableSecurityException on Android 10+ when needed,
     * or falls back to display-only rename if the provider does not support renaming.
     */
    suspend fun renameVideoOnDisk(video: VideoEntity, requestedBaseName: String): RenameVideoOutcome =
        withContext(Dispatchers.IO) {
            val sanitized = requestedBaseName.trim()
                .replace(Regex("[/\\\\:*?\"<>|]"), "_")
                .trim()
            if (sanitized.isEmpty()) return@withContext RenameVideoOutcome.Failed

            val oldUriStr = video.uri
            val oldUri = runCatching { Uri.parse(oldUriStr) }.getOrNull()
            val knownExts = setOf(
                "mp4", "mkv", "mov", "webm", "avi", "m4v", "3gp", "flv", "ts", "m2ts",
                "wmv", "mpg", "mpeg", "ogv", "vob", "rmvb"
            )
            val currentDot = video.title.lastIndexOf('.')
            val rawOldExt = if (currentDot in 1 until video.title.length - 1) {
                video.title.substring(currentDot + 1).lowercase(java.util.Locale.US)
            } else ""
            val ext = if (rawOldExt in knownExts) ".$rawOldExt" else ""
            val sanitizedDot = sanitized.lastIndexOf('.')
            val sanitizedExt = if (sanitizedDot in 1 until sanitized.length - 1) {
                sanitized.substring(sanitizedDot + 1).lowercase(java.util.Locale.US)
            } else ""
            val targetFileName = if (ext.isNotEmpty() && sanitizedExt !in knownExts) {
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
                                scanPathsAndWait(listOf(srcFile.absolutePath, dstFile.absolutePath))
                            }
                        }
                    }
                    "content" -> {
                        if (oldUri.authority == MediaStore.AUTHORITY) {
                            var recoverableException: RecoverableSecurityException? = null
                            var updatedRows = 0
                            try {
                                val values = android.content.ContentValues().apply {
                                    put(MediaStore.Video.Media.DISPLAY_NAME, targetFileName)
                                }
                                updatedRows = context.contentResolver.update(oldUri, values, null, null)
                            } catch (secEx: SecurityException) {
                                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q &&
                                    secEx is RecoverableSecurityException
                                ) {
                                    recoverableException = secEx
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                            }

                            if (updatedRows > 0) {
                                renamedOnDisk = true
                            } else if (hasDirectDiskWriteAccess()) {
                                val dataPath = queryMediaStoreDataPath(oldUri)
                                if (!dataPath.isNullOrBlank()) {
                                    val srcFile = java.io.File(dataPath)
                                    val dstFile = java.io.File(srcFile.parentFile ?: srcFile, targetFileName)
                                    if (srcFile.exists() && !dstFile.exists() && runCatching { srcFile.renameTo(dstFile) }.getOrDefault(false)) {
                                        renamedOnDisk = true
                                        scanPathsAndWait(listOf(srcFile.absolutePath, dstFile.absolutePath))
                                    }
                                }
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    val sender = runCatching {
                                        MediaStore.createWriteRequest(context.contentResolver, listOf(oldUri)).intentSender
                                    }.getOrNull()
                                    if (sender != null) {
                                        return@withContext RenameVideoOutcome.PendingPermission(
                                            intentSender = sender,
                                            video = video,
                                            requestedBaseName = sanitized,
                                            targetFileName = targetFileName
                                        )
                                    }
                                } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && recoverableException != null) {
                                    return@withContext RenameVideoOutcome.PendingPermission(
                                        intentSender = recoverableException.userAction.actionIntent.intentSender,
                                        video = video,
                                        requestedBaseName = sanitized,
                                        targetFileName = targetFileName
                                    )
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
                commitRenamedVideoRecord(video, oldUriStr, newUriStr, targetFileName)
                RenameVideoOutcome.RenamedOnDisk
            } else {
                preferences.setRenamedTitle(oldUriStr, sanitized)
                RenameVideoOutcome.DisplayOnlyRenamed
            }
        }

    suspend fun finalizePendingVideoRename(
        video: VideoEntity,
        requestedBaseName: String,
        targetFileName: String
    ): RenameVideoOutcome = withContext(Dispatchers.IO) {
        val oldUriStr = video.uri
        val oldUri = runCatching { Uri.parse(oldUriStr) }.getOrNull()
            ?: return@withContext RenameVideoOutcome.Failed
        val updatedRows = runCatching {
            val values = android.content.ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, targetFileName)
            }
            context.contentResolver.update(oldUri, values, null, null)
        }.getOrDefault(0)
        if (updatedRows > 0) {
            commitRenamedVideoRecord(video, oldUriStr, oldUriStr, targetFileName)
            RenameVideoOutcome.RenamedOnDisk
        } else {
            val dataPath = queryMediaStoreDataPath(oldUri)
            if (!dataPath.isNullOrBlank()) {
                val srcFile = java.io.File(dataPath)
                val dstFile = java.io.File(srcFile.parentFile ?: srcFile, targetFileName)
                if (srcFile.exists() && !dstFile.exists() && runCatching { srcFile.renameTo(dstFile) }.getOrDefault(false)) {
                    scanPathsAndWait(listOf(srcFile.absolutePath, dstFile.absolutePath))
                    val refreshedUriStr = queryMediaStoreUriForPath(dstFile.absolutePath) ?: oldUriStr
                    commitRenamedVideoRecord(video, oldUriStr, refreshedUriStr, targetFileName)
                    return@withContext RenameVideoOutcome.RenamedOnDisk
                }
            }
            preferences.setRenamedTitle(oldUriStr, requestedBaseName)
            RenameVideoOutcome.DisplayOnlyRenamed
        }
    }

    private suspend fun commitRenamedVideoRecord(
        video: VideoEntity,
        oldUriStr: String,
        newUriStr: String,
        targetFileName: String
    ) {
        if (newUriStr != oldUriStr) {
            dao.deleteVideo(oldUriStr)
            dao.upsertVideo(video.copy(uri = newUriStr, title = targetFileName))
            dao.migrateVideoUriReferences(oldUriStr, newUriStr)
            preferences.renameSavedUriKeys(oldUriStr, newUriStr)
        } else {
            dao.upsertVideo(video.copy(title = targetFileName))
        }
        preferences.setRenamedTitle(oldUriStr, "")
        preferences.setRenamedTitle(newUriStr, "")
    }

    suspend fun renameFolderOnDisk(folder: FolderEntity, newName: String): RenameFolderResult = withContext(Dispatchers.IO) {
        val sanitized = newName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_").trim()
        if (sanitized.isEmpty()) return@withContext RenameFolderResult(false, folder)

        var renamedOnDisk = false
        var updatedFolder = folder.copy(name = sanitized)

        if (folder.treeUri.startsWith("content://") && !folder.treeUri.startsWith("mediastore://")) {
            val docUri = runCatching { Uri.parse(folder.treeUri) }.getOrNull()
            if (docUri != null) {
                renamedOnDisk = runCatching {
                    val doc = DocumentFile.fromTreeUri(context, docUri)
                    doc?.renameTo(sanitized) == true
                }.getOrDefault(false)
            }
        } else if (folder.treeUri.startsWith("mediastore://") && hasDirectDiskWriteAccess()) {
            val preRenameVideos = dao.getAllVideosOnce().filter { it.folderUri == folder.treeUri }
            val preRenamePaths = preRenameVideos.mapNotNull { v ->
                queryMediaStoreDataPath(Uri.parse(v.uri))?.let { path -> path to v }
            }
            val srcDir = preRenamePaths.firstOrNull()?.first?.let { java.io.File(it).parentFile }
            if (srcDir != null && srcDir.exists() && srcDir.isDirectory) {
                val dstDir = java.io.File(srcDir.parentFile ?: srcDir, sanitized)
                if (!dstDir.exists() && runCatching { srcDir.renameTo(dstDir) }.getOrDefault(false)) {
                    renamedOnDisk = true
                    val oldPaths = preRenamePaths.map { it.first }
                    val newPaths = dstDir.listFiles()
                        ?.filter { it.isFile }
                        ?.map { it.absolutePath }
                        ?.takeIf { it.isNotEmpty() }
                        ?: listOf(dstDir.absolutePath)
                    scanPathsAndWait((oldPaths + newPaths).distinct())
                    scanDeviceMediaStore(pruneStale = false)

                    // Preserve progress, favorites, playlists, bookmarks & track prefs if MediaStore reassigned URIs/bucketId
                    val uriMigrations = LinkedHashMap<String, String>()
                    var detectedNewBucketFolderUri: String? = null
                    val videosNow = dao.getAllVideosOnce()
                    val byPathAfter = videosNow.mapNotNull { v ->
                        queryMediaStoreDataPath(Uri.parse(v.uri))?.let { p -> p to v }
                    }.toMap()

                    val updatedEntities = mutableListOf<VideoEntity>()
                    preRenamePaths.forEach { (oldPath, oldVideo) ->
                        val expectedNewPath = java.io.File(dstDir, java.io.File(oldPath).name).absolutePath
                        val matched = byPathAfter[expectedNewPath]
                        if (matched != null) {
                            if (detectedNewBucketFolderUri == null && matched.folderUri?.startsWith("mediastore://") == true) {
                                detectedNewBucketFolderUri = matched.folderUri
                            }
                            if (matched.uri != oldVideo.uri) {
                                uriMigrations[oldVideo.uri] = matched.uri
                                dao.migrateVideoUriReferences(oldVideo.uri, matched.uri)
                                updatedEntities.add(
                                    matched.copy(
                                        lastPositionMs = maxOf(matched.lastPositionMs, oldVideo.lastPositionMs),
                                        lastPlayedAt = maxOf(matched.lastPlayedAt, oldVideo.lastPlayedAt),
                                        isFavorite = matched.isFavorite || oldVideo.isFavorite
                                    )
                                )
                            }
                        }
                    }
                    if (updatedEntities.isNotEmpty()) {
                        dao.upsertVideos(updatedEntities)
                    }
                    if (uriMigrations.isNotEmpty()) {
                        preferences.migrateUriKeysMap(uriMigrations)
                    }
                    val allVideosFinal = dao.getAllVideosOnce().mapTo(HashSet()) { it.uri }
                    val allFoldersFinal = dao.getFoldersOnce().mapTo(HashSet()) { it.treeUri }
                    runCatching { preferences.pruneStaleEntries(allVideosFinal, allFoldersFinal) }
                    val targetFolderUri = detectedNewBucketFolderUri
                    if (!targetFolderUri.isNullOrBlank()) {
                        updatedFolder = dao.getFoldersOnce().firstOrNull { it.treeUri == targetFolderUri }
                            ?: updatedFolder.copy(treeUri = targetFolderUri)
                    }
                }
            }
        }

        if (renamedOnDisk) {
            preferences.setRenamedTitle(folder.treeUri, "")
            preferences.setRenamedTitle(updatedFolder.treeUri, "")
            if (folder.treeUri.startsWith("content://")) {
                dao.upsertFolder(updatedFolder)
            }
        } else {
            preferences.setRenamedTitle(folder.treeUri, sanitized)
        }
        RenameFolderResult(renamedOnDisk = renamedOnDisk, updatedFolder = updatedFolder)
    }

    @Suppress("DEPRECATION")
    private fun queryMediaStoreDataPath(uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.Video.Media.DATA),
            null,
            null,
            null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun queryMediaStoreUriForPath(absPath: String): String? = runCatching {
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media._ID),
            "${MediaStore.Video.Media.DATA} = ?",
            arrayOf(absPath),
            null
        )?.use { c ->
            if (c.moveToFirst()) {
                val id = c.getLong(0)
                android.content.ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id).toString()
            } else null
        }
    }.getOrNull()

    private suspend fun scanPathsAndWait(paths: List<String>, timeoutMs: Long = 4_000L) {
        if (paths.isEmpty()) return
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                var remaining = paths.size
                val lock = Any()
                MediaScannerConnection.scanFile(
                    context,
                    paths.toTypedArray(),
                    null
                ) { _, _ ->
                    val done = synchronized(lock) {
                        remaining--
                        remaining <= 0
                    }
                    if (done && cont.isActive) {
                        cont.resume(Unit)
                    }
                }
            }
        }
    }

    suspend fun moveVideoToVaultDetailed(video: VideoEntity): VaultMoveOutcome = withContext(Dispatchers.IO) {
        val journal = vaultManager.getVaultMoveJournal()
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

            // Persist durable journal entry BEFORE deleting original so a crash never hides a vaulted video.
            journal.recordPending(
                com.example.data.vault.PendingVaultMove.fromEntity(encrypted, video.folderUri)
            )

            when (val del = vaultManager.deleteOriginalAfterVaultMove(uri)) {
                is com.example.data.vault.DeleteOriginalResult.Deleted -> {
                    dao.upsertVaultVideo(encrypted)
                    dao.removeVideoFromAllPlaylists(video.uri)
                    dao.deleteBookmarksForVideo(video.uri)
                    dao.deleteVideo(video.uri)
                    video.folderUri?.let { refreshFolderCount(it) }
                    journal.removePending(encrypted.id)
                    VaultMoveOutcome.Success(encrypted, originalDeleted = true)
                }
                is com.example.data.vault.DeleteOriginalResult.PendingPermission -> {
                    VaultMoveOutcome.PendingDelete(del.intentSender, encrypted, video)
                }
                is com.example.data.vault.DeleteOriginalResult.Unavailable -> {
                    // Keep the original video visible in the library because it could not be removed from storage.
                    dao.upsertVaultVideo(encrypted)
                    journal.removePending(encrypted.id)
                    VaultMoveOutcome.Success(encrypted, originalDeleted = false)
                }
            }
        }.getOrDefault(VaultMoveOutcome.Failed)
    }

    suspend fun moveVideosToVaultBatch(videos: List<VideoEntity>): VaultBatchMoveOutcome =
        withContext(Dispatchers.IO) {
            if (videos.isEmpty()) return@withContext VaultBatchMoveOutcome.Failed
            val journal = vaultManager.getVaultMoveJournal()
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
                    journal.recordPending(
                        com.example.data.vault.PendingVaultMove.fromEntity(encrypted, video.folderUri)
                    )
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
    ): VaultBatchMoveOutcome = withContext(Dispatchers.IO) {
        val uris = originalVideos.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
        val del = vaultManager.finalizeOriginalsAfterPrompt(uris)
        val sender = del.pendingPermission
        if (sender != null) {
            val handledUris = del.deletedUris + del.failedUris
            val settledItems = mutableListOf<VaultVideoEntity>()
            val settledVideos = mutableListOf<VideoEntity>()
            val remainingItems = mutableListOf<VaultVideoEntity>()
            val remainingVideos = mutableListOf<VideoEntity>()
            originalVideos.forEachIndexed { idx, video ->
                val item = vaultItems.getOrNull(idx)
                if (video.uri in handledUris) {
                    if (item != null) settledItems.add(item)
                    settledVideos.add(video)
                } else {
                    if (item != null) remainingItems.add(item)
                    remainingVideos.add(video)
                }
            }
            if (settledVideos.isNotEmpty()) {
                removeDeletedOriginalsAndPersistVault(
                    vaultItems = settledItems,
                    originalVideos = settledVideos,
                    deletedUris = del.deletedUris
                )
            }
            if (remainingVideos.isNotEmpty()) {
                return@withContext VaultBatchMoveOutcome.PendingDelete(
                    intentSender = sender,
                    vaultItems = remainingItems,
                    originalVideos = remainingVideos
                )
            }
        }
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
        val journal = vaultManager.getVaultMoveJournal()
        val affectedFolders = mutableSetOf<String>()
        vaultItems.forEach { dao.upsertVaultVideo(it) }
        var deletedCount = 0
        originalVideos.forEach { video ->
            if (video.uri in deletedUris) {
                deletedCount++
                dao.removeVideoFromAllPlaylists(video.uri)
                dao.deleteBookmarksForVideo(video.uri)
                dao.deleteVideo(video.uri)
                video.folderUri?.let { affectedFolders.add(it) }
            }
        }
        affectedFolders.forEach { refreshFolderCount(it) }
        vaultItems.forEach { journal.removePending(it.id) }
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
            val journal = vaultManager.getVaultMoveJournal()
            vaultItems.forEach { item ->
                vaultManager.deleteVaultItemFiles(item)
                dao.deleteVaultVideo(item.id)
                journal.removePending(item.id)
            }
        }

    suspend fun importUrisToVault(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        val journal = vaultManager.getVaultMoveJournal()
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
                    journal.recordPending(
                        com.example.data.vault.PendingVaultMove.fromEntity(encrypted, folderUri = null)
                    )
                    dao.upsertVaultVideo(encrypted)
                    journal.removePending(encrypted.id)
                    count++
                }
            }
        }
        count
    }

    /**
     * Reconciles incomplete vault operations after a crash or process kill:
     * 1. Removes stale `.part` writes and temporary playback cache files.
     * 2. Replays or cleans up pending journal entries recorded before original-file deletion.
     * 3. Recovers any valid unindexed `v_*.nexa` containers into the database (and deletes corrupt ones).
     */
    suspend fun recoverIncompleteVaultOperations() = withContext(Dispatchers.IO) {
        vaultManager.cleanupStaleTempFiles()
        val journal = vaultManager.getVaultMoveJournal()
        val pendingEntries = journal.loadAllPending()
        val affectedFolders = mutableSetOf<String>()

        for (entry in pendingEntries) {
            if (vaultManager.isVaultFileValid(entry.encryptedFilePath)) {
                dao.upsertVaultVideo(entry.toEntity())
                if (entry.originalUri.isNotBlank() && !vaultManager.originalUriStillExists(entry.originalUri)) {
                    dao.removeVideoFromAllPlaylists(entry.originalUri)
                    dao.deleteBookmarksForVideo(entry.originalUri)
                    dao.deleteVideo(entry.originalUri)
                    entry.folderUri?.let { affectedFolders.add(it) }
                }
            } else {
                vaultManager.removeOrphanVaultFilesById(entry.id)
                dao.deleteVaultVideo(entry.id)
            }
            journal.removePending(entry.id)
        }
        affectedFolders.forEach { refreshFolderCount(it) }

        val knownIds = dao.getAllVaultVideosOnce().mapTo(HashSet()) { it.id }
        val orphans = vaultManager.findOrphanedVaultVideoFiles(knownIds)
        for ((id, file) in orphans) {
            if (vaultManager.isVaultFileValid(file.absolutePath)) {
                val recovered = VaultVideoEntity(
                    id = id,
                    title = "Recovered Video ${id.take(6)}.mp4",
                    originalUri = "",
                    encryptedFilePath = file.absolutePath,
                    encryptedThumbPath = vaultManager.findThumbPathIfExists(id),
                    durationMs = 0L,
                    sizeBytes = file.length(),
                    width = 0,
                    height = 0
                )
                dao.upsertVaultVideo(recovered)
            } else {
                vaultManager.removeOrphanVaultFilesById(id)
            }
        }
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
                    mimeType = result.mimeType,
                    durationMs = item.durationMs,
                    sizeBytes = if (file.exists()) file.length() else item.sizeBytes,
                    width = item.width,
                    height = item.height,
                    addedAt = System.currentTimeMillis()
                )
                dao.upsertVideo(video)
                refreshFolderCount(restoredFolderUri, fallbackName = "KinoX Vault")
            } else if (result.restoredUri.startsWith("content://")) {
                val restoredUri = Uri.parse(result.restoredUri)
                val entity = runCatching {
                    scanner.extractVideoMetadata(restoredUri, folderUri = null, titleOverride = item.title)
                }.getOrNull() ?: VideoEntity(
                    uri = result.restoredUri,
                    folderUri = null,
                    title = item.title,
                    mimeType = result.mimeType,
                    durationMs = item.durationMs,
                    sizeBytes = item.sizeBytes,
                    width = item.width,
                    height = item.height,
                    addedAt = System.currentTimeMillis()
                )
                dao.upsertVideo(entity)
                scanDeviceMediaStore()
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
