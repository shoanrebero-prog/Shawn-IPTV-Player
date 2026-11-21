package com.shawn.iptvplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.media3.common.MediaItem as PlayerMediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.shawn.iptvplayer.core.network.NetworkMonitor
import com.shawn.iptvplayer.data.local.CatalogItemEntity
import com.shawn.iptvplayer.data.local.CatalogSectionStateEntity
import com.shawn.iptvplayer.data.local.UserMediaStateEntity
import com.shawn.iptvplayer.data.remote.CatalogKind
import com.shawn.iptvplayer.data.epg.EpgGuideChannel
import com.shawn.iptvplayer.data.repository.CatalogRepository
import com.shawn.iptvplayer.data.repository.CatalogSort
import com.shawn.iptvplayer.ui.components.ChannelArtwork
import com.shawn.iptvplayer.ui.components.PosterCard
import com.shawn.iptvplayer.ui.components.PremiumHomeScreen
import com.shawn.iptvplayer.ui.components.ShawnHeroBanner
import com.shawn.iptvplayer.ui.theme.ShawnTheme
import com.shawn.iptvplayer.player.PremiumPlayerScreen
import com.shawn.iptvplayer.player.PlayerEngine
import com.shawn.iptvplayer.player.PlayerEnginePreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private val Night = Color(0xFF06131B)
private val Panel = Color(0xFF102A36)
private val PanelRaised = Color(0xFF163B4D)
private val Blue = Color(0xFF168CFF)
private val TextPrimary = Color(0xFFF4F8FB)
private val Muted = Color(0xFFB4C2CC)
private val Green = Color(0xFF69D69A)
private val Warning = Color(0xFFFFB36B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ShawnApp() }
    }
}

enum class MediaKind { LIVE, MOVIE, SERIES, EPISODE }

data class PlaylistCredentials(
    val name: String,
    val server: String,
    val username: String,
    val password: String
)

data class XtreamEntry(
    val id: String,
    val name: String,
    val icon: String,
    val categoryId: String,
    val extension: String,
    val kind: MediaKind,
    val season: String = ""
)

private fun android.content.Context.findActivityForBack(): android.app.Activity? {
    var current = this
    while (current is android.content.ContextWrapper) {
        if (current is android.app.Activity) return current
        current = current.baseContext
    }
    return null
}

