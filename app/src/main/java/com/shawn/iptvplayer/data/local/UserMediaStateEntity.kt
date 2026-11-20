package com.shawn.iptvplayer.data.local

import androidx.room.Entity
import androidx.room.Index

/**
 * User-owned playback state is independent of provider catalogue snapshots.
 * Catalogue refreshes therefore cannot erase favourites or resume progress.
 */
@Entity(
    tableName = "user_media_state",
    primaryKeys = ["profileId", "kind", "itemId"],
    indices = [
        Index(value = ["profileId", "isFavorite", "lastWatchedAt"]),
        Index(value = ["profileId", "lastWatchedAt"])
    ]
)
data class UserMediaStateEntity(
    val profileId: String,
    val kind: String,
    val itemId: String,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long = 0,
    val resumePositionMs: Long = 0,
    val durationMs: Long = 0,
    val viewCount: Int = 0,
    val mediaName: String = "",
    val iconUrl: String = "",
    val categoryName: String = "",
    val extension: String = "mp4",
    val season: String = ""
)
