package com.shawn.iptvplayer.data.repository

import android.content.Context
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.shawn.iptvplayer.PlaylistCredentials
import com.shawn.iptvplayer.PlaylistStore
import com.shawn.iptvplayer.data.local.CatalogCategoryEntity
import com.shawn.iptvplayer.data.local.CatalogDatabase
import com.shawn.iptvplayer.data.local.CatalogItemEntity
import com.shawn.iptvplayer.data.local.CatalogSectionStateEntity
import com.shawn.iptvplayer.data.local.UserMediaStateEntity
import com.shawn.iptvplayer.data.remote.AuthenticationResult
import com.shawn.iptvplayer.data.remote.CatalogKind
import com.shawn.iptvplayer.data.remote.SectionRefreshResult
import com.shawn.iptvplayer.data.remote.XtreamRemoteDataSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest

enum class CatalogSort(val value: String, val label: String) {
    DEFAULT("DEFAULT", "Provider order"),
    AZ("AZ", "A–Z"),
    ZA("ZA", "Z–A"),
    RECENT("RECENT", "Recently added"),
    RATING("RATING", "Rating"),
    YEAR("YEAR", "Year"),
    MOST_WATCHED("MOST_WATCHED", "Most watched")
}

class CatalogRepository(context: Context) {
    private val database = CatalogDatabase.getInstance(context)
    private val dao = database.catalogDao()
    private val remote = XtreamRemoteDataSource()

    suspend fun authenticateAndSave(credentials: PlaylistCredentials): AuthenticationResult {
        val result = remote.authenticate(credentials)
        if (result.success) PlaylistStore.save(context, credentials)
        return result
    }

    private val context = context.applicationContext

    fun savedPlaylist(): PlaylistCredentials? = PlaylistStore.load(context)

    fun profileId(credentials: PlaylistCredentials): String = remote.profileId(credentials)

    fun observeSectionStates(profileId: String): Flow<List<CatalogSectionStateEntity>> =
        dao.observeSectionStates(profileId)

    fun observeRecentContent(profileId: String, limit: Int = 12): Flow<List<CatalogItemEntity>> =
        dao.observeRecentContent(profileId, limit)

    fun observeSectionState(profileId: String, kind: CatalogKind): Flow<CatalogSectionStateEntity?> =
        dao.observeSectionState(profileId, kind.apiName)

    suspend fun getSectionState(profileId: String, kind: CatalogKind): CatalogSectionStateEntity? =
        dao.getSectionState(profileId, kind.apiName)

    suspend fun hasCatalog(profileId: String, kind: CatalogKind): Boolean {
        val state = dao.getSectionState(profileId, kind.apiName)
        return state != null && state.status != "ERROR"
    }

    fun observeCategories(profileId: String, kind: CatalogKind): Flow<List<CatalogCategoryEntity>> =
        dao.observeActiveCategories(profileId, kind.apiName)

    fun observeCategoryItemCount(profileId: String, kind: CatalogKind, categoryId: String): Flow<Int> =
        dao.observeCategoryItemCount(profileId, kind.apiName, categoryId)

    fun pageItems(
        profileId: String,
        kind: CatalogKind,
        categoryId: String?,
        sort: CatalogSort
    ): Flow<PagingData<CatalogItemEntity>> =
        Pager(
            config = PagingConfig(
                pageSize = 60,
                prefetchDistance = 30,
                initialLoadSize = 120,
                enablePlaceholders = false,
                maxSize = 360
            ),
            pagingSourceFactory = {
                dao.pageSection(profileId, kind.apiName, categoryId, sort.value)
            }
        ).flow

    fun search(
        profileId: String,
        query: String,
        kind: CatalogKind?,
        categoryId: String?,
        sort: CatalogSort
    ): Flow<PagingData<CatalogItemEntity>> {
        val searchText = query.trim()
        if (searchText.isBlank()) return flowOf(PagingData.empty())
        return Pager(
            config = PagingConfig(
                pageSize = 50,
                prefetchDistance = 25,
                initialLoadSize = 100,
                enablePlaceholders = false,
                maxSize = 300
            ),
            pagingSourceFactory = {
                dao.search(
                    profileId = profileId,
                    searchText = searchText,
                    kind = kind?.apiName,
                    categoryId = categoryId,
                    sortOrder = sort.value
                )
            }
        ).flow
    }

    suspend fun refreshSection(
        credentials: PlaylistCredentials,
        kind: CatalogKind,
        onProgress: (Long) -> Unit = {}
    ): SectionRefreshResult {
        val profileId = profileId(credentials)
        return remote.refreshSection(credentials, profileId, kind, dao, onProgress)
    }

