@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.shawn.iptvplayer.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.view.View
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Rational
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import androidx.media3.common.C
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.shawn.iptvplayer.XtreamEntry
import kotlinx.coroutines.delay
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

private val PlayerBackground = Color(0xFF07131F)
private val PlayerPanel = Color(0xFF102233)
private val PlayerMuted = Color(0xFFA9BBC9)
private val PlayerBlue = Color(0xFF269DFF)

data class PlayerTrackOption(
    val id: String,
    val label: String
)

interface ShawnPlayerController {
    fun togglePlayback()
    fun seekTo(positionMs: Long)
    fun setSpeed(speed: Float)
    fun selectAudioTrack(id: String)
    fun selectSubtitleTrack(id: String)
}

@Composable
fun ColumnScope.PremiumPlayerScreen(
    entry: XtreamEntry,
    url: String,
    onFullscreenChange: (Boolean) -> Unit = {},
    onPlaybackProgress: (Long, Long, Boolean) -> Unit = { _, _, _ -> },
    initialPositionMs: Long = 0L
) {
    val context = LocalContext.current
    val playerPreferences = remember(context) { PlayerEnginePreferences(context) }
    val latestPlaybackProgress by rememberUpdatedState(onPlaybackProgress)
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var volumeLevel by remember(context) {
        mutableStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat())
    }
    val maxVolume = remember(context) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var activeEngine by remember(url) { mutableStateOf(playerPreferences.preferredEngine()) }
    var controller by remember(url) { mutableStateOf<ShawnPlayerController?>(null) }
    var isPlaying by remember(url) { mutableStateOf(false) }
    var positionMs by remember(url) { mutableStateOf(0L) }
    var durationMs by remember(url) { mutableStateOf(0L) }
    var speed by remember(url) { mutableStateOf(1f) }
    var aspectRatio by remember(url) { mutableStateOf("FIT") }
    var audioTracks by remember(url) { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var subtitleTracks by remember(url) { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var audioMenu by remember { mutableStateOf(false) }
    var subtitleMenu by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    var aspectMenu by remember { mutableStateOf(false) }
    var playerError by remember(url) { mutableStateOf("") }
    var statusMessage by remember(url) { mutableStateOf("Preparing stream…") }
    var videoZoom by remember(url) { mutableStateOf(1f) }
    var fullscreen by remember(url) { mutableStateOf(false) }
    var fullscreenControlsVisible by remember(url) { mutableStateOf(true) }
    var fullscreenControlsInteraction by remember(url) { mutableIntStateOf(0) }
    var gestureFeedback by remember(url) { mutableStateOf("") }
    var gestureFeedbackValue by remember(url) { mutableStateOf("") }
    var gestureFeedbackKey by remember(url) { mutableIntStateOf(0) }
    var screenBrightness by remember(context) { mutableStateOf((context.findActivity()?.window?.attributes?.screenBrightness ?: 0.5f).let { if (it < 0f) 0.5f else it }) }

    fun revealFullscreenControls() {
        fullscreenControlsVisible = true
        fullscreenControlsInteraction++
    }

    LaunchedEffect(fullscreen, fullscreenControlsVisible, fullscreenControlsInteraction) {
        if (fullscreen && fullscreenControlsVisible) {
            delay(3_000L)
            fullscreenControlsVisible = false
        }
    }

    LaunchedEffect(fullscreen) {
        if (fullscreen) fullscreenControlsVisible = true
    }

    LaunchedEffect(gestureFeedbackKey) {
        if (gestureFeedback.isNotBlank()) {
            delay(1_300L)
            gestureFeedback = ""
            gestureFeedbackValue = ""
        }
    }

    DisposableEffect(fullscreen) {
        val activity = context.findActivity()
        val decor = activity?.window?.decorView
        val oldUiFlags = decor?.systemUiVisibility
        if (fullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            decor?.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        } else {
            decor?.systemUiVisibility = oldUiFlags ?: View.SYSTEM_UI_FLAG_VISIBLE
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        onFullscreenChange(fullscreen)
        onDispose {
            if (fullscreen) {
                decor?.systemUiVisibility = oldUiFlags ?: View.SYSTEM_UI_FLAG_VISIBLE
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            onFullscreenChange(false)
        }
    }

    BackHandler(enabled = fullscreen) {
        if (fullscreenControlsVisible) {
            fullscreenControlsVisible = false
        } else {
            fullscreen = false
        }
    }

    var resumeApplied by remember(controller, initialPositionMs) { mutableStateOf(false) }
    LaunchedEffect(controller, initialPositionMs, isPlaying) {
        if (!resumeApplied && initialPositionMs > 0L && controller != null && isPlaying) {
            controller?.seekTo(initialPositionMs)
            resumeApplied = true
            statusMessage = "Resuming from saved position"
        }
    }

    Column(
        modifier = if (fullscreen) Modifier.fillMaxSize().background(Color.Black)
            else Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!fullscreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        entry.name,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        when (entry.kind.name) {
                            "LIVE" -> "LIVE TV"
                            "MOVIE" -> "MOVIE"
                            "SERIES", "EPISODE" -> "SERIES / EPISODE"
                            else -> "NOW PLAYING"
                        },
                        color = PlayerMuted,
                        fontSize = 9.sp,
                        letterSpacing = 1.4.sp
                    )
                }
                Text(
                    "AUTO • VLC preferred",
                    color = PlayerBlue,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
    
            }

        Box(
            modifier = (if (fullscreen) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                .clip(if (fullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp))
                .background(Color.Black)
                .pointerInput(controller, positionMs, durationMs, speed) {
                    var boostedSpeedForHold = false
                    detectTapGestures(
                        onPress = {
                            try {
                                awaitRelease()
                            } finally {
                                if (boostedSpeedForHold) {
                                    boostedSpeedForHold = false
                                    controller?.setSpeed(speed)
                                    statusMessage = "Playback speed restored to ${speed}×"
                                }
                            }
                        },
                        onTap = {
                            if (fullscreen) {
                                fullscreenControlsVisible = !fullscreenControlsVisible
                                fullscreenControlsInteraction++
                            }
                        },
                        onDoubleTap = { offset ->
                            if (fullscreen) revealFullscreenControls()
                            val target = if (offset.x < size.width / 2f) {
                                positionMs - 30_000L
                            } else {
                                positionMs + 30_000L
                            }
                            controller?.seekTo(target.coerceAtLeast(0L).coerceAtMost(if (durationMs > 0) durationMs else Long.MAX_VALUE))
                        },
                        onLongPress = {
                            boostedSpeedForHold = true
                            controller?.setSpeed(2f)
                            statusMessage = "2× speed while holding"
                        }
                    )
                }
                .pointerInput(controller, positionMs) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f; if (fullscreen) revealFullscreenControls() },
                        onHorizontalDrag = { change, amount ->
                            totalDrag += amount
                            change.consume()
                        },
                        onDragEnd = {
                            val target = positionMs + (totalDrag * 150L).toLong()
                            controller?.seekTo(target.coerceAtLeast(0L).coerceAtMost(if (durationMs > 0) durationMs else Long.MAX_VALUE))
                        }
                    )
                }
                .pointerInput(context) {
                    var gestureStartX = 0f
                    detectVerticalDragGestures(
                        onDragStart = { gestureStartX = it.x },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            if (fullscreen) revealFullscreenControls()
                            if (gestureStartX < size.width / 2f) {
                                screenBrightness = (screenBrightness - dragAmount / 500f).coerceIn(0.02f, 1f)
                                adjustWindowBrightness(context, -dragAmount / 500f)
                                gestureFeedback = "BRIGHTNESS"
                                gestureFeedbackValue = "${(screenBrightness * 100).toInt()}%"
                            } else {
                                adjustMusicVolume(context, -dragAmount / 70f)
                                volumeLevel = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                gestureFeedback = "VOLUME"
                                gestureFeedbackValue = "${(volumeLevel / maxVolume * 100).toInt()}%"
                            }
                            gestureFeedbackKey++
                        }
                    )
                }
                .pointerInput(url) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        videoZoom = (videoZoom * zoomChange).coerceIn(1f, 2.5f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            key(activeEngine, url) {
                when (activeEngine) {
                    PlayerEngine.VLC -> VlcPlayerSurface(
                        url = url,
                        aspectRatio = aspectRatio,
                        videoZoom = videoZoom,
                        onControllerReady = { controller = it },
                        onProgress = { position, duration, playing ->
                            positionMs = position
                            durationMs = duration
                            isPlaying = playing
                            latestPlaybackProgress(position, duration, playing)
                        },
                        onTracks = { audio, subtitles ->
                            audioTracks = audio
                            subtitleTracks = subtitles
                        },
                        onStatus = { statusMessage = it },
                        onFallback = { message ->
                            activeEngine = PlayerEngine.MEDIA3
                            controller = null
                            playerError = ""
                            statusMessage = message
                        },
                        onError = { message ->
                            playerError = message
                            statusMessage = "VLC playback could not start."
                        }
                    )
                    PlayerEngine.MEDIA3 -> Media3PlayerSurface(
                        url = url,
                        aspectRatio = aspectRatio,
                        videoZoom = videoZoom,
                        onControllerReady = { controller = it },
                        onProgress = { position, duration, playing ->
                            positionMs = position
                            durationMs = duration
                            isPlaying = playing
                            latestPlaybackProgress(position, duration, playing)
                        },
                        onTracks = { audio, subtitles ->
                            audioTracks = audio
                            subtitleTracks = subtitles
                        },
                        onError = { message ->
                            playerError = message
                            statusMessage = "Both playback attempts failed."
                        }
                    )
                }
            }

            if (fullscreen && fullscreenControlsVisible) {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 12.dp),
                    onClick = { fullscreen = false },
                    color = Color(0xCC07131F),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("BACK", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (fullscreen && fullscreenControlsVisible && playerError.isBlank()) {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0xCC07131F))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Slider(
                        value = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs).toFloat() else 0f,
                        onValueChange = { controller?.seekTo(it.toLong()); if (fullscreen) revealFullscreenControls() },
                        valueRange = 0f..(durationMs.coerceAtLeast(1L).toFloat()),
                        enabled = durationMs > 0L,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(formatPlayerTime(positionMs), color = Color.White, fontSize = 11.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                controller?.seekTo((positionMs - 30_000L).coerceAtLeast(0L))
                            }) { Text("−30s", color = Color.White) }
                            IconButton(onClick = { controller?.togglePlayback() }) {
                                Icon(
                                    if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White
                                )
                            }
                            TextButton(onClick = {
                                controller?.seekTo((positionMs + 30_000L).coerceAtMost(durationMs))
                            }) { Text("+30s", color = Color.White) }
                        }
                        Text(formatPlayerTime(durationMs), color = Color.White, fontSize = 11.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.VolumeUp, contentDescription = "Volume", tint = Color.White)
                        Slider(
                            value = volumeLevel.coerceIn(0f, maxVolume.toFloat()),
                            onValueChange = { level ->
                                volumeLevel = level
                                revealFullscreenControls()
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, level.toInt(), 0)
                            },
                            valueRange = 0f..maxVolume.toFloat(),
                            modifier = Modifier.weight(1f)
                        )
                        Text("${(volumeLevel / maxVolume * 100).toInt()}%", color = Color.White, fontSize = 11.sp)
                    }
                }
            }

            if (fullscreen && fullscreenControlsVisible && gestureFeedback.isNotBlank()) {
                Surface(modifier = Modifier.align(Alignment.Center), color = Color(0xD91A2638), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (gestureFeedback == "BRIGHTNESS") Icons.Outlined.Brightness6 else Icons.Outlined.VolumeUp, contentDescription = null, tint = PlayerBlue, modifier = Modifier.size(25.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(gestureFeedback, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(gestureFeedbackValue, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            if (!isPlaying && playerError.isBlank()) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(50),
                    color = Color(0x88000000)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(15.dp).size(27.dp),
                        color = PlayerBlue,
                        strokeWidth = 2.5.dp
                    )
                }
            }
            if (playerError.isNotBlank()) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Playback failed", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(playerError, color = Color(0xFFD1DCE5), fontSize = 11.sp)
                    TextButton(onClick = {
                        playerError = ""
                        activeEngine = PlayerEngine.VLC
                        statusMessage = "Retrying with VLC…"
                        controller = null
                    }) {
                        Text("RETRY STREAM", color = PlayerBlue)
                    }
                }
            }
            if (!fullscreen || fullscreenControlsVisible) {
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                        .background(Color(0xCC102233), RoundedCornerShape(12.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (fullscreen) IconButton(onClick = { fullscreen = false }) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "Exit fullscreen", tint = Color.White)
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        .background(Color(0xCC102233), RoundedCornerShape(12.dp)).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                Box {
                    TextButton(onClick = { aspectMenu = true }) {
                        Text("FIT: $aspectRatio", color = Color.White, fontSize = 10.sp)
                    }
                    DropdownMenu(expanded = aspectMenu, onDismissRequest = { aspectMenu = false }) {
                        listOf("FIT", "FILL", "16:9", "4:3", "STRETCH").forEach { mode ->
                            DropdownMenuItem(text = { Text(mode) }, onClick = { aspectRatio = mode; aspectMenu = false })
                        }
                    }
                }
                IconButton(onClick = { fullscreen = !fullscreen }) {
                    Icon(
                        if (fullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = if (fullscreen) "Exit full screen" else "Full screen",
                        tint = Color.White
                    )
                }
                }
            }

        }

        if (!fullscreen) {
        if (statusMessage.isNotBlank() && playerError.isBlank()) {
            Text(statusMessage, color = PlayerMuted, fontSize = 10.sp)
        }

        if (durationMs > 0L) {
            Slider(
                value = positionMs.coerceIn(0L, durationMs).toFloat(),
                onValueChange = { controller?.seekTo(it.toLong()) },
                valueRange = 0f..durationMs.toFloat(),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Spacer(Modifier.height(5.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(formatPlayerTime(positionMs), color = PlayerMuted, fontSize = 10.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { controller?.seekTo((positionMs - 10_000L).coerceAtLeast(0L)) }) {
                    Icon(Icons.Outlined.Replay10, contentDescription = "Back 10 seconds", tint = Color.White)
                }
                IconButton(onClick = { controller?.togglePlayback() }) {
                    Icon(
                        if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(onClick = {
                    controller?.seekTo((positionMs + 10_000L).coerceAtMost(if (durationMs > 0) durationMs else Long.MAX_VALUE))
                }) {
                    Icon(Icons.Outlined.Replay10, contentDescription = "Forward 10 seconds", tint = Color.White)
                }
            }
            Text(formatPlayerTime(durationMs), color = PlayerMuted, fontSize = 10.sp)
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = PlayerPanel,
            shape = RoundedCornerShape(15.dp)
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        TextButton(onClick = { speedMenu = true }) {
                            Icon(Icons.Outlined.VideoSettings, contentDescription = null, tint = PlayerBlue)
                            Spacer(Modifier.width(5.dp))
                            Text("${speed}×", color = Color.White, fontSize = 11.sp)
                        }
                        DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                            listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f).forEach { value ->
                                DropdownMenuItem(
                                    text = { Text("${value}×") },
                                    onClick = {
                                        speed = value
                                        controller?.setSpeed(value)
                                        speedMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { aspectMenu = true }) {
                            Icon(Icons.Outlined.Fullscreen, contentDescription = null, tint = PlayerBlue)
                            Spacer(Modifier.width(5.dp))
                            Text(aspectRatio, color = Color.White, fontSize = 10.sp)
                        }
                        DropdownMenu(expanded = aspectMenu, onDismissRequest = { aspectMenu = false }) {
                            listOf("FIT", "FILL", "16:9", "4:3", "STRETCH").forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode) },
                                    onClick = { aspectRatio = mode; aspectMenu = false }
                                )
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { audioMenu = true }) {
                            Icon(Icons.Outlined.Audiotrack, contentDescription = null, tint = PlayerBlue)
                            Spacer(Modifier.width(4.dp))
                            Text("AUDIO", color = Color.White, fontSize = 10.sp)
                        }
                        DropdownMenu(expanded = audioMenu, onDismissRequest = { audioMenu = false }) {
                            if (audioTracks.isEmpty()) {
                                DropdownMenuItem(text = { Text("No alternate audio tracks") }, onClick = { audioMenu = false })
                            } else {
                                audioTracks.forEach { track ->
                                    DropdownMenuItem(
                                        text = { Text(track.label) },
                                        onClick = { controller?.selectAudioTrack(track.id); audioMenu = false }
                                    )
                                }
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { subtitleMenu = true }) {
                            Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = PlayerBlue)
                            Spacer(Modifier.width(4.dp))
                            Text("SUBS", color = Color.White, fontSize = 10.sp)
                        }
                        DropdownMenu(expanded = subtitleMenu, onDismissRequest = { subtitleMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Off") },
                                onClick = { controller?.selectSubtitleTrack("-1"); subtitleMenu = false }
                            )
                            subtitleTracks.forEach { track ->
                                DropdownMenuItem(
                                    text = { Text(track.label) },
                                    onClick = { controller?.selectSubtitleTrack(track.id); subtitleMenu = false }
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (activeEngine == PlayerEngine.VLC) "VLC • preferred engine"
                        else "Media3 • automatic fallback",
                        color = PlayerMuted,
                        fontSize = 9.sp
                    )
                    IconButton(onClick = { enterPictureInPicture(context) }) {
                        Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = "Picture in picture", tint = PlayerBlue)
                    }
                }
            }
        }

        Text(
            "Gestures: double-tap to skip ±30s • drag the timeline to seek • left vertical swipe for brightness • right vertical swipe for volume • long-press for 2×",
            color = PlayerMuted,
            fontSize = 9.sp
        )
        }
    }
}

