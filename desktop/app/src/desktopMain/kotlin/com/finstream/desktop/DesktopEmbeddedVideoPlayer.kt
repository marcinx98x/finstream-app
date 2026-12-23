package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import com.sun.jna.NativeLibrary
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionListener
import java.awt.event.MouseWheelEvent
import java.awt.event.MouseWheelListener
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import uk.co.caprica.vlcj.binding.lib.LibC
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.factory.discovery.strategy.NativeDiscoveryStrategy
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.component.EmbeddedMediaPlayerComponent
import uk.co.caprica.vlcj.player.component.InputEvents
import uk.co.caprica.vlcj.player.component.MediaPlayerSpecs

data class VlcTrack(
    val id: Int,
    val label: String,
)

/** Thread-safe handle to the active VLC media player (Swing thread for mutations). */
class VlcPlaybackController {
    @Volatile
    private var mediaPlayer: MediaPlayer? = null
    private var sourceVideoWidth = 0
    private var sourceVideoHeight = 0
    private val startMs = AtomicLong(0L)
    private val startApplied = AtomicBoolean(false)
    private var onTracksChanged: ((List<VlcTrack>, List<VlcTrack>, Int?, Int?) -> Unit)? = null
    @Volatile
    private var desiredVolume = 100
    @Volatile
    private var desiredMuted = false
    private val audioApplied = AtomicBoolean(false)
    private val audioRetryRunning = AtomicBoolean(false)

    fun attach(
        player: MediaPlayer,
        startPositionMs: Long,
        onTracksChanged: (List<VlcTrack>, List<VlcTrack>, Int?, Int?) -> Unit,
    ) {
        if (mediaPlayer !== player) {
            sourceVideoWidth = 0
            sourceVideoHeight = 0
        }
        mediaPlayer = player
        startMs.set(startPositionMs.coerceAtLeast(0L))
        startApplied.set(false)
        this.onTracksChanged = onTracksChanged
        applyAudio()
    }

