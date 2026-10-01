package com.finstream.ui.components

import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.finstream.android.core.playback.AudioLevelingPreference
import com.finstream.shared.model.PlaybackSession
import com.finstream.shared.repository.PlaybackRepository
import com.finstream.ui.R
import com.finstream.ui.player.TrackApplyState
import com.finstream.ui.player.applyJellyfinTracks
import com.finstream.ui.player.audio.LevelingRenderersFactory
import com.finstream.ui.player.audio.LoudnessLevelingAudioProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

private const val TAG = "FinStreamTrailer"
private const val REPORT_START_DELAY_MS = 500L

/** Scope przeżywający dispose — sesja i reportStopped nie mogą być anulowane przez recomposition. */
private val trailerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

class JellyfinTrailerPlayback internal constructor(
    val trailerItemId: String,
    val exoPlayer: ExoPlayer,
    val loadFailed: Boolean,
    val hasRenderedFrame: Boolean = false,
)

private fun logSessionDiagnostics(trailerItemId: String, session: PlaybackSession) {
    val mediaSource = session.mediaSource
    val videoCodec = mediaSource.mediaStreams
        .firstOrNull { it.type.equals("Video", ignoreCase = true) }
        ?.codec
    val path = if (session.stream.isTranscoded) "transcoded" else "direct"
    val urlForLog = session.stream.url.substringBefore("api_key=")
    Log.i(
        TAG,
        "session itemId=$trailerItemId container=${mediaSource.container} " +
            "videoCodec=$videoCodec supportsDirectPlay=${mediaSource.supportsDirectPlay} " +
            "supportsDirectStream=${mediaSource.supportsDirectStream} " +
            "supportsTranscoding=${mediaSource.supportsTranscoding} path=$path " +
            "playMethod=${session.stream.playMethod} url=$urlForLog",
    )
}

private fun reportStoppedAsync(
    playbackRepository: PlaybackRepository,
    trailerItemId: String,
    session: PlaybackSession,
    positionTicks: Long,
) {
    val playSessionId = session.stream.playSessionId ?: return
    trailerScope.launch(Dispatchers.IO) {
        runCatching {
            playbackRepository.reportStopped(
                itemId = trailerItemId,
                mediaSourceId = session.stream.mediaSourceId,
                playSessionId = playSessionId,
                positionTicks = positionTicks,
            )
        }
    }
}