@Composable
private fun VlcPlayerSurface(
    url: String,
    aspectRatio: String,
    videoZoom: Float,
    onControllerReady: (ShawnPlayerController?) -> Unit,
    onProgress: (Long, Long, Boolean) -> Unit,
    onTracks: (List<PlayerTrackOption>, List<PlayerTrackOption>) -> Unit,
    onStatus: (String) -> Unit,
    onFallback: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val libVlc = remember(url) { LibVLC(context, arrayListOf<String>()) }
    val mediaPlayer = remember(libVlc) { MediaPlayer(libVlc) }
    var softwareRetry by remember(url) { mutableStateOf(false) }
    var softwareRetryUsed by remember(url) { mutableStateOf(false) }

    val latestFallback by rememberUpdatedState(onFallback)
    val latestError by rememberUpdatedState(onError)
    val latestStatus by rememberUpdatedState(onStatus)
    val retryAlreadyUsed by rememberUpdatedState(softwareRetryUsed)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val playerController = remember(mediaPlayer) {
        object : ShawnPlayerController {
            override fun togglePlayback() {
                if (mediaPlayer.isPlaying) mediaPlayer.pause() else mediaPlayer.play()
            }
            override fun seekTo(positionMs: Long) {
                mediaPlayer.setTime(positionMs.coerceAtLeast(0L))
            }
            override fun setSpeed(speed: Float) {
                mediaPlayer.setRate(speed)
            }
            override fun selectAudioTrack(id: String) {
                id.toIntOrNull()?.let(mediaPlayer::setAudioTrack)
            }
            override fun selectSubtitleTrack(id: String) {
                id.toIntOrNull()?.let(mediaPlayer::setSpuTrack)
            }
        }
    }

    DisposableEffect(mediaPlayer) {
        mediaPlayer.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.EncounteredError -> mainHandler.post {
                    if (!retryAlreadyUsed) {
                        softwareRetryUsed = true
                        softwareRetry = true
                        latestStatus("VLC hardware decode failed. Retrying with software decoding…")
                    } else {
                        latestFallback("VLC failed after software-decoding retry. Switching to Media3…")
                    }
                }
                MediaPlayer.Event.Playing -> mainHandler.post {
                    latestStatus("Playing with VLC")
                    onTracksFromVlc(mediaPlayer, onTracks)
                }
                MediaPlayer.Event.ESAdded, MediaPlayer.Event.ESDeleted, MediaPlayer.Event.ESSelected -> mainHandler.post {
                    onTracksFromVlc(mediaPlayer, onTracks)
                }
            }
        }
        onControllerReady(playerController)
        onDispose {
            onControllerReady(null)
            runCatching { mediaPlayer.stop() }
            runCatching { mediaPlayer.detachViews() }
            runCatching { mediaPlayer.release() }
            runCatching { libVlc.release() }
        }
    }

    AndroidView(
        factory = { viewContext ->
            VLCVideoLayout(viewContext).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                mediaPlayer.attachViews(this, null, true, false)
            }
        },
        modifier = Modifier.fillMaxSize().graphicsLayer {
            scaleX = videoZoom
            scaleY = videoZoom
        }
    )

    LaunchedEffect(url, softwareRetry) {
        runCatching { mediaPlayer.stop() }
        val media = Media(libVlc, Uri.parse(url))
        media.setHWDecoderEnabled(!softwareRetry, false)
        media.addOption(":network-caching=1500")
        media.addOption(":live-caching=1500")
        media.addOption(":file-caching=1500")
        media.addOption(":http-reconnect=true")
        mediaPlayer.media = media
        media.release()
        mediaPlayer.play()
        onStatus(if (softwareRetry) "Retrying stream with software decoding…" else "Starting VLC…")
    }

    LaunchedEffect(mediaPlayer, aspectRatio) {
        when (aspectRatio) {
            "16:9" -> mediaPlayer.setAspectRatio("16:9")
            "4:3" -> mediaPlayer.setAspectRatio("4:3")
            "FILL" -> mediaPlayer.setAspectRatio("16:9")
            "FIT", "STRETCH" -> {
                mediaPlayer.setAspectRatio(null)
                mediaPlayer.setScale(0f)
            }
        }
    }

    LaunchedEffect(mediaPlayer) {
        while (true) {
            val position = runCatching { mediaPlayer.time }.getOrDefault(0L).coerceAtLeast(0L)
            val duration = runCatching { mediaPlayer.length }.getOrDefault(0L).coerceAtLeast(0L)
            val playing = runCatching { mediaPlayer.isPlaying }.getOrDefault(false)
            onProgress(position, duration, playing)
            delay(400)
        }
    }
}

