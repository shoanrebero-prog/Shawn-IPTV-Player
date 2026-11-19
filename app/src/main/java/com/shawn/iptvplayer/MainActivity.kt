package com.shawn.iptvplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as PlayerMediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch

private val Night = Color(0xFF06131B)
private val Panel = Color(0xFF102A36)
private val PanelRaised = Color(0xFF163B4D)
private val Blue = Color(0xFF168CFF)
private val TextPrimary = Color(0xFFF4F8FB)
private val Muted = Color(0xFFB4C2CC)
private val Green = Color(0xFF69D69A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ShawnApp() }
    }
}

enum class MediaKind { LIVE, MOVIE, SERIES, EPISODE }
data class PlaylistCredentials(
    val name: String, val server: String, val username: String, val password: String
)
data class XtreamCategory(val id: String, val name: String)
data class XtreamEntry(
    val id: String,
    val name: String,
    val icon: String,
    val categoryId: String,
    val extension: String,
    val kind: MediaKind,
    val season: String = ""
)
data class XtreamCatalog(
    val liveCategories: List<XtreamCategory>,
    val live: List<XtreamEntry>,
    val movieCategories: List<XtreamCategory>,
    val movies: List<XtreamEntry>,
    val seriesCategories: List<XtreamCategory>,
    val series: List<XtreamEntry>,
    val checks: List<ApiCheck> = emptyList()
)
data class ApiCheck(
    val action: String,
    val status: String,
    val count: Int,
    val detail: String
)
data class LoadResult(
    val success: Boolean,
    val message: String,
    val catalog: XtreamCatalog? = null
)

