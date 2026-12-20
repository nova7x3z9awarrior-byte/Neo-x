package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FolderEntity::class,
        VideoEntity::class,
        PlaylistEntity::class,
        PlaylistVideoCrossRef::class,
        VaultVideoEntity::class,
        BookmarkEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class KinoXDatabase : RoomDatabase() {
    abstract fun kinoXDao(): KinoXDao

    companion object {
        @Volatile
        private var INSTANCE: KinoXDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS playlists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS playlist_videos (playlistId INTEGER NOT NULL, videoUri TEXT NOT NULL, addedAt INTEGER NOT NULL, PRIMARY KEY(playlistId, videoUri))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS vault_videos (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, originalUri TEXT NOT NULL, encryptedFilePath TEXT NOT NULL, encryptedThumbPath TEXT NOT NULL, durationMs INTEGER NOT NULL, sizeBytes INTEGER NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, addedAt INTEGER NOT NULL)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_videos_folderUri ON videos (folderUri)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_videos_lastPlayedAt ON videos (lastPlayedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_videos_addedAt ON videos (addedAt)")
                db.execSQL("DROP TABLE IF EXISTS streams")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS bookmarks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, videoUri TEXT NOT NULL, positionMs INTEGER NOT NULL, label TEXT NOT NULL, createdAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bookmarks_videoUri ON bookmarks (videoUri)")
            }
        }

        fun getInstance(context: Context): KinoXDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KinoXDatabase::class.java,
                    "kinox_media.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