private fun onTracksFromVlc(
    mediaPlayer: MediaPlayer,
    onTracks: (List<PlayerTrackOption>, List<PlayerTrackOption>) -> Unit
) {
    val audio = runCatching {
        mediaPlayer.audioTracks.orEmpty().map { PlayerTrackOption(it.id.toString(), it.name ?: "Audio") }
    }.getOrDefault(emptyList())
    val subtitles = runCatching {
        mediaPlayer.spuTracks.orEmpty().map { PlayerTrackOption(it.id.toString(), it.name ?: "Subtitle") }
            .filterNot { it.id == "-1" }
    }.getOrDefault(emptyList())
    onTracks(audio, subtitles)
}

@Composable
private fun Media3PlayerSurface(
    url: String,
    aspectRatio: String,
    videoZoom: Float,
    onControllerReady: (ShawnPlayerController?) -> Unit,
    onProgress: (Long, Long, Boolean) -> Unit,
    onTracks: (List<PlayerTrackOption>, List<PlayerTrackOption>) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val exoPlayer = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(Media3Item.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    val latestError by rememberUpdatedState(onError)
    val latestTracks by rememberUpdatedState(onTracks)

    val controller = remember(exoPlayer) {
        object : ShawnPlayerController {
            override fun togglePlayback() {
                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
            }
            override fun seekTo(positionMs: Long) {
                exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
            }
            override fun setSpeed(speed: Float) {
                exoPlayer.setPlaybackSpeed(speed)
            }
            override fun selectAudioTrack(id: String) {
                selectMedia3Track(exoPlayer, id, C.TRACK_TYPE_AUDIO)
            }
            override fun selectSubtitleTrack(id: String) {
                if (id == "-1") {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                } else {
                    selectMedia3Track(exoPlayer, id, C.TRACK_TYPE_TEXT)
                }
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                latestError(error.message ?: "Media3 could not play this stream.")
            }
            override fun onTracksChanged(tracks: Tracks) {
                latestTracks(
                    mapMedia3Tracks(tracks, C.TRACK_TYPE_AUDIO),
                    mapMedia3Tracks(tracks, C.TRACK_TYPE_TEXT)
                )
            }
        }
        exoPlayer.addListener(listener)
        onControllerReady(controller)
        onDispose {
            onControllerReady(null)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                player = exoPlayer
                useController = false
                resizeMode = media3ResizeMode(aspectRatio)
                setShutterBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { view ->
            view.player = exoPlayer
            view.resizeMode = media3ResizeMode(aspectRatio)
        },
        modifier = Modifier.fillMaxSize().graphicsLayer {
            scaleX = videoZoom
            scaleY = videoZoom
        }
    )

    LaunchedEffect(exoPlayer) {
        while (true) {
            onProgress(
                exoPlayer.currentPosition.coerceAtLeast(0L),
                exoPlayer.duration.coerceAtLeast(0L),
                exoPlayer.isPlaying
            )
            delay(400)
        }
    }
}

private fun selectMedia3Track(player: ExoPlayer, id: String, trackType: Int) {
    val pieces = id.split(":")
    val groupIndex = pieces.getOrNull(0)?.toIntOrNull() ?: return
    val trackIndex = pieces.getOrNull(1)?.toIntOrNull() ?: return
    val group = player.currentTracks.groups.getOrNull(groupIndex) ?: return
    if (trackIndex !in 0 until group.length) return
    val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex))
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(trackType, false)
        .setOverrideForType(override)
        .build()
}

