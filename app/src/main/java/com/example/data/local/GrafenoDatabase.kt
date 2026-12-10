package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

@Database(
    entities = [
        LinkedFolderEntity::class,
        VideoEntryEntity::class,
        PlaybackStateEntity::class,
        WatchStatEntity::class,
        TitleWatchStatEntity::class,
        HourlyWatchStatEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class GrafenoDatabase : RoomDatabase() {
    abstract fun grafenoDao(): GrafenoDao

    companion object {
        private const val DB_NAME = "grafeno_vault.db"

        // Intentional legacy bridge for one-time migration from pre-release v1 installs.
        private const val LEGACY_DB_NAME = "lumacine_vault.db"

        @Volatile
        private var INSTANCE: GrafenoDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watch_stats (
                        dateIso TEXT NOT NULL,
                        categoryKey TEXT NOT NULL,
                        watchedMs INTEGER NOT NULL,
                        PRIMARY KEY(dateIso, categoryKey)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE video_entries ADD COLUMN detectedCategory TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS title_watch_stats (
                        dateIso TEXT NOT NULL,
                        videoUri TEXT NOT NULL,
                        categoryKey TEXT NOT NULL,
                        title TEXT NOT NULL,
                        watchedMs INTEGER NOT NULL,
                        weightedSpeedSumMs REAL NOT NULL,
                        PRIMARY KEY(dateIso, videoUri)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS hourly_watch_stats (
                        dateIso TEXT NOT NULL,
                        hourOfDay INTEGER NOT NULL,
                        watchedMs INTEGER NOT NULL,
                        PRIMARY KEY(dateIso, hourOfDay)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "UPDATE watch_stats SET categoryKey = 'SERIES' WHERE categoryKey = 'SERIES_ANIME'",
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE video_entries ADD COLUMN synopsis TEXT")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN studioOrAuthor TEXT")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN seasonNumber INTEGER")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN episodeNumber INTEGER")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN releaseYear INTEGER")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN genres TEXT")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN posterRemoteUrl TEXT")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN metadataSource TEXT")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN identificationConfidence REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN isMetadataLocked INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE video_entries ADD COLUMN isPrivateVault INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE video_entries ADD COLUMN isRemoteStream INTEGER NOT NULL DEFAULT 0")
            }
        }

        private fun migrateLegacyDatabaseIfNeeded(context: Context) {
            runCatching {
                val targetDb = context.getDatabasePath(DB_NAME)
                val legacyDb = context.getDatabasePath(LEGACY_DB_NAME)
                if (!targetDb.exists() && legacyDb.exists()) {
                    targetDb.parentFile?.mkdirs()
                    legacyDb.copyTo(targetDb, overwrite = false)
                    listOf("-wal", "-shm").forEach { suffix ->
                        val legacySidecar = File(legacyDb.absolutePath + suffix)
                        val targetSidecar = File(targetDb.absolutePath + suffix)
                        if (legacySidecar.exists() && !targetSidecar.exists()) {
                            legacySidecar.copyTo(targetSidecar, overwrite = false)
                        }
                    }
                }
            }
        }

        fun getInstance(context: Context): GrafenoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    migrateLegacyDatabaseIfNeeded(appContext)
                    Room.databaseBuilder(
                        appContext,
                        GrafenoDatabase::class.java,
                        DB_NAME,
                    )
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                        .build()
                }.also { INSTANCE = it }
            }
        }
    }
}
