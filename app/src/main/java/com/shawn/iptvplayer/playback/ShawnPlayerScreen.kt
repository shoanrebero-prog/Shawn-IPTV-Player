package com.shawn.iptvplayer.playback

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.shawn.iptvplayer.MediaKind
import com.shawn.iptvplayer.XtreamEntry
import kotlinx.coroutines.delay
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.Locale

private val PlayerBackground = Color(0xFF050A10)
private val PlayerPanel = Color(0xFF102233)
private val PlayerBlue = Color(0xFF269DFF)
private val PlayerMuted = Color(0xFFA9BBC9)

@Composable
fun ColumnScope.ShawnPlayerScreen(
    entry: XtreamEntry,
    url: String,
    preferredEngine: PlayerEngine,
    onVlcFallback: () -> Unit
) {
    val context = LocalContext.current
    var activeEngine by remember(url, preferredEngine) { mutableStateOf(preferredEngine) }
    var fallbackMessage by remember(url) { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var seekDraft by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var speedMenu by remember { mutableStateOf(false) }
    var aspectMenu by remember { mutableStateOf(false) }
    var audioMenu by remember { mutableStateOf(false) }
    var subtitleMenu by remember { mutableStateOf(false) }
    var aspectRatio by remember { mutableStateOf("Fit") }
    var audioTracks by remember { mutableStateOf<List<VlcTrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<VlcTrackOption>>(emptyList()) }
    var videoZoom by remember { mutableFloatStateOf(1f) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    val onVlcErrorState = rememberUpdatedState(newValue = {
        if (activeEngine == PlayerEngine.LIBVLC) {
            fallbackMessage = "VLC could not open this stream. Switched to Media3 for this playback."
            activeEngine = PlayerEngine.MEDIA3
            onVlcFallback()
        }
    })

    val vlcController = remember(url, preferredEngine) {
        if (preferredEngine == PlayerEngine.LIBVLC) {
            runCatching {
                VlcPlaybackController(context) { onVlcErrorState.value.invoke() }
            }.getOrNull()
        } else null
    }

    LaunchedEffect(preferredEngine, vlcController) {
        if (preferredEngine == PlayerEngine.LIBVLC && vlcController == null) {
            fallbackMessage = "VLC is unavailable on this device. Using Media3."
            activeEngine = PlayerEngine.MEDIA3
            onVlcFallback()
        }
    }

    DisposableEffect(vlcController) {
        onDispose { vlcController?.release() }
    }

    var exoPlayer by remember(url, activeEngine) { mutableStateOf<ExoPlayer?>(null) }
    DisposableEffect(url, activeEngine) {
        if (activeEngine == PlayerEngine.MEDIA3) {
            val instance = ExoPlayer.Builder(context.applicationContext).build().apply {
                setMediaItem(Media3Item.fromUri(url))
                playWhenReady = true
                prepare()
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        playbackError = error.errorCodeName.ifBlank { "Media3 playback failed." }
                    }
                })
            }
            exoPlayer = instance
            onDispose {
                exoPlayer = null
                instance.release()
            }
        } else {
            exoPlayer = null
            onDispose { }
        }
    }

    LaunchedEffect(activeEngine, vlcController, exoPlayer) {
        while (true) {
            when (activeEngine) {
                PlayerEngine.LIBVLC -> {
                    currentPosition = vlcController?.currentPosition() ?: 0L
                    duration = vlcController?.duration() ?: 0L
                    isPlaying = vlcController?.isPlaying() == true
                    audioTracks = vlcController?.audioTracks().orEmpty()
                    subtitleTracks = vlcController?.subtitleTracks().orEmpty()
                }
                PlayerEngine.MEDIA3 -> {
                    currentPosition = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    duration = exoPlayer?.duration?.takeIf { it > 0L } ?: 0L
                    isPlaying = exoPlayer?.isPlaying == true
                }
            }
            seekDraft = if (duration > 0L) currentPosition.toFloat() / duration.toFloat() else 0f
            delay(650L)
        }
    }

    fun seekTo(positionMs: Long) {
        when (activeEngine) {
            PlayerEngine.LIBVLC -> vlcController?.seekTo(positionMs)
            PlayerEngine.MEDIA3 -> exoPlayer?.seekTo(positionMs.coerceAtLeast(0L))
        }
    }

    fun seekBy(deltaMs: Long) = seekTo(currentPosition + deltaMs)

    fun togglePlayback() {
        when (activeEngine) {
            PlayerEngine.LIBVLC -> vlcController?.togglePlayback()
            PlayerEngine.MEDIA3 -> exoPlayer?.let { if (it.isPlaying) it.pause() else it.play() }
        }
    }

    fun applySpeed(value: Float) {
        speed = value
        when (activeEngine) {
            PlayerEngine.LIBVLC -> vlcController?.setSpeed(value)
            PlayerEngine.MEDIA3 -> exoPlayer?.playbackParameters = PlaybackParameters(value)
        }
    }

    fun applyAspect(value: String) {
        aspectRatio = value
        if (activeEngine == PlayerEngine.LIBVLC) vlcController?.setAspectRatio(value)
    }

    fun changeBrightness(deltaY: Float) {
        val activity = context.findActivity() ?: return
        val attributes = activity.window.attributes
        val current = if (attributes.screenBrightness in 0.01f..1f) attributes.screenBrightness else 0.5f
        attributes.screenBrightness = (current - deltaY / 650f).coerceIn(0.05f, 1f)
        activity.window.attributes = attributes
    }

    fun changeVolume(deltaY: Float) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val step = (deltaY / 55f).toInt()
        if (step != 0) audio.setStreamVolume(AudioManager.STREAM_MUSIC, (current - step).coerceIn(0, max), 0)
    }

    Column(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    entry.name,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    when (entry.kind) {
                        MediaKind.LIVE -> "LIVE TV"
                        MediaKind.MOVIE -> "MOVIE"
                        MediaKind.SERIES -> "SERIES"
                        MediaKind.EPISODE -> "EPISODE"
                    },
                    color = PlayerMuted,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Surface(
                color = if (activeEngine == PlayerEngine.LIBVLC) Color(0xFF123C39) else Color(0xFF173D58),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    if (activeEngine == PlayerEngine.LIBVLC) "VLC ENGINE" else "MEDIA3 ENGINE",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp))
                .background(PlayerBackground),
            contentAlignment = Alignment.Center
        ) {
            if (activeEngine == PlayerEngine.LIBVLC && vlcController != null) {
                AndroidView(
                    factory = { viewContext ->
                        VLCVideoLayout(viewContext).also { layout ->
                            runCatching {
                                vlcController.attach(layout)
                                vlcController.open(url)
                            }.onFailure {
                                fallbackMessage = "VLC initialization failed. Switched to Media3."
                                activeEngine = PlayerEngine.MEDIA3
                                onVlcFallback()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = videoZoom
                        scaleY = videoZoom
                    }
                )
            } else if (activeEngine == PlayerEngine.MEDIA3 && exoPlayer != null) {
                AndroidView(
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            player = exoPlayer
                            useController = false
                            resizeMode = if (aspectRatio == "Fill") {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            } else {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        }
                    },
                    update = { it.player = exoPlayer },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = videoZoom
                        scaleY = videoZoom
                    }
                )
            } else {
                CircularProgressIndicator(color = PlayerBlue)
            }

            Box(
                Modifier.fillMaxSize()
                    .pointerInput(activeEngine, currentPosition, vlcController, exoPlayer) {
                        var dragMode = 0
                        detectDragGestures(
                            onDragStart = { start ->
                                dragMode = when {
                                    start.x < size.width * 0.38f -> 2
                                    start.x > size.width * 0.62f -> 3
                                    else -> 1
                                }
                            },
                            onDragEnd = { dragMode = 0 },
                            onDragCancel = { dragMode = 0 },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                when (dragMode) {
                                    1 -> seekBy((dragAmount.x * 85f).toLong())
                                    2 -> changeBrightness(dragAmount.y)
                                    3 -> changeVolume(dragAmount.y)
                                }
                            }
                        )
                    }
                    .pointerInput(activeEngine, vlcController, exoPlayer) {
                        var boosted = false
                        detectTapGestures(
                            onPress = {
                                try {
                                    awaitRelease()
                                } finally {
                                    if (boosted) {
                                        applySpeed(1f)
                                        boosted = false
                                    }
                                }
                            },
                            onTap = { controlsVisible = !controlsVisible },
                            onLongPress = {
                                boosted = true
                                applySpeed(2f)
                                controlsVisible = true
                            },
                            onDoubleTap = { offset ->
                                if (offset.x < size.width / 2f) seekBy(-10_000L) else seekBy(10_000L)
                                controlsVisible = true
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoomChange, _ ->
                            videoZoom = (videoZoom * zoomChange).coerceIn(1f, 2.5f)
                            if (activeEngine == PlayerEngine.LIBVLC) vlcController?.setZoom(videoZoom)
                        }
                    }
            )

            if (controlsVisible) {
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Color(0xB807131F)).padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatTime(currentPosition), color = Color.White, fontSize = 10.sp,
                            modifier = Modifier.padding(end = 8.dp))
                        Slider(
                            value = seekDraft.coerceIn(0f, 1f),
                            onValueChange = { seekDraft = it },
                            onValueChangeFinished = {
                                if (duration > 0L) seekTo((seekDraft * duration).toLong())
                            },
                            modifier = Modifier.weight(1f),
                            colors = androidx.compose.material3.SliderDefaults.colors(
                                thumbColor = PlayerBlue,
                                activeTrackColor = PlayerBlue,
                                inactiveTrackColor = Color(0xFF526979)
                            )
                        )
                        Text(formatTime(duration), color = Color.White, fontSize = 10.sp,
                            modifier = Modifier.padding(start = 8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { seekBy(-10_000L) }) {
                            Icon(Icons.Outlined.Replay10, contentDescription = "Back 10 seconds", tint = Color.White)
                        }
                        IconButton(onClick = ::togglePlayback) {
                            Icon(
                                if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        IconButton(onClick = { seekBy(10_000L) }) {
                            Icon(Icons.Outlined.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White)
                        }
                        Box {
                            Text(
                                String.format(Locale.US, "%.2f", speed) + "×",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                    .background(PlayerPanel).padding(horizontal = 10.dp, vertical = 8.dp)
                                    .pointerInput(Unit) { detectTapGestures(onTap = { speedMenu = true }) }
                            )
                            DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                                listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f).forEach { value ->
                                    DropdownMenuItem(
                                        text = { Text(value.toString() + "×") },
                                        onClick = { applySpeed(value); speedMenu = false }
                                    )
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { aspectMenu = true }) {
                                Icon(Icons.Outlined.Tune, contentDescription = "Aspect ratio", tint = Color.White)
                            }
                            DropdownMenu(expanded = aspectMenu, onDismissRequest = { aspectMenu = false }) {
                                listOf("Fit", "Fill", "16:9", "4:3", "Stretch").forEach { value ->
                                    DropdownMenuItem(text = { Text(value) },
                                        onClick = { applyAspect(value); aspectMenu = false })
                                }
                            }
                        }
                        if (activeEngine == PlayerEngine.LIBVLC) {
                            Box {
                                IconButton(onClick = { audioMenu = true }) {
                                    Icon(Icons.Outlined.AudioFile, contentDescription = "Audio track", tint = Color.White)
                                }
                                DropdownMenu(expanded = audioMenu, onDismissRequest = { audioMenu = false }) {
                                    if (audioTracks.isEmpty()) {
                                        DropdownMenuItem(text = { Text("No audio tracks detected yet") }, onClick = { audioMenu = false })
                                    } else audioTracks.forEach { track ->
                                        DropdownMenuItem(text = { Text(track.title) },
                                            onClick = { vlcController?.selectAudioTrack(track.id); audioMenu = false })
                                    }
                                }
                            }
                            Box {
                                IconButton(onClick = { subtitleMenu = true }) {
                                    Icon(Icons.Outlined.Subtitles, contentDescription = "Subtitles", tint = Color.White)
                                }
                                DropdownMenu(expanded = subtitleMenu, onDismissRequest = { subtitleMenu = false }) {
                                    DropdownMenuItem(text = { Text("Subtitles off") },
                                        onClick = { vlcController?.selectSubtitleTrack(-1); subtitleMenu = false })
                                    subtitleTracks.forEach { track ->
                                        DropdownMenuItem(text = { Text(track.title) },
                                            onClick = { vlcController?.selectSubtitleTrack(track.id); subtitleMenu = false })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        fallbackMessage?.let { message ->
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = Color(0xFF123C39)) {
                Text(message, color = Color(0xFFB8F7DD), fontSize = 11.sp, modifier = Modifier.padding(11.dp))
            }
        }

        playbackError?.let { message ->
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = Color(0xFF3A2826)) {
                Text("Playback error: $message", color = Color(0xFFFFC9BB), fontSize = 11.sp,
                    modifier = Modifier.padding(11.dp))
            }
        }

        Row(
            Modifier.fillMaxWidth().background(PlayerPanel, RoundedCornerShape(12.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Double-tap to skip 10s", color = PlayerMuted, fontSize = 10.sp)
            Text("Swipe: seek · brightness · volume", color = PlayerMuted, fontSize = 10.sp)
            Text("Pinch: zoom", color = PlayerMuted, fontSize = 10.sp)
        }
    }
}

private fun formatTime(valueMs: Long): String {
    if (valueMs <= 0L) return "00:00"
    val totalSeconds = valueMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