private fun mapMedia3Tracks(tracks: Tracks, trackType: Int): List<PlayerTrackOption> =
    buildList {
        tracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type == trackType && group.isSupported) {
                for (trackIndex in 0 until group.length) {
                    val format = group.getTrackFormat(trackIndex)
                    val label = format.label
                        ?: format.language
                        ?: if (trackType == C.TRACK_TYPE_AUDIO) "Audio ${trackIndex + 1}" else "Subtitle ${trackIndex + 1}"
                    add(PlayerTrackOption("$groupIndex:$trackIndex", label))
                }
            }
        }
    }

private fun media3ResizeMode(aspectRatio: String): Int =
    when (aspectRatio) {
        "FILL" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        "STRETCH" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

private fun adjustMusicVolume(context: Context, amount: Float) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val next = (current + amount * max).toInt().coerceIn(0, max)
    audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
}

private fun adjustWindowBrightness(context: Context, amount: Float) {
    val activity = context.findActivity() ?: return
    val attributes = activity.window.attributes
    val current = if (attributes.screenBrightness < 0f) 0.5f else attributes.screenBrightness
    attributes.screenBrightness = (current + amount).coerceIn(0.02f, 1f)
    activity.window.attributes = attributes
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is android.content.ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

private fun enterPictureInPicture(context: Context) {
    val activity = context.findActivity() ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching {
            activity.enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
            )
        }
    }
}

private fun formatPlayerTime(timeMs: Long): String {
    val seconds = (timeMs.coerceAtLeast(0L) / 1000L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, remainder)
    else "%02d:%02d".format(minutes, remainder)
}
