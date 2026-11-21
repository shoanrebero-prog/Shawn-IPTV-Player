package com.shawn.iptvplayer.data.local

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Transaction
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<CatalogItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CatalogCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSectionState(state: CatalogSectionStateEntity)

    @Query("""
        SELECT * FROM catalog_section_state
        WHERE profileId = :profileId
        ORDER BY kind
    """)
    fun observeSectionStates(profileId: String): Flow<List<CatalogSectionStateEntity>>

    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId
            AND i.kind = s.kind
            AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId
            AND i.kind IN ('MOVIE', 'SERIES')
        ORDER BY
            CASE WHEN i.addedTimestamp > 0 THEN i.addedTimestamp
                 ELSE -i.sourceOrder END DESC,
            i.sourceOrder DESC
        LIMIT :limit
    """)
    fun observeRecentContent(profileId: String, limit: Int = 12): Flow<List<CatalogItemEntity>>

    @Query("""
        SELECT * FROM catalog_section_state
        WHERE profileId = :profileId AND kind = :kind
        LIMIT 1
    """)
    suspend fun getSectionState(profileId: String, kind: String): CatalogSectionStateEntity?

    @Query("""
        SELECT * FROM catalog_section_state
        WHERE profileId = :profileId AND kind = :kind
        LIMIT 1
    """)
    fun observeSectionState(profileId: String, kind: String): Flow<CatalogSectionStateEntity?>

    @Query("""
        UPDATE catalog_section_state
        SET status = 'ERROR', errorMessage = :errorMessage, lastSyncedAt = :failedAt
        WHERE profileId = :profileId AND kind = :kind
    """)
    suspend fun markSectionError(
        profileId: String,
        kind: String,
        errorMessage: String,
        failedAt: Long
    ): Int

    @Query("""
        SELECT c.* FROM catalog_categories AS c
        INNER JOIN catalog_section_state AS s
            ON c.profileId = s.profileId
            AND c.kind = s.kind
            AND c.snapshotId = s.snapshotId
        WHERE c.profileId = :profileId AND c.kind = :kind
        ORDER BY c.name COLLATE NOCASE
    """)
    fun observeActiveCategories(profileId: String, kind: String): Flow<List<CatalogCategoryEntity>>

    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId
            AND i.kind = s.kind
            AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId
            AND i.kind = :kind
            AND (:categoryId IS NULL OR i.categoryId = :categoryId)
        ORDER BY
            CASE WHEN :sortOrder = 'AZ' THEN i.name END COLLATE NOCASE ASC,
            CASE WHEN :sortOrder = 'ZA' THEN i.name END COLLATE NOCASE DESC,
            CASE WHEN :sortOrder = 'RECENT' THEN i.addedTimestamp END DESC,
            CASE WHEN :sortOrder = 'RATING' THEN i.rating END DESC,
            CASE WHEN :sortOrder = 'YEAR' THEN i.year END DESC,
            CASE WHEN :sortOrder = 'MOST_WATCHED' THEN i.viewCount END DESC,
            i.sourceOrder ASC
    """)
    fun pageSection(
        profileId: String,
        kind: String,
        categoryId: String?,
        sortOrder: String
    ): PagingSource<Int, CatalogItemEntity>

    @Query("""
        SELECT COUNT(*) FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId AND i.kind = s.kind AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId AND i.kind = :kind AND i.categoryId = :categoryId
    """)
    fun observeCategoryItemCount(profileId: String, kind: String, categoryId: String): Flow<Int>

    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId
            AND i.kind = s.kind
            AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId
            AND LOWER(i.name) LIKE '%' || LOWER(:searchText) || '%'
            AND (:kind IS NULL OR i.kind = :kind)
            AND (:categoryId IS NULL OR i.categoryId = :categoryId)
        ORDER BY
            CASE WHEN :kind IS NULL THEN
                CASE i.kind WHEN 'LIVE' THEN 0 WHEN 'MOVIE' THEN 1 WHEN 'SERIES' THEN 2 ELSE 9 END
                ELSE 0 END ASC,
            CASE WHEN :sortOrder = 'AZ' THEN i.name END COLLATE NOCASE ASC,
            CASE WHEN :sortOrder = 'ZA' THEN i.name END COLLATE NOCASE DESC,
            CASE WHEN :sortOrder = 'RECENT' THEN i.addedTimestamp END DESC,
            CASE WHEN :sortOrder = 'RATING' THEN i.rating END DESC,
            CASE WHEN :sortOrder = 'YEAR' THEN i.year END DESC,
            CASE WHEN :sortOrder = 'MOST_WATCHED' THEN i.viewCount END DESC,
            i.sourceOrder ASC
    """)
    fun search(
        profileId: String,
        searchText: String,
        kind: String?,
        categoryId: String?,
        sortOrder: String
    ): PagingSource<Int, CatalogItemEntity>

    @Query("""
        DELETE FROM catalog_items
        WHERE profileId = :profileId AND kind = :kind AND snapshotId = :snapshotId
    """)
    suspend fun deleteItemSnapshot(profileId: String, kind: String, snapshotId: String)

    @Query("""
        DELETE FROM catalog_categories
        WHERE profileId = :profileId AND kind = :kind AND snapshotId = :snapshotId
    """)
    suspend fun deleteCategorySnapshot(profileId: String, kind: String, snapshotId: String)

    @Query("""
        DELETE FROM catalog_items
        WHERE profileId = :profileId AND kind = :kind AND snapshotId != :activeSnapshotId
    """)
    suspend fun deleteOldItemSnapshots(profileId: String, kind: String, activeSnapshotId: String)

    @Query("""
        DELETE FROM catalog_categories
        WHERE profileId = :profileId AND kind = :kind AND snapshotId != :activeSnapshotId
    """)
    suspend fun deleteOldCategorySnapshots(profileId: String, kind: String, activeSnapshotId: String)

    @Query("""
        SELECT COUNT(*) FROM catalog_items
        WHERE profileId = :profileId AND kind = :kind AND snapshotId = :snapshotId
    """)
    suspend fun countSnapshot(profileId: String, kind: String, snapshotId: String): Long

    @Query("""
        UPDATE catalog_items
        SET isFavorite = :favorite
        WHERE profileId = :profileId AND kind = :kind AND itemId = :itemId
    """)
    suspend fun setFavorite(profileId: String, kind: String, itemId: String, favorite: Boolean)

    @Query("""
        SELECT * FROM catalog_items
        WHERE profileId = :profileId AND isFavorite = 1
        ORDER BY name COLLATE NOCASE
    """)
    fun observeFavorites(profileId: String): Flow<List<CatalogItemEntity>>


    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensureUserState(state: UserMediaStateEntity)

    @Query("""
        UPDATE user_media_state SET isFavorite = :favorite
        WHERE profileId = :profileId AND kind = :kind AND itemId = :itemId
    """)
    suspend fun updateUserFavorite(profileId: String, kind: String, itemId: String, favorite: Boolean)

    @Transaction
    suspend fun setUserFavorite(profileId: String, kind: String, itemId: String, favorite: Boolean) {
        ensureUserState(UserMediaStateEntity(profileId, kind, itemId))
        updateUserFavorite(profileId, kind, itemId, favorite)
    }

    @Query("""
        UPDATE user_media_state SET
            lastWatchedAt = :watchedAt,
            resumePositionMs = :positionMs,
            durationMs = :durationMs,
            viewCount = viewCount + CASE WHEN :newPlayback = 1 THEN 1 ELSE 0 END,
            mediaName = CASE WHEN :mediaName != '' THEN :mediaName ELSE mediaName END,
            iconUrl = CASE WHEN :iconUrl != '' THEN :iconUrl ELSE iconUrl END,
            categoryName = CASE WHEN :categoryName != '' THEN :categoryName ELSE categoryName END,
            extension = CASE WHEN :extension != '' THEN :extension ELSE extension END,
            season = CASE WHEN :season != '' THEN :season ELSE season END
        WHERE profileId = :profileId AND kind = :kind AND itemId = :itemId
    """)
    suspend fun updatePlaybackProgress(
        profileId: String,
        kind: String,
        itemId: String,
        watchedAt: Long,
        positionMs: Long,
        durationMs: Long,
        newPlayback: Boolean,
        mediaName: String,
        iconUrl: String,
        categoryName: String,
        extension: String,
        season: String
    )

    @Transaction
    suspend fun recordPlaybackProgress(
        profileId: String,
        kind: String,
        itemId: String,
        watchedAt: Long,
        positionMs: Long,
        durationMs: Long,
        newPlayback: Boolean,
        mediaName: String = "",
        iconUrl: String = "",
        categoryName: String = "",
        extension: String = "mp4",
        season: String = ""
    ) {
        ensureUserState(UserMediaStateEntity(profileId, kind, itemId))
        updatePlaybackProgress(profileId, kind, itemId, watchedAt, positionMs, durationMs, newPlayback,
            mediaName, iconUrl, categoryName, extension, season)
    }

    @Query("""
        SELECT * FROM user_media_state
        WHERE profileId = :profileId AND isFavorite = 1
        ORDER BY lastWatchedAt DESC, kind, itemId
    """)
    fun observeUserFavorites(profileId: String): Flow<List<UserMediaStateEntity>>

    @Query("""
        SELECT * FROM user_media_state
        WHERE profileId = :profileId AND resumePositionMs > 0
          AND (durationMs <= 0 OR resumePositionMs < durationMs - 60000)
        ORDER BY lastWatchedAt DESC
    """)
    fun observeContinueWatching(profileId: String): Flow<List<UserMediaStateEntity>>

    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId AND i.kind = s.kind AND i.snapshotId = s.snapshotId
        INNER JOIN user_media_state AS u
            ON i.profileId = u.profileId AND i.kind = u.kind AND i.itemId = u.itemId
        WHERE i.profileId = :profileId AND u.isFavorite = 1
        ORDER BY u.lastWatchedAt DESC, i.name COLLATE NOCASE
    """)
    fun observeFavoriteCatalogItems(profileId: String): Flow<List<CatalogItemEntity>>

    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId AND i.kind = s.kind AND i.snapshotId = s.snapshotId
        INNER JOIN user_media_state AS u
            ON i.profileId = u.profileId AND i.kind = u.kind AND i.itemId = u.itemId
        WHERE i.profileId = :profileId
          AND u.resumePositionMs > 0
          AND (u.durationMs <= 0 OR u.resumePositionMs < u.durationMs - 60000)
        ORDER BY u.lastWatchedAt DESC
    """)
    fun observeContinueWatchingItems(profileId: String): Flow<List<CatalogItemEntity>>

    @Query("""
        SELECT * FROM user_media_state
        WHERE profileId = :profileId AND kind = 'EPISODE' AND resumePositionMs > 0
          AND (durationMs <= 0 OR resumePositionMs < durationMs - 60000)
        ORDER BY lastWatchedAt DESC
    """)
    fun observeContinueWatchingEpisodes(profileId: String): Flow<List<UserMediaStateEntity>>

    @Query("""
        UPDATE user_media_state
        SET lastWatchedAt = 0, resumePositionMs = 0, durationMs = 0, viewCount = 0
        WHERE profileId = :profileId AND resumePositionMs > 0
    """)
    suspend fun clearAllPlaybackProgress(profileId: String)

    @Query("""
        SELECT * FROM user_media_state
        WHERE profileId = :profileId AND kind = :kind AND itemId = :itemId
        LIMIT 1
    """)
    suspend fun getUserMediaState(profileId: String, kind: String, itemId: String): UserMediaStateEntity?

    @Query("""
        UPDATE user_media_state
        SET lastWatchedAt = 0,
            resumePositionMs = 0,
            durationMs = 0,
            viewCount = 0
        WHERE profileId = :profileId AND kind = :kind AND itemId = :itemId
    """)
    suspend fun clearPlaybackProgress(profileId: String, kind: String, itemId: String)

    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId
            AND i.kind = s.kind
            AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId
            AND i.kind = :kind
            AND i.itemId = :itemId
        LIMIT 1
    """)
    suspend fun findItem(profileId: String, kind: String, itemId: String): CatalogItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId")
    suspend fun clearEpgPrograms(profileId: String)

    @Transaction
    suspend fun replaceEpgPrograms(profileId: String, programs: List<EpgProgramEntity>) {
        clearEpgPrograms(profileId)
        programs.chunked(500).forEach { batch -> insertEpgPrograms(batch) }
    }

    @Query("""
        SELECT * FROM epg_programs
        WHERE profileId = :profileId AND matchedItemId = :itemId
          AND startTimeUtc <= :nowUtc AND endTimeUtc > :nowUtc
        ORDER BY startTimeUtc DESC LIMIT 1
    """)
    suspend fun getCurrentEpgProgram(profileId: String, itemId: String, nowUtc: Long): EpgProgramEntity?

    @Query("""
        SELECT * FROM epg_programs
        WHERE profileId = :profileId AND matchedItemId = :itemId
          AND startTimeUtc >= :nowUtc
        ORDER BY startTimeUtc ASC LIMIT 1
    """)
    suspend fun getNextEpgProgram(profileId: String, itemId: String, nowUtc: Long): EpgProgramEntity?

    @Query("""
        SELECT * FROM epg_programs
        WHERE profileId = :profileId AND matchedItemId = :itemId
          AND endTimeUtc > :fromUtc
        ORDER BY startTimeUtc ASC LIMIT :limit
    """)
    fun observeEpgSchedule(profileId: String, itemId: String, fromUtc: Long, limit: Int = 24): Flow<List<EpgProgramEntity>>

    @Query("SELECT COUNT(*) FROM epg_programs WHERE profileId = :profileId")
    suspend fun countEpgPrograms(profileId: String): Int


    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId AND i.kind = s.kind AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId AND i.kind = 'LIVE'
        ORDER BY i.name COLLATE NOCASE
    """)
    suspend fun getActiveLiveItems(profileId: String): List<CatalogItemEntity>


    @Query("""
        SELECT * FROM epg_programs
        WHERE profileId = :profileId AND matchedItemId != ''
          AND endTimeUtc > :nowUtc AND startTimeUtc < :untilUtc
        ORDER BY matchedItemId, startTimeUtc
    """)
    suspend fun getEpgWindow(profileId: String, nowUtc: Long, untilUtc: Long): List<EpgProgramEntity>


    @Query("""
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
        GROUP BY channelId
        ORDER BY channelName COLLATE NOCASE
    """)
    suspend fun getEpgChannels(profileId: String): List<EpgProgramEntity>

    @Query("""
        UPDATE epg_programs
        SET matchedItemId = :itemId
        WHERE profileId = :profileId AND channelId = :channelId
    """)
    suspend fun setEpgChannelMatch(profileId: String, channelId: String, itemId: String)

    @Query("""
        SELECT * FROM epg_programs
        WHERE profileId = :profileId AND matchedItemId = :itemId
          AND endTimeUtc > :fromUtc AND startTimeUtc < :untilUtc
        ORDER BY startTimeUtc ASC
    """)
    suspend fun getEpgScheduleForDay(
        profileId: String,
        itemId: String,
        fromUtc: Long,
        untilUtc: Long
    ): List<EpgProgramEntity>

}
