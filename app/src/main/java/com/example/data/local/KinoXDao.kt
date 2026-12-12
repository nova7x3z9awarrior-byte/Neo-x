package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KinoXDao {
    @Query("SELECT * FROM folders ORDER BY addedAt DESC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getFoldersOnce(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE treeUri = :treeUri")
    suspend fun deleteFolder(treeUri: String)

    @Query("SELECT * FROM videos ORDER BY addedAt DESC")
    fun observeAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE folderUri = :folderUri ORDER BY title COLLATE NOCASE ASC")
    fun observeVideosInFolder(folderUri: String): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 1")
    fun observeLastPlayedVideo(): Flow<VideoEntity?>

    @Query("SELECT * FROM videos WHERE uri = :uri LIMIT 1")
    suspend fun getVideoByUri(uri: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVideosIgnore(videos: List<VideoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: VideoEntity)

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
}
