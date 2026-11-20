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
        UserMediaStateEntity::class,
        EpgProgramEntity::class
    ],
    version = 4,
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

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_media_state ADD COLUMN mediaName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_media_state ADD COLUMN iconUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_media_state ADD COLUMN categoryName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_media_state ADD COLUMN extension TEXT NOT NULL DEFAULT 'mp4'")
                db.execSQL("ALTER TABLE user_media_state ADD COLUMN season TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS epg_programs (
                        profileId TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        matchedItemId TEXT NOT NULL,
                        channelName TEXT NOT NULL,
                        startTimeUtc INTEGER NOT NULL,
                        endTimeUtc INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        category TEXT NOT NULL,
                        PRIMARY KEY(profileId, channelId, startTimeUtc)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_epg_programs_profileId_matchedItemId_startTimeUtc ON epg_programs(profileId, matchedItemId, startTimeUtc)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_epg_programs_profileId_channelId_startTimeUtc_endTimeUtc ON epg_programs(profileId, channelId, startTimeUtc, endTimeUtc)")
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
