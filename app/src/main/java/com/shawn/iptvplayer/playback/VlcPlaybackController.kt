package com.shawn.iptvplayer.playback

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

data class VlcTrackOption(val id: Int, val title: String)

class VlcPlaybackController(
    context: Context,
    private val onPlaybackError: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val libVlc: LibVLC
    val mediaPlayer: MediaPlayer
    private var viewsAttached = false
    private var released = false

    init {
        val options = arrayListOf(
            "--network-caching=1800",
            "--live-caching=1800",
            "--file-caching=1200",
            "--drop-late-frames",
            "--skip-frames"
        )
        libVlc = LibVLC(context.applicationContext, options)
        mediaPlayer = MediaPlayer(libVlc)
        mediaPlayer.setEventListener { event ->
            if (event.type == MediaPlayer.Event.EncounteredError) {
                mainHandler.post { onPlaybackError() }
            }
        }
    }

    fun attach(layout: VLCVideoLayout) {
        check(!released) { "VLC player has already been released." }
        if (!viewsAttached) {
            mediaPlayer.attachViews(layout, null, false, false)
            viewsAttached = true
        }
    }

    fun open(url: String) {
        check(!released) { "VLC player has already been released." }
        runCatching {
            mediaPlayer.stop()
            val media = Media(libVlc, Uri.parse(url))
            media.setHWDecoderEnabled(true, false)
            media.addOption(":network-caching=1800")
            media.addOption(":live-caching=1800")
            media.addOption(":http-reconnect")
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
        }.onFailure { mainHandler.post { onPlaybackError() } }
    }

    fun isPlaying(): Boolean = !released && mediaPlayer.isPlaying
    fun currentPosition(): Long = if (released) 0L else mediaPlayer.time.coerceAtLeast(0L)
    fun duration(): Long = if (released) 0L else mediaPlayer.length.coerceAtLeast(0L)

    fun togglePlayback() {
        if (released) return
        if (mediaPlayer.isPlaying) mediaPlayer.pause() else mediaPlayer.play()
    }

    fun seekTo(positionMs: Long) {
        if (!released && mediaPlayer.isSeekable) {
            val end = duration()
            val target = if (end > 0L) positionMs.coerceIn(0L, end) else positionMs.coerceAtLeast(0L)
            mediaPlayer.time = target
        }
    }

    fun seekBy(deltaMs: Long) = seekTo(currentPosition() + deltaMs)

    fun setSpeed(speed: Float) {
        if (!released) mediaPlayer.rate = speed.coerceIn(0.25f, 4.0f)
    }

    fun setAspectRatio(label: String) {
        if (released) return
        mediaPlayer.videoScale = when (label) {
            "Fill" -> MediaPlayer.ScaleType.SURFACE_FILL
            "16:9" -> MediaPlayer.ScaleType.SURFACE_16_9
            "4:3" -> MediaPlayer.ScaleType.SURFACE_4_3
            "Stretch" -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
            else -> MediaPlayer.ScaleType.SURFACE_BEST_FIT
        }
    }

    fun setZoom(scale: Float) {
        if (!released) mediaPlayer.scale = scale.coerceIn(1.0f, 2.5f)
    }

    fun audioTracks(): List<VlcTrackOption> {
        if (released) return emptyList()
        return runCatching { mediaPlayer.audioTracks.orEmpty().map { VlcTrackOption(it.id, it.name) } }
            .getOrDefault(emptyList())
    }

    fun subtitleTracks(): List<VlcTrackOption> {
        if (released) return emptyList()
        return runCatching { mediaPlayer.spuTracks.orEmpty().map { VlcTrackOption(it.id, it.name) } }
            .getOrDefault(emptyList())
    }

    fun selectAudioTrack(id: Int) {
        if (!released) mediaPlayer.setAudioTrack(id)
    }

    fun selectSubtitleTrack(id: Int) {
        if (!released) mediaPlayer.setSpuTrack(id)
    }

    fun release() {
        if (released) return
        released = true
        runCatching { mediaPlayer.setEventListener(null) }
        runCatching { mediaPlayer.stop() }
        if (viewsAttached) runCatching { mediaPlayer.detachViews() }
        runCatching { mediaPlayer.release() }
        runCatching { libVlc.release() }
    }
}
