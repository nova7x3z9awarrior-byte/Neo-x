package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val treeUri: String,
    val name: String,
    val colorIndex: Int,
    val videoCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["folderUri"]),
        Index(value = ["lastPlayedAt"]),
        Index(value = ["addedAt"])
    ]
)
data class VideoEntity(
    @PrimaryKey val uri: String,
    val folderUri: String? = null,
    val title: String,
    val mimeType: String = "video/*",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false
)

@Immutable
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "playlist_videos",
    primaryKeys = ["playlistId", "videoUri"]
)
data class PlaylistVideoCrossRef(
    val playlistId: Long,
    val videoUri: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "vault_videos")
data class VaultVideoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val originalUri: String,
    val encryptedFilePath: String,
    val encryptedThumbPath: String,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["videoUri"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoUri: String,
    val positionMs: Long,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val videoCount: Int
)
