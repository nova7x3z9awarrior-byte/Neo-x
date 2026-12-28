package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface KinoXDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getFoldersOnce(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<FolderEntity>)

    @Query("DELETE FROM folders WHERE treeUri = :treeUri")
    suspend fun deleteFolder(treeUri: String)

    @Query("DELETE FROM folders WHERE treeUri LIKE 'mediastore://%' AND treeUri NOT IN (:activeIds)")
    suspend fun deleteStaleMediaStoreFolders(activeIds: List<String>)

    @Query("DELETE FROM folders WHERE treeUri LIKE 'mediastore://%'")
    suspend fun deleteAllMediaStoreFolders()

    @Query("SELECT * FROM videos ORDER BY addedAt DESC")
    fun observeAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos")
    suspend fun getAllVideosOnce(): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE uri = :uri LIMIT 1")
    suspend fun getVideoByUri(uri: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVideosIgnore(videos: List<VideoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: VideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideos(videos: List<VideoEntity>)

    @Query("DELETE FROM videos WHERE folderUri LIKE 'mediastore://%' AND uri NOT IN (:activeUris)")
    suspend fun deleteStaleMediaStoreVideos(activeUris: List<String>)

    @Query("DELETE FROM videos WHERE folderUri LIKE 'mediastore://%'")
    suspend fun deleteAllMediaStoreVideos()

    @Query("DELETE FROM folders WHERE treeUri IN (:ids)")
    suspend fun deleteFoldersByIds(ids: List<String>)

    @Query("DELETE FROM videos WHERE uri IN (:uris)")
    suspend fun deleteVideosByUris(uris: List<String>)

    /**
     * Single atomic transaction so Room emits only one update per MediaStore scan (eliminates UI flicker).
     * Deletes stale rows in chunks of 500 to avoid SQLite's 999 bind-parameter limit on API 24-29.
     */
    @Transaction
    suspend fun replaceMediaStoreSnapshot(
        videos: List<VideoEntity>,
        folders: List<FolderEntity>
    ) {
        if (videos.isNotEmpty()) {
            val activeUris = videos.mapTo(HashSet(videos.size)) { it.uri }
            val staleVideoUris = getAllVideosOnce()
                .filter { it.folderUri?.startsWith("mediastore://") == true && it.uri !in activeUris }
                .map { it.uri }
            upsertVideos(videos)
            staleVideoUris.chunked(500).forEach { deleteVideosByUris(it) }
        } else {
            deleteAllMediaStoreVideos()
        }
        if (folders.isNotEmpty()) {
            val activeFolderIds = folders.mapTo(HashSet(folders.size)) { it.treeUri }
            val staleFolderIds = getFoldersOnce()
                .filter { it.treeUri.startsWith("mediastore://") && it.treeUri !in activeFolderIds }
                .map { it.treeUri }
            upsertFolders(folders)
            staleFolderIds.chunked(500).forEach { deleteFoldersByIds(it) }
        } else {
            deleteAllMediaStoreFolders()
        }
    }

    @Query("UPDATE videos SET lastPositionMs = :positionMs, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END, lastPlayedAt = :playedAt WHERE uri = :uri")
    suspend fun updatePlaybackProgress(uri: String, positionMs: Long, durationMs: Long, playedAt: Long)

    @Query("UPDATE videos SET lastPositionMs = 0, lastPlayedAt = 0")
    suspend fun clearAllPlaybackProgress()

    @Query("UPDATE videos SET isFavorite = :favorite WHERE uri = :uri")
    suspend fun updateFavorite(uri: String, favorite: Boolean)

    @Query("DELETE FROM videos WHERE uri = :uri")
    suspend fun deleteVideo(uri: String)

    @Query("DELETE FROM videos WHERE folderUri = :folderUri")
    suspend fun deleteVideosInFolder(folderUri: String)

    @Query("DELETE FROM playlist_videos WHERE videoUri IN (SELECT uri FROM videos WHERE folderUri = :folderUri)")
    suspend fun removePlaylistRefsInFolder(folderUri: String)

    @Query("DELETE FROM bookmarks WHERE videoUri IN (SELECT uri FROM videos WHERE folderUri = :folderUri)")
    suspend fun deleteBookmarksInFolder(folderUri: String)

    @Query("DELETE FROM playlist_videos WHERE videoUri IN (SELECT uri FROM videos WHERE folderUri LIKE 'demo://%')")
    suspend fun deleteLegacyDemoPlaylistRefs()

    @Query("DELETE FROM videos WHERE folderUri LIKE 'demo://%'")
    suspend fun deleteLegacyDemoVideos()

    @Query("DELETE FROM folders WHERE treeUri LIKE 'demo://%'")
    suspend fun deleteLegacyDemoFolders()

    @Transaction
    suspend fun deleteLegacyDemoData() {
        deleteLegacyDemoPlaylistRefs()
        deleteLegacyDemoVideos()
        deleteLegacyDemoFolders()
    }

    // Playlists
    @Query(
        """
        SELECT p.id, p.name, p.createdAt, COUNT(v.uri) AS videoCount
        FROM playlists p
        LEFT JOIN playlist_videos pv ON p.id = pv.playlistId
        LEFT JOIN videos v ON v.uri = pv.videoUri
        GROUP BY p.id
        ORDER BY p.createdAt DESC
        """
    )
    fun observePlaylistsWithCounts(): Flow<List<PlaylistWithCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_videos WHERE playlistId = :playlistId")
    suspend fun clearPlaylistVideos(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addVideoToPlaylist(crossRef: PlaylistVideoCrossRef)

    @Query("DELETE FROM playlist_videos WHERE playlistId = :playlistId AND videoUri = :videoUri")
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUri: String)

    @Query("DELETE FROM playlist_videos WHERE videoUri = :videoUri")
    suspend fun removeVideoFromAllPlaylists(videoUri: String)

    @Query(
        """
        SELECT v.* FROM videos v
        INNER JOIN playlist_videos pv ON v.uri = pv.videoUri
        WHERE pv.playlistId = :playlistId
        ORDER BY pv.addedAt ASC
        """
    )
    fun observeVideosForPlaylist(playlistId: Long): Flow<List<VideoEntity>>

    // Private Vault
    @Query("SELECT * FROM vault_videos ORDER BY addedAt DESC")
    fun observeVaultVideos(): Flow<List<VaultVideoEntity>>

    @Query("SELECT * FROM vault_videos")
    suspend fun getAllVaultVideosOnce(): List<VaultVideoEntity>

    @Query("SELECT COUNT(*) FROM vault_videos")
    fun observeVaultCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultVideo(item: VaultVideoEntity)

    @Query("DELETE FROM vault_videos WHERE id = :id")
    suspend fun deleteVaultVideo(id: String)

    @Query("SELECT * FROM vault_videos WHERE id = :id LIMIT 1")
    suspend fun getVaultVideoById(id: String): VaultVideoEntity?

    @Query("UPDATE vault_videos SET encryptedThumbPath = :thumbPath WHERE id = :id")
    suspend fun updateVaultThumbPath(id: String, thumbPath: String)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE videoUri = :videoUri ORDER BY positionMs ASC")
    fun observeBookmarksForVideo(videoUri: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Query("DELETE FROM bookmarks WHERE videoUri = :videoUri")
    suspend fun deleteBookmarksForVideo(videoUri: String)

    @Query("UPDATE bookmarks SET videoUri = :newUri WHERE videoUri = :oldUri")
    suspend fun migrateBookmarkVideoUri(oldUri: String, newUri: String)

    @Query("SELECT * FROM playlist_videos WHERE videoUri = :oldUri")
    suspend fun getPlaylistRefsForVideo(oldUri: String): List<PlaylistVideoCrossRef>

    @Query("DELETE FROM playlist_videos WHERE videoUri = :oldUri")
    suspend fun deletePlaylistRefsForVideo(oldUri: String)

    @Transaction
    suspend fun migrateVideoUriReferences(oldUri: String, newUri: String) {
        if (oldUri == newUri) return
        migrateBookmarkVideoUri(oldUri, newUri)
        val refs = getPlaylistRefsForVideo(oldUri)
        if (refs.isNotEmpty()) {
            deletePlaylistRefsForVideo(oldUri)
            refs.forEach { ref ->
                addVideoToPlaylist(ref.copy(videoUri = newUri))
            }
        }
    }
}
