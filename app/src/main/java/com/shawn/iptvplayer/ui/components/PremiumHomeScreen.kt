package com.shawn.iptvplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shawn.iptvplayer.data.local.CatalogSectionStateEntity

private val HomeBg = Color(0xFF080D1B)
private val HomePanel = Color(0xFF121B32)
private val HomeMuted = Color(0xFF9CA9C4)
private val HomeBlue = Color(0xFF4D8DFF)
private val HomePurple = Color(0xFF9A68FF)

@Composable
fun androidx.compose.foundation.layout.ColumnScope.PremiumHomeScreen(
    playlistName: String,
    sectionStates: List<CatalogSectionStateEntity>,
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
        verticalArrangement = Arrangement.spacedBy(17.dp),
        contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(HomeBlue, HomePurple))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("SHAWN", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                            Text("IPTV PLAYER PRO", color = HomeMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        }
                    }
                    Spacer(Modifier.height(13.dp))
                    Text("Welcome back", color = HomeMuted, fontSize = 12.sp)
                    Text("Your entertainment,\\none destination.", color = Color.White, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeIconButton(Icons.Outlined.Search, "Search", onOpenSearch)
                        HomeIconButton(Icons.Outlined.NotificationsNone, "Notifications") {}
                    }
                    Surface(shape = CircleShape, color = if (online) Color(0xFF123D37) else Color(0xFF493522)) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(if (online) Color(0xFF52D6A0) else Color(0xFFFFB36B)))
                            Spacer(Modifier.width(6.dp))
                            Text(if (online) "CONNECTED" else "OFFLINE", color = if (online) Color(0xFF70E0B1) else Color(0xFFFFC078), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF263F91), Color(0xFF522F91), Color(0xFF17254A))))
                    .padding(19.dp)
            ) {
                Column(Modifier.fillMaxWidth(0.78f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("YOUR PREMIUM ENTERTAINMENT HUB", color = Color(0xFFD9D6FF), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                    Text("Stream without\\nlimits.", color = Color.White, fontSize = 25.sp, lineHeight = 29.sp, fontWeight = FontWeight.ExtraBold)
                    Text(playlistName, color = Color(0xFFD8E1FF), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Button(
                        onClick = { onOpenSection("LIVE TV") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF263F91)),
                        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(5.dp))
                        Text("EXPLORE LIVE TV", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0x66FFFFFF), modifier = Modifier.align(Alignment.CenterEnd).size(82.dp))
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("EXPLORE", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Your content library", color = HomeMuted, fontSize = 10.sp)
                }
                Text(if (busy) "SYNCING…" else "REFRESH", color = HomeBlue, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = online && !busy, onClick = onRefreshAll).padding(8.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PremiumSectionCard("Live TV", "LIVE CHANNELS", Icons.Outlined.LiveTv, sectionStates.firstOrNull { it.kind == "LIVE" }, HomeBlue, Modifier.weight(1f)) { onOpenSection("LIVE TV") }
                PremiumSectionCard("Movies", "MOVIE LIBRARY", Icons.Outlined.Movie, sectionStates.firstOrNull { it.kind == "MOVIE" }, HomePurple, Modifier.weight(1f)) { onOpenSection("MOVIES") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PremiumSectionCard("Series", "TV SHOWS", Icons.Outlined.VideoLibrary, sectionStates.firstOrNull { it.kind == "SERIES" }, Color(0xFF16B8B0), Modifier.weight(1f)) { onOpenSection("TV SERIES") }
                PremiumSectionCard("Catch Up", "REPLAY TV", Icons.Outlined.History, null, Color(0xFFDE8A55), Modifier.weight(1f), enabled = false) {}
            }
        }
        item {
            Text("QUICK ACCESS", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAccess("Favourites", Icons.Outlined.FavoriteBorder, HomePurple, onOpenFavorites)
                QuickAccess("Multi-Screen", Icons.Outlined.GridView, HomeBlue, enabled = false)
                QuickAccess("EPG Guide", Icons.Outlined.CalendarMonth, Color(0xFF16B8B0), onOpenGuide)
                QuickAccess("Recordings", Icons.Outlined.FiberManualRecord, Color(0xFFDE8A55), enabled = false)
                QuickAccess("Settings", Icons.Outlined.Settings, HomeMuted, onOpenSettings)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HomePanel)
                    .clickable(onClick = onOpenContinue).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF253A69)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.PlaylistPlay, contentDescription = null, tint = Color(0xFF9DBDFF))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Continue Watching", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Pick up where you left off", color = HomeMuted, fontSize = 10.sp)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = HomeBlue)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(status, color = HomeMuted, fontSize = 10.sp)
                Text("Playlist: $playlistName", color = HomeMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = HomePanel, modifier = Modifier.size(38.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(19.dp)) }
    }
}

@Composable
private fun PremiumSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    state: CatalogSectionStateEntity?,
    accent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF19243E), Color(0xFF111A2D))))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(37.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.17f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.weight(1f))
            if (!enabled) Text("SOON", color = HomeMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            else Text(state?.itemCount?.toString() ?: "—", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(if (!enabled) subtitle else "$subtitle  •  "+(state?.status ?: "NOT LOADED"), color = HomeMuted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickAccess(label: String, icon: ImageVector, accent: Color, onClick: () -> Unit = {}, enabled: Boolean = true) {
    Column(
        Modifier.width(84.dp).clip(RoundedCornerShape(15.dp)).background(HomePanel)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 13.dp, horizontal = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) accent else HomeMuted, modifier = Modifier.size(23.dp))
        Text(label, color = if (enabled) Color.White else HomeMuted, fontSize = 9.sp, maxLines = 1)
    }
}
