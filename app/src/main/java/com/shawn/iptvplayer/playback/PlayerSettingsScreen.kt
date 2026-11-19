package com.shawn.iptvplayer.playback

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PlayerSettingsScreen(
    engine: PlayerEngine,
    onEngineSelected: (PlayerEngine) -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Settings, contentDescription = null, tint = Color(0xFF91D6FB))
            Spacer(Modifier.width(7.dp))
            Column {
                Text("PLAYER SETTINGS", color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("Choose the playback engine for your streams.", color = Color(0xFFA9BBC9), fontSize = 12.sp)
            }
        }

        PlayerEngine.entries.forEach { option ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onEngineSelected(option) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (engine == option) Color(0xFF173A50) else Color(0xFF102233)
                )
            ) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = engine == option, onClick = { onEngineSelected(option) })
                    Column(Modifier.weight(1f)) {
                        Text(option.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(option.description, color = Color(0xFFA9BBC9), fontSize = 11.sp)
                    }
                    if (engine == option) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = Color(0xFF47D7C4))
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF102233))
        ) {
            Column(Modifier.padding(15.dp)) {
                Text("AUTOMATIC FALLBACK", color = Color(0xFF91D6FB), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Spacer(Modifier.height(5.dp))
                Text(
                    "When VLC cannot start a stream, Shawn IPTV automatically tries Media3 for that playback. Your preferred engine setting is not changed.",
                    color = Color(0xFFA9BBC9),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Text(
            "VLC is recommended for broad container, codec and streaming-protocol support. Media3 remains available as a manual alternative.",
            color = Color(0xFFA9BBC9),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }
}
