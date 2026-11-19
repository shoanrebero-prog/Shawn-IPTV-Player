package com.shawn.iptvplayer.data.local

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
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
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_items_fts AS f ON i.rowid = f.rowid
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId
            AND i.kind = s.kind
            AND i.snapshotId = s.snapshotId
        WHERE catalog_items_fts MATCH :matchQuery
            AND i.profileId = :profileId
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
        matchQuery: String,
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
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId
            AND i.kind = s.kind
            AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId AND i.isFavorite = 1
        ORDER BY i.name COLLATE NOCASE
    """)
    fun observeFavorites(profileId: String): Flow<List<CatalogItemEntity>>

    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId
            AND i.kind = s.kind
            AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId AND i.isFavorite = 1
        ORDER BY i.name COLLATE NOCASE
    """)
    fun pageFavorites(profileId: String): PagingSource<Int, CatalogItemEntity>

    @Query("""
        SELECT i.* FROM catalog_items AS i
        INNER JOIN catalog_section_state AS s
            ON i.profileId = s.profileId
            AND i.kind = s.kind
            AND i.snapshotId = s.snapshotId
        WHERE i.profileId = :profileId
            AND i.kind IN ('MOVIE', 'SERIES')
            AND i.isWatched = 0
            AND i.resumePositionMs > 0
            AND (i.durationMs = 0 OR i.resumePositionMs < i.durationMs)
        ORDER BY i.lastWatchedAt DESC
        LIMIT 24
    """)
    fun observeContinueWatching(profileId: String): Flow<List<CatalogItemEntity>>

    @Query("""
        UPDATE catalog_items
        SET resumePositionMs = CASE WHEN :completed THEN 0 ELSE :positionMs END,
            durationMs = :durationMs,
            lastWatchedAt = :watchedAt,
            isWatched = CASE WHEN :completed THEN 1 ELSE isWatched END,
            viewCount = CASE WHEN :completed AND isWatched = 0 THEN viewCount + 1 ELSE viewCount END
        WHERE profileId = :profileId AND kind = :kind AND itemId = :itemId
    """)
    suspend fun updatePlaybackProgress(
        profileId: String,
        kind: String,
        itemId: String,
        positionMs: Long,
        durationMs: Long,
        watchedAt: Long,
        completed: Boolean
    )

    @Query("""
        UPDATE catalog_items
        SET isFavorite = COALESCE((
                SELECT old.isFavorite FROM catalog_items AS old
                WHERE old.profileId = catalog_items.profileId
                    AND old.kind = catalog_items.kind
                    AND old.itemId = catalog_items.itemId
                    AND old.snapshotId != :newSnapshotId
                ORDER BY old.snapshotId DESC LIMIT 1
            ), isFavorite),
            isWatched = COALESCE((
                SELECT old.isWatched FROM catalog_items AS old
                WHERE old.profileId = catalog_items.profileId
                    AND old.kind = catalog_items.kind
                    AND old.itemId = catalog_items.itemId
                    AND old.snapshotId != :newSnapshotId
                ORDER BY old.snapshotId DESC LIMIT 1
            ), isWatched),
            lastWatchedAt = COALESCE((
                SELECT old.lastWatchedAt FROM catalog_items AS old
                WHERE old.profileId = catalog_items.profileId
                    AND old.kind = catalog_items.kind
                    AND old.itemId = catalog_items.itemId
                    AND old.snapshotId != :newSnapshotId
                ORDER BY old.snapshotId DESC LIMIT 1
            ), lastWatchedAt),
            resumePositionMs = COALESCE((
                SELECT old.resumePositionMs FROM catalog_items AS old
                WHERE old.profileId = catalog_items.profileId
                    AND old.kind = catalog_items.kind
                    AND old.itemId = catalog_items.itemId
                    AND old.snapshotId != :newSnapshotId
                ORDER BY old.snapshotId DESC LIMIT 1
            ), resumePositionMs),
            durationMs = COALESCE((
                SELECT old.durationMs FROM catalog_items AS old
                WHERE old.profileId = catalog_items.profileId
                    AND old.kind = catalog_items.kind
                    AND old.itemId = catalog_items.itemId
                    AND old.snapshotId != :newSnapshotId
                ORDER BY old.snapshotId DESC LIMIT 1
            ), durationMs),
            viewCount = COALESCE((
                SELECT old.viewCount FROM catalog_items AS old
                WHERE old.profileId = catalog_items.profileId
                    AND old.kind = catalog_items.kind
                    AND old.itemId = catalog_items.itemId
                    AND old.snapshotId != :newSnapshotId
                ORDER BY old.snapshotId DESC LIMIT 1
            ), viewCount)
        WHERE profileId = :profileId AND kind = :kind AND snapshotId = :newSnapshotId
    """)
    suspend fun copyPersonalStateToSnapshot(profileId: String, kind: String, newSnapshotId: String): Int

    @Query("""
        SELECT * FROM catalog_items
        WHERE profileId = :profileId AND kind = :kind AND itemId = :itemId
        ORDER BY snapshotId DESC
        LIMIT 1
    """)
    suspend fun findItem(profileId: String, kind: String, itemId: String): CatalogItemEntity?
}
