package com.shawn.iptvplayer.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "epg_programs",
    primaryKeys = ["profileId", "channelId", "startTimeUtc"],
    indices = [
        Index(value = ["profileId", "matchedItemId", "startTimeUtc"]),
        Index(value = ["profileId", "channelId", "startTimeUtc", "endTimeUtc"])
    ]
)
data class EpgProgramEntity(
    val profileId: String,
    val channelId: String,
    val matchedItemId: String = "",
    val channelName: String = "",
    val startTimeUtc: Long,
    val endTimeUtc: Long,
    val title: String,
    val description: String = "",
    val category: String = ""
)
