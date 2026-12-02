package com.offlinemusic.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PlaylistEntity::class, PlaylistSongCrossRef::class, LyricsEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        /**
         * v1 → v2: adds `playlists.isFavorites` (built-in Favorites playlist).
         *
         * Without this migration Room would refuse to open an existing v1 database and the
         * app would crash on first launch after updating. NOT NULL with a DEFAULT keeps the
         * ALTER valid for existing rows; Room never relies on the default (inserts always
         * supply the value) and does not compare it against the entity during validation.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE playlists ADD COLUMN isFavorites INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /**
         * v2 → v3: adds the `lyrics` cache (one row per looked-up song, keyed by MediaStore id).
         * Column names, types and NOT NULL flags must match [LyricsEntity] exactly — Room
         * validates the schema against the entities when the database opens.
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lyrics` (" +
                        "`trackId` INTEGER NOT NULL, " +
                        "`plainLyrics` TEXT, " +
                        "`syncedLyrics` TEXT, " +
                        "`instrumental` INTEGER NOT NULL, " +
                        "`notFound` INTEGER NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`fetchedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`trackId`))"
                )
            }
        }

        /**
         * v3 → v4: adds `playlists.sortMode` (Title / Custom order — see PlaylistSort). Every
         * existing playlist gets 'TITLE', i.e. automatic A→Z; their stored song positions are
         * untouched and reappear when a playlist is switched to Custom order.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN sortMode TEXT NOT NULL DEFAULT 'TITLE'")
            }
        }

        fun create(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "offline_music.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
        }
    }
}
