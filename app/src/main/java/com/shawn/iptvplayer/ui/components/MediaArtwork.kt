package com.shawn.iptvplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

@Composable
fun PosterCard(
    title: String,
    imageUrl: String,
    kindLabel: String,
    year: Int,
    rating: Double,
    isHd: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null
) {
    var imageFailed by remember(imageUrl) { mutableStateOf(imageUrl.isBlank()) }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF102233)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(8.dp)) {
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(0.69f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1D435D), Color(0xFF102233), Color(0xFF18354A))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!imageFailed) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(0.69f),
                        onError = { imageFailed = true }
                    )
                } else {
                    Icon(
                        imageVector = if (kindLabel == "SERIES") Icons.Outlined.PlayCircleOutline else Icons.Outlined.Movie,
                        contentDescription = null,
                        tint = Color(0xFF83B9D8),
                        modifier = Modifier.size(42.dp)
                    )
                }

                if (onFavoriteClick != null) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                        shape = RoundedCornerShape(50),
                        color = Color(0xAA07131F)
                    ) {
                        IconButton(onClick = onFavoriteClick, modifier = Modifier.size(31.dp)) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from favourites" else "Add to favourites",
                                tint = if (isFavorite) Color(0xFFFF7898) else Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                if (isHd) {
                    Text(
                        "HD",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopStart)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC087E85))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
                if (rating > 0.0) {
                    Text(
                        "★ ${"%.1f".format(rating)}",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC07131F))
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    kindLabel,
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
                if (year > 0) {
                    Text("  •  $year", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
fun ChannelArtwork(
    imageUrl: String,
    modifier: Modifier = Modifier
) {
    var imageFailed by remember(imageUrl) { mutableStateOf(imageUrl.isBlank()) }
    Box(
        modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1A3A50)),
        contentAlignment = Alignment.Center
    ) {
        if (!imageFailed) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Channel logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.padding(5.dp).fillMaxWidth().aspectRatio(1f),
                onError = { imageFailed = true }
            )
        } else {
            Icon(
                Icons.Outlined.LiveTv,
                contentDescription = null,
                tint = Color(0xFF8BCBEB),
                modifier = Modifier.size(25.dp)
            )
        }
    }
}