@Composable
fun ShawnApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(PlaylistStore.load(context)) }
    var playlistName by remember { mutableStateOf(saved?.name.orEmpty()) }
    var server by remember { mutableStateOf(saved?.server.orEmpty()) }
    var username by remember { mutableStateOf(saved?.username.orEmpty()) }
    var password by remember { mutableStateOf(saved?.password.orEmpty()) }
    var connected by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Enter your Xtream Codes details to load your playlist.") }
    var catalog by remember { mutableStateOf<XtreamCatalog?>(null) }
    var activeSection by remember { mutableStateOf<String?>(null) }
    var activeCategory by remember { mutableStateOf("all") }
    var selectedSeries by remember { mutableStateOf<XtreamEntry?>(null) }
    var episodes by remember { mutableStateOf<List<XtreamEntry>>(emptyList()) }
    var playing by remember { mutableStateOf<XtreamEntry?>(null) }
    var playUrl by remember { mutableStateOf<String?>(null) }

    suspend fun loadAndConnect(credentials: PlaylistCredentials, save: Boolean) {
        busy = true
        status = "Checking account and loading your content…"
        val result = XtreamClient.loadPlaylist(credentials)
        if (result.success && result.catalog != null) {
            catalog = result.catalog
            saved = credentials
            if (save) {
                try {
                    PlaylistStore.save(context, credentials)
                } catch (e: Exception) {
                    status = "Content loaded, but playlist could not be saved securely: ${e.message}"
                }
            }
            connected = true
            activeSection = null
            selectedSeries = null
            playing = null
            if (result.catalog.live.isEmpty() && result.catalog.movies.isEmpty() && result.catalog.series.isEmpty()) {
                status = "Login accepted, but the provider returned no catalogue. Ask your provider to enable the player API/content for this account."
            } else {
                status = result.message
            }
        } else {
            connected = false
            status = result.message
        }
        busy = false
    }

    LaunchedEffect(Unit) {
        val restored = saved
        if (restored != null) loadAndConnect(restored, save = false)
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue, onPrimary = Color.White, background = Night,
            onBackground = TextPrimary, surface = Panel, onSurface = TextPrimary,
            surfaceVariant = PanelRaised, onSurfaceVariant = Muted
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Night, contentColor = TextPrimary) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (connected) {
                        Text("‹", color = TextPrimary, fontSize = 38.sp,
                            modifier = Modifier.clickable {
                                when {
                                    playing != null -> { playing = null; playUrl = null }
                                    selectedSeries != null -> selectedSeries = null
                                    activeSection != null -> { activeSection = null; activeCategory = "all" }
                                    else -> { connected = false }
                                }
                            }.padding(horizontal = 10.dp))
                    } else Spacer(Modifier.width(24.dp))
                    Spacer(Modifier.weight(1f))
                    Text("SHAWN IPTV PLAYER", color = TextPrimary, fontSize = 19.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.width(24.dp))
                }

                Spacer(Modifier.height(24.dp))

                when {
                    !connected -> LoginScreen(
                        playlistName, { playlistName = it },
                        server, { server = it },
                        username, { username = it },
                        password, { password = it },
                        status, busy,
                        onConnect = {
                            val credentials = PlaylistCredentials(
                                playlistName.trim().ifBlank { "My Playlist" },
                                server.trim().trimEnd('/'), username.trim(), password
                            )
                            scope.launch { loadAndConnect(credentials, save = true) }
                        },
                        onDeleteSaved = {
                            PlaylistStore.clear(context)
                            saved = null
                            playlistName = ""; server = ""; username = ""; password = ""
                            status = "Saved playlist removed."
                        },
                        hasSaved = saved != null
                    )
                    playing != null && playUrl != null -> PlayerScreen(
                        entry = playing!!, url = playUrl!!
                    )
                    selectedSeries != null -> SeriesEpisodesScreen(
                        series = selectedSeries!!,
                        episodes = episodes,
                        onPlay = { ep ->
                            playing = ep
                            playUrl = XtreamClient.streamUrl(saved!!, ep)
                        },
                        onBack = { selectedSeries = null }
                    )
                    activeSection != null -> ContentScreen(
                        section = activeSection!!,
                        catalog = catalog!!,
                        selectedCategory = activeCategory,
                        onCategory = { activeCategory = it },
                        onEntry = { entry ->
                            if (entry.kind == MediaKind.SERIES) {
                                busy = true
                                status = "Loading episodes for ${entry.name}…"
                                scope.launch {
                                    episodes = XtreamClient.loadSeriesEpisodes(saved!!, entry.id)
                                    selectedSeries = entry
                                    busy = false
                                    status = if (episodes.isEmpty()) "No episodes were returned for this series." else ""
                                }
                            } else {
                                playing = entry
                                playUrl = XtreamClient.streamUrl(saved!!, entry)
                            }
                        },
                        busy = busy
                    )
                    else -> Dashboard(
                        name = saved?.name ?: playlistName.ifBlank { "My Playlist" },
                        catalog = catalog,
                        status = status,
                        onOpen = { section -> activeSection = section; activeCategory = "all" },
                        onChangePlaylist = { connected = false },
                        onRefresh = {
                            val credentials = saved
                            if (credentials != null && !busy) {
                                scope.launch { loadAndConnect(credentials, save = false) }
                            }
                        }
                    )
                }

                Spacer(Modifier.height(34.dp))
                Text("SHAWN IPTV PLAYER  •  VERSION 1.1.0", color = Color(0xFF8FA3AF),
                    fontSize = 10.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun LoginScreen(
    name: String, onName: (String) -> Unit,
    server: String, onServer: (String) -> Unit,
    username: String, onUsername: (String) -> Unit,
    password: String, onPassword: (String) -> Unit,
    status: String, busy: Boolean,
    onConnect: () -> Unit,
    onDeleteSaved: () -> Unit,
    hasSaved: Boolean
) {
    var selectedTab by remember { mutableStateOf("XTREAM CODES API") }
    Text("ADD A PLAYLIST", color = TextPrimary, fontSize = 21.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
    Spacer(Modifier.height(22.dp))
    Row(Modifier.fillMaxWidth().border(1.dp, Color(0xFF365463), RoundedCornerShape(10.dp))
        .background(Panel, RoundedCornerShape(10.dp)).padding(5.dp)) {
        listOf("ADD PLAYLIST", "XTREAM CODES API").forEach { tab ->
            Box(Modifier.weight(1f).background(
                if (selectedTab == tab) PanelRaised else Color.Transparent,
                RoundedCornerShape(8.dp)).clickable { selectedTab = tab }.padding(13.dp),
                contentAlignment = Alignment.Center) {
                Text(tab, color = if (selectedTab == tab) TextPrimary else Muted,
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(22.dp))
    FormField("Playlist Name", name, onName, "name")
    Spacer(Modifier.height(14.dp))
    FormField("URL + Port", server, onServer, "http://server_domain:8080")
    Spacer(Modifier.height(14.dp))
    FormField("Username", username, onUsername, "Username")
    Spacer(Modifier.height(14.dp))
    FormField("Password", password, onPassword, "Password", secret = true)
    Spacer(Modifier.height(26.dp))
    Button(onClick = onConnect, enabled = !busy && server.isNotBlank() &&
        username.isNotBlank() && password.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(if (busy) "LOADING PLAYLIST…" else if (hasSaved) "CONNECT / REFRESH PLAYLIST" else "ADD A PLAYLIST",
            color = Color.White, fontWeight = FontWeight.Bold)
    }
    if (hasSaved) {
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onDeleteSaved) { Text("REMOVE SAVED PLAYLIST", color = Muted) }
    }
    Spacer(Modifier.height(16.dp))
    Text(status, color = if (status.startsWith("Connected")) Green else Muted,
        fontSize = 12.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Text("Playlist details are stored encrypted on this device.", color = Muted,
        fontSize = 11.sp, textAlign = TextAlign.Center)
}

@Composable
private fun Dashboard(
    name: String, catalog: XtreamCatalog?, status: String,
    onOpen: (String) -> Unit, onChangePlaylist: () -> Unit,
    onRefresh: () -> Unit
) {
    Text("YOUR PLAYLIST", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(8.dp))
    Text(name, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(10.dp))
    Text("CONTENT LOADED", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(18.dp))
    DashboardTile("LIVE TV", catalog?.live?.size ?: 0, onClick = { onOpen("LIVE TV") })
    DashboardTile("MOVIES", catalog?.movies?.size ?: 0, onClick = { onOpen("MOVIES") })
    DashboardTile("TV SERIES", catalog?.series?.size ?: 0, onClick = { onOpen("TV SERIES") })
    Spacer(Modifier.height(12.dp))
    Text(status, color = Muted, fontSize = 12.sp)
    Spacer(Modifier.height(14.dp))
    Text("API BACKEND CHECK", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    catalog?.checks?.forEach { check ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp)
                .background(Panel, RoundedCornerShape(7.dp)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(check.action.replace('_', ' ').uppercase(), color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(check.detail, color = Muted, fontSize = 10.sp)
            }
            Text(
                if (check.status == "OK") "OK · ${check.count}" else check.status,
                color = if (check.status == "OK") Green else Color(0xFFFFB36B),
                fontSize = 11.sp, fontWeight = FontWeight.Bold
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
        Text("REFRESH CONTENT", color = TextPrimary)
    }
    OutlinedButton(onClick = onChangePlaylist, modifier = Modifier.fillMaxWidth()) {
        Text("CHANGE / ADD PLAYLIST", color = TextPrimary)
    }
}

@Composable
private fun DashboardTile(label: String, count: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)
        .background(Panel, RoundedCornerShape(11.dp)).clickable(onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 21.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(Modifier.weight(1f))
        Text(count.toString(), color = Green, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.width(12.dp))
        Text("›", color = Blue, fontSize = 26.sp)
    }
}

@Composable
private fun ContentScreen(
    section: String, catalog: XtreamCatalog, selectedCategory: String,
    onCategory: (String) -> Unit, onEntry: (XtreamEntry) -> Unit, busy: Boolean
) {
    val (categories, entries) = when (section) {
        "LIVE TV" -> catalog.liveCategories to catalog.live
        "MOVIES" -> catalog.movieCategories to catalog.movies
        else -> catalog.seriesCategories to catalog.series
    }
    val filtered = if (selectedCategory == "all") entries else entries.filter { it.categoryId == selectedCategory }
    Text(section, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text("${filtered.size} items", color = Muted, fontSize = 12.sp)
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CategoryChip("ALL", selectedCategory == "all") { onCategory("all") }
        categories.forEach { cat -> CategoryChip(cat.name, selectedCategory == cat.id) { onCategory(cat.id) } }
    }
    Spacer(Modifier.height(12.dp))
    if (busy) {
        CircularProgressIndicator(color = Blue)
    } else if (filtered.isEmpty()) {
        Text("No items in this category. Try ALL or refresh the playlist.",
            color = Muted, fontSize = 14.sp)
    } else {
        filtered.take(500).forEach { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .background(Panel, RoundedCornerShape(9.dp))
                .clickable { onEntry(item) }
                .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    if (item.categoryId.isNotBlank()) {
                        Text(categories.firstOrNull { it.id == item.categoryId }?.name.orEmpty(),
                            color = Muted, fontSize = 11.sp)
                    }
                }
                Text(if (section == "LIVE TV") "▶" else "›", color = Blue, fontSize = 20.sp)
            }
        }
        if (filtered.size > 500) Text("Showing first 500 items. Refine by category.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.background(if (selected) PanelRaised else Panel, RoundedCornerShape(50))
        .border(1.dp, if (selected) Blue else Color(0xFF365463), RoundedCornerShape(50))
        .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(label, color = if (selected) TextPrimary else Muted, fontSize = 12.sp)
    }
}

@Composable
private fun SeriesEpisodesScreen(
    series: XtreamEntry, episodes: List<XtreamEntry>,
    onPlay: (XtreamEntry) -> Unit, onBack: () -> Unit
) {
    Text(series.name, color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(10.dp))
    Text("${episodes.size} episodes", color = Muted, fontSize = 12.sp)
    if (episodes.isEmpty()) {
        Spacer(Modifier.height(20.dp))
        Text("No episode list was returned by the provider.", color = Muted)
        TextButton(onClick = onBack) { Text("BACK TO SERIES", color = Blue) }
    } else {
        episodes.forEach { episode ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)
                .background(Panel, RoundedCornerShape(9.dp)).clickable { onPlay(episode) }
                .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(episode.name, color = TextPrimary, fontSize = 14.sp)
                    Text("Season ${episode.season}", color = Muted, fontSize = 11.sp)
                }
                Text("▶", color = Blue)
            }
        }
    }
}

@Composable
private fun PlayerScreen(entry: XtreamEntry, url: String) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(PlayerMediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    Text(entry.name, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    AndroidView(
        factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
        modifier = Modifier.fillMaxWidth().height(230.dp).background(Color.Black)
    )
    Spacer(Modifier.height(12.dp))
    Text("If playback fails, the provider may require a different stream format or may not allow this device/session.",
        color = Muted, fontSize = 12.sp)
}

@Composable
private fun FormField(
    label: String, value: String, onValue: (String) -> Unit, hint: String,
    modifier: Modifier = Modifier, secret: Boolean = false
) {
    Column(modifier) {
        Text(label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(7.dp))
        OutlinedTextField(
            value = value, onValueChange = onValue, singleLine = true,
            placeholder = { Text(hint, color = Muted, fontSize = 14.sp) },
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (label == "URL + Port") KeyboardOptions(keyboardType = KeyboardType.Uri) else KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(7.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Blue, unfocusedBorderColor = Color(0xFF46606D),
                focusedContainerColor = Color(0xFF1C303A), unfocusedContainerColor = Color(0xFF1C303A),
                focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                cursorColor = Blue
            )
        )
    }
}
