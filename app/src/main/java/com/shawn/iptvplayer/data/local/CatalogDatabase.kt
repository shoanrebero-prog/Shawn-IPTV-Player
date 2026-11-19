package com.shawn.iptvplayer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CatalogItemEntity::class,
        CatalogItemFtsEntity::class,
        CatalogCategoryEntity::class,
        CatalogSectionStateEntity::class,
        UserMediaStateEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class CatalogDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS user_media_state (
                        profileId TEXT NOT NULL,
                        kind TEXT NOT NULL,
                        itemId TEXT NOT NULL,
                        isFavorite INTEGER NOT NULL DEFAULT 0,
                        lastWatchedAt INTEGER NOT NULL DEFAULT 0,
                        resumePositionMs INTEGER NOT NULL DEFAULT 0,
                        durationMs INTEGER NOT NULL DEFAULT 0,
                        viewCount INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(profileId, kind, itemId)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_user_media_state_profileId_isFavorite_lastWatchedAt ON user_media_state(profileId, isFavorite, lastWatchedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_user_media_state_profileId_lastWatchedAt ON user_media_state(profileId, lastWatchedAt)")
                db.execSQL("""
                    INSERT OR REPLACE INTO user_media_state
                    (profileId, kind, itemId, isFavorite, lastWatchedAt, resumePositionMs, durationMs, viewCount)
                    SELECT profileId, kind, itemId, MAX(isFavorite), MAX(lastWatchedAt),
                           MAX(resumePositionMs), MAX(durationMs), MAX(viewCount)
                    FROM catalog_items
                    GROUP BY profileId, kind, itemId
                    HAVING MAX(isFavorite) = 1 OR MAX(lastWatchedAt) > 0 OR MAX(resumePositionMs) > 0
                """.trimIndent())
            }
        }

        @Volatile
        private var INSTANCE: CatalogDatabase? = null

        fun getInstance(context: Context): CatalogDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CatalogDatabase::class.java,
                    "shawn_catalog.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
