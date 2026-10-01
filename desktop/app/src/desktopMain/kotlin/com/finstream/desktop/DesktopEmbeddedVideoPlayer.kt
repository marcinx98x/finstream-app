package com.finstream.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import kotlinx.coroutines.isActive
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.CallbackVideoSurface
import uk.co.caprica.vlcj.player.embedded.videosurface.VideoSurfaceAdapters
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat

data class VlcTrack(
    val id: Int,
    val label: String,
)

/** Thread-safe handle to the active VLC media player (Swing thread for mutations). */
class VlcPlaybackController {
    @Volatile
    private var mediaPlayer: MediaPlayer? = null
    private val startMs = AtomicLong(0L)
    private val startApplied = AtomicBoolean(false)
    private var onTracksChanged: ((List<VlcTrack>, List<VlcTrack>, Int?, Int?) -> Unit)? = null

    fun attach(
        player: MediaPlayer,
        startPositionMs: Long,
        onTracksChanged: (List<VlcTrack>, List<VlcTrack>, Int?, Int?) -> Unit,
    ) {
        mediaPlayer = player
        startMs.set(startPositionMs.coerceAtLeast(0L))
        startApplied.set(false)
        this.onTracksChanged = onTracksChanged
    }

    fun detach(player: MediaPlayer) {
        if (mediaPlayer === player) {
            mediaPlayer = null
            onTracksChanged = null
        }
    }

    fun play() {
        SwingUtilities.invokeLater {
            runCatching { mediaPlayer?.controls()?.play() }
        }
    }

    fun pause() {
        SwingUtilities.invokeLater {
            runCatching { mediaPlayer?.controls()?.setPause(true) }
        }
    }

    fun togglePlayPause() {
        SwingUtilities.invokeLater {
            runCatching {
                val player = mediaPlayer ?: return@runCatching
                if (player.status().isPlaying) {
                    player.controls().setPause(true)
                } else {
                    player.controls().play()
                }
            }
        }
    }