    suspend fun refreshAll(
        credentials: PlaylistCredentials,
        onSectionFinished: (SectionRefreshResult) -> Unit = {}
    ): List<SectionRefreshResult> {
        val gate = Semaphore(2)
        return coroutineScope {
            CatalogKind.entries.map { kind ->
                async {
                    gate.withPermit {
                        refreshSection(credentials, kind).also(onSectionFinished)
                    }
                }
            }.awaitAll()
        }
    }

    suspend fun setFavorite(profileId: String, item: CatalogItemEntity, favorite: Boolean) {
        dao.setUserFavorite(profileId, item.kind, item.itemId, favorite)
    }

    suspend fun recordPlaybackProgress(
        profileId: String,
        kind: String,
        itemId: String,
        positionMs: Long,
        durationMs: Long,
        newPlayback: Boolean = false,
        mediaName: String = "",
        iconUrl: String = "",
        categoryName: String = "",
        extension: String = "mp4",
        season: String = ""
    ) {
        dao.recordPlaybackProgress(
            profileId = profileId,
            kind = kind,
            itemId = itemId,
            watchedAt = System.currentTimeMillis(),
            positionMs = positionMs.coerceAtLeast(0),
            durationMs = durationMs.coerceAtLeast(0),
            newPlayback = newPlayback,
            mediaName = mediaName,
            iconUrl = iconUrl,
            categoryName = categoryName,
            extension = extension,
            season = season
        )
    }

    fun observeFavorites(profileId: String): Flow<List<UserMediaStateEntity>> =
        dao.observeUserFavorites(profileId)

    fun observeContinueWatching(profileId: String): Flow<List<UserMediaStateEntity>> =
        dao.observeContinueWatching(profileId)

    fun observeContinueWatchingEpisodes(profileId: String): Flow<List<UserMediaStateEntity>> =
        dao.observeContinueWatchingEpisodes(profileId)

    suspend fun clearAllPlaybackProgress(profileId: String) =
        dao.clearAllPlaybackProgress(profileId)

    fun observeFavoriteItems(profileId: String): Flow<List<CatalogItemEntity>> =
        dao.observeFavoriteCatalogItems(profileId)

    fun observeContinueWatchingItems(profileId: String): Flow<List<CatalogItemEntity>> =
        dao.observeContinueWatchingItems(profileId)

    suspend fun getUserMediaState(profileId: String, kind: String, itemId: String): UserMediaStateEntity? =
        dao.getUserMediaState(profileId, kind, itemId)

    suspend fun findCatalogItem(profileId: String, kind: String, itemId: String): CatalogItemEntity? =
        dao.findItem(profileId, kind, itemId)

    suspend fun clearPlaybackProgress(profileId: String, kind: String, itemId: String) =
        dao.clearPlaybackProgress(profileId, kind, itemId)


    suspend fun importEpgFromUrl(profileId: String, url: String): com.shawn.iptvplayer.data.epg.EpgImportResult =
        com.shawn.iptvplayer.data.epg.EpgRepository(dao).importFromUrl(profileId, url)

    suspend fun getEpgGuide(profileId: String): List<com.shawn.iptvplayer.data.epg.EpgGuideChannel> =
        com.shawn.iptvplayer.data.epg.EpgRepository(dao).guide(profileId)

    suspend fun getEpgProgramCount(profileId: String): Int = dao.countEpgPrograms(profileId)

    suspend fun clearEpgData(profileId: String) = dao.clearEpgPrograms(profileId)

    suspend fun getEpgChannels(profileId: String): List<com.shawn.iptvplayer.data.local.EpgProgramEntity> =
        com.shawn.iptvplayer.data.epg.EpgRepository(dao).channels(profileId)

    suspend fun mapEpgChannel(profileId: String, xmltvChannelId: String, liveItemId: String) =
        com.shawn.iptvplayer.data.epg.EpgRepository(dao).mapChannel(profileId, xmltvChannelId, liveItemId)

    suspend fun getEpgScheduleForDay(profileId: String, liveItemId: String, dayOffset: Int): List<com.shawn.iptvplayer.data.local.EpgProgramEntity> =
        com.shawn.iptvplayer.data.epg.EpgRepository(dao).scheduleForDay(profileId, liveItemId, dayOffset)

    suspend fun getLiveChannels(profileId: String): List<CatalogItemEntity> =
        dao.getActiveLiveItems(profileId)


    private fun toFtsQuery(raw: String): String {
        val tokens = raw.trim()
            .split(Regex("\\s+"))
            .map { it.replace(Regex("[^\\p{L}\\p{N}]"), "") }
            .filter { it.length >= 1 }
            .distinct()
        return tokens.joinToString(" AND ") { token -> "\"$token\"*" }
    }
}
