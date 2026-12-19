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

    @Query("SELECT * FROM videos WHERE folderUri = :folderUri ORDER BY title COLLATE NOCASE ASC")
    fun observeVideosInFolder(folderUri: String): Flow<List<VideoEntity>>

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

    /**
     * Single atomic transaction so Room emits only one update per MediaStore scan (eliminates UI flicker).
     */
    @Transaction
    suspend fun replaceMediaStoreSnapshot(
        videos: List<VideoEntity>,
        folders: List<FolderEntity>
    ) {
        if (videos.isNotEmpty()) {
            upsertVideos(videos)
            deleteStaleMediaStoreVideos(videos.map { it.uri })
        } else {
            deleteAllMediaStoreVideos()
        }
        if (folders.isNotEmpty()) {
            upsertFolders(folders)
            deleteStaleMediaStoreFolders(folders.map { it.treeUri })
        } else {
            deleteAllMediaStoreFolders()
        }
    }

    @Query("UPDATE videos SET lastPositionMs = :positionMs, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END, lastPlayedAt = :playedAt WHERE uri = :uri")
    suspend fun updatePlaybackProgress(uri: String, positionMs: Long, durationMs: Long, playedAt: Long)

    @Query("UPDATE videos SET isFavorite = :favorite WHERE uri = :uri")
    suspend fun updateFavorite(uri: String, favorite: Boolean)

    @Query("DELETE FROM videos WHERE uri = :uri")
    suspend fun deleteVideo(uri: String)

    @Query("DELETE FROM videos WHERE folderUri = :folderUri")
    suspend fun deleteVideosInFolder(folderUri: String)

    @Query("SELECT * FROM streams ORDER BY lastPlayedAt DESC")
    fun observeStreams(): Flow<List<StreamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStream(stream: StreamEntity): Long

    @Query("DELETE FROM streams WHERE id = :id")
    suspend fun deleteStream(id: Long)

    // Playlists
    @Query(
        """
        SELECT p.id, p.name, p.createdAt, COUNT(pv.videoUri) AS videoCount
        FROM playlists p
        LEFT JOIN playlist_videos pv ON p.id = pv.playlistId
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

    @Query("SELECT COUNT(*) FROM vault_videos")
    fun observeVaultCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultVideo(item: VaultVideoEntity)

    @Query("DELETE FROM vault_videos WHERE id = :id")
    suspend fun deleteVaultVideo(id: String)

    @Query("SELECT * FROM vault_videos WHERE id = :id LIMIT 1")
    suspend fun getVaultVideoById(id: String): VaultVideoEntity?
}