    fun detach(player: MediaPlayer) {
        if (mediaPlayer === player) {
            mediaPlayer = null
            onTracksChanged = null
            sourceVideoWidth = 0
            sourceVideoHeight = 0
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

    fun setVolume(percent: Int) {
        val next = percent.coerceIn(0, 100)
        if (next > 0) desiredVolume = next
        desiredMuted = next == 0
        applyAudio()
    }

    fun setMute(muted: Boolean) {
        desiredMuted = muted
        if (!muted && desiredVolume <= 0) desiredVolume = 100
        applyAudio()
    }

    fun applyAudio() {
        audioApplied.set(false)
        SwingUtilities.invokeLater { applyLatestAudio() }
        scheduleAudioRetry()
    }

    fun syncAudio() {
        if (audioApplied.get()) return
        applyAudio()
    }

    private fun applyLatestAudio() {
        val muted = desiredMuted
        val volume = desiredVolume
        val applied = runCatching {
            val audio = mediaPlayer?.audio() ?: return@runCatching false
            val target = if (muted) 0 else volume.coerceIn(1, 100)
            audio.setMute(muted)
            audio.setVolume(target) && audio.volume() == target
        }.getOrDefault(false)
        if (applied && muted == desiredMuted && volume == desiredVolume) {
            audioApplied.set(true)
        } else if (!applied) {
            scheduleAudioRetry()
        }
    }

    private fun scheduleAudioRetry() {
        if (!audioRetryRunning.compareAndSet(false, true)) return
        Thread({
            try {
                repeat(40) {
                    if (audioApplied.get() || mediaPlayer == null) return@Thread
                    Thread.sleep(100)
                    runCatching { SwingUtilities.invokeAndWait { applyLatestAudio() } }
                }
            } finally {
                audioRetryRunning.set(false)
                if (!audioApplied.get() && mediaPlayer != null) {
                    scheduleAudioRetry()
                }
            }
        }, "finstream-vlc-audio").apply { isDaemon = true }.start()
    }

    /**
     * Crop the decoded frame so it covers [surfaceWidth] x [surfaceHeight],
     * matching RESIZE_MODE_ZOOM used by the TV hero trailer.
     * Returns false while the video size is still unknown.
     */
    fun fillSurface(surfaceWidth: Int, surfaceHeight: Int): Boolean {
        val player = mediaPlayer ?: return false
        val video = runCatching { player.video().videoDimension() }.getOrNull() ?: return false
        if (video.width <= 0 || video.height <= 0) return false
        sourceVideoWidth = video.width
        sourceVideoHeight = video.height
        if (surfaceWidth <= 0 || surfaceHeight <= 0) return false
        val surfaceAspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        val videoAspect = video.width.toFloat() / video.height.toFloat()
        val geometry = if (kotlin.math.abs(surfaceAspect - videoAspect) > 0.01f) {
            "$surfaceWidth:$surfaceHeight"
        } else {
            null
        }
        SwingUtilities.invokeLater {
            runCatching {
                mediaPlayer?.video()?.setCropGeometry(geometry)
            }
        }
        return true
    }

    fun stop() {
        runOnSwing {
            runCatching {
                mediaPlayer?.audio()?.setMute(true)
                mediaPlayer?.controls()?.stop()
            }
        }
    }

    fun release(component: EmbeddedMediaPlayerComponent) {
        runOnSwing {
            runCatching { component.mediaPlayer().audio()?.setMute(true) }
            runCatching { component.mediaPlayer().controls()?.stop() }
            runCatching { component.release() }
        }
        detach(component.mediaPlayer())
    }

    private fun runOnSwing(block: () -> Unit) {
        if (SwingUtilities.isEventDispatchThread()) {
            block()
        } else {
            SwingUtilities.invokeAndWait(block)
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

enum class DesktopPlaybackFailure {
    VlcMissing,
    VlcStart,
    StreamOpen,
}

/**
 * Windows-reliable path: VLC renders into a heavyweight AWT Canvas via
 * [EmbeddedMediaPlayerComponent] hosted in Compose [SwingPanel].
 * Callback/Skia frame copies stayed black with audio only on this stack.
 */
@Composable
fun DesktopEmbeddedVideoPlayer(
    streamUrl: String,
    authorizationHeader: String?,
    controller: VlcPlaybackController,
    modifier: Modifier = Modifier,
    startPositionMs: Long = 0L,
    onPositionMsChanged: (Long) -> Unit = {},
    onDurationMsChanged: (Long) -> Unit = {},
    onPlayingChanged: (Boolean) -> Unit = {},
    onEnded: () -> Unit = {},
    onTracksChanged: (List<VlcTrack>, List<VlcTrack>, Int?, Int?) -> Unit = { _, _, _, _ -> },
    onPlaybackError: (DesktopPlaybackFailure, String?) -> Unit = { _, _ -> },
    /** Fired on AWT mouse move/enter over the heavyweight video surface (Compose Popup is click-through). */
    onMouseActivity: () -> Unit = {},
    /** Fired on AWT click over the video surface when the transparent overlay does not receive it. */
    onVideoClick: (clickCount: Int) -> Unit = {},
    onMouseExit: () -> Unit = {},
    onMouseWheel: ((Float) -> Unit)? = null,
    onMousePress: ((MouseEvent) -> Unit)? = null,
    onMouseDragScreen: ((MouseEvent) -> Unit)? = null,
    onMouseRelease: ((MouseEvent) -> Unit)? = null,
    surfaceEpoch: Int = 0,
) {
    val vlcAvailable = remember { discoverPlaybackVlc() }
    val onMouseActivityState = rememberUpdatedState(onMouseActivity)
    val onVideoClickState = rememberUpdatedState(onVideoClick)
    val onMouseExitState = rememberUpdatedState(onMouseExit)
    val onMouseWheelState = rememberUpdatedState(onMouseWheel)
    val onMousePressState = rememberUpdatedState(onMousePress)
    val onMouseDragScreenState = rememberUpdatedState(onMouseDragScreen)
    val onMouseReleaseState = rememberUpdatedState(onMouseRelease)
    if (!vlcAvailable) {
        LaunchedEffect(streamUrl) {
            onPlaybackError(DesktopPlaybackFailure.VlcMissing, null)
        }
        Box(modifier.fillMaxSize().background(Color.Black))
        return
    }

    val streamProxyRef = remember { AtomicReference<DesktopStreamProxy?>(null) }
    val componentRef = remember { AtomicReference<EmbeddedMediaPlayerComponent?>(null) }
    val playedKeyRef = remember { AtomicReference<String?>(null) }
    val listenerAttached = remember { AtomicBoolean(false) }
    val mouseListenerAttached = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        onDispose {
            controller.stop()
            componentRef.getAndSet(null)?.let { component ->
                controller.release(component)
            }
            runCatching { streamProxyRef.getAndSet(null)?.close() }
        }
    }

    SwingPanel(
        background = Color.Black,
        modifier = modifier.fillMaxSize(),
        factory = {
            prepareBundledVlcEnvironment()
            // DISABLE_NATIVE: Java receives mouse events on the Canvas (needed for control peek).
            MediaPlayerSpecs.embeddedMediaPlayerSpec()
                .withFactory(MediaPlayerFactory(*vlcFactoryArgs()))
                .withInputEvents(InputEvents.DISABLE_NATIVE)
                .embeddedMediaPlayer()
                .also { componentRef.set(it) }
        },
        update = { component ->
            val player = component.mediaPlayer()
            if (!listenerAttached.getAndSet(true)) {
                player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
                    override fun playing(mediaPlayer: MediaPlayer) {
                        onPlayingChanged(true)
                        controller.applyStartPositionIfNeeded()
                        controller.applyAudio()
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
                        onPlaybackError(DesktopPlaybackFailure.StreamOpen, null)
                    }

                    override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                        onPositionMsChanged(newTime)
                        controller.syncAudio()
                    }

                    override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                        onDurationMsChanged(newLength)
                    }

                    override fun mediaPlayerReady(mediaPlayer: MediaPlayer) {
                        controller.refreshTracks()
                    }
                })
            }

            if (!mouseListenerAttached.getAndSet(true)) {
                val mouseBridge = object : MouseAdapter(), MouseMotionListener {
                    override fun mouseMoved(e: MouseEvent) {
                        onMouseActivityState.value()
                    }

                    override fun mousePressed(e: MouseEvent) {
                        onMousePressState.value?.invoke(e)
                    }

                    override fun mouseDragged(e: MouseEvent) {
                        onMouseActivityState.value()
                        onMouseDragScreenState.value?.invoke(e)
                    }

                    override fun mouseReleased(e: MouseEvent) {
                        onMouseReleaseState.value?.invoke(e)
                    }

                    override fun mouseEntered(e: MouseEvent) {
                        onMouseActivityState.value()
                    }

                    override fun mouseExited(e: MouseEvent) {
                        onMouseExitState.value()
                    }

                    override fun mouseClicked(e: MouseEvent) {
                        onVideoClickState.value(e.clickCount)
                        e.consume()
                    }
                }
                val surface = component.videoSurfaceComponent()
                surface.addMouseListener(mouseBridge)
                surface.addMouseMotionListener(mouseBridge)
                component.addMouseListener(mouseBridge)
                component.addMouseMotionListener(mouseBridge)
                if (onMouseWheelState.value != null) {
                    val wheelBridge = MouseWheelListener { event: MouseWheelEvent ->
                        val unit = if (event.scrollType == MouseWheelEvent.WHEEL_BLOCK_SCROLL) 320f else 64f
                        val deltaPx = event.preciseWheelRotation.toFloat() * unit
                        if (deltaPx != 0f) {
                            onMouseWheelState.value?.invoke(deltaPx)
                            event.consume()
                        }
                    }
                    surface.addMouseWheelListener(wheelBridge)
                    component.addMouseWheelListener(wheelBridge)
                }
            }

            controller.attach(player, startPositionMs, onTracksChanged)
            if (surfaceEpoch > 0) {
                component.videoSurfaceComponent().revalidate()
                component.videoSurfaceComponent().repaint()
                component.repaint()
            }

            val playKey = "$streamUrl|${authorizationHeader.orEmpty()}|$startPositionMs"
            if (playedKeyRef.get() == playKey) return@SwingPanel

            runCatching {
                streamProxyRef.getAndSet(null)?.close()
                val playbackUrl = if (authorizationHeader.isNullOrBlank()) {
                    streamUrl
                } else {
                    DesktopStreamProxy(streamUrl, authorizationHeader).also { proxy ->
                        streamProxyRef.set(proxy)
                    }.start()
                }
                playedKeyRef.set(playKey)
                player.media().play(playbackUrl)
            }.onFailure { throwable ->
                playedKeyRef.set(null)
                onPlaybackError(
                    DesktopPlaybackFailure.VlcStart,
                    throwable.message ?: throwable::class.simpleName,
                )
            }
        },
    )
}

