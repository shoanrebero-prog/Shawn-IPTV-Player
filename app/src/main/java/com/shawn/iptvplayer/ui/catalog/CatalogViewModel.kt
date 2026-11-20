package com.shawn.iptvplayer.ui.catalog

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.shawn.iptvplayer.PlaylistCredentials
import com.shawn.iptvplayer.data.local.CatalogItemEntity
import com.shawn.iptvplayer.data.local.CatalogSectionStateEntity
import com.shawn.iptvplayer.data.remote.AuthenticationResult
import com.shawn.iptvplayer.data.remote.CatalogKind
import com.shawn.iptvplayer.data.remote.SectionRefreshResult
import com.shawn.iptvplayer.data.repository.CatalogRepository
import com.shawn.iptvplayer.data.repository.CatalogSort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.util.concurrent.CopyOnWriteArrayList

data class CatalogueRefreshState(
    val busy: Boolean = false,
    val message: String = "",
    val completedSections: Int = 0,
    val totalSections: Int = 0,
    val lastResults: List<SectionRefreshResult> = emptyList()
)

/**
 * UI-facing coordinator for the Room-backed catalogue.
 * Network loading is streamed into Room by XtreamRemoteDataSource; screens observe
 * paged database data rather than retaining the provider's entire JSON catalogue.
 */
class CatalogViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CatalogRepository(application)

    private val _profileId = MutableStateFlow<String?>(null)
    val profileId: StateFlow<String?> = _profileId.asStateFlow()

    private val _refreshState = MutableStateFlow(CatalogueRefreshState())
    val refreshState: StateFlow<CatalogueRefreshState> = _refreshState.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _kind = MutableStateFlow<CatalogKind?>(null)
    private val _categoryId = MutableStateFlow<String?>(null)
    private val _sort = MutableStateFlow(CatalogSort.DEFAULT)

    init {
        repository.savedPlaylist()?.let { credentials ->
            _profileId.value = repository.profileId(credentials)
        }
    }

    val sectionStates: StateFlow<List<CatalogSectionStateEntity>> =
        _profileId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeSectionStates(id)
        }.catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val searchResults = combine(
        _profileId,
        _query.debounce(250),
        _kind,
        _categoryId,
        _sort
    ) { id, text, kind, category, sort ->
        SearchRequest(id, text, kind, category, sort)
    }.flatMapLatest { request ->
        val id = request.profileId
        if (id.isNullOrBlank() || request.query.isBlank()) {
            flowOf(PagingData.empty<CatalogItemEntity>())
        } else {
            repository.search(
                profileId = id,
                query = request.query,
                kind = request.kind,
                categoryId = request.categoryId,
                sort = request.sort
            )
        }
    }.cachedIn(viewModelScope)

    fun setSearchQuery(value: String) {
        _query.value = value
    }

    fun setSearchFilters(
        kind: CatalogKind? = _kind.value,
        categoryId: String? = _categoryId.value,
        sort: CatalogSort = _sort.value
    ) {
        _kind.value = kind
        _categoryId.value = categoryId
        _sort.value = sort
    }

    fun pageSection(
        kind: CatalogKind,
        categoryId: String? = null,
        sort: CatalogSort = CatalogSort.DEFAULT
    ) = _profileId.flatMapLatest { id ->
        if (id.isNullOrBlank()) flowOf(PagingData.empty<CatalogItemEntity>())
        else repository.pageItems(id, kind, categoryId, sort)
    }.cachedIn(viewModelScope)

    fun authenticateAndRefresh(credentials: PlaylistCredentials) {
        viewModelScope.launch {
            _refreshState.value = CatalogueRefreshState(busy = true, message = "Checking account…")
            val auth: AuthenticationResult = repository.authenticateAndSave(credentials)
            if (!auth.success) {
                _refreshState.value = CatalogueRefreshState(message = auth.message)
                return@launch
            }

            val id = repository.profileId(credentials)
            _profileId.value = id
            _refreshState.value = CatalogueRefreshState(
                busy = true,
                message = "Account verified. Loading Live TV, Movies and Series…",
                totalSections = CatalogKind.entries.size
            )

            val results = CopyOnWriteArrayList<SectionRefreshResult>()
            try {
                val completed = repository.refreshAll(credentials) { result ->
                    results.add(result)
                    _refreshState.value = _refreshState.value.copy(
                        completedSections = results.size,
                        lastResults = results.toList(),
                        message = "Loaded ${results.size} of ${CatalogKind.entries.size} sections"
                    )
                }
                val failed = completed.filterNot { it.success }
                _refreshState.value = CatalogueRefreshState(
                    busy = false,
                    message = if (failed.isEmpty()) "All catalogue sections are ready."
                    else "${failed.size} section(s) need attention. Retry them individually.",
                    completedSections = completed.size,
                    totalSections = CatalogKind.entries.size,
                    lastResults = completed
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _refreshState.value = _refreshState.value.copy(
                    busy = false,
                    message = error.message ?: "Catalogue refresh failed."
                )
            }
        }
    }

    fun refreshOneSection(credentials: PlaylistCredentials, kind: CatalogKind) {
        viewModelScope.launch {
            _refreshState.value = _refreshState.value.copy(busy = true, message = "Refreshing ${kind.name}…")
            val result = repository.refreshSection(credentials, kind)
            _refreshState.value = _refreshState.value.copy(
                busy = false,
                message = result.message,
                lastResults = _refreshState.value.lastResults
                    .filterNot { it.kind == kind } + result
            )
        }
    }

    fun setFavorite(item: CatalogItemEntity, favorite: Boolean) {
        val id = _profileId.value ?: return
        viewModelScope.launch { repository.setFavorite(id, item, favorite) }
    }

    private data class SearchRequest(
        val profileId: String?,
        val query: String,
        val kind: CatalogKind?,
        val categoryId: String?,
        val sort: CatalogSort
    )
}
