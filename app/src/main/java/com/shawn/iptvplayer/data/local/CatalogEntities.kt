package com.shawn.iptvplayer.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "catalog_items",
    indices = [
        Index(value = ["profileId", "kind", "snapshotId", "itemId"], unique = true),
        Index(value = ["profileId", "kind", "snapshotId", "categoryId"]),
        Index(value = ["profileId", "kind", "snapshotId", "name"]),
        Index(value = ["profileId", "kind", "snapshotId", "addedTimestamp"]),
        Index(value = ["profileId", "kind", "snapshotId", "rating"])
    ]
)
data class CatalogItemEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "rowid")
    val rowId: Long = 0,
    val profileId: String,
    val kind: String,
    val snapshotId: String,
    val itemId: String,
    val name: String,
    val categoryId: String = "",
    val categoryName: String = "",
    val iconUrl: String = "",
    val extension: String = "",
    val addedTimestamp: Long = 0,
    val rating: Double = 0.0,
    val year: Int = 0,
    val language: String = "",
    val country: String = "",
    val isHd: Boolean = false,
    val isFavorite: Boolean = false,
    val isWatched: Boolean = false,
    val lastWatchedAt: Long = 0,
    val resumePositionMs: Long = 0,
    val durationMs: Long = 0,
    val sourceOrder: Long = 0,
    val viewCount: Int = 0
)

@Fts4(contentEntity = CatalogItemEntity::class)
@Entity(tableName = "catalog_items_fts")
data class CatalogItemFtsEntity(
    @PrimaryKey
    @ColumnInfo(name = "rowid")
    val rowId: Long,
    val name: String,
    val categoryName: String
)

@Entity(
    tableName = "catalog_categories",
    primaryKeys = ["profileId", "kind", "snapshotId", "categoryId"],
    indices = [Index(value = ["profileId", "kind", "snapshotId", "name"])]
)
data class CatalogCategoryEntity(
    val profileId: String,
    val kind: String,
    val snapshotId: String,
    val categoryId: String,
    val name: String,
    val parentId: String = ""
)

@Entity(
    tableName = "catalog_section_state",
    primaryKeys = ["profileId", "kind"]
)
data class CatalogSectionStateEntity(
    val profileId: String,
    val kind: String,
    val snapshotId: String,
    val itemCount: Long,
    val categoryCount: Int,
    val lastSyncedAt: Long,
    val status: String,
    val errorMessage: String = ""
)