private fun discoverPlaybackVlc(): Boolean {
    val bundled = bundledVlcDirectory()
    if (bundled != null && NativeDiscovery(BundledVlcDiscovery(bundled)).discover()) {
        return true
    }
    return NativeDiscovery().discover()
}

private fun bundledVlcDirectory(): File? {
    val resources = System.getProperty("compose.application.resources.dir") ?: return null
    val dir = File(resources, "vlc")
    return dir.takeIf { File(it, "libvlc.dll").isFile && File(it, "plugins").isDirectory }
}

private fun prepareBundledVlcEnvironment() {
    val vlcRoot = bundledVlcDirectory() ?: return
    val plugins = File(vlcRoot, "plugins")
    if (plugins.isDirectory) {
        LibC.INSTANCE._putenv("VLC_PLUGIN_PATH=${plugins.absolutePath}")
    }
    val currentPath = System.getenv("PATH").orEmpty()
    if (!currentPath.split(File.pathSeparator).any { it.equals(vlcRoot.absolutePath, ignoreCase = true) }) {
        LibC.INSTANCE._putenv("PATH=${vlcRoot.absolutePath}${File.pathSeparator}$currentPath")
    }
}

private fun vlcFactoryArgs(): Array<String> = arrayOf(
    "--intf=dummy",
    "--no-video-title-show",
    "--no-osd",
    "--quiet",
)

private class BundledVlcDiscovery(
    private val directory: File,
) : NativeDiscoveryStrategy {
    override fun supported(): Boolean = true

    override fun discover(): String = directory.absolutePath

    override fun onFound(path: String): Boolean {
        NativeLibrary.addSearchPath("libvlccore", path)
        return true
    }

    override fun onSetPluginPath(path: String): Boolean {
        val plugins = File(path, "plugins")
        if (!plugins.isDirectory) return false
        return LibC.INSTANCE._putenv("VLC_PLUGIN_PATH=${plugins.absolutePath}") == 0
    }
}