@Composable
fun ShawnApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { CatalogRepository(context) }
    val networkMonitor = remember { NetworkMonitor(context) }
    val playerPreferences = remember(context) { PlayerEnginePreferences(context) }
    var preferredEngine by remember { mutableStateOf(playerPreferences.preferredEngine()) }
    val initialPlaylist = remember { repository.savedPlaylist() }

    var saved by remember { mutableStateOf(initialPlaylist) }
    val profileId = remember(saved) { saved?.let(repository::profileId) }
    var connected by remember { mutableStateOf(initialPlaylist != null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf(
            if (initialPlaylist == null) "Enter your Xtream Codes details to connect."
            else "Restoring your saved playlist…"
        )
    }
    var destination by remember { mutableStateOf("HOME") }
    var categorySearchText by remember { mutableStateOf("") }
    var globalSearchText by remember { mutableStateOf("") }
    var committedGlobalSearch by remember { mutableStateOf("") }
    var channelSearchText by remember { mutableStateOf("") }
    var committedChannelSearch by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var sortOrder by remember { mutableStateOf(CatalogSort.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var selectedSeries by remember { mutableStateOf<XtreamEntry?>(null) }
    var episodes by remember { mutableStateOf<List<XtreamEntry>>(emptyList()) }
    var playing by remember { mutableStateOf<XtreamEntry?>(null) }
    var playUrl by remember { mutableStateOf<String?>(null) }
    var initialResumePositionMs by remember { mutableLongStateOf(0L) }
    var lastPersistedProgressMs by remember(playing?.id) { mutableLongStateOf(-5000L) }
    var playbackCounted by remember(playing?.id) { mutableStateOf(false) }
    var playerFullscreen by remember { mutableStateOf(false) }

    fun navigateBack() {
        when {
            playerFullscreen -> Unit
            playing != null -> {
                playing = null
                playUrl = null
                playerFullscreen = false
            }
            selectedSeries != null -> selectedSeries = null
            selectedCategory != null -> {
                selectedCategory = null
                channelSearchText = ""
            }
            destination != "HOME" -> {
                destination = "HOME"
                selectedCategory = null
                categorySearchText = ""
                channelSearchText = ""
            }
            !connected -> context.findActivityForBack()?.finish()
        }
    }

    BackHandler(enabled = !playerFullscreen) { navigateBack() }
    var lastOnline by remember { mutableStateOf(true) }

    val online by networkMonitor.connectivity.collectAsStateWithLifecycle(initialValue = true)

    val sectionStatesFlow = remember(profileId) {
        if (profileId == null) flowOf(emptyList())
        else repository.observeSectionStates(profileId)
    }
    val sectionStates by sectionStatesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val favoriteItemsFlow = remember(profileId) {
        if (profileId == null) flowOf(emptyList())
        else repository.observeFavoriteItems(profileId)
    }
    val favoriteItems by favoriteItemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val continueItemsFlow = remember(profileId) {
        if (profileId == null) flowOf(emptyList())
        else repository.observeContinueWatchingItems(profileId)
    }
    val continueItems by continueItemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val continueEpisodeFlow = remember(profileId) {
        if (profileId == null) flowOf(emptyList())
        else repository.observeContinueWatchingEpisodes(profileId)
    }
    val continueEpisodeItems by continueEpisodeFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val favoriteIds = remember(favoriteItems) { favoriteItems.map { "${it.kind}:${it.itemId}" }.toSet() }

    val activeKind = when (destination) {
        "LIVE TV" -> CatalogKind.LIVE
        "MOVIES" -> CatalogKind.MOVIE
        "TV SERIES" -> CatalogKind.SERIES
        else -> null
    }

    val categoriesFlow = remember(profileId, activeKind) {
        if (profileId == null || activeKind == null) flowOf(emptyList())
        else repository.observeCategories(profileId, activeKind)
    }
    val categories by categoriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val categoryCountFlow = remember(profileId, activeKind, selectedCategory) {
        val categoryId = selectedCategory
        if (profileId == null || activeKind == null || categoryId == null) flowOf(0)
        else repository.observeCategoryItemCount(profileId, activeKind, categoryId)
    }
    val selectedCategoryItemCount by categoryCountFlow.collectAsStateWithLifecycle(initialValue = 0)

    LaunchedEffect(channelSearchText) {
        delay(300)
        committedChannelSearch = channelSearchText.trim()
    }

    LaunchedEffect(globalSearchText) {
        delay(300)
        committedGlobalSearch = globalSearchText.trim()
    }

    suspend fun refreshAll(credentials: PlaylistCredentials) {
        busy = true
        status = "Refreshing Live TV, Movies and Series…"
        val results = repository.refreshAll(credentials)
        val successCount = results.count { it.success }
        val failed = results.filterNot { it.success }
        status = when {
            failed.isEmpty() -> "Catalogue refresh complete. " +
                results.joinToString(" • ") { "${it.kind.apiName}: ${it.itemCount}" }
            successCount > 0 -> "Some sections loaded; other sections need attention. " +
                failed.joinToString { "${it.kind.apiName}: ${it.message}" }
            else -> "Catalogue refresh failed. " + failed.joinToString { "${it.kind.apiName}: ${it.message}" }
        }
        busy = false
    }

    // Restore the encrypted playlist and only fetch missing sections on a cold start.
    LaunchedEffect(Unit) {
        val credentials = saved
        if (credentials != null) {
            connected = true
            val key = repository.profileId(credentials)
            val missing = CatalogKind.entries.filterNot { repository.hasCatalog(key, it) }
            if (missing.isNotEmpty() && online) {
                busy = true
                status = "Restoring your saved playlist and downloading missing sections…"
                val results = repository.refreshAll(credentials)
                val failed = results.filterNot { it.success }
                status = if (failed.isEmpty()) {
                    "Saved playlist restored. Content is ready."
                } else {
                    "Saved playlist restored. Some sections could not refresh: " +
                        failed.joinToString { "${it.kind.apiName}: ${it.message}" }
                }
                busy = false
            } else {
                status = if (online) "Saved playlist restored from this device."
                    else "Saved playlist is available offline. Waiting for network…"
            }
        }
    }

    // If mobile data/Wi-Fi changes and returns, refresh sections without discarding the local catalogue.
    LaunchedEffect(online) {
        if (online && !lastOnline) {
            val credentials = saved
            if (credentials != null && !busy) {
                refreshAll(credentials)
            }
        }
        lastOnline = online
    }

    val itemFlow = remember(profileId, destination, activeKind, selectedCategory, committedChannelSearch, committedGlobalSearch, sortOrder) {
        when {
            profileId == null -> flowOf(PagingData.empty<CatalogItemEntity>())
            destination == "SEARCH" && committedGlobalSearch.isNotBlank() ->
                repository.search(profileId, committedGlobalSearch, null, null, sortOrder)
            destination == "SEARCH" -> flowOf(PagingData.empty<CatalogItemEntity>())
            activeKind == null || selectedCategory == null ->
                flowOf(PagingData.empty<CatalogItemEntity>())
            committedChannelSearch.isBlank() ->
                repository.pageItems(profileId, activeKind, selectedCategory, sortOrder)
            else -> repository.search(profileId, committedChannelSearch, activeKind, selectedCategory, sortOrder)
        }
    }
    val pagedItems = itemFlow.collectAsLazyPagingItems()

    ShawnTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Night,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (playerFullscreen) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing))
                    .then(if (playerFullscreen) Modifier else Modifier.imePadding())
                    .padding(if (playerFullscreen) 0.dp else 10.dp)
            ) {
                if (!playerFullscreen && destination != "HOME") AppHeader(
                    title = "WORLD SMART IPTV PRO",
                    showBack = true,
                    onBack = { navigateBack() },
                    onSettings = { destination = "SETTINGS" }
                )

                if (!playerFullscreen) Spacer(Modifier.height(6.dp))

                when {
                    !connected -> LoginScreen(
                        status = status,
                        busy = busy,
                        onConnect = { name, server, username, password ->
                            scope.launch {
                                busy = true
                                status = "Checking account details…"
                                val credentials = PlaylistCredentials(
                                    name = name.trim().ifBlank { "My Playlist" },
                                    server = server.trim().trimEnd('/'),
                                    username = username.trim(),
                                    password = password
                                )
                                val result = repository.authenticateAndSave(credentials)
                                if (result.success) {
                                    saved = credentials
                                    connected = true
                                    destination = "HOME"
                                    status = "Account accepted. Loading your catalogue…"
                                    refreshAll(credentials)
                                } else {
                                    status = result.message
                                    busy = false
                                }
                            }
                        }
                    )

                    playing != null && playUrl != null -> PlayerScreen(
                        entry = playing!!,
                        url = playUrl!!,
                        onFullscreenChange = { playerFullscreen = it },
                        onPlaybackProgress = { position, duration, isPlaying ->
                            val entry = playing
                            val key = profileId
                            if (entry != null && key != null && entry.kind in setOf(MediaKind.MOVIE, MediaKind.EPISODE) &&
                                (kotlin.math.abs(position - lastPersistedProgressMs) >= 5000L ||
                                    (!isPlaying && position != lastPersistedProgressMs))
                            ) {
                                lastPersistedProgressMs = position
                                val countThisPlayback = !playbackCounted
                                playbackCounted = true
                                scope.launch {
                                    repository.recordPlaybackProgress(
                                        profileId = key,
                                        kind = if (entry.kind == MediaKind.EPISODE) "EPISODE" else CatalogKind.MOVIE.apiName,
                                        itemId = entry.id,
                                        positionMs = position,
                                        durationMs = duration,
                                        newPlayback = countThisPlayback,
                                        mediaName = entry.name,
                                        iconUrl = entry.icon,
                                        categoryName = if (entry.kind == MediaKind.EPISODE) "Season ${entry.season}" else "Movies",
                                        extension = entry.extension,
                                        season = entry.season
                                    )
                                }
                            }
                        },
                        initialPositionMs = initialResumePositionMs
                    )

                    selectedSeries != null -> SeriesEpisodesScreen(
                        series = selectedSeries!!,
                        episodes = episodes,
                        onPlay = { episode ->
                            val credentials = saved
                            if (credentials != null) {
                                scope.launch {
                                    val key = profileId
                                    val state = if (key != null) repository.getUserMediaState(key, "EPISODE", episode.id) else null
                                    initialResumePositionMs = state?.resumePositionMs ?: 0L
                                    playing = episode
                                    playUrl = XtreamClient.streamUrl(credentials, episode)
                                }
                            }
                        },
                        onBack = { selectedSeries = null }
                    )

                    destination == "FAVORITES" -> PersonalLibraryScreen(
                        title = "FAVOURITES",
                        subtitle = "Your saved channels, movies and series",
                        items = favoriteItems,
                        emptyMessage = "Your favourites will appear here.",
                        onItem = { item ->
                            openCatalogItem(
                                item = item,
                                credentials = saved,
                                scope = scope,
                                onPlay = { entry, url ->
                                    scope.launch {
                                        val state = if (entry.kind == MediaKind.MOVIE && profileId != null) {
                                            repository.getUserMediaState(profileId, CatalogKind.MOVIE.apiName, entry.id)
                                        } else null
                                        initialResumePositionMs = state?.resumePositionMs ?: 0L
                                        playing = entry
                                        playUrl = url
                                    }
                                },
                                onSeries = { series, list -> selectedSeries = series; episodes = list }
                            )
                        },
                        onRemoveFavorite = { item ->
                            val key = profileId
                            if (key != null) scope.launch { repository.setFavorite(key, item, false) }
                        }
                    )

                    destination == "CONTINUE" -> PersonalLibraryScreen(
                        title = "CONTINUE WATCHING",
                        subtitle = "Pick up where you left off",
                        items = continueItems,
                        emptyMessage = "Movies and episodes with saved progress will appear here.",
                        episodeItems = continueEpisodeItems,
                        onClearAllProgress = {
                            val key = profileId
                            if (key != null) scope.launch { repository.clearAllPlaybackProgress(key) }
                        },
                        onEpisode = { state ->
                            val credentials = saved
                            if (credentials != null) {
                                val episode = XtreamEntry(
                                    id = state.itemId,
                                    name = state.mediaName.ifBlank { "Episode ${state.itemId}" },
                                    icon = state.iconUrl,
                                    categoryId = "",
                                    extension = state.extension,
                                    kind = MediaKind.EPISODE,
                                    season = state.season
                                )
                                initialResumePositionMs = state.resumePositionMs
                                playing = episode
                                playUrl = XtreamClient.streamUrl(credentials, episode)
                            }
                        },
                        onClearEpisode = { state ->
                            val key = profileId
                            if (key != null) scope.launch {
                                repository.clearPlaybackProgress(key, "EPISODE", state.itemId)
                            }
                        },
                        onClearProgress = { item ->
                            val key = profileId
                            if (key != null) scope.launch {
                                repository.clearPlaybackProgress(key, item.kind, item.itemId)
                            }
                        },
                        onItem = { item ->
                            openCatalogItem(
                                item = item,
                                credentials = saved,
                                scope = scope,
                                onPlay = { entry, url ->
                                    scope.launch {
                                        val state = if (entry.kind == MediaKind.MOVIE && profileId != null) {
                                            repository.getUserMediaState(profileId, CatalogKind.MOVIE.apiName, entry.id)
                                        } else null
                                        initialResumePositionMs = state?.resumePositionMs ?: 0L
                                        playing = entry
                                        playUrl = url
                                    }
                                },
                                onSeries = { series, list -> selectedSeries = series; episodes = list }
                            )
                        }
                    )


                    destination == "GUIDE" -> EpgGuideScreen(
                        profileId = profileId,
                        repository = repository,
                        onWatch = { itemId ->
                            val credentials = saved
                            val key = profileId
                            if (credentials != null && key != null) scope.launch {
                                val item = repository.findCatalogItem(key, "LIVE", itemId)
                                if (item != null) {
                                    val entry = XtreamEntry(
                                        id = item.itemId,
                                        name = item.name,
                                        icon = item.iconUrl,
                                        categoryId = item.categoryId,
                                        extension = item.extension,
                                        kind = MediaKind.LIVE
                                    )
                                    playing = entry
                                    playUrl = XtreamClient.streamUrl(credentials, entry)
                                }
                            }
                        }
                    )

                    destination == "SEARCH" -> GlobalSearchScreen(
                        query = globalSearchText,
                        onQueryChange = { globalSearchText = it },
                        items = pagedItems,
                        favoriteIds = favoriteIds,
                        onFavorite = { item, favorite ->
                            val key = profileId
                            if (key != null) scope.launch { repository.setFavorite(key, item, favorite) }
                        },
                        onItem = { item ->
                            openCatalogItem(
                                item = item,
                                credentials = saved,
                                scope = scope,
                                onPlay = { entry, url ->
                                    scope.launch {
                                        val state = if (entry.kind == MediaKind.MOVIE && profileId != null) {
                                            repository.getUserMediaState(profileId, CatalogKind.MOVIE.apiName, entry.id)
                                        } else null
                                        initialResumePositionMs = state?.resumePositionMs ?: 0L
                                        playing = entry
                                        playUrl = url
                                    }
                                },
                                onSeries = { series, list -> selectedSeries = series; episodes = list }
                            )
                        }
                    )

                    destination == "SETTINGS" -> SettingsScreen(
                        playlistName = saved?.name ?: "My Playlist",
                        online = online,
                        busy = busy,
                        status = status,
                        preferredEngine = preferredEngine,
                        onEngineChange = { engine ->
                            playerPreferences.setPreferredEngine(engine)
                            preferredEngine = engine
                        },
                        onRefreshAll = {
                            val credentials = saved
                            if (credentials != null && !busy) scope.launch { refreshAll(credentials) }
                        },
                        onChangePlaylist = {
                            connected = false
                            destination = "HOME"
                        },
                        onOpenGuide = { destination = "GUIDE" }
                    )

                    destination == "HOME" -> PremiumHomeScreen(
                        playlistName = saved?.name ?: "My Playlist",
                        sectionStates = sectionStates,
                        continueItems = continueItems,
                        favoriteCount = favoriteItems.size,
                        status = status,
                        online = online,
                        busy = busy,
                        onOpenSection = { destination = it; selectedCategory = null },
                        onRefreshAll = {
                            val credentials = saved
                            if (credentials != null && !busy) scope.launch { refreshAll(credentials) }
                        },
                        onOpenSettings = { destination = "SETTINGS" },
                        onOpenFavorites = { destination = "FAVORITES" },
                        onOpenGuide = { destination = "GUIDE" },
                        onOpenSearch = { destination = "SEARCH" },
                        onOpenContinue = { destination = "CONTINUE" }
                    )

                    activeKind != null -> SectionScreen(
                        kind = activeKind,
                        categories = categories,
                        selectedCategory = selectedCategory,
                        onCategory = { selectedCategory = it; channelSearchText = "" },
                        categorySearch = categorySearchText,
                        onCategorySearch = { categorySearchText = it },
                        channelSearch = channelSearchText,
                        onChannelSearch = { channelSearchText = it },
                        showCategoryMenu = showCategoryMenu,
                        onShowCategoryMenu = { showCategoryMenu = it },
                        sortOrder = sortOrder,
                        showSortMenu = showSortMenu,
                        onShowSortMenu = { showSortMenu = it },
                        onSort = { sortOrder = it },
                        items = pagedItems,
                        favoriteIds = favoriteIds,
                        onFavorite = { item, favorite ->
                            val key = profileId
                            if (key != null) scope.launch { repository.setFavorite(key, item, favorite) }
                        },
                        busy = busy,
                        sectionState = sectionStates.firstOrNull { it.kind == activeKind.apiName },
                        categoryItemCount = selectedCategoryItemCount,
                        onRefresh = {
                            val credentials = saved
                            if (credentials != null && !busy) {
                                scope.launch {
                                    busy = true
                                    val result = repository.refreshSection(credentials, activeKind)
                                    status = "${activeKind.apiName}: ${result.message}"
                                    busy = false
                                }
                            }
                        },
                        onItem = { item ->
                            openCatalogItem(
                                item = item,
                                credentials = saved,
                                scope = scope,
                                onPlay = { entry, url ->
                                    scope.launch {
                                        val state = if (entry.kind == MediaKind.MOVIE && profileId != null) {
                                            repository.getUserMediaState(profileId, CatalogKind.MOVIE.apiName, entry.id)
                                        } else null
                                        initialResumePositionMs = state?.resumePositionMs ?: 0L
                                        playing = entry
                                        playUrl = url
                                    }
                                },
                                onSeries = { series, list -> selectedSeries = series; episodes = list }
                            )
                        }
                    )
                }

                if (!playerFullscreen && connected && playing == null && selectedSeries == null) {
                    Spacer(Modifier.height(8.dp))
                    BottomNavigationBar(
                        selected = destination,
                        onSelect = {
                            destination = it
                            selectedCategory = null
                            categorySearchText = ""
                            channelSearchText = ""
                        }
                    )
                }

                if (!playerFullscreen) Spacer(Modifier.height(2.dp))
            }
        }
    }
}

