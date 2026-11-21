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
    recentItems: List<CatalogItemEntity>,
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
    onOpenContinue: () -> Unit,
    onOpenRecent: (CatalogItemEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 2.dp, bottom = 8.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("WORLD SMART IPTV PRO", color = Color.White, fontSize = 18.sp,
                            fontWeight = FontWeight.Black, letterSpacing = 0.4.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text("YOUR ENTERTAINMENT HUB", color = HomeBlue, fontSize = 9.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
                    }
                    IconButton(onClick = onOpenSearch, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search library", tint = Color.White)
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape)
                        .background(if (online) Color(0xFF52D6A0) else Color(0xFFFFB36B)))
                    Spacer(Modifier.width(6.dp))
                    Text(if (online) "Connected" else "Offline • library available",
                        color = HomeMuted, fontSize = 10.sp, maxLines = 1)
                    Spacer(Modifier.weight(1f))
                    Text(if (busy) "SYNCING…" else "SYNC",
                        color = HomeBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = online && !busy, onClick = onRefreshAll)
                            .padding(horizontal = 8.dp, vertical = 5.dp))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeLibraryTile("LIVE TV", countFor(sectionStates, "LIVE"), Icons.Outlined.LiveTv,
                    Modifier.weight(1f)) { onOpenSection("LIVE TV") }
                HomeLibraryTile("MOVIES", countFor(sectionStates, "MOVIE"), Icons.Outlined.Movie,
                    Modifier.weight(1f)) { onOpenSection("MOVIES") }
                HomeLibraryTile("SERIES", countFor(sectionStates, "SERIES"), Icons.Outlined.VideoLibrary,
                    Modifier.weight(1f)) { onOpenSection("TV SERIES") }
            }
        }
        if (continueItems.isNotEmpty()) {
            item { SectionHeading("Continue Watching", "View all", onOpenContinue) }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    continueItems.take(12).forEach { media ->
                        Column(Modifier.width(104.dp).clickable(onClick = onOpenContinue),
                            verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            PosterCard(
                                title = media.name, imageUrl = media.iconUrl, kindLabel = media.kind,
                                year = media.year, rating = media.rating, isHd = media.isHd,
                                onClick = onOpenContinue
                            )
                            if (media.durationMs > 0L) {
                                val progress = (media.resumePositionMs.toFloat() /
                                    media.durationMs.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                    color = HomeBlue, trackColor = HomePanel
                                )
                            }
                        }
                    }
                }
            }
        }
        if (recentItems.isNotEmpty()) {
            item { SectionHeading("Recently Added", "Browse", { onOpenSection("MOVIES") }) }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    recentItems.take(12).forEach { media ->
                        Column(Modifier.width(104.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            PosterCard(
                                title = media.name,
                                imageUrl = media.iconUrl,
                                kindLabel = media.kind,
                                year = media.year,
                                rating = media.rating,
                                isHd = media.isHd,
                                onClick = { onOpenRecent(media) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeActionTile("TV GUIDE", "Now • Next • Schedule", Icons.Outlined.CalendarMonth,
                    Modifier.weight(1f), onOpenGuide)
                HomeActionTile("FAVOURITES", "$favoriteCount saved", Icons.Outlined.FavoriteBorder,
                    Modifier.weight(1f), onOpenFavorites)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("PLAYLIST", color = HomeMuted, fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text(playlistName, color = Color.White, fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(status, color = HomeMuted, fontSize = 10.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun countFor(states: List<CatalogSectionStateEntity>, kind: String): String =
    states.firstOrNull { it.kind == kind }?.itemCount?.toString() ?: "—"

@Composable
private fun HomeLibraryTile(
    label: String,
    count: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(HomePanel)
        .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, contentDescription = label, tint = HomeBlue, modifier = Modifier.size(23.dp))
        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(count, color = HomeMuted, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun HomeActionTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(HomePanel)
        .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(icon, contentDescription = title, tint = HomeBlue, modifier = Modifier.size(23.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = HomeMuted, fontSize = 9.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SectionHeading(title: String, action: String, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f))
        Text(action, color = HomeBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onAction).padding(6.dp))
    }
}
