package com.shawn.iptvplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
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
import com.shawn.iptvplayer.data.remote.CatalogKind
import com.shawn.iptvplayer.data.remote.EpgProgramme
import com.shawn.iptvplayer.data.repository.CatalogRepository
import com.shawn.iptvplayer.data.repository.CatalogSort
import com.shawn.iptvplayer.ui.components.ChannelArtwork
import com.shawn.iptvplayer.ui.components.PosterCard
import com.shawn.iptvplayer.ui.components.ShawnHeroBanner
import com.shawn.iptvplayer.ui.theme.ShawnTheme
import com.shawn.iptvplayer.player.PremiumPlayerScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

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

@Composable
fun ShawnApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { CatalogRepository(context) }
    val networkMonitor = remember { NetworkMonitor(context) }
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
    var searchText by remember { mutableStateOf("") }
    var committedSearch by remember { mutableStateOf("") }
    var searchKind by remember { mutableStateOf<CatalogKind?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var sortOrder by remember { mutableStateOf(CatalogSort.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showSearchKindMenu by remember { mutableStateOf(false) }
    var selectedSeries by remember { mutableStateOf<XtreamEntry?>(null) }
    var episodes by remember { mutableStateOf<List<XtreamEntry>>(emptyList()) }
    var playing by remember { mutableStateOf<XtreamEntry?>(null) }
    var playUrl by remember { mutableStateOf<String?>(null) }
    var playingCatalogItem by remember { mutableStateOf<CatalogItemEntity?>(null) }
    var lastOnline by remember { mutableStateOf(true) }

    val online by networkMonitor.connectivity.collectAsStateWithLifecycle(initialValue = true)

    val sectionStatesFlow = remember(profileId) {
        if (profileId == null) flowOf(emptyList())
        else repository.observeSectionStates(profileId)
    }
    val sectionStates by sectionStatesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val continueWatchingFlow = remember(profileId) {
        if (profileId == null) flowOf(emptyList()) else repository.observeContinueWatching(profileId)
    }
    val continueWatching by continueWatchingFlow.collectAsStateWithLifecycle(initialValue = emptyList())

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

    LaunchedEffect(searchText) {
        delay(350)
        committedSearch = searchText.trim()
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

    val itemFlow = remember(profileId, destination, committedSearch, searchKind, selectedCategory, sortOrder) {
        if (profileId == null) {
            flowOf(PagingData.empty<CatalogItemEntity>())
        } else if (destination == "FAVORITES") {
            repository.pageFavorites(profileId)
        } else if (destination == "SEARCH") {
            if (committedSearch.isBlank()) {
                flowOf(PagingData.empty<CatalogItemEntity>())
            } else {
                repository.search(
                    profileId = profileId,
                    query = committedSearch,
                    kind = searchKind,
                    categoryId = null,
                    sort = sortOrder
                )
            }
        } else if (activeKind != null) {
            repository.pageItems(profileId, activeKind, selectedCategory, sortOrder)
        } else {
            flowOf(PagingData.empty<CatalogItemEntity>())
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
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                AppHeader(
                    title = "SHAWN IPTV PLAYER",
                    showBack = playing != null || selectedSeries != null,
                    onBack = {
                        when {
                            playing != null -> {
                                playing = null
                                playUrl = null
                                playingCatalogItem = null
                            }
                            selectedSeries != null -> selectedSeries = null
                        }
                    }
                )

                Spacer(Modifier.height(14.dp))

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
                        item = playingCatalogItem,
                        onPlaybackProgress = { position, duration ->
                            val item = playingCatalogItem
                            val id = profileId
                            if (item != null && id != null) scope.launch {
                                repository.updatePlaybackProgress(id, item, position, duration)
                            }
                        }
                    )

                    selectedSeries != null -> SeriesEpisodesScreen(
                        series = selectedSeries!!,
                        episodes = episodes,
                        onPlay = { episode ->
                            val credentials = saved
                            if (credentials != null) {
                                playing = episode
                                playUrl = XtreamClient.streamUrl(credentials, episode)
                                playingCatalogItem = null
                            }
                        },
                        onBack = { selectedSeries = null }
                    )

                    destination == "HOME" -> HomeScreen(
                        playlistName = saved?.name ?: "My Playlist",
                        sectionStates = sectionStates,
                        status = status,
                        online = online,
                        busy = busy,
                        continueWatching = continueWatching,
                        onResumeItem = { item ->
                            openCatalogItem(
                                item = item, credentials = saved, scope = scope,
                                onPlay = { entry, url -> playing = entry; playUrl = url; playingCatalogItem = item },
                                onSeries = { series, list -> selectedSeries = series; episodes = list }
                            )
                        },
                        onFavoriteChange = { item, favorite ->
                            val id = profileId
                            if (id != null) scope.launch { repository.setFavorite(id, item, favorite) }
                        },
                        onOpenSection = { destination = it; selectedCategory = null },
                        onRefreshAll = {
                            val credentials = saved
                            if (credentials != null && !busy) scope.launch { refreshAll(credentials) }
                        },
                        onChangePlaylist = { connected = false }
                    )

                    destination == "FAVORITES" -> FavoritesScreen(
                        items = pagedItems,
                        busy = busy,
                        credentials = saved,
                        repository = repository,
                        onFavoriteChange = { item, favorite ->
                            val id = profileId
                            if (id != null) scope.launch { repository.setFavorite(id, item, favorite) }
                        },
                        onItem = { item ->
                            openCatalogItem(
                                item = item, credentials = saved, scope = scope,
                                onPlay = { entry, url -> playing = entry; playUrl = url; playingCatalogItem = item },
                                onSeries = { series, list -> selectedSeries = series; episodes = list }
                            )
                        }
                    )

                    destination == "SEARCH" -> SearchScreen(
                        query = searchText,
                        onQuery = { searchText = it },
                        selectedKind = searchKind,
                        onKind = { searchKind = it },
                        showKindMenu = showSearchKindMenu,
                        onShowKindMenu = { showSearchKindMenu = it },
                        sortOrder = sortOrder,
                        showSortMenu = showSortMenu,
                        onShowSortMenu = { showSortMenu = it },
                        onSort = { sortOrder = it },
                        items = pagedItems,
                        busy = busy,
                        credentials = saved,
                        repository = repository,
                        onFavoriteChange = { item, favorite ->
                            val id = profileId
                            if (id != null) scope.launch { repository.setFavorite(id, item, favorite) }
                        },
                        onItem = { item ->
                            openCatalogItem(
                                item = item,
                                credentials = saved,
                                scope = scope,
                                onPlay = { entry, url -> playing = entry; playUrl = url; playingCatalogItem = item },
                                onSeries = { series, list -> selectedSeries = series; episodes = list }
                            )
                        }
                    )

                    activeKind != null -> SectionScreen(
                        kind = activeKind,
                        categories = categories,
                        selectedCategory = selectedCategory,
                        onCategory = { selectedCategory = it },
                        showCategoryMenu = showCategoryMenu,
                        onShowCategoryMenu = { showCategoryMenu = it },
                        sortOrder = sortOrder,
                        showSortMenu = showSortMenu,
                        onShowSortMenu = { showSortMenu = it },
                        onSort = { sortOrder = it },
                        items = pagedItems,
                        busy = busy,
                        sectionState = sectionStates.firstOrNull { it.kind == activeKind.apiName },
                        credentials = saved,
                        repository = repository,
                        onFavoriteChange = { item, favorite ->
                            val id = profileId
                            if (id != null) scope.launch { repository.setFavorite(id, item, favorite) }
                        },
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
                                onPlay = { entry, url -> playing = entry; playUrl = url; playingCatalogItem = item },
                                onSeries = { series, list -> selectedSeries = series; episodes = list }
                            )
                        }
                    )
                }

                if (connected && playing == null && selectedSeries == null) {
                    Spacer(Modifier.height(8.dp))
                    BottomNavigationBar(
                        selected = destination,
                        onSelect = {
                            destination = it
                            selectedCategory = null
                            if (it != "SEARCH") searchText = ""
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    "SHAWN IPTV PLAYER  •  VERSION 1.4.0",
                    color = Color(0xFF8FA3AF),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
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
private fun AppHeader(title: String, showBack: Boolean, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showBack) {
            IconButton(onClick = onBack) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
        } else Spacer(Modifier.width(48.dp))
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Text("STREAM • DISCOVER • ENJOY", color = Muted, fontSize = 8.sp, letterSpacing = 2.sp)
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(48.dp))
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
        Text("Welcome to Shawn IPTV", color = TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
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
    continueWatching: List<CatalogItemEntity>,
    onResumeItem: (CatalogItemEntity) -> Unit,
    onFavoriteChange: (CatalogItemEntity, Boolean) -> Unit,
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
        if (continueWatching.isNotEmpty()) {
            item {
                Text("CONTINUE WATCHING", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(continueWatching, key = { "${it.kind}:${it.itemId}" }) { item ->
                        Column(Modifier.width(142.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            PosterCard(
                                title = item.name,
                                imageUrl = item.iconUrl,
                                kindLabel = item.kind,
                                year = item.year,
                                rating = item.rating,
                                isHd = item.isHd,
                                onClick = { onResumeItem(item) },
                                modifier = Modifier.width(142.dp),
                                isFavorite = item.isFavorite,
                                onFavoriteClick = { onFavoriteChange(item, !item.isFavorite) }
                            )
                            val progress = if (item.durationMs > 0L) {
                                (item.resumePositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            LinearProgressIndicator(
                                progress = progress,
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                                color = Blue,
                                trackColor = PanelRaised
                            )
                            Text("Resume · ${(progress * 100).toInt()}% watched", color = Muted, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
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
                Text("CHANGE PLAYLIST", color = TextPrimary)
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
private fun ColumnScope.SectionScreen(
    kind: CatalogKind,
    categories: List<com.shawn.iptvplayer.data.local.CatalogCategoryEntity>,
    selectedCategory: String?,
    onCategory: (String?) -> Unit,
    showCategoryMenu: Boolean,
    onShowCategoryMenu: (Boolean) -> Unit,
    sortOrder: CatalogSort,
    showSortMenu: Boolean,
    onShowSortMenu: (Boolean) -> Unit,
    onSort: (CatalogSort) -> Unit,
    items: androidx.paging.compose.LazyPagingItems<CatalogItemEntity>,
    busy: Boolean,
    sectionState: CatalogSectionStateEntity?,
    credentials: PlaylistCredentials?,
    repository: CatalogRepository,
    onFavoriteChange: (CatalogItemEntity, Boolean) -> Unit,
    onRefresh: () -> Unit,
    onItem: (CatalogItemEntity) -> Unit
) {
    val title = when (kind) {
        CatalogKind.LIVE -> "LIVE TV"
        CatalogKind.MOVIE -> "MOVIES"
        CatalogKind.SERIES -> "TV SERIES"
    }
    Text(title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box {
            TextButton(onClick = { onShowCategoryMenu(true) }) {
                Icon(Icons.Outlined.FilterList, contentDescription = null, tint = Blue)
                Spacer(Modifier.width(4.dp))
                Text(categories.firstOrNull { it.categoryId == selectedCategory }?.name ?: "ALL CATEGORIES",
                    color = TextPrimary, fontSize = 11.sp)
            }
            DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { onShowCategoryMenu(false) }) {
                DropdownMenuItem(text = { Text("All categories") }, onClick = { onCategory(null); onShowCategoryMenu(false) })
                categories.forEach { category ->
                    DropdownMenuItem(text = { Text(category.name) }, onClick = {
                        onCategory(category.categoryId); onShowCategoryMenu(false)
                    })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box {
            TextButton(onClick = { onShowSortMenu(true) }) {
                Icon(Icons.Outlined.Sort, contentDescription = null, tint = Blue)
                Spacer(Modifier.width(4.dp))
                Text(sortOrder.label, color = Blue, fontSize = 11.sp)
            }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { onShowSortMenu(false) }) {
                CatalogSort.entries.forEach { sort ->
                    DropdownMenuItem(text = { Text(sort.label) }, onClick = {
                        onSort(sort); onShowSortMenu(false)
                    })
                }
            }
        }
        IconButton(onClick = onRefresh, enabled = !busy) {
            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh section", tint = Blue)
        }
    }
    Text("${sectionState?.itemCount ?: 0} items in local catalogue", color = Muted, fontSize = 11.sp)
    if (sectionState?.status == "ERROR") {
        Spacer(Modifier.height(6.dp))
        Column(Modifier.fillMaxWidth().background(Color(0xFF392B20), RoundedCornerShape(8.dp)).padding(10.dp)) {
            Text("Refresh failed — saved content is kept.", color = Warning, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(sectionState.errorMessage, color = Muted, fontSize = 10.sp)
        }
    }
    Spacer(Modifier.height(8.dp))
    PagingContentList(
        lazyItems = items,
        onItem = onItem,
        busy = busy,
        emptyText = "No content in this section yet.",
        kind = kind,
        credentials = credentials,
        repository = repository,
        onFavoriteChange = onFavoriteChange
    )
}

@Composable
private fun ColumnScope.SearchScreen(
    query: String,
    onQuery: (String) -> Unit,
    selectedKind: CatalogKind?,
    onKind: (CatalogKind?) -> Unit,
    showKindMenu: Boolean,
    onShowKindMenu: (Boolean) -> Unit,
    sortOrder: CatalogSort,
    showSortMenu: Boolean,
    onShowSortMenu: (Boolean) -> Unit,
    onSort: (CatalogSort) -> Unit,
    items: androidx.paging.compose.LazyPagingItems<CatalogItemEntity>,
    busy: Boolean,
    credentials: PlaylistCredentials?,
    repository: CatalogRepository,
    onFavoriteChange: (CatalogItemEntity, Boolean) -> Unit,
    onItem: (CatalogItemEntity) -> Unit
) {
    Text("SEARCH", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = Muted) },
        placeholder = { Text("Search Live TV, Movies and Series", color = Muted) },
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Blue, unfocusedBorderColor = Color(0xFF46606D),
            focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
            cursorColor = Blue, focusedContainerColor = Panel, unfocusedContainerColor = Panel
        )
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box {
            TextButton(onClick = { onShowKindMenu(true) }) {
                Icon(Icons.Outlined.FilterList, contentDescription = null, tint = Blue)
                Spacer(Modifier.width(4.dp))
                Text(selectedKind?.apiName ?: "ALL TYPES", color = TextPrimary, fontSize = 11.sp)
            }
            DropdownMenu(expanded = showKindMenu, onDismissRequest = { onShowKindMenu(false) }) {
                DropdownMenuItem(text = { Text("All types") }, onClick = { onKind(null); onShowKindMenu(false) })
                CatalogKind.entries.forEach { kind ->
                    DropdownMenuItem(text = { Text(kind.apiName) }, onClick = { onKind(kind); onShowKindMenu(false) })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box {
            TextButton(onClick = { onShowSortMenu(true) }) {
                Text("SORT: ${sortOrder.label}", color = Blue, fontSize = 11.sp)
            }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { onShowSortMenu(false) }) {
                CatalogSort.entries.forEach { sort ->
                    DropdownMenuItem(text = { Text(sort.label) }, onClick = {
                        onSort(sort); onShowSortMenu(false)
                    })
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    if (query.isBlank()) {
        Text("Search is indexed locally. Enter at least one character.", color = Muted, fontSize = 12.sp)
    } else {
        PagingContentList(
            lazyItems = items,
            onItem = onItem,
            busy = busy,
            emptyText = "No matching content.",
            kind = selectedKind,
            credentials = credentials,
            repository = repository,
            onFavoriteChange = onFavoriteChange
        )
    }
}

@Composable
private fun ColumnScope.PagingContentList(
    lazyItems: androidx.paging.compose.LazyPagingItems<CatalogItemEntity>,
    onItem: (CatalogItemEntity) -> Unit,
    busy: Boolean,
    emptyText: String,
    kind: CatalogKind? = null,
    credentials: PlaylistCredentials? = null,
    repository: CatalogRepository? = null,
    onFavoriteChange: (CatalogItemEntity, Boolean) -> Unit = { _, _ -> }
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
                    items(count = lazyItems.itemCount, key = { index: Int ->
                        lazyItems.peek(index)?.let { item -> "${item.kind}:${item.itemId}" } ?: "poster-placeholder-$index"
                    }) { index: Int ->
                        val item = lazyItems[index]
                        if (item != null) {
                            PosterCard(
                                title = item.name,
                                imageUrl = item.iconUrl,
                                kindLabel = item.kind,
                                year = item.year,
                                rating = item.rating,
                                isHd = item.isHd,
                                onClick = { onItem(item) },
                                isFavorite = item.isFavorite,
                                onFavoriteClick = { onFavoriteChange(item, !item.isFavorite) }
                            )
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
                        if (item != null) CatalogRow(
                            item = item,
                            onClick = { onItem(item) },
                            credentials = credentials,
                            repository = repository,
                            onFavoriteChange = onFavoriteChange
                        )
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
private fun CatalogRow(
    item: CatalogItemEntity,
    onClick: () -> Unit,
    credentials: PlaylistCredentials? = null,
    repository: CatalogRepository? = null,
    onFavoriteChange: (CatalogItemEntity, Boolean) -> Unit = { _, _ -> }
) {
    var programmes by remember(item.itemId) { mutableStateOf<List<EpgProgramme>>(emptyList()) }
    val epgProfileKey = credentials?.let { "${it.server.lowercase()}|${it.username}|${it.password.hashCode()}" }
    LaunchedEffect(epgProfileKey, item.kind, item.itemId) {
        programmes = if (item.kind == "LIVE" && credentials != null && repository != null) {
            runCatching { repository.getShortEpg(credentials, item.itemId) }.getOrDefault(emptyList())
        } else emptyList()
    }
    var minuteTick by remember(item.itemId) { mutableStateOf(0L) }
    LaunchedEffect(item.itemId, programmes) {
        while (true) {
            delay(60_000L)
            minuteTick++
        }
    }
    val nowSeconds = System.currentTimeMillis() / 1000L + minuteTick - minuteTick
    val currentProgramme = programmes.firstOrNull { nowSeconds >= it.startTimestamp && nowSeconds < it.stopTimestamp }
        ?: programmes.firstOrNull()
    val nextProgramme = programmes.firstOrNull { currentProgramme != null && it.startTimestamp >= currentProgramme.stopTimestamp }
    val progress = currentProgramme?.let {
        ((nowSeconds - it.startTimestamp).toFloat() / (it.stopTimestamp - it.startTimestamp).toFloat()).coerceIn(0f, 1f)
    } ?: 0f

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            ChannelArtwork(imageUrl = item.iconUrl)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.name, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${item.kind} • ${item.categoryName.ifBlank { "Uncategorised" }}", color = Muted,
                    fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.kind == "LIVE" && currentProgramme != null) {
                    Text("NOW  ·  ${currentProgramme.title}", color = Color(0xFF9ED9FF), fontSize = 9.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = Blue, trackColor = PanelRaised)
                    if (nextProgramme != null) Text("NEXT  ·  ${nextProgramme.title}", color = Muted, fontSize = 9.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else if (item.isWatched) {
                    Text("WATCHED", color = Green, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                } else if (item.resumePositionMs > 0L && item.durationMs > 0L) {
                    val pct = (item.resumePositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = pct, modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = Blue, trackColor = PanelRaised)
                    Text("RESUME  ·  ${(pct * 100).toInt()}%", color = Muted, fontSize = 9.sp)
                }
            }
            if (item.isHd) Surface(shape = RoundedCornerShape(5.dp), color = Color(0xFF123F3C)) {
                Text("HD", color = Green, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
            }
            IconButton(onClick = { onFavoriteChange(item, !item.isFavorite) }) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (item.isFavorite) "Remove from favourites" else "Add to favourites",
                    tint = if (item.isFavorite) Color(0xFFFF7898) else Muted,
                    modifier = Modifier.size(18.dp)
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
private fun BottomNavigationBar(selected: String, onSelect: (String) -> Unit) {
    val destinations = listOf(
        "HOME" to Icons.Outlined.Home,
        "LIVE TV" to Icons.Outlined.LiveTv,
        "MOVIES" to Icons.Outlined.Movie,
        "TV SERIES" to Icons.Outlined.VideoLibrary,
        "SEARCH" to Icons.Outlined.Search,
        "FAVORITES" to Icons.Filled.Favorite
    )
    NavigationBar(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Panel,
        contentColor = TextPrimary,
        tonalElevation = 0.dp
    ) {
        destinations.forEach { (destination, icon) ->
            val label = when (destination) {
                "LIVE TV" -> "Live"
                "TV SERIES" -> "Series"
                "FAVORITES" -> "Saved"
                else -> destination.lowercase().replaceFirstChar { it.uppercase() }
            }
            NavigationBarItem(
                selected = selected == destination,
                onClick = { onSelect(destination) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, fontSize = 10.sp, maxLines = 1) },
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
    }
}

@Composable
private fun ColumnScope.FavoritesScreen(
    items: androidx.paging.compose.LazyPagingItems<CatalogItemEntity>,
    busy: Boolean,
    credentials: PlaylistCredentials?,
    repository: CatalogRepository,
    onFavoriteChange: (CatalogItemEntity, Boolean) -> Unit,
    onItem: (CatalogItemEntity) -> Unit
) {
    Text("YOUR FAVOURITES", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Text("Your saved channels, movies and series", color = Muted, fontSize = 11.sp)
    Spacer(Modifier.height(8.dp))
    PagingContentList(
        lazyItems = items,
        onItem = onItem,
        busy = busy,
        emptyText = "You have not saved any favourites yet.",
        credentials = credentials,
        repository = repository,
        onFavoriteChange = onFavoriteChange
    )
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
    item: CatalogItemEntity?,
    onPlaybackProgress: (Long, Long) -> Unit
) {
    PremiumPlayerScreen(
        entry = entry,
        url = url,
        resumePositionMs = item?.resumePositionMs ?: 0L,
        onPlaybackProgress = if (item == null) null else onPlaybackProgress
    )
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

