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
import com.shawn.iptvplayer.data.remote.AuthenticationResult
import com.shawn.iptvplayer.data.remote.EpgProgramme
import com.shawn.iptvplayer.data.remote.CatalogKind
import com.shawn.iptvplayer.data.remote.SectionRefreshResult
import com.shawn.iptvplayer.data.remote.XtreamRemoteDataSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import java.util.concurrent.ConcurrentHashMap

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
    private val epgCache = ConcurrentHashMap<String, Pair<Long, List<EpgProgramme>>>()
    private val epgGate = Semaphore(3)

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

    fun observeSectionState(profileId: String, kind: CatalogKind): Flow<CatalogSectionStateEntity?> =
        dao.observeSectionState(profileId, kind.apiName)

    suspend fun getSectionState(profileId: String, kind: CatalogKind): CatalogSectionStateEntity? =
        dao.getSectionState(profileId, kind.apiName)

    suspend fun hasCatalog(profileId: String, kind: CatalogKind): Boolean =
        dao.getSectionState(profileId, kind.apiName)?.status != null &&
            dao.getSectionState(profileId, kind.apiName)?.status != "ERROR"

    fun observeCategories(profileId: String, kind: CatalogKind): Flow<List<CatalogCategoryEntity>> =
        dao.observeActiveCategories(profileId, kind.apiName)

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
        val matchQuery = toFtsQuery(query)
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
                    matchQuery = matchQuery,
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
        dao.setFavorite(profileId, item.kind, item.itemId, favorite)
    }

    fun observeFavorites(profileId: String): Flow<List<CatalogItemEntity>> =
        dao.observeFavorites(profileId)

    fun pageFavorites(profileId: String): Flow<PagingData<CatalogItemEntity>> =
        Pager(
            config = PagingConfig(
                pageSize = 60,
                prefetchDistance = 30,
                initialLoadSize = 120,
                enablePlaceholders = false,
                maxSize = 360
            ),
            pagingSourceFactory = { dao.pageFavorites(profileId) }
        ).flow

    fun observeContinueWatching(profileId: String): Flow<List<CatalogItemEntity>> =
        dao.observeContinueWatching(profileId)

    suspend fun updatePlaybackProgress(
        profileId: String,
        item: CatalogItemEntity,
        positionMs: Long,
        durationMs: Long
    ) {
        if (item.kind == "LIVE" || durationMs <= 0L || positionMs <= 0L) return
        val completed = positionMs >= (durationMs - 15_000L).coerceAtLeast(1L) ||
            positionMs.toDouble() / durationMs.toDouble() >= 0.95
        dao.updatePlaybackProgress(
            profileId = profileId,
            kind = item.kind,
            itemId = item.itemId,
            positionMs = positionMs,
            durationMs = durationMs,
            watchedAt = System.currentTimeMillis(),
            completed = completed
        )
    }

    suspend fun getShortEpg(
        credentials: PlaylistCredentials,
        streamId: String
    ): List<EpgProgramme> {
        val key = "${profileId(credentials)}:$streamId"
        val now = System.currentTimeMillis()
        epgCache[key]?.takeIf { it.first > now }?.let { return it.second }
        val programmes = epgGate.withPermit { remote.getShortEpg(credentials, streamId, 2) }
        epgCache[key] = (now + 90_000L) to programmes
        if (epgCache.size > 500) {
            epgCache.entries.removeAll { it.value.first <= now }
        }
        return programmes
    }

    private fun toFtsQuery(raw: String): String {
        val tokens = raw.trim()
            .split(Regex("\\s+"))
            .map { it.replace(Regex("[^\\p{L}\\p{N}]"), "") }
            .filter { it.length >= 1 }
            .distinct()
        return tokens.joinToString(" AND ") { token -> "\"$token\"*" }
    }
}