    fun seekTo(ms: Long) {
        SwingUtilities.invokeLater {
            runCatching {
                mediaPlayer?.controls()?.setTime(ms.coerceAtLeast(0L))
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        SwingUtilities.invokeLater {
            runCatching {
                val player = mediaPlayer ?: return@runCatching
                val current = player.status().time().coerceAtLeast(0L)
                val length = player.status().length().coerceAtLeast(0L)
                val target = (current + deltaMs).coerceIn(0L, if (length > 0) length else Long.MAX_VALUE)
                player.controls().setTime(target)
            }
        }
    }

    fun restart() {
        SwingUtilities.invokeLater {
            runCatching {
                val player = mediaPlayer ?: return@runCatching
                player.controls().setTime(0L)
                player.controls().play()
            }
        }
    }

    fun setAudioTrack(id: Int) {
        SwingUtilities.invokeLater {
            runCatching {
                mediaPlayer?.audio()?.setTrack(id)
                publishTracks()
            }
        }
    }

    fun setSubtitleTrack(id: Int?) {
        SwingUtilities.invokeLater {
            runCatching {
                mediaPlayer?.subpictures()?.setTrack(id ?: -1)
                publishTracks()
            }
        }
    }

    fun applyStartPositionIfNeeded() {
        if (!startApplied.compareAndSet(false, true)) return
        val ms = startMs.get()
        if (ms <= 0L) {
            publishTracks()
            return
        }
        SwingUtilities.invokeLater {
            runCatching {
                mediaPlayer?.controls()?.setTime(ms)
                publishTracks()
            }
        }
    }

    fun refreshTracks() {
        SwingUtilities.invokeLater { publishTracks() }
    }

    private fun publishTracks() {
        val player = mediaPlayer ?: return
        val callback = onTracksChanged ?: return
        runCatching {
            val audio = player.audio().trackDescriptions()
                .orEmpty()
                .filter { it.id() >= 0 }
                .map { VlcTrack(it.id(), it.description().orEmpty().ifBlank { "Audio ${it.id()}" }) }
            val subs = player.subpictures().trackDescriptions()
                .orEmpty()
                .filter { it.id() >= 0 }
                .map { VlcTrack(it.id(), it.description().orEmpty().ifBlank { "Sub ${it.id()}" }) }
            val selectedAudio = player.audio().track().takeIf { it >= 0 }
            val selectedSub = player.subpictures().track().takeIf { it >= 0 }
            callback(audio, subs, selectedAudio, selectedSub)
        }
    }
}

@Composable
fun DesktopEmbeddedVideoPlayer(
    streamUrl: String,
    controller: VlcPlaybackController,
    modifier: Modifier = Modifier,
    startPositionMs: Long = 0L,
    onPositionMsChanged: (Long) -> Unit = {},
    onDurationMsChanged: (Long) -> Unit = {},
    onPlayingChanged: (Boolean) -> Unit = {},
    onEnded: () -> Unit = {},
    onTracksChanged: (List<VlcTrack>, List<VlcTrack>, Int?, Int?) -> Unit = { _, _, _, _ -> },
    onPlaybackError: () -> Unit = {},
) {
    val vlcAvailable = remember {
        NativeDiscovery().discover()
    }

    if (!vlcAvailable) {
        LaunchedEffect(streamUrl) {
            onPlaybackError()
        }
        return
    }

    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    val pendingFrame = remember { AtomicReference<ImageBitmap?>(null) }
    val holder = remember { VlcDirectPlayerHolder() }

    LaunchedEffect(streamUrl) {
        while (isActive) {
            withFrameMillis {
                pendingFrame.getAndSet(null)?.let { frame = it }
            }
        }
    }

    DisposableEffect(streamUrl, controller) {
        holder.play(
            url = streamUrl,
            controller = controller,
            startPositionMs = startPositionMs,
            pendingFrame = pendingFrame,
            onPositionMsChanged = onPositionMsChanged,
            onDurationMsChanged = onDurationMsChanged,
            onPlayingChanged = onPlayingChanged,
            onEnded = onEnded,
            onTracksChanged = onTracksChanged,
            onPlaybackError = onPlaybackError,
        )
        onDispose {
            holder.release(controller)
            pendingFrame.set(null)
            frame = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        frame?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Direct VLC rendering: [CallbackVideoSurface] + raw RV32 [ByteBuffer] → Skia [Bitmap] → Compose.
 * Pattern from ComposeVideoPlayer — no Swing surface / CallbackMediaPlayerComponent.
 */
private class VlcDirectPlayerHolder {
    private var factory: MediaPlayerFactory? = null
    private var mediaPlayer: EmbeddedMediaPlayer? = null

    fun play(
        url: String,
        controller: VlcPlaybackController,
        startPositionMs: Long,
        pendingFrame: AtomicReference<ImageBitmap?>,
        onPositionMsChanged: (Long) -> Unit,
        onDurationMsChanged: (Long) -> Unit,
        onPlayingChanged: (Boolean) -> Unit,
        onEnded: () -> Unit,
        onTracksChanged: (List<VlcTrack>, List<VlcTrack>, Int?, Int?) -> Unit,
        onPlaybackError: () -> Unit,
    ) {
        SwingUtilities.invokeLater {
            runCatching {
                releaseInternal(controller)

                val pixelBuffer = AtomicReference<ByteArray?>(null)
                val imageInfo = AtomicReference<ImageInfo?>(null)

                val bufferFormatCallback = object : BufferFormatCallback {
                    override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
                        imageInfo.set(ImageInfo.makeN32(sourceWidth, sourceHeight, ColorAlphaType.OPAQUE))
                        return RV32BufferFormat(sourceWidth, sourceHeight)
                    }

                    override fun allocatedBuffers(buffers: Array<ByteBuffer>) {
                        pixelBuffer.set(ByteArray(buffers[0].capacity()))
                    }
                }

                val renderCallback = object : RenderCallback {
                    override fun display(
                        mediaPlayer: MediaPlayer,
                        nativeBuffers: Array<ByteBuffer>,
                        bufferFormat: BufferFormat,
                    ) {
                        val bytes = pixelBuffer.get() ?: return
                        val info = imageInfo.get() ?: return
                        val native = nativeBuffers[0]
                        native.get(bytes)
                        native.rewind()
                        val bmp = Bitmap()
                        bmp.allocPixels(info)
                        bmp.installPixels(bytes)
                        pendingFrame.set(bmp.asComposeImageBitmap())
                    }
                }

                val mediaFactory = MediaPlayerFactory()
                val player = mediaFactory.mediaPlayers().newEmbeddedMediaPlayer()
                val surface = CallbackVideoSurface(
                    bufferFormatCallback,
                    renderCallback,
                    true,
                    VideoSurfaceAdapters.getVideoSurfaceAdapter(),
                )
                player.videoSurface().set(surface)

                factory = mediaFactory
                mediaPlayer = player
                controller.attach(player, startPositionMs, onTracksChanged)

                player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
                    override fun playing(mediaPlayer: MediaPlayer) {
                        onPlayingChanged(true)
                        controller.applyStartPositionIfNeeded()
                    }

                    override fun paused(mediaPlayer: MediaPlayer) {
                        onPlayingChanged(false)
                    }

                    override fun stopped(mediaPlayer: MediaPlayer) {
                        onPlayingChanged(false)
                    }

                    override fun finished(mediaPlayer: MediaPlayer) {
                        onPlayingChanged(false)
                        onEnded()
                    }

                    override fun error(mediaPlayer: MediaPlayer) {
                        onPlaybackError()
                    }

                    override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                        onPositionMsChanged(newTime)
                    }

                    override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                        onDurationMsChanged(newLength)
                    }

                    override fun mediaPlayerReady(mediaPlayer: MediaPlayer) {
                        controller.refreshTracks()
                    }
                })

                player.media().play(url)
            }.onFailure {
                onPlaybackError()
            }
        }
    }

    fun release(controller: VlcPlaybackController) {
        SwingUtilities.invokeLater {
            releaseInternal(controller)
        }
    }

    private fun releaseInternal(controller: VlcPlaybackController) {
        runCatching {
            mediaPlayer?.let { controller.detach(it) }
            mediaPlayer?.release()
            factory?.release()
        }
        mediaPlayer = null
        factory = null
    }
}
