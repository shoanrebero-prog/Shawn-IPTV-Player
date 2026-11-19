package com.shawn.iptvplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShawnHeroBanner(
    playlistName: String,
    onExploreLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(23.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF174A6C),
                        Color(0xFF12344C),
                        Color(0xFF102233),
                        Color(0xFF153A45)
                    )
                )
            )
            .padding(20.dp)
    ) {
        Surface(
            modifier = Modifier.align(Alignment.TopEnd).size(104.dp),
            shape = CircleShape,
            color = Color(0x1FFFFFFF)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFA8E9FF),
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Column(
            Modifier.fillMaxWidth(0.82f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SHAWN IPTV",
                    color = Color(0xFFB7E7FF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.size(8.dp))
                Box(
                    Modifier.size(5.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                )
                Text("  YOUR ENTERTAINMENT HUB", color = Color(0xFFC2D5E2), fontSize = 8.sp)
            }
            Text(
                "Everything you watch.\nAll in one place.",
                color = Color.White,
                fontSize = 25.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                playlistName,
                color = Color(0xFFD1E4EF),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onExploreLive,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2EAAFF),
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                Text("  EXPLORE LIVE TV", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
}
