package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.components.FinStreamNextEpisodeOverlay
import com.finstream.designsystem.components.FinStreamPlayerLoading
import com.finstream.designsystem.components.FinStreamPlayerOverlay
import com.finstream.designsystem.components.FinStreamSkipSegmentsOverlay
import com.finstream.designsystem.components.PlayerTracksPickerMode
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.MediaSegment
import com.finstream.shared.playback.SkipPillVisibility
import com.finstream.shared.playback.resolveOutroWindow
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.PlaybackRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.getKoin

private const val CONTROLS_AUTO_HIDE_MS = 3_500L
private const val SEEK_STEP_MS = 10_000L
private const val NEXT_EPISODE_COUNTDOWN_SEC = 15
private const val NEXT_EPISODE_TRIGGER_REMAINING_MS = 40_000L

@Composable
fun DesktopPlayerScreen(
    itemId: String,
    startTicks: Long,
    onBack: () -> Unit,
    onPlayItem: (String, Long) -> Unit = { _, _ -> },
) {
    val playbackRepository = remember { getKoin().get<PlaybackRepository>() }
    val libraryRepository = remember { getKoin().get<LibraryRepository>() }
    val scope = rememberCoroutineScope()
    val vlcController = remember { VlcPlaybackController() }

    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var streamUrl by remember { mutableStateOf<String?>(null) }
    var item by remember { mutableStateOf<MediaItem?>(null) }
    var titleLine by remember { mutableStateOf("") }
    var subtitleLine by remember { mutableStateOf("") }
    var showControls by remember { mutableStateOf(true) }
    var positionMs by remember { mutableStateOf(startTicks / 10_000L) }
    var durationMs by remember { mutableStateOf(0L) }
    var mediaSourceId by remember { mutableStateOf<String?>(null) }
    var playSessionId by remember { mutableStateOf<String?>(null) }
    var isPaused by remember { mutableStateOf(false) }
    var useExternalPlayer by remember { mutableStateOf(false) }

    var audioTracks by remember { mutableStateOf<List<VlcTrack>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<VlcTrack>>(emptyList()) }
    var selectedAudioId by remember { mutableStateOf<Int?>(null) }
    var selectedSubtitleId by remember { mutableStateOf<Int?>(null) }
    var tracksPickerMode by remember { mutableStateOf(PlayerTracksPickerMode.None) }

    var segments by remember { mutableStateOf<List<MediaSegment>>(emptyList()) }
    var nextEpisode by remember { mutableStateOf<MediaItem?>(null) }
    var showNextEpisodeOverlay by remember { mutableStateOf(false) }
    var nextEpisodeCountdown by remember { mutableStateOf<Int?>(null) }
    var introAutoHidden by remember { mutableStateOf(false) }
    var recapAutoHidden by remember { mutableStateOf(false) }
    var outroAutoHidden by remember { mutableStateOf(false) }
    var wasInIntro by remember { mutableStateOf(false) }
    var wasInRecap by remember { mutableStateOf(false) }
    var wasInOutro by remember { mutableStateOf(false) }
    var controlsEpoch by remember { mutableStateOf(0) }

    fun peekControls() {
        showControls = true
        controlsEpoch += 1
    }

    LaunchedEffect(itemId, startTicks) {
        isLoading = true
        error = null
        useExternalPlayer = false
        showNextEpisodeOverlay = false
        nextEpisodeCountdown = null
        tracksPickerMode = PlayerTracksPickerMode.None
        audioTracks = emptyList()
        subtitleTracks = emptyList()
        segments = emptyList()
        nextEpisode = null
        introAutoHidden = false
        recapAutoHidden = false
        outroAutoHidden = false
        wasInIntro = false
        wasInRecap = false
        wasInOutro = false
        runCatching {
            val mediaItem = libraryRepository.getItem(itemId)
            val session = playbackRepository.getPlaybackSession(itemId, startTicks)
            item = mediaItem
            streamUrl = session.stream.url
            mediaSourceId = session.stream.mediaSourceId
            playSessionId = session.stream.playSessionId
            durationMs = mediaItem.runTimeTicks?.div(10_000L) ?: 0L
            positionMs = startTicks / 10_000L
            titleLine = when (mediaItem.type) {
                JellyfinItemType.Episode -> mediaItem.seriesName ?: mediaItem.name
                else -> mediaItem.name
            }
            subtitleLine = when (mediaItem.type) {
                JellyfinItemType.Episode -> mediaItem.name
                else -> ""
            }
            segments = runCatching { playbackRepository.getMediaSegments(itemId) }
                .getOrDefault(emptyList())
            val seriesId = mediaItem.seriesId
            nextEpisode = if (
                mediaItem.type == JellyfinItemType.Episode && !seriesId.isNullOrBlank()
            ) {
                runCatching { playbackRepository.getNextEpisode(seriesId, itemId) }.getOrNull()
            } else {
                null
            }
            playbackRepository.reportStart(
                itemId = itemId,
                mediaSourceId = session.stream.mediaSourceId,
                playSessionId = session.stream.playSessionId,
                positionTicks = startTicks,
                playMethod = session.stream.playMethod,
            )
        }.onSuccess {
            isLoading = false
            peekControls()
        }.onFailure {
            error = it.message
            isLoading = false
        }
    }

    DisposableEffect(itemId) {
        onDispose {
            val sourceId = mediaSourceId ?: return@onDispose
            scope.launch {
                playbackRepository.reportStopped(
                    itemId = itemId,
                    mediaSourceId = sourceId,
                    playSessionId = playSessionId,
                    positionTicks = positionMs * 10_000L,
                )
            }
        }
    }

    LaunchedEffect(showControls, controlsEpoch, isPaused, tracksPickerMode) {
        if (!showControls || isPaused || tracksPickerMode != PlayerTracksPickerMode.None) return@LaunchedEffect
        delay(CONTROLS_AUTO_HIDE_MS)
        showControls = false
    }

    val positionTicks = positionMs * 10_000L
    val durationTicks = durationMs * 10_000L
    val inIntro = segments.any {
        it.type.equals("Intro", true) && positionTicks in it.startTicks until it.endTicks
    }
    val inRecap = segments.any {
        it.type.equals("Recap", true) && positionTicks in it.startTicks until it.endTicks
    }
    val outroWindow = remember(segments, durationTicks) {
        resolveOutroWindow(segments, durationTicks)
    }
    val inOutro = outroWindow != null &&
        positionTicks in outroWindow.startTicks until outroWindow.endTicks

    LaunchedEffect(inIntro) {
        if (inIntro && !wasInIntro) introAutoHidden = false
        if (!inIntro) introAutoHidden = false
        wasInIntro = inIntro
        if (inIntro) {
            delay(SkipPillVisibility.VISIBLE_MS)
            if (inIntro) introAutoHidden = true
        }
    }
    LaunchedEffect(inRecap) {
        if (inRecap && !wasInRecap) recapAutoHidden = false
        if (!inRecap) recapAutoHidden = false
        wasInRecap = inRecap
        if (inRecap) {
            delay(SkipPillVisibility.VISIBLE_MS)
            if (inRecap) recapAutoHidden = true
        }
    }
    LaunchedEffect(inOutro) {
        if (inOutro && !wasInOutro) outroAutoHidden = false
        if (!inOutro) outroAutoHidden = false
        wasInOutro = inOutro
        if (inOutro) {
            delay(SkipPillVisibility.VISIBLE_MS)
            if (inOutro) outroAutoHidden = true
        }
    }

    val showSkipIntro = SkipPillVisibility.shouldShow(inIntro, introAutoHidden, showControls)
    val showSkipRecap = SkipPillVisibility.shouldShow(inRecap, recapAutoHidden, showControls)
    val showSkipOutro = SkipPillVisibility.shouldShow(inOutro, outroAutoHidden, showControls) &&
        !showNextEpisodeOverlay

    // Trigger next-episode overlay near end for series episodes.
    LaunchedEffect(positionMs, durationMs, nextEpisode, showNextEpisodeOverlay) {
        val next = nextEpisode ?: return@LaunchedEffect
        if (showNextEpisodeOverlay || durationMs <= 0L) return@LaunchedEffect
        val remaining = durationMs - positionMs
        if (remaining in 1 until NEXT_EPISODE_TRIGGER_REMAINING_MS || remaining <= 0L) {
            showNextEpisodeOverlay = true
            nextEpisodeCountdown = NEXT_EPISODE_COUNTDOWN_SEC
        }
    }

    LaunchedEffect(showNextEpisodeOverlay, nextEpisode?.id) {
        if (!showNextEpisodeOverlay) return@LaunchedEffect
        val next = nextEpisode ?: return@LaunchedEffect
        var remaining = NEXT_EPISODE_COUNTDOWN_SEC
        nextEpisodeCountdown = remaining
        while (remaining > 0 && showNextEpisodeOverlay) {
            delay(1_000)
            remaining -= 1
            nextEpisodeCountdown = remaining
        }
        if (showNextEpisodeOverlay) {
            onPlayItem(next.id, 0L)
        }
    }

    fun skipToSegmentEnd(type: String) {
        val segment = segments.firstOrNull {
            it.type.equals(type, true) && positionTicks in it.startTicks until it.endTicks
        } ?: return
        val targetMs = segment.endTicks / 10_000L
        vlcController.seekTo(targetMs)
        positionMs = targetMs
        peekControls()
    }

    fun skipOutro() {
        val window = outroWindow ?: return
        val targetMs = window.endTicks / 10_000L
        if (durationMs > 0 && targetMs >= durationMs - 1_500L) {
            nextEpisode?.let {
                showNextEpisodeOverlay = false
                onPlayItem(it.id, 0L)
                return
            }
        }
        vlcController.seekTo(targetMs.coerceAtMost((durationMs - 500L).coerceAtLeast(0L)))
        positionMs = targetMs
        peekControls()
    }

    fun playNextNow() {
        val next = nextEpisode ?: return
        showNextEpisodeOverlay = false
        nextEpisodeCountdown = null
        onPlayItem(next.id, 0L)
    }

    val progress = if (durationMs > 0) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val posterUrl = item?.let { libraryRepository.backdropUrl(it) ?: libraryRepository.posterUrl(it) }
    val url = streamUrl
    val startMs = startTicks / 10_000L
    val audioLabel = audioTracks.firstOrNull { it.id == selectedAudioId }?.label
        ?: audioTracks.firstOrNull()?.label
        ?: ""
    val subtitleLabel = if (selectedSubtitleId == null) {
        S(Strings.StringKey.SUBTITLES_OFF)
    } else {
        subtitleTracks.firstOrNull { it.id == selectedSubtitleId }?.label
            ?: S(Strings.StringKey.SUBTITLES_OFF)
    }
    val nextImageUrl = nextEpisode?.let {
        libraryRepository.thumbUrl(it)
            ?: libraryRepository.backdropUrl(it, height = 240)
            ?: libraryRepository.posterUrl(it)
    }
    val nextSubtitle = nextEpisode?.let { ep ->
        buildString {
            val season = ep.parentIndexNumber
            val episode = ep.indexNumber
            if (season != null && episode != null) {
                append(S(Strings.StringKey.SEASON_EPISODE).format(season, episode))
                append(" · ")
            }
            append(ep.name)
        }
    }.orEmpty()

    fun handleKey(key: Key): Boolean {
        when (key) {
            Key.Escape -> {
                if (tracksPickerMode != PlayerTracksPickerMode.None) {
                    tracksPickerMode = PlayerTracksPickerMode.None
                    peekControls()
                } else if (showNextEpisodeOverlay) {
                    showNextEpisodeOverlay = false
                    nextEpisodeCountdown = null
                } else {
                    onBack()
                }
                return true
            }
            Key.Spacebar, Key.DirectionCenter -> {
                vlcController.togglePlayPause()
                peekControls()
                return true
            }
            Key.DirectionLeft -> {
                vlcController.seekBy(-SEEK_STEP_MS)
                peekControls()
                return true
            }
            Key.DirectionRight -> {
                vlcController.seekBy(SEEK_STEP_MS)
                peekControls()
                return true
            }
            else -> return false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (url != null && !useExternalPlayer && !isLoading && error == null) {
                    androidx.compose.ui.graphics.Color.Black
                } else {
                    FinStreamColors.Background
                },
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                handleKey(event.key)
            }
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                if (tracksPickerMode != PlayerTracksPickerMode.None) {
                    tracksPickerMode = PlayerTracksPickerMode.None
                } else {
                    showControls = !showControls
                    if (showControls) controlsEpoch += 1
                }
            },
    ) {
        when {
            isLoading -> FinStreamPlayerLoading()
            error != null -> Text(
                text = error ?: S(Strings.StringKey.ERROR_GENERIC),
                color = FinStreamColors.Accent,
                modifier = Modifier.align(Alignment.Center),
            )
            url != null && !useExternalPlayer -> {
                DesktopEmbeddedVideoPlayer(
                    streamUrl = url,
                    controller = vlcController,
                    startPositionMs = startMs,
                    modifier = Modifier.fillMaxSize(),
                    onPositionMsChanged = { positionMs = it },
                    onDurationMsChanged = { duration -> if (duration > 0) durationMs = duration },
                    onPlayingChanged = { playing -> isPaused = !playing },
                    onEnded = {
                        nextEpisode?.let { playNextNow() }
                    },
                    onTracksChanged = { audio, subs, audioId, subId ->
                        audioTracks = audio
                        subtitleTracks = subs
                        selectedAudioId = audioId
                        selectedSubtitleId = subId
                    },
                    onPlaybackError = { useExternalPlayer = true },
                )
                FinStreamPlayerOverlay(
                    visible = showControls || tracksPickerMode != PlayerTracksPickerMode.None,
                    titleLine = titleLine,
                    subtitleLine = subtitleLine,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    progress = progress,
                    bufferedProgress = progress,
                    isPaused = isPaused,
                    playLabel = S(Strings.StringKey.PLAY),
                    pauseLabel = S(Strings.StringKey.PAUSE),
                    audioSubtitlesLabel = S(Strings.StringKey.AUDIO_SUBTITLES),
                    onTogglePlayPause = {
                        vlcController.togglePlayPause()
                        peekControls()
                    },
                    onOpenTracksMenu = {
                        tracksPickerMode = PlayerTracksPickerMode.Audio
                        peekControls()
                    },
                    onSeekToFraction = { fraction ->
                        if (durationMs > 0) {
                            val target = (durationMs * fraction).toLong().coerceIn(0L, durationMs)
                            vlcController.seekTo(target)
                            positionMs = target
                            peekControls()
                        }
                    },
                    useTvLayout = true,
                    enableTouchScrubbing = true,
                    onSeekBackward = {
                        vlcController.seekBy(-SEEK_STEP_MS)
                        peekControls()
                    },
                    onSeekForward = {
                        vlcController.seekBy(SEEK_STEP_MS)
                        peekControls()
                    },
                    tracksPickerMode = tracksPickerMode,
                    currentAudioLabel = audioLabel,
                    currentSubtitleLabel = subtitleLabel,
                    showNextEpisodeButton = nextEpisode != null,
                    subtitlesOffLabel = S(Strings.StringKey.SUBTITLES_OFF),
                    audioTracks = audioTracks.map { it.id to it.label },
                    subtitleTracks = subtitleTracks.map { it.id to it.label },
                    selectedAudioIndex = selectedAudioId,
                    selectedSubtitleIndex = selectedSubtitleId,
                    subtitlesDisabled = selectedSubtitleId == null,
                    onBack = onBack,
                    onRestart = {
                        vlcController.restart()
                        positionMs = 0L
                        peekControls()
                    },
                    onNextEpisode = { playNextNow() },
                    onOpenAudioPicker = {
                        tracksPickerMode = if (tracksPickerMode == PlayerTracksPickerMode.Audio) {
                            PlayerTracksPickerMode.None
                        } else {
                            PlayerTracksPickerMode.Audio
                        }
                        peekControls()
                    },
                    onOpenSubtitlesPicker = {
                        tracksPickerMode = if (tracksPickerMode == PlayerTracksPickerMode.Subtitles) {
                            PlayerTracksPickerMode.None
                        } else {
                            PlayerTracksPickerMode.Subtitles
                        }
                        peekControls()
                    },
                    onApplyAudio = { id ->
                        vlcController.setAudioTrack(id)
                        selectedAudioId = id
                        tracksPickerMode = PlayerTracksPickerMode.None
                        peekControls()
                    },
                    onApplySubtitle = { id ->
                        vlcController.setSubtitleTrack(id)
                        selectedSubtitleId = id
                        tracksPickerMode = PlayerTracksPickerMode.None
                        peekControls()
                    },
                    onTvDismissControls = {
                        tracksPickerMode = PlayerTracksPickerMode.None
                        showControls = false
                    },
                )
                FinStreamSkipSegmentsOverlay(
                    visible = showSkipIntro || showSkipRecap || showSkipOutro,
                    showSkipIntro = showSkipIntro,
                    showSkipRecap = showSkipRecap,
                    showSkipOutro = showSkipOutro,
                    skipIntroLabel = S(Strings.StringKey.SKIP_INTRO),
                    skipRecapLabel = S(Strings.StringKey.SKIP_RECAP),
                    skipCreditsLabel = S(Strings.StringKey.SKIP_CREDITS),
                    onSkipIntro = { skipToSegmentEnd("Intro") },
                    onSkipRecap = { skipToSegmentEnd("Recap") },
                    onSkipOutro = { skipOutro() },
                    useTvLayout = true,
                )
                FinStreamNextEpisodeOverlay(
                    visible = showNextEpisodeOverlay && nextEpisode != null,
                    nextEpisodeSubtitleLine = nextSubtitle,
                    nextEpisodeImageUrl = nextImageUrl,
                    countdownSeconds = nextEpisodeCountdown,
                    nextEpisodeInLabel = S(Strings.StringKey.NEXT_EPISODE_IN),
                    skipCreditsLabel = S(Strings.StringKey.SKIP_CREDITS),
                    onSkipCredits = { playNextNow() },
                    useTvLayout = true,
                )
            }
            else -> {
                if (posterUrl != null) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = titleLine,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.35f),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    )
                }
                FinStreamPlayerOverlay(
                    visible = true,
                    titleLine = titleLine,
                    subtitleLine = subtitleLine,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    progress = progress,
                    bufferedProgress = progress,
                    isPaused = true,
                    playLabel = S(Strings.StringKey.OPEN_IN_PLAYER),
                    pauseLabel = S(Strings.StringKey.PAUSE),
                    audioSubtitlesLabel = S(Strings.StringKey.AUDIO_SUBTITLES),
                    onTogglePlayPause = {
                        url?.let { stream ->
                            runCatching {
                                java.awt.Desktop.getDesktop().browse(java.net.URI(stream))
                            }
                        }
                    },
                    onOpenTracksMenu = {},
                    onSeekToFraction = {},
                    useTvLayout = true,
                    onBack = onBack,
                )
                FinStreamAccentButton(
                    text = S(Strings.StringKey.BACK),
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp),
                )
            }
        }
    }
}