private fun openCatalogItem(
    item: CatalogItemEntity,
    credentials: PlaylistCredentials?,
    scope: kotlinx.coroutines.CoroutineScope,
    onPlay: (XtreamEntry, String) -> Unit,
    onSeries: (XtreamEntry, List<XtreamEntry>) -> Unit
) {
    val account = credentials ?: return
    val kind = when (item.kind) {
        "LIVE" -> MediaKind.LIVE
        "MOVIE" -> MediaKind.MOVIE
        "SERIES" -> MediaKind.SERIES
        else -> return
    }
    val entry = XtreamEntry(
        id = item.itemId,
        name = item.name,
        icon = item.iconUrl,
        categoryId = item.categoryId,
        extension = item.extension,
        kind = kind
    )
    if (kind == MediaKind.SERIES) {
        scope.launch {
            val list = XtreamClient.loadSeriesEpisodes(account, item.itemId)
            onSeries(entry, list)
        }
    } else {
        onPlay(entry, XtreamClient.streamUrl(account, entry))
    }
}

@Composable
private fun AppHeader(title: String, showBack: Boolean, onBack: () -> Unit, onSettings: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showBack) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
        } else Spacer(Modifier.width(40.dp))
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Text("STREAM • DISCOVER • ENJOY", color = Muted, fontSize = 8.sp, letterSpacing = 2.sp)
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSettings, modifier = Modifier.size(40.dp)) { Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = TextPrimary) }
    }
}

