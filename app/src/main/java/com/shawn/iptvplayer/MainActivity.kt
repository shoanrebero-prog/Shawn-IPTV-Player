package com.shawn.iptvplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Night = Color(0xFF06131B)
private val Panel = Color(0xFF0B202B)
private val Blue = Color(0xFF168CFF)
private val Muted = Color(0xFF9BAAB5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShawnApp()
        }
    }
}

@Composable
fun ShawnApp() {
    var playlistName by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember {
        mutableStateOf("Enter your Xtream Codes account details to connect.")
    }
    var connected by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("XTREAM CODES API") }
    val scope = rememberCoroutineScope()

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue,
            background = Night,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Night)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "‹",
                        color = Color.White,
                        fontSize = 38.sp,
                        modifier = Modifier
                            .clickable { connected = false }
                            .padding(horizontal = 10.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "SHAWN IPTV PLAYER",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.width(24.dp))
                }

                Spacer(Modifier.height(30.dp))
                Text(
                    text = if (connected) "YOUR PLAYLIST" else "ADD A PLAYLIST",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .border(1.dp, Color(0xFF29414E), RoundedCornerShape(10.dp))
                        .background(Panel, RoundedCornerShape(10.dp))
                        .padding(5.dp)
                ) {
                    listOf("ADD PLAYLIST", "XTREAM CODES API").forEach { tab ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    if (selectedTab == tab) Color(0xFF18394B) else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedTab = tab }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab,
                                color = if (selectedTab == tab) Color.White else Muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))

                if (!connected) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            FormField(
                                label = "Playlist Name",
                                value = playlistName,
                                onValue = { playlistName = it },
                                hint = "name",
                                modifier = Modifier.weight(1f)
                            )
                            FormField(
                                label = "URL + Port",
                                value = server,
                                onValue = { server = it },
                                hint = "http://server_domain:8080",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            FormField(
                                label = "Username",
                                value = username,
                                onValue = { username = it },
                                hint = "Username",
                                modifier = Modifier.weight(1f)
                            )
                            FormField(
                                label = "Password",
                                value = password,
                                onValue = { password = it },
                                hint = "Password",
                                modifier = Modifier.weight(1f),
                                secret = true
                            )
                        }
                    }

                    Spacer(Modifier.height(30.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                status = XtreamClient.connect(server, username, password)
                                connected = status.startsWith("Connected")
                                busy = false
                            }
                        },
                        enabled = !busy &&
                            server.isNotBlank() &&
                            username.isNotBlank() &&
                            password.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Blue),
                        modifier = Modifier
                            .widthIn(min = 220.dp)
                            .height(50.dp)
                    ) {
                        Text(
                            text = if (busy) "CONNECTING…" else "ADD A PLAYLIST",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = status,
                        color = if (connected) Color(0xFF69D69A) else Muted,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Use only an IPTV service and content you are authorized to access.",
                        color = Muted,
                        fontSize = 11.sp
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = playlistName.ifBlank { "My Playlist" },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(16.dp))
                        listOf(
                            "LIVE TV",
                            "MOVIES",
                            "TV SERIES",
                            "CATCH UP",
                            "FAVOURITES",
                            "SETTINGS"
                        ).forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                                    .background(Panel, RoundedCornerShape(9.dp))
                                    .clickable {
                                        status = "$item module is planned for the next build."
                                    }
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = item, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.weight(1f))
                                Text(text = "›", color = Blue, fontSize = 24.sp)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(text = status, color = Muted, fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(40.dp))
                Text(
                    text = "SHAWN IPTV PLAYER  •  VERSION 1.0.0",
                    color = Color(0xFF607581),
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false
) {
    Column(modifier = modifier) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            placeholder = { Text(hint, color = Muted, fontSize = 14.sp) },
            visualTransformation = if (secret) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = if (label == "URL + Port") {
                KeyboardOptions(keyboardType = KeyboardType.Uri)
            } else {
                KeyboardOptions.Default
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(7.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Blue,
                unfocusedBorderColor = Color(0xFF334A56),
                focusedContainerColor = Color(0xFF26343B),
                unfocusedContainerColor = Color(0xFF26343B),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Blue
            )
        )
    }
}
