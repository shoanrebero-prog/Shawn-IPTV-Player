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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
            onPrimary = Color.White,
            background = Night,
            onBackground = TextPrimary,
            surface = Panel,
            onSurface = TextPrimary,
            surfaceVariant = PanelRaised,
            onSurfaceVariant = Muted
        )
    ) {
        // Surface provides a white default content colour to every Text on the dark screen.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Night,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 18.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (connected) {
                        Text(
                            text = "‹",
                            color = TextPrimary,
                            fontSize = 38.sp,
                            modifier = Modifier
                                .clickable { connected = false }
                                .padding(horizontal = 10.dp)
                        )
                    } else {
                        Spacer(Modifier.width(24.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "SHAWN IPTV PLAYER",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.width(24.dp))
                }

                Spacer(Modifier.height(30.dp))
                Text(
                    text = if (connected) "YOUR PLAYLIST" else "ADD A PLAYLIST",
                    color = TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(22.dp))

                if (!connected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .border(1.dp, Color(0xFF365463), RoundedCornerShape(10.dp))
                            .background(Panel, RoundedCornerShape(10.dp))
                            .padding(5.dp)
                    ) {
                        listOf("ADD PLAYLIST", "XTREAM CODES API").forEach { tab ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (selectedTab == tab) PanelRaised else Color.Transparent,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedTab = tab }
                                    .padding(13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab,
                                    color = if (selectedTab == tab) TextPrimary else Muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                }

                if (!connected) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    ) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            if (maxWidth < 600.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    FormField("Playlist Name", playlistName, { playlistName = it }, "name")
                                    FormField("URL + Port", server, { server = it }, "http://server_domain:8080")
                                    FormField("Username", username, { username = it }, "Username")
                                    FormField("Password", password, { password = it }, "Password", secret = true)
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        FormField("Playlist Name", playlistName, { playlistName = it }, "name", Modifier.weight(1f))
                                        FormField("URL + Port", server, { server = it }, "http://server_domain:8080", Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        FormField("Username", username, { username = it }, "Username", Modifier.weight(1f))
                                        FormField("Password", password, { password = it }, "Password", Modifier.weight(1f), true)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                status = XtreamClient.connect(server, username, password)
                                connected = status.startsWith("Connected")
                                busy = false
                            }
                        },
                        enabled = !busy && server.isNotBlank() &&
                            username.isNotBlank() && password.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Blue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .widthIn(min = 220.dp)
                            .height(50.dp)
                    ) {
                        Text(
                            text = if (busy) "CONNECTING…" else "ADD A PLAYLIST",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = status,
                        color = if (connected) Green else Muted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Use only an IPTV service and content you are authorized to access.",
                        color = Muted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = playlistName.ifBlank { "My Playlist" },
                            color = TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(18.dp))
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
                                    .background(Panel, RoundedCornerShape(11.dp))
                                    .clickable {
                                        status = "$item module is planned for the next build."
                                    }
                                    .padding(horizontal = 18.dp, vertical = 22.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                )
                                Spacer(Modifier.weight(1f))
                                Text(text = "›", color = Blue, fontSize = 26.sp)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = status,
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(Modifier.height(42.dp))
                Text(
                    text = "SHAWN IPTV PLAYER  •  VERSION 1.0.1",
                    color = Color(0xFF8FA3AF),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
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
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            placeholder = {
                Text(hint, color = Muted, fontSize = 14.sp)
            },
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
                unfocusedBorderColor = Color(0xFF46606D),
                focusedContainerColor = Color(0xFF1C303A),
                unfocusedContainerColor = Color(0xFF1C303A),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = Blue
            )
        )
    }
}
