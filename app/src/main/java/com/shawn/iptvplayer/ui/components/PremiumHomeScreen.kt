package com.shawn.iptvplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shawn.iptvplayer.data.local.CatalogItemEntity
import com.shawn.iptvplayer.data.local.CatalogSectionStateEntity

private val HomePanel = Color(0xFF111B2D)
private val HomeMuted = Color(0xFF9CA9C4)
private val HomeBlue = Color(0xFF4D8DFF)

@Composable
fun androidx.compose.foundation.layout.ColumnScope.PremiumHomeScreen(
    playlistName: String,
    sectionStates: List<CatalogSectionStateEntity>,
    continueItems: List<CatalogItemEntity>,
    favoriteCount: Int,
    status: String,
    online: Boolean,
    busy: Boolean,
    onOpenSection: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenContinue: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("WORLD SMART", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text("IPTV PRO", color = HomeBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.4.sp)
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search library", tint = Color.White)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = Color.White)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 5.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (online) Color(0xFF52D6A0) else Color(0xFFFFB36B)))
                Spacer(Modifier.width(7.dp))
                Text(if (online) "Connected" else "Offline • local library", color = HomeMuted, fontSize = 10.sp)
                Spacer(Modifier.weight(1f))
                Text(if (busy) "SYNCING…" else "REFRESH", color = HomeBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = online && !busy, onClick = onRefreshAll).padding(8.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                HomeShortcut("Live TV", Icons.Outlined.LiveTv, Modifier.weight(1f)) { onOpenSection("LIVE TV") }
                HomeShortcut("Movies", Icons.Outlined.Movie, Modifier.weight(1f)) { onOpenSection("MOVIES") }
                HomeShortcut("Series", Icons.Outlined.VideoLibrary, Modifier.weight(1f)) { onOpenSection("TV SERIES") }
                HomeShortcut("Guide", Icons.Outlined.CalendarMonth, Modifier.weight(1f)) { onOpenGuide() }
            }
        }
        if (continueItems.isNotEmpty()) {
            item { SectionHeading("Continue Watching", "View all", onOpenContinue) }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    continueItems.take(10).forEach { media ->
                        Column(Modifier.width(112.dp).clickable(onClick = onOpenContinue), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PosterCard(
                                title = media.name, imageUrl = media.iconUrl, kindLabel = media.kind,
                                year = media.year, rating = media.rating, isHd = media.isHd,
                                onClick = onOpenContinue
                            )
                            if (media.durationMs > 0L) {
                                val progress = (media.resumePositionMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(3.dp), color = HomeBlue, trackColor = HomePanel)
                            }
                        }
                    }
                }
            }
        }
        item { SectionHeading("Your Library", if (busy) "Syncing…" else "Refresh", onRefreshAll) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryRow("Live TV", "${countFor(sectionStates, "LIVE")} channels", Icons.Outlined.LiveTv) { onOpenSection("LIVE TV") }
                LibraryRow("Movies", "${countFor(sectionStates, "MOVIE")} titles", Icons.Outlined.Movie) { onOpenSection("MOVIES") }
                LibraryRow("TV Series", "${countFor(sectionStates, "SERIES")} series", Icons.Outlined.VideoLibrary) { onOpenSection("TV SERIES") }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HomePanel).clickable(onClick = onOpenFavorites).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = Color(0xFFB48BFF))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Favourites", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("$favoriteCount saved items", color = HomeMuted, fontSize = 10.sp)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = HomeMuted)
            }
        }
        item {
            Text("Playlist: $playlistName", color = HomeMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, color = HomeMuted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun countFor(states: List<CatalogSectionStateEntity>, kind: String): String =
    states.firstOrNull { it.kind == kind }?.itemCount?.toString() ?: "—"

@Composable
private fun HomeShortcut(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(HomePanel).clickable { onClick() }.padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Icon(icon, contentDescription = label, tint = HomeBlue, modifier = Modifier.size(22.dp))
        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun SectionHeading(title: String, action: String, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(action, color = HomeBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onAction).padding(6.dp))
    }
}

@Composable
private fun LibraryRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HomePanel).clickable { onClick() }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF1B2C4A)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = HomeBlue, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = HomeMuted, fontSize = 10.sp)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = HomeMuted)
    }
}