@Composable
fun rememberJellyfinTrailerPlayback(
    trailerItemId: String?,
    muted: Boolean,
    startPositionTicks: Long = 0L,
    maxDurationMs: Long? = null,
    reportPlayback: Boolean = true,
    onPlayingChanged: (Boolean) -> Unit = {},
    onPlaybackEnded: () -> Unit = {},
    onError: () -> Unit = {},
): JellyfinTrailerPlayback? {
    if (trailerItemId.isNullOrBlank()) {
        return null
    }

    val context = LocalContext.current
    val playbackRepository: PlaybackRepository = koinInject()
    val onPlayingChangedState = rememberUpdatedState(onPlayingChanged)
    val onPlaybackEndedState = rememberUpdatedState(onPlaybackEnded)
    val onErrorState = rememberUpdatedState(onError)
    // Content clips: open at 0 and seek client-side after READY. LocalTrailer: open at start ticks.
    val sessionStartTicks = if (reportPlayback) startPositionTicks else 0L
    val seekTargetMs = if (startPositionTicks > 0L) startPositionTicks / 10_000L else 0L
    val deferSeekUntilReady = !reportPlayback && seekTargetMs > 0L

    var playbackSession by remember(trailerItemId, startPositionTicks, reportPlayback) {
        mutableStateOf<PlaybackSession?>(null)
    }
    var loadFailed by remember(trailerItemId, startPositionTicks, reportPlayback) {
        mutableStateOf(false)
    }
    var hasRenderedFrame by remember(trailerItemId, startPositionTicks, reportPlayback) {
        mutableStateOf(false)
    }
    var forceHlsRetry by remember(trailerItemId, startPositionTicks, reportPlayback) {
        mutableStateOf(false)
    }
    var hlsRetryUsed by remember(trailerItemId, startPositionTicks, reportPlayback) {
        mutableStateOf(false)
    }

    val trackSelector = remember(trailerItemId, startPositionTicks, reportPlayback) {
        DefaultTrackSelector(context)
    }
    val trackApplyState = remember(trailerItemId, startPositionTicks, reportPlayback) {
        TrackApplyState()
    }
    val audioLevelingPreference: AudioLevelingPreference = koinInject()
    val audioLeveling by audioLevelingPreference.mode.collectAsState()
    val levelingProcessor = remember(trailerItemId, startPositionTicks, reportPlayback) {
        LoudnessLevelingAudioProcessor(audioLeveling)
    }
    val exoPlayer = remember(trailerItemId, startPositionTicks, reportPlayback) {
        Log.i(TAG, "playerCreated itemId=$trailerItemId startTicks=$startPositionTicks seekMs=$seekTargetMs")
        ExoPlayer.Builder(context, LevelingRenderersFactory(context, levelingProcessor, audioLeveling))
            .setTrackSelector(trackSelector)
            .build()
            .also { it.volume = if (muted) 0f else 1f }
    }

    LaunchedEffect(muted) {
        exoPlayer.volume = if (muted) 0f else 1f
    }

    LaunchedEffect(levelingProcessor, audioLeveling) {
        levelingProcessor.mode = audioLeveling
    }

    val playbackSessionState = rememberUpdatedState(playbackSession)

    fun requestHlsRetryOrFail() {
        if (!hlsRetryUsed) {
            hlsRetryUsed = true
            forceHlsRetry = true
            Log.i(TAG, "hlsRetry itemId=$trailerItemId")
            return
        }
        loadFailed = true
        onErrorState.value()
    }

    DisposableEffect(trailerItemId, startPositionTicks, reportPlayback) {
        onDispose {
            Log.i(TAG, "playerRelease itemId=$trailerItemId")
            if (reportPlayback) {
                playbackSessionState.value?.let { session ->
                    reportStoppedAsync(
                        playbackRepository = playbackRepository,
                        trailerItemId = trailerItemId,
                        session = session,
                        positionTicks = exoPlayer.currentPosition * 10_000L,
                    )
                }
            }
            exoPlayer.release()
        }
    }

    LaunchedEffect(trailerItemId, startPositionTicks, reportPlayback, forceHlsRetry) {
        loadFailed = false
        hasRenderedFrame = false
        if (forceHlsRetry) {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
        runCatching {
            withContext(Dispatchers.IO) {
                playbackRepository.getTrailerPlaybackSession(
                    itemId = trailerItemId,
                    startPositionTicks = sessionStartTicks,
                    forceMkvTranscode = forceHlsRetry,
                )
            }
        }.onSuccess { session ->
            playbackSession = session
            logSessionDiagnostics(trailerItemId, session)
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Log.e(TAG, "Failed to load trailer session itemId=$trailerItemId", error)
            requestHlsRetryOrFail()
        }
    }

    val session = playbackSession
    if (session != null) {
        val sessionState = rememberUpdatedState(session)

        LaunchedEffect(trailerItemId, startPositionTicks, session.stream.url) {
            val activeSession = sessionState.value
            hasRenderedFrame = false

            trackApplyState.reset()
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.setMediaItem(MediaItem.fromUri(activeSession.stream.url))
            exoPlayer.prepare()
            if (seekTargetMs > 0L && !deferSeekUntilReady) {
                exoPlayer.seekTo(seekTargetMs)
            }
            exoPlayer.playWhenReady = true

            if (reportPlayback) {
                delay(REPORT_START_DELAY_MS)
                val playSessionId = activeSession.stream.playSessionId
                if (!playSessionId.isNullOrBlank()) {
                    runCatching {
                        playbackRepository.reportStart(
                            itemId = trailerItemId,
                            mediaSourceId = activeSession.stream.mediaSourceId,
                            playSessionId = playSessionId,
                            positionTicks = startPositionTicks,
                            playMethod = activeSession.stream.playMethod,
                        )
                    }.onSuccess {
                        Log.i(TAG, "reportStart ok itemId=$trailerItemId path=${activeSession.stream.isTranscoded}")
                    }.onFailure { error ->
                        Log.w(TAG, "reportStart failed itemId=$trailerItemId", error)
                    }
                }
            }
        }

        if (maxDurationMs != null && maxDurationMs > 0L) {
            LaunchedEffect(trailerItemId, startPositionTicks, maxDurationMs, session.stream.url) {
                while (!exoPlayer.isPlaying) {
                    delay(100L)
                }
                delay(maxDurationMs)
                if (exoPlayer.isPlaying || exoPlayer.playbackState == Player.STATE_READY) {
                    exoPlayer.stop()
                    onPlaybackEndedState.value()
                }
            }
        }

        DisposableEffect(exoPlayer, session.stream.url, seekTargetMs, deferSeekUntilReady, forceHlsRetry) {
            var pendingContentSeek = deferSeekUntilReady
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        hasRenderedFrame = true
                    }
                    onPlayingChangedState.value(isPlaying)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            val size = exoPlayer.videoSize
                            val posMs = exoPlayer.currentPosition
                            Log.i(
                                TAG,
                                "STATE_READY itemId=$trailerItemId " +
                                    "videoSize=${size.width}x${size.height} " +
                                    "posMs=$posMs seekMs=$seekTargetMs " +
                                    "transcoded=${sessionState.value.stream.isTranscoded}",
                            )
                            if (pendingContentSeek && seekTargetMs > 0L) {
                                pendingContentSeek = false
                                exoPlayer.seekTo(seekTargetMs)
                                Log.i(TAG, "contentSeek itemId=$trailerItemId seekMs=$seekTargetMs")
                            } else if (
                                !deferSeekUntilReady &&
                                seekTargetMs > 0L &&
                                posMs < seekTargetMs - 1_000L
                            ) {
                                exoPlayer.seekTo(seekTargetMs)
                            }
                        }
                        Player.STATE_ENDED -> onPlaybackEndedState.value()
                    }
                }

                override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                    val activeSession = sessionState.value
                    if (!activeSession.stream.isTranscoded) return
                    applyJellyfinTracks(
                        state = trackApplyState,
                        player = exoPlayer,
                        trackSelector = trackSelector,
                        audioTracks = activeSession.audioTracks,
                        subtitleTracks = activeSession.subtitleTracks,
                        selectedAudioIndex = activeSession.selectedAudioIndex,
                        selectedSubtitleIndex = activeSession.selectedSubtitleIndex,
                        subtitlesDisabled = true,
                        hasSidecarSubtitles = false,
                        force = false,
                    )
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    Log.i(TAG, "videoSize itemId=$trailerItemId ${videoSize.width}x${videoSize.height}")
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        hasRenderedFrame = true
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.e(
                        TAG,
                        "playerError itemId=$trailerItemId code=${error.errorCodeName} message=${error.message}",
                        error,
                    )
                    requestHlsRetryOrFail()
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                exoPlayer.removeListener(listener)
            }
        }
    }

    return remember(trailerItemId, startPositionTicks, loadFailed, hasRenderedFrame) {
        JellyfinTrailerPlayback(
            trailerItemId = trailerItemId,
            exoPlayer = exoPlayer,
            loadFailed = loadFailed,
            hasRenderedFrame = hasRenderedFrame,
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun JellyfinTrailerPlayerSurface(
    playback: JellyfinTrailerPlayback,
    modifier: Modifier = Modifier,
    showControls: Boolean = false,
    blockTouchInput: Boolean = false,
    useTextureView: Boolean = false,
) {
    if (playback.loadFailed) {
        return
    }

    val exoPlayer = playback.exoPlayer
    val touchPassthrough = if (blockTouchInput) {
        Modifier.pointerInteropFilter { false }
    } else {
        Modifier
    }
    // Keep poster visible under overlay until the first frame — no black flash.
    val surfaceReady = playback.hasRenderedFrame
    val backdrop = if (surfaceReady) Color.Black else Color.Transparent
    val shutterColor = if (surfaceReady) {
        android.graphics.Color.BLACK
    } else {
        android.graphics.Color.TRANSPARENT
    }

    Box(modifier = modifier.fillMaxSize().background(backdrop)) {
        AndroidView(
            factory = { ctx ->
                val layoutId = if (useTextureView) {
                    R.layout.jellyfin_trailer_player_texture
                } else {
                    R.layout.jellyfin_trailer_player
                }
                (LayoutInflater.from(ctx).inflate(layoutId, null) as PlayerView).apply {
                    player = exoPlayer
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    useController = showControls
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(shutterColor)
                    setKeepContentOnPlayerReset(true)
                    isFocusable = false
                    isFocusableInTouchMode = false
                }
            },
            update = { playerView ->
                if (playerView.player != exoPlayer) {
                    playerView.player = exoPlayer
                }
                playerView.useController = showControls
                playerView.setShutterBackgroundColor(shutterColor)
            },
            modifier = Modifier.fillMaxSize().then(touchPassthrough),
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun JellyfinTrailerPlayer(
    trailerItemId: String,
    modifier: Modifier = Modifier,
    showControls: Boolean = false,
    blockTouchInput: Boolean = false,
    useTextureView: Boolean = false,
    muted: Boolean = false,
    startPositionTicks: Long = 0L,
    maxDurationMs: Long? = null,
    reportPlayback: Boolean = true,
    onPlayingChanged: (Boolean) -> Unit = {},
    onPlaybackEnded: () -> Unit = {},
    onError: () -> Unit = {},
) {
    val playback = rememberJellyfinTrailerPlayback(
        trailerItemId = trailerItemId,
        muted = muted,
        startPositionTicks = startPositionTicks,
        maxDurationMs = maxDurationMs,
        reportPlayback = reportPlayback,
        onPlayingChanged = onPlayingChanged,
        onPlaybackEnded = onPlaybackEnded,
        onError = onError,
    ) ?: return

    if (playback.loadFailed) {
        return
    }

    JellyfinTrailerPlayerSurface(
        playback = playback,
        modifier = modifier,
        showControls = showControls,
        blockTouchInput = blockTouchInput,
        useTextureView = useTextureView,
    )
}