@Composable
private fun ColumnScope.LoginScreen(
    status: String,
    busy: Boolean,
    onConnect: (String, String, String, String) -> Unit
) {
    var playlistName by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(23.dp)).background(Color(0xFF153D58)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.PlaylistAdd, contentDescription = null, tint = Color(0xFF9BDFFF), modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("Welcome to World Smart IPTV PRO", color = TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Connect your Xtream Codes playlist", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 540.dp),
            shape = RoundedCornerShape(22.dp),
            color = Panel
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("PLAYLIST DETAILS", color = Color(0xFF8DCDF0), fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                FormField("Playlist Name", playlistName, { playlistName = it }, "My Playlist")
                Spacer(Modifier.height(12.dp))
                FormField("Server URL + Port", server, { server = it }, "http://server:8080")
                Spacer(Modifier.height(12.dp))
                FormField("Username", username, { username = it }, "Username")
                Spacer(Modifier.height(12.dp))
                FormField("Password", password, { password = it }, "Password", secret = true)
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { onConnect(playlistName, server, username, password) },
                    enabled = !busy && server.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White)
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                    } else {
                        Icon(Icons.Outlined.PlaylistAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (busy) "CONNECTING…" else "CONNECT PLAYLIST", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(14.dp))
                Text(status, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = Green, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text("Your playlist credentials are encrypted on this device.", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ColumnScope.HomeScreen(
    playlistName: String,
    sectionStates: List<CatalogSectionStateEntity>,
    status: String,
    online: Boolean,
    busy: Boolean,
    onOpenSection: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onChangePlaylist: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("GOOD TO SEE YOU", color = Muted, fontSize = 9.sp, letterSpacing = 1.8.sp)
                    Text("Discover your library", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Surface(shape = RoundedCornerShape(50), color = if (online) Color(0xFF123C39) else Color(0xFF493522)) {
                    Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (online) Green else Warning))
                        Spacer(Modifier.width(6.dp))
                        Text(if (online) "ONLINE" else "OFFLINE", color = if (online) Green else Warning, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { ShawnHeroBanner(playlistName = playlistName, onExploreLive = { onOpenSection("LIVE TV") }) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("YOUR CONTENT", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(if (busy) "SYNCING…" else "LOCAL LIBRARY", color = Muted, fontSize = 9.sp)
            }
        }
        item { SectionSummaryTile("LIVE TV", sectionStates.firstOrNull { it.kind == "LIVE" }, onClick = { onOpenSection("LIVE TV") }) }
        item { SectionSummaryTile("MOVIES", sectionStates.firstOrNull { it.kind == "MOVIE" }, onClick = { onOpenSection("MOVIES") }) }
        item { SectionSummaryTile("TV SERIES", sectionStates.firstOrNull { it.kind == "SERIES" }, onClick = { onOpenSection("TV SERIES") }) }
        item {
            Button(
                onClick = onRefreshAll,
                enabled = online && !busy,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Blue)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (busy) "REFRESHING CONTENT…" else "REFRESH ALL CONTENT", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        item {
            OutlinedButton(onClick = onChangePlaylist, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                Icon(Icons.Outlined.Settings, contentDescription = null, tint = Muted)
                Spacer(Modifier.width(8.dp))
                Text("OPEN SETTINGS", color = TextPrimary)
            }
        }
        item { Text(status, color = Muted, fontSize = 11.sp) }
    }
}

@Composable
private fun SectionSummaryTile(title: String, state: CatalogSectionStateEntity?, onClick: () -> Unit) {
    val icon = when (title) {
        "LIVE TV" -> Icons.Outlined.LiveTv
        "MOVIES" -> Icons.Outlined.Movie
        else -> Icons.Outlined.VideoLibrary
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = Panel),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF173D54)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color(0xFF91D6FB), modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    when (state?.status) {
                        "READY" -> "Ready to explore"
                        "EMPTY" -> "No items returned by provider"
                        "ERROR" -> "Refresh needs attention"
                        else -> state?.status ?: "Not loaded yet"
                    },
                    color = Muted,
                    fontSize = 10.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(state?.itemCount?.toString() ?: "—", color = Green, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Text("ITEMS", color = Muted, fontSize = 8.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.width(7.dp))
            Icon(Icons.Outlined.ArrowForward, contentDescription = "Open $title", tint = Blue, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun ColumnScope.GlobalSearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    items: androidx.paging.compose.LazyPagingItems<CatalogItemEntity>,
    favoriteIds: Set<String>,
    onFavorite: (CatalogItemEntity, Boolean) -> Unit,
    onItem: (CatalogItemEntity) -> Unit
) {
    Column(Modifier.fillMaxWidth().weight(1f)) {
        Text("SEARCH", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Find channels, movies and series in your library", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = Blue) },
            trailingIcon = {
                if (query.isNotBlank()) TextButton(onClick = { onQueryChange("") }) {
                    Text("CLEAR", color = Blue, fontSize = 10.sp)
                }
            },
            placeholder = { Text("Search all content…", color = Muted) },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Blue,
                unfocusedBorderColor = Color(0xFF36546A),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = Blue,
                focusedContainerColor = Panel,
                unfocusedContainerColor = Panel
            )
        )
        Spacer(Modifier.height(8.dp))
        if (query.isBlank()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = Color(0xFF7297AD), modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Search your entire playlist", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text("Live TV • Movies • Series", color = Muted, fontSize = 11.sp)
                }
            }
        } else {
            PagingContentList(
                lazyItems = items,
                onItem = onItem,
                busy = false,
                favoriteIds = favoriteIds,
                onFavorite = onFavorite,
                emptyText = "No results found for “$query”.",
                kind = null
            )
        }
    }
}

@Composable
private fun ColumnScope.SettingsScreen(
    playlistName: String,
    online: Boolean,
    busy: Boolean,
    status: String,
    preferredEngine: PlayerEngine,
    onEngineChange: (PlayerEngine) -> Unit,
    onRefreshAll: () -> Unit,
    onChangePlaylist: () -> Unit,
    onOpenGuide: () -> Unit
) {
    var engineMenu by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("SETTINGS", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Manage your playlist and playback experience", color = Muted, fontSize = 11.sp)
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(17.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PLAYLIST ACCOUNT", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(playlistName, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (online) Green else Warning))
                    Spacer(Modifier.width(7.dp))
                    Text(if (online) "Connected • Network available" else "Offline • Local library available", color = Muted, fontSize = 11.sp)
                }
                Text(status, color = Muted, fontSize = 10.sp)
                Button(
                    onClick = onRefreshAll,
                    enabled = online && !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null)
                    Spacer(Modifier.width(7.dp))
                    Text(if (busy) "REFRESHING…" else "REFRESH ALL CONTENT")
                }
                OutlinedButton(onClick = onChangePlaylist, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.PlaylistAdd, contentDescription = null)
                    Spacer(Modifier.width(7.dp))
                    Text("CHANGE PLAYLIST")
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(17.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PLAYBACK", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("Preferred video engine", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text("The selected engine is used for the next stream. Automatic fallback remains available when VLC cannot play a stream.", color = Muted, fontSize = 10.sp)
                Box {
                    OutlinedButton(onClick = { engineMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (preferredEngine == PlayerEngine.VLC) "VLC Player • Recommended" else "Media3 Player")
                    }
                    DropdownMenu(expanded = engineMenu, onDismissRequest = { engineMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("VLC Player • Recommended") },
                            onClick = { onEngineChange(PlayerEngine.VLC); engineMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Media3 Player") },
                            onClick = { onEngineChange(PlayerEngine.MEDIA3); engineMenu = false }
                        )
                    }
                }
                OutlinedButton(onClick = onOpenGuide, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.LiveTv, contentDescription = null)
                    Spacer(Modifier.width(7.dp))
                    Text("TV GUIDE & EPG SETTINGS")
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(17.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("ABOUT", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("WORLD SMART IPTV PRO", color = TextPrimary, fontWeight = FontWeight.Bold)
                Text("Version 1.5.0 • Xtream Codes • Local catalogue • VLC / Media3 playback", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun ColumnScope.SectionScreen(
    kind: CatalogKind,
    categories: List<com.shawn.iptvplayer.data.local.CatalogCategoryEntity>,
    selectedCategory: String?,
    onCategory: (String?) -> Unit,
    categorySearch: String,
    onCategorySearch: (String) -> Unit,
    channelSearch: String,
    onChannelSearch: (String) -> Unit,
    showCategoryMenu: Boolean,
    onShowCategoryMenu: (Boolean) -> Unit,
    sortOrder: CatalogSort,
    showSortMenu: Boolean,
    onShowSortMenu: (Boolean) -> Unit,
    onSort: (CatalogSort) -> Unit,
    items: androidx.paging.compose.LazyPagingItems<CatalogItemEntity>,
    favoriteIds: Set<String>,
    onFavorite: (CatalogItemEntity, Boolean) -> Unit,
    busy: Boolean,
    sectionState: CatalogSectionStateEntity?,
    categoryItemCount: Int,
    onRefresh: () -> Unit,
    onItem: (CatalogItemEntity) -> Unit
) {
    val title = when (kind) {
        CatalogKind.LIVE -> "LIVE TV"
        CatalogKind.MOVIE -> "MOVIES"
        CatalogKind.SERIES -> "TV SERIES"
    }
    val selected = categories.firstOrNull { it.categoryId == selectedCategory }
    Text(title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    if (selectedCategory == null) {
        Text("SELECT A CATEGORY", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = categorySearch,
            onValueChange = onCategorySearch,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = Muted) },
            placeholder = { Text("Search categories (e.g. Kannada, FIFA, Cricket)", color = Muted) },
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Blue, unfocusedBorderColor = Color(0xFF46606D),
                focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                cursorColor = Blue, focusedContainerColor = Panel, unfocusedContainerColor = Panel
            )
        )
        Spacer(Modifier.height(8.dp))
        val filteredCategories = categories.filter { it.name.contains(categorySearch.trim(), ignoreCase = true) }
        if (filteredCategories.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(if (categories.isEmpty()) "No categories are available." else "No matching categories.", color = Muted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(filteredCategories, key = { it.categoryId }) { category ->
                    Card(
                        onClick = { onCategory(category.categoryId) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        colors = CardDefaults.cardColors(containerColor = Panel)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Folder, contentDescription = null, tint = Blue)
                            Spacer(Modifier.width(12.dp))
                            Text(category.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Icon(Icons.Outlined.ArrowForward, contentDescription = "Open category", tint = Muted)
                        }
                    }
                }
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onCategory(null); onChannelSearch("") }) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = null, tint = Blue)
                Spacer(Modifier.width(4.dp))
                Text("CATEGORIES", color = Blue, fontSize = 11.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(selected?.name ?: "CATEGORY", color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        OutlinedTextField(
            value = channelSearch,
            onValueChange = onChannelSearch,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = Muted) },
            placeholder = { Text("Search channels or content in this category", color = Muted) },
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Blue, unfocusedBorderColor = Color(0xFF46606D),
                focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                cursorColor = Blue, focusedContainerColor = Panel, unfocusedContainerColor = Panel
            )
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("$categoryItemCount items in this category", color = Muted, fontSize = 10.sp)
            Spacer(Modifier.weight(1f))
            Box {
                TextButton(onClick = { onShowSortMenu(true) }) {
                    Icon(Icons.Outlined.Sort, contentDescription = null, tint = Blue)
                    Spacer(Modifier.width(4.dp))
                    Text(sortOrder.label, color = Blue, fontSize = 11.sp)
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { onShowSortMenu(false) }) {
                    CatalogSort.entries.forEach { sort ->
                        DropdownMenuItem(text = { Text(sort.label) }, onClick = { onSort(sort); onShowSortMenu(false) })
                    }
                }
            }
            IconButton(onClick = onRefresh, enabled = !busy) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh section", tint = Blue)
            }
        }
        if (sectionState?.status == "ERROR") {
            Column(Modifier.fillMaxWidth().background(Color(0xFF392B20), RoundedCornerShape(8.dp)).padding(10.dp)) {
                Text("Refresh failed — saved content is kept.", color = Warning, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(sectionState.errorMessage, color = Muted, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        PagingContentList(
            lazyItems = items, onItem = onItem, busy = busy,
            favoriteIds = favoriteIds, onFavorite = onFavorite,
            emptyText = if (channelSearch.isBlank()) "No content in this category yet." else "No matching channels or content.",
            kind = kind
        )
    }
}

@Composable
private fun ColumnScope.PagingContentList(
    lazyItems: androidx.paging.compose.LazyPagingItems<CatalogItemEntity>,
    onItem: (CatalogItemEntity) -> Unit,
    busy: Boolean,
    favoriteIds: Set<String>,
    onFavorite: (CatalogItemEntity, Boolean) -> Unit,
    emptyText: String,
    kind: CatalogKind? = null
) {
    when (val refresh = lazyItems.loadState.refresh) {
        is LoadState.Error -> ErrorPanel(
            message = refresh.error.message ?: "Could not load this section.",
            onRetry = { lazyItems.retry() }
        )
        is LoadState.Loading -> {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Blue)
            }
        }
        else -> {
            if (lazyItems.itemCount == 0 && !busy) {
                Column(
                    Modifier.fillMaxWidth().weight(1f).padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val emptyIcon = when (kind) {
                        CatalogKind.LIVE -> Icons.Outlined.LiveTv
                        CatalogKind.MOVIE -> Icons.Outlined.Movie
                        CatalogKind.SERIES -> Icons.Outlined.VideoLibrary
                        else -> Icons.Outlined.Search
                    }
                    Icon(emptyIcon, contentDescription = null, tint = Color(0xFF7297AD), modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(emptyText, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text("Refresh this section to check for new content.", color = Muted, fontSize = 11.sp)
                }
            } else if (kind == CatalogKind.MOVIE || kind == CatalogKind.SERIES) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 136.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    items(
                        count = lazyItems.itemCount,
                        key = { index: Int ->
                            lazyItems.peek(index)?.let { item -> "${item.kind}:${item.itemId}" }
                                ?: "poster-placeholder-$index"
                        }
                    ) { index: Int ->
                        val item = lazyItems[index]
                        if (item != null) {
                            Box {
                                PosterCard(
                                    title = item.name,
                                    imageUrl = item.iconUrl,
                                    kindLabel = item.kind,
                                    year = item.year,
                                    rating = item.rating,
                                    isHd = item.isHd,
                                    onClick = { onItem(item) }
                                )
                                IconButton(
                                    onClick = { onFavorite(item, "${item.kind}:${item.itemId}" !in favoriteIds) },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .background(Color(0xAA06131B), CircleShape)
                                ) {
                                    val isFavorite = "${item.kind}:${item.itemId}" in favoriteIds
                                    Icon(
                                        if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                        contentDescription = if (isFavorite) "Remove favourite" else "Add favourite",
                                        tint = if (isFavorite) Color(0xFFFFC857) else Color.White
                                    )
                                }
                            }
                        }
                    }
                    if (lazyItems.loadState.append is LoadState.Loading) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Blue)
                            }
                        }
                    }
                    if (lazyItems.loadState.append is LoadState.Error) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ErrorPanel(
                                message = (lazyItems.loadState.append as? LoadState.Error)?.error?.message ?: "Could not load more items.",
                                onRetry = { lazyItems.retry() }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(bottom = 14.dp)
                ) {
                    items(lazyItems.itemCount) { index ->
                        val item = lazyItems[index]
                        if (item != null) CatalogRow(item = item, onClick = { onItem(item) }, isFavorite = "${item.kind}:${item.itemId}" in favoriteIds, onFavorite = { onFavorite(item, it) })
                    }
                    if (lazyItems.loadState.append is LoadState.Loading) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Blue)
                            }
                        }
                    }
                    if (lazyItems.loadState.append is LoadState.Error) {
                        item {
                            ErrorPanel(
                                message = (lazyItems.loadState.append as? LoadState.Error)?.error?.message ?: "Could not load more items.",
                                onRetry = { lazyItems.retry() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogRow(item: CatalogItemEntity, onClick: () -> Unit, isFavorite: Boolean, onFavorite: (Boolean) -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelArtwork(imageUrl = item.iconUrl)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    item.name,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${item.kind} • ${item.categoryName.ifBlank { "Uncategorised" }}",
                    color = Muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.isHd) {
                Surface(shape = RoundedCornerShape(5.dp), color = Color(0xFF123F3C)) {
                    Text("HD", color = Green, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                }
                Spacer(Modifier.width(8.dp))
            }
            IconButton(onClick = { onFavorite(!isFavorite) }) {
                Icon(
                    if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (isFavorite) "Remove favourite" else "Add favourite",
                    tint = if (isFavorite) Color(0xFFFFC857) else Muted
                )
            }
            Icon(Icons.Outlined.ArrowForward, contentDescription = "Open", tint = Blue)
        }
    }
}

@Composable
private fun ErrorPanel(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF30251F))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.FilterList, contentDescription = null, tint = Warning, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text("Unable to load content", color = TextPrimary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(message, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("RETRY", color = Color.White)
            }
        }
    }
}


@Composable
private fun EpgGuideScreen(
    profileId: String?,
    repository: CatalogRepository,
    onWatch: (String) -> Unit
) {
    val context = LocalContext.current
    var sourceUrl by remember(profileId) {
        mutableStateOf(profileId?.let { EpgSourceStore.load(context, it) }.orEmpty())
    }
    var importing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var guide by remember { mutableStateOf<List<EpgGuideChannel>>(emptyList()) }
    var programCount by remember { mutableIntStateOf(0) }
    var xmltvChannels by remember { mutableStateOf<List<com.shawn.iptvplayer.data.local.EpgProgramEntity>>(emptyList()) }
    var liveChannels by remember { mutableStateOf<List<com.shawn.iptvplayer.data.local.CatalogItemEntity>>(emptyList()) }
    var showMapping by remember { mutableStateOf(false) }
    var selectedChannelId by remember { mutableStateOf("") }
    var selectedDay by remember { mutableIntStateOf(0) }
    var schedule by remember { mutableStateOf<List<com.shawn.iptvplayer.data.local.EpgProgramEntity>>(emptyList()) }
    val scope = rememberCoroutineScope()

    suspend fun reloadGuide(key: String) {
        guide = repository.getEpgGuide(key)
        programCount = repository.getEpgProgramCount(key)
        xmltvChannels = repository.getEpgChannels(key)
        liveChannels = repository.getLiveChannels(key)
        if (selectedChannelId.isNotBlank()) {
            schedule = repository.getEpgScheduleForDay(key, selectedChannelId, selectedDay)
        }
    }

    LaunchedEffect(profileId) {
        val key = profileId ?: return@LaunchedEffect
        reloadGuide(key)
        val savedSource = EpgSourceStore.load(context, key)
        if (savedSource.isNotBlank()) EpgRefreshScheduler.schedule(context, key)
        while (true) {
            delay(60_000L)
            reloadGuide(key)
        }
    }

    LaunchedEffect(selectedChannelId, selectedDay, profileId) {
        val key = profileId ?: return@LaunchedEffect
        if (selectedChannelId.isNotBlank()) {
            schedule = repository.getEpgScheduleForDay(key, selectedChannelId, selectedDay)
        }
    }

    fun importGuide() {
        val key = profileId
        if (key == null) {
            message = "Connect your IPTV playlist before importing a guide."
            return
        }
        scope.launch {
            importing = true
            message = "Downloading and matching XMLTV programmes…"
            try {
                val result = repository.importEpgFromUrl(key, sourceUrl)
                EpgSourceStore.save(context, key, sourceUrl.trim())
                EpgRefreshScheduler.schedule(context, key)
                message = "Imported ${result.importedPrograms} programmes. Matched ${result.matchedChannels} channels; ${result.unmatchedChannels} need manual matching."
                reloadGuide(key)
            } catch (error: Exception) {
                message = error.message ?: "Could not import this XMLTV source."
            } finally {
                importing = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TV GUIDE", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Independent XMLTV • Now, Next & 7-day schedule", color = Muted, fontSize = 10.sp)
            }
            Text("$programCount", color = Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Panel),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                Text("EPG SOURCE", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = sourceUrl,
                    onValueChange = { sourceUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("XMLTV URL") },
                    placeholder = { Text("https://example.com/guide.xml") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Blue,
                        unfocusedBorderColor = Color(0xFF36546A),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = Blue
                    )
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { importGuide() },
                        enabled = !importing && sourceUrl.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Blue),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        if (importing) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("IMPORT / REFRESH", fontSize = 10.sp)
                    }
                    OutlinedButton(
                        onClick = { showMapping = true },
                        enabled = xmltvChannels.isNotEmpty() && liveChannels.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) { Text("MATCH CHANNELS", fontSize = 10.sp) }
                    OutlinedButton(
                        onClick = {
                            val key = profileId
                            if (key != null) scope.launch {
                                repository.clearEpgData(key)
                                EpgRefreshScheduler.cancel(context, key)
                                EpgSourceStore.clear(context, key)
                                sourceUrl = ""
                                selectedChannelId = ""
                                schedule = emptyList()
                                message = "EPG source and imported guide removed."
                                reloadGuide(key)
                            }
                        },
                        enabled = sourceUrl.isNotBlank() || programCount > 0,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) { Text("REMOVE", fontSize = 10.sp) }
                }
                if (message.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(message, color = Muted, fontSize = 10.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        if (profileId == null) {
            EpgEmptyState("Connect your IPTV playlist to set up an independent TV guide.", Modifier.weight(1f))
        } else if (programCount == 0) {
            EpgEmptyState("No guide is configured. Live TV continues working normally. Add an XMLTV URL to import programme information.", Modifier.weight(1f))
        } else if (guide.isEmpty()) {
            EpgEmptyState("Guide data is imported, but no current or upcoming programmes are matched. Use MATCH CHANNELS to link XMLTV channels manually.", Modifier.weight(1f))
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("LIVE CHANNELS", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("Select SCHEDULE for 7 days", color = Muted, fontSize = 9.sp)
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(guide, key = { it.itemId }) { channel ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ChannelArtwork(imageUrl = channel.iconUrl)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(channel.channelName, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    if (channel.current != null) {
                                        Text("NOW • ${channel.current.title}", color = Green, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${formatEpgTime(channel.current.startTimeUtc)} – ${formatEpgTime(channel.current.endTimeUtc)}", color = Muted, fontSize = 9.sp)
                                    } else Text("No current programme listed", color = Muted, fontSize = 9.sp)
                                    channel.next?.let { Text("NEXT • ${it.title}", color = TextPrimary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    TextButton(onClick = { onWatch(channel.itemId) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                        Text("WATCH", color = Blue, fontSize = 9.sp)
                                    }
                                    TextButton(onClick = {
                                        selectedChannelId = channel.itemId
                                        selectedDay = 0
                                    }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                        Text(if (selectedChannelId == channel.itemId) "SCHEDULE ✓" else "SCHEDULE", color = Blue, fontSize = 9.sp)
                                    }
                                }
                            }
                            if (selectedChannelId == channel.itemId) {
                                Spacer(Modifier.height(6.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    (0..6).forEach { day ->
                                        TextButton(
                                            onClick = { selectedDay = day },
                                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)
                                        ) {
                                            Text(
                                                when (day) { 0 -> "TODAY"; 1 -> "TMR"; else -> "+$day" },
                                                color = if (selectedDay == day) Blue else Muted,
                                                fontSize = 9.sp,
                                                fontWeight = if (selectedDay == day) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                                if (schedule.isEmpty()) {
                                    Text("No programmes scheduled for this day.", color = Muted, fontSize = 10.sp)
                                } else {
                                    schedule.forEach { program ->
                                        Divider(color = Color(0xFF294254), thickness = 0.5.dp)
                                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(formatEpgTime(program.startTimeUtc), color = Blue, fontSize = 10.sp, modifier = Modifier.width(58.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(program.title, color = TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                                if (program.description.isNotBlank()) Text(program.description, color = Muted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                            Text(formatEpgTime(program.endTimeUtc), color = Muted, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMapping) {
        AlertDialog(
            onDismissRequest = { showMapping = false },
            title = { Text("Match XMLTV channels", color = TextPrimary) },
            text = {
                LazyColumn(Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(xmltvChannels, key = { it.channelId }) { xmlChannel ->
                        var expanded by remember(xmlChannel.channelId) { mutableStateOf(false) }
                        val currentMatch = liveChannels.firstOrNull { it.itemId == xmlChannel.matchedItemId }
                        Column(Modifier.fillMaxWidth()) {
                            Text(xmlChannel.channelName.ifBlank { xmlChannel.channelId }, color = TextPrimary, fontSize = 11.sp)
                            Box {
                                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(currentMatch?.name ?: "Select Live TV channel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    liveChannels.forEach { live ->
                                        DropdownMenuItem(
                                            text = { Text(live.name, maxLines = 1) },
                                            onClick = {
                                                val key = profileId
                                                if (key != null) scope.launch {
                                                    repository.mapEpgChannel(key, xmlChannel.channelId, live.itemId)
                                                    reloadGuide(key)
                                                }
                                                expanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMapping = false }) { Text("DONE", color = Blue) }
            },
            containerColor = Panel
        )
    }
}

@Composable
private fun EpgEmptyState(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Outlined.LiveTv, contentDescription = null, tint = Color(0xFF7297AD), modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(10.dp))
        Text("Programme guide unavailable", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(message, color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

private fun formatEpgTime(epochMillis: Long): String =
    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(epochMillis))

@Composable
private fun BottomNavigationBar(selected: String, onSelect: (String) -> Unit) {
    var moreExpanded by remember { mutableStateOf(false) }
    val moreDestinations = setOf("FAVORITES", "CONTINUE", "GUIDE", "SEARCH", "SETTINGS")
    val destinations = listOf(
        "HOME" to (Icons.Outlined.Home to "Home"),
        "LIVE TV" to (Icons.Outlined.LiveTv to "Live"),
        "MOVIES" to (Icons.Outlined.Movie to "Movies"),
        "TV SERIES" to (Icons.Outlined.VideoLibrary to "Series")
    )
    NavigationBar(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Panel,
        contentColor = TextPrimary,
        tonalElevation = 0.dp
    ) {
        destinations.forEach { (destination, pair) ->
            NavigationBarItem(
                selected = selected == destination,
                onClick = { moreExpanded = false; onSelect(destination) },
                icon = { Icon(pair.first, contentDescription = pair.second) },
                label = { Text(pair.second, fontSize = 10.sp, maxLines = 1) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Blue,
                    selectedTextColor = TextPrimary,
                    unselectedIconColor = Muted,
                    unselectedTextColor = Muted,
                    indicatorColor = PanelRaised
                )
            )
        }
        Box(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth()) {
                NavigationBarItem(
                    selected = selected in moreDestinations,
                    onClick = { moreExpanded = true },
                    icon = { Icon(Icons.Outlined.Folder, contentDescription = "More") },
                    label = { Text("More", fontSize = 10.sp, maxLines = 1) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Blue,
                        selectedTextColor = TextPrimary,
                        unselectedIconColor = Muted,
                        unselectedTextColor = Muted,
                        indicatorColor = PanelRaised
                    )
                )
            }
            DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                listOf(
                    Triple("SEARCH", "Search", Icons.Outlined.Search),
                    Triple("FAVORITES", "Favourites", Icons.Outlined.Star),
                    Triple("CONTINUE", "Continue watching", Icons.Outlined.PlaylistAdd),
                    Triple("GUIDE", "TV guide", Icons.Outlined.LiveTv),
                    Triple("SETTINGS", "Settings", Icons.Outlined.Settings)
                ).forEach { (destination, label, icon) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        leadingIcon = { Icon(icon, contentDescription = null) },
                        onClick = { moreExpanded = false; onSelect(destination) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PersonalLibraryScreen(
    title: String,
    subtitle: String,
    items: List<CatalogItemEntity>,
    emptyMessage: String,
    onItem: (CatalogItemEntity) -> Unit,
    onRemoveFavorite: ((CatalogItemEntity) -> Unit)? = null,
    onClearProgress: ((CatalogItemEntity) -> Unit)? = null,
    episodeItems: List<UserMediaStateEntity> = emptyList(),
    onEpisode: (UserMediaStateEntity) -> Unit = {},
    onClearEpisode: (UserMediaStateEntity) -> Unit = {},
    onClearAllProgress: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth().weight(1f)) {
        Text(title, color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(14.dp))
        if (items.isEmpty() && episodeItems.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.VideoLibrary, contentDescription = null, tint = Color(0xFF7297AD), modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(emptyMessage, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        } else {
            if (onClearAllProgress != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClearAllProgress) { Text("CLEAR ALL HISTORY", color = Warning, fontSize = 10.sp) }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                items(items, key = { "${it.kind}:${it.itemId}" }) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp))
                            .clickable { onItem(item) }.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelArtwork(imageUrl = item.iconUrl)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.name, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${item.kind} • ${item.categoryName.ifBlank { "Uncategorised" }}", color = Muted, fontSize = 10.sp)
                        }
                        when {
                            onRemoveFavorite != null -> {
                                IconButton(onClick = { onRemoveFavorite(item) }) {
                                    Icon(Icons.Outlined.Star, contentDescription = "Remove from favourites", tint = Blue)
                                }
                            }
                            onClearProgress != null -> {
                                IconButton(onClick = { onClearProgress(item) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Remove from Continue Watching", tint = Muted)
                                }
                            }
                            else -> Icon(Icons.Outlined.PlaylistAdd, contentDescription = "Open item", tint = Blue)
                        }
                    }
                }
                if (episodeItems.isNotEmpty()) {
                    item(key = "episode-history-heading") {
                        Text("SERIES EPISODES", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    items(episodeItems, key = { "EPISODE:${it.itemId}" }) { episode ->
                        Row(
                            modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp))
                                .clickable { onEpisode(episode) }.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChannelArtwork(imageUrl = episode.iconUrl)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(episode.mediaName.ifBlank { "Episode ${episode.itemId}" }, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text("Season ${episode.season} • ${episode.resumePositionMs / 60000L} min saved", color = Muted, fontSize = 10.sp)
                            }
                            IconButton(onClick = { onClearEpisode(episode) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove episode history", tint = Muted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SeriesEpisodesScreen(
    series: XtreamEntry,
    episodes: List<XtreamEntry>,
    onPlay: (XtreamEntry) -> Unit,
    onBack: () -> Unit
) {
    Text(series.name, color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text("${episodes.size} episodes", color = Muted, fontSize = 12.sp)
    if (episodes.isEmpty()) {
        Spacer(Modifier.height(18.dp))
        Text("No episode list was returned by the provider.", color = Muted)
        TextButton(onClick = onBack) { Text("BACK TO SERIES", color = Blue) }
    } else {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(episodes) { episode ->
                Row(
                    Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(9.dp))
                        .clickable { onPlay(episode) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(episode.name, color = TextPrimary, fontSize = 14.sp)
                        Text("Season ${episode.season}", color = Muted, fontSize = 11.sp)
                    }
                    Text("▶", color = Blue)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PlayerScreen(
    entry: XtreamEntry,
    url: String,
    onFullscreenChange: (Boolean) -> Unit,
    onPlaybackProgress: (Long, Long, Boolean) -> Unit,
    initialPositionMs: Long
) {
    PremiumPlayerScreen(entry, url, onFullscreenChange, onPlaybackProgress, initialPositionMs)
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    hint: String,
    secret: Boolean = false
) {
    val leading = when {
        label.contains("Playlist") -> Icons.Outlined.PlaylistAdd
        label.startsWith("Server") -> Icons.Outlined.Movie
        label == "Username" -> Icons.Outlined.Person
        else -> Icons.Outlined.Lock
    }
    Column {
        Text(label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            placeholder = { Text(hint, color = Muted, fontSize = 13.sp) },
            leadingIcon = {
                Icon(leading, contentDescription = null, tint = Muted, modifier = Modifier.size(19.dp))
            },
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (label.startsWith("Server")) KeyboardOptions(keyboardType = KeyboardType.Uri) else KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Blue,
                unfocusedBorderColor = Color(0xFF36546A),
                focusedContainerColor = Color(0xFF122A3B),
                unfocusedContainerColor = Color(0xFF122A3B),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = Blue
            )
        )
    }
}



// Encrypted XMLTV source storage and periodic refresh scheduling are kept in
// the app's primary source file to ensure these declarations are compiled
// with the Compose application entry point.
internal object EpgSourceStore {
    private const val PREFS = "shawn_epg_secure_sources"
    private const val KEY_ALIAS = "shawn_iptv_epg_aes_v1"

    private fun getOrCreateKey(): javax.crypto.SecretKey {
        val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? javax.crypto.SecretKey)?.let { return it }
        val generator = javax.crypto.KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun save(context: android.content.Context, profileId: String, sourceUrl: String) {
        if (profileId.isBlank() || sourceUrl.isBlank()) return
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(sourceUrl.toByteArray(Charsets.UTF_8))
        val stored = android.util.Base64.encodeToString(cipher.iv, android.util.Base64.NO_WRAP) + "." +
            android.util.Base64.encodeToString(encrypted, android.util.Base64.NO_WRAP)
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putString(profileId, stored).apply()
    }

    fun load(context: android.content.Context, profileId: String): String {
        if (profileId.isBlank()) return ""
        val appContext = context.applicationContext
        val securePreferences = appContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val stored = securePreferences.getString(profileId, null)
        if (stored == null) {
            val legacy = appContext.getSharedPreferences("shawn_epg_preferences", android.content.Context.MODE_PRIVATE)
            val legacyUrl = (legacy.getString("xmltv_url_$profileId", null) ?: legacy.getString("xmltv_url", null)).orEmpty()
            if (legacyUrl.isBlank()) return ""
            save(appContext, profileId, legacyUrl)
            legacy.edit().remove("xmltv_url_$profileId").remove("xmltv_url").apply()
            return legacyUrl
        }
        return try {
            val parts = stored.split(".", limit = 2)
            require(parts.size == 2)
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                javax.crypto.spec.GCMParameterSpec(128, android.util.Base64.decode(parts[0], android.util.Base64.NO_WRAP))
            )
            String(cipher.doFinal(android.util.Base64.decode(parts[1], android.util.Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    fun clear(context: android.content.Context, profileId: String) {
        if (profileId.isBlank()) return
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().remove(profileId).apply()
    }
}

private object EpgRefreshScheduler {
    private fun workName(profileId: String) = "epg-refresh-$profileId"

    fun schedule(context: android.content.Context, profileId: String) {
        if (profileId.isBlank()) return
        val request = androidx.work.PeriodicWorkRequestBuilder<com.shawn.iptvplayer.data.epg.EpgRefreshWorker>(12, java.util.concurrent.TimeUnit.HOURS)
            .setConstraints(
                androidx.work.Constraints.Builder()
                    .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(
                androidx.work.Data.Builder()
                    .putString(com.shawn.iptvplayer.data.epg.EpgRefreshWorker.KEY_PROFILE_ID, profileId)
                    .build()
            )
            .build()
        androidx.work.WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            workName(profileId),
            androidx.work.ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: android.content.Context, profileId: String) {
        if (profileId.isNotBlank()) {
            androidx.work.WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(profileId))
        }
    }
}
