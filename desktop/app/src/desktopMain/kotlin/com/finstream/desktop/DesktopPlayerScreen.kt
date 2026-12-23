package com.finstream.desktop

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeDialog
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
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
import com.finstream.shared.model.PlayMethod
import com.finstream.shared.playback.SkipPillVisibility
import com.finstream.shared.playback.resolveOutroWindow
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.PlaybackRepository
import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.DefaultAudioLanguage
import com.finstream.shared.settings.DefaultSubtitlePreference
import java.awt.Dialog
import java.awt.MouseInfo
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.JFrame
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.getKoin

/** Content area of [hostWindow], excluding the native title bar / frame. */
internal fun Window.contentBoundsOrNull(): java.awt.Rectangle? {
    val content = (this as? JFrame)?.contentPane ?: return null
    val loc = runCatching { content.locationOnScreen }.getOrNull() ?: return null
    return java.awt.Rectangle(loc.x, loc.y, content.width, content.height)
}

private const val CONTROLS_AUTO_HIDE_MS = 3_500L
private const val SEEK_STEP_MS = 10_000L
private const val NEXT_EPISODE_COUNTDOWN_SEC = 15
private const val NEXT_EPISODE_TRIGGER_REMAINING_MS = 40_000L
private const val PROGRESS_REPORT_MS = 10_000L
private const val VOLUME_STEP = 5
private const val DOUBLE_CLICK_MS = 280L

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun DesktopPlayerScreen(
    itemId: String,
    startTicks: Long,
    hostWindow: Window,
    windowState: WindowState,
    onBack: (playedItemId: String) -> Unit,
    onPlayItem: (String, Long) -> Unit = { _, _ -> },
) {
    val playbackRepository = remember { getKoin().get<PlaybackRepository>() }
    val libraryRepository = remember { getKoin().get<LibraryRepository>() }
    val appSettingsStorage = remember { getKoin().get<AppSettingsStorage>() }
    val scope = rememberCoroutineScope()
    val vlcController = remember { VlcPlaybackController() }

    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var streamUrl by remember { mutableStateOf<String?>(null) }
    var authorizationHeader by remember { mutableStateOf<String?>(null) }
    var titleLine by remember { mutableStateOf("") }
    var subtitleLine by remember { mutableStateOf("") }
    var showControls by remember { mutableStateOf(true) }
    var positionMs by remember { mutableStateOf(startTicks / 10_000L) }
    var durationMs by remember { mutableStateOf(0L) }
    var mediaSourceId by remember { mutableStateOf<String?>(null) }
    var playSessionId by remember { mutableStateOf<String?>(null) }
    var playMethod by remember { mutableStateOf<PlayMethod?>(null) }
    var activeItemId by remember { mutableStateOf(itemId) }
    var isPaused by remember { mutableStateOf(false) }
    var volumePercent by remember { mutableStateOf(100) }
    var muted by remember { mutableStateOf(false) }
    var lastAudibleVolume by remember { mutableStateOf(100) }
    var autoplayNextEpisode by remember { mutableStateOf(true) }
    var defaultAudioLanguage by remember { mutableStateOf(DefaultAudioLanguage.POLISH) }
    var defaultSubtitlePreference by remember { mutableStateOf(DefaultSubtitlePreference.OFF) }
    var appliedTrackPreferences by remember { mutableStateOf(false) }
    val stopReported = remember { AtomicBoolean(false) }
    val isPausedState = rememberUpdatedState(isPaused)
    val mutedState = rememberUpdatedState(muted)
    val volumePercentState = rememberUpdatedState(volumePercent)
    val positionMsState = rememberUpdatedState(positionMs)
    val activeItemIdState = rememberUpdatedState(activeItemId)
    val mediaSourceIdState = rememberUpdatedState(mediaSourceId)
    val playSessionIdState = rememberUpdatedState(playSessionId)
    val playMethodState = rememberUpdatedState(playMethod)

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
    var pendingVideoClick by remember { mutableStateOf<Job?>(null) }
    var lastControlsToggleAt by remember { mutableStateOf(0L) }
    var lastFullscreenToggleAt by remember { mutableStateOf(0L) }
    var suppressPeekUntil by remember { mutableStateOf(0L) }

    fun peekControls() {
        if (System.currentTimeMillis() < suppressPeekUntil) return
        showControls = true
        controlsEpoch += 1
    }

    fun toggleControlsFromClick() {
        val now = System.currentTimeMillis()
        if (now - lastControlsToggleAt < 160L) return
        lastControlsToggleAt = now
        pendingVideoClick?.cancel()
        pendingVideoClick = null
        if (tracksPickerMode != PlayerTracksPickerMode.None) {
            tracksPickerMode = PlayerTracksPickerMode.None
        } else {
            showControls = !showControls
            if (showControls) {
                controlsEpoch += 1
            } else {
                suppressPeekUntil = now + 220L
            }
        }
    }

    fun applyVolume(percent: Int) {
        val next = percent.coerceIn(0, 100)
        volumePercent = next
        muted = next == 0
        if (next > 0) lastAudibleVolume = next
        vlcController.setMute(next == 0)
        vlcController.setVolume(next)
        peekControls()
    }

    fun toggleMute() {
        if (muted) {
            val restore = volumePercent.takeIf { it > 0 } ?: lastAudibleVolume.coerceIn(1, 100)
            volumePercent = restore
            lastAudibleVolume = restore
            muted = false
            vlcController.setMute(false)
            vlcController.setVolume(restore)
        } else {
            if (volumePercent > 0) lastAudibleVolume = volumePercent
            muted = true
            vlcController.setMute(true)
            vlcController.setVolume(0)
        }
        peekControls()
    }

    fun toggleFullscreen() {
        val now = System.currentTimeMillis()
        if (now - lastFullscreenToggleAt < 400L) return
        lastFullscreenToggleAt = now
        windowState.placement = if (windowState.placement == WindowPlacement.Fullscreen) {
            WindowPlacement.Floating
        } else {
            WindowPlacement.Fullscreen
        }
        peekControls()
    }

    fun handleAwtVideoClick(clickCount: Int) {
        if (clickCount >= 2) {
            pendingVideoClick?.cancel()
            pendingVideoClick = null
            toggleFullscreen()
            return
        }
        pendingVideoClick?.cancel()
        pendingVideoClick = scope.launch {
            delay(DOUBLE_CLICK_MS)
            toggleControlsFromClick()
        }
    }

    suspend fun reportStoppedIfNeeded() {
        val sourceId = mediaSourceIdState.value ?: return
        if (!stopReported.compareAndSet(false, true)) return
        runCatching {
            playbackRepository.reportStopped(
                itemId = activeItemIdState.value,
                mediaSourceId = sourceId,
                playSessionId = playSessionIdState.value,
                positionTicks = positionMsState.value * 10_000L,
            )
        }
    }

    fun leavePlayer() {
        vlcController.stop()
        scope.launch {
            reportStoppedIfNeeded()
            onBack(activeItemIdState.value)
        }
    }

    LaunchedEffect(itemId, startTicks) {
        reportStoppedIfNeeded()
        isLoading = true
        error = null
        showNextEpisodeOverlay = false
        nextEpisodeCountdown = null
        tracksPickerMode = PlayerTracksPickerMode.None
        audioTracks = emptyList()
        subtitleTracks = emptyList()
        appliedTrackPreferences = false
        stopReported.set(false)
        segments = emptyList()
        nextEpisode = null
        introAutoHidden = false
        recapAutoHidden = false
        outroAutoHidden = false
        wasInIntro = false
        wasInRecap = false
        wasInOutro = false
        runCatching {
            // Safety net: Series/Season ids must become an Episode before PlaybackInfo.
            val playable = libraryRepository.resolvePlayablePlayback(
                itemId = itemId,
                startTicks = startTicks.takeIf { it > 0L },
            )
            val playItemId = playable.itemId
            val playStartTicks = playable.startTicks
            val mediaItem = playable.item
            activeItemId = playItemId
            val session = playbackRepository.getPlaybackSession(playItemId, playStartTicks)
            streamUrl = session.stream.url
            authorizationHeader = session.stream.authorizationHeader
            mediaSourceId = session.stream.mediaSourceId
            playSessionId = session.stream.playSessionId
            playMethod = session.stream.playMethod
            val playbackSettings = appSettingsStorage.getPlaybackSettings()
            autoplayNextEpisode = playbackSettings.autoplayNextEpisode
            defaultAudioLanguage = playbackSettings.defaultAudioLanguage
            defaultSubtitlePreference = playbackSettings.defaultSubtitlePreference
            durationMs = mediaItem.runTimeTicks?.div(10_000L) ?: 0L
            positionMs = playStartTicks / 10_000L
            titleLine = when (mediaItem.type) {
                JellyfinItemType.Episode -> mediaItem.seriesName ?: mediaItem.name
                else -> mediaItem.name
            }
            subtitleLine = when (mediaItem.type) {
                JellyfinItemType.Episode -> mediaItem.name
                else -> ""
            }
            segments = runCatching { playbackRepository.getMediaSegments(playItemId) }
                .getOrDefault(emptyList())
            val seriesId = mediaItem.seriesId
            nextEpisode = if (
                mediaItem.type == JellyfinItemType.Episode && !seriesId.isNullOrBlank()
            ) {
                runCatching { playbackRepository.getNextEpisode(seriesId, playItemId) }.getOrNull()
            } else {
                null
            }
            playbackRepository.reportStart(
                itemId = playItemId,
                mediaSourceId = session.stream.mediaSourceId,
                playSessionId = session.stream.playSessionId,
                positionTicks = playStartTicks,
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

    DisposableEffect(activeItemId) {
        onDispose {
            scope.launch { reportStoppedIfNeeded() }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            vlcController.stop()
        }
    }

    LaunchedEffect(activeItemId, mediaSourceId, playSessionId, playMethod) {
        val sourceId = mediaSourceId ?: return@LaunchedEffect
        val method = playMethod ?: return@LaunchedEffect
        while (isActive) {
            delay(PROGRESS_REPORT_MS)
            if (activeItemIdState.value != activeItemId) continue
            runCatching {
                playbackRepository.reportProgress(
                    itemId = activeItemId,
                    mediaSourceId = sourceId,
                    playSessionId = playSessionId,
                    positionTicks = positionMsState.value * 10_000L,
                    isPaused = isPausedState.value,
                    playMethod = method,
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
            nextEpisodeCountdown = if (autoplayNextEpisode) NEXT_EPISODE_COUNTDOWN_SEC else null
        }
    }

    LaunchedEffect(showNextEpisodeOverlay, nextEpisode?.id, autoplayNextEpisode) {
        if (!showNextEpisodeOverlay || !autoplayNextEpisode) return@LaunchedEffect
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
                    leavePlayer()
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
            Key.DirectionUp -> {
                applyVolume(volumePercent + VOLUME_STEP)
                return true
            }
            Key.DirectionDown -> {
                applyVolume(volumePercent - VOLUME_STEP)
                return true
            }
            Key.F, Key.F11 -> {
                toggleFullscreen()
                return true
            }
            Key.M -> {
                toggleMute()
                return true
            }
            else -> return false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (url != null && !isLoading && error == null) {
                    androidx.compose.ui.graphics.Color.Black
                } else {
                    FinStreamColors.Background
                },
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                handleKey(event.key)
            }
            .combinedClickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { toggleControlsFromClick() },
                onDoubleClick = {
                    pendingVideoClick?.cancel()
                    pendingVideoClick = null
                    toggleFullscreen()
                },
            ),
    ) {
        when {
            isLoading -> FinStreamPlayerLoading()
            error != null -> {
                Text(
                    text = error ?: S(Strings.StringKey.ERROR_GENERIC),
                    color = FinStreamColors.Accent,
                    modifier = Modifier.align(Alignment.Center),
                )
                FinStreamAccentButton(
                    text = S(Strings.StringKey.BACK),
                    onClick = { leavePlayer() },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp),
                )
            }
            url != null -> {
                DesktopEmbeddedVideoPlayer(
                    streamUrl = url,
                    authorizationHeader = authorizationHeader,
                    controller = vlcController,
                    startPositionMs = startMs,
                    modifier = Modifier.fillMaxSize(),
                    onPositionMsChanged = { positionMs = it },
                    onDurationMsChanged = { duration -> if (duration > 0) durationMs = duration },
                    onPlayingChanged = { playing ->
                        isPaused = !playing
                        if (playing) {
                            val silent = mutedState.value
                            vlcController.setMute(silent)
                            vlcController.setVolume(if (silent) 0 else volumePercentState.value.coerceAtLeast(1))
                        }
                    },
                    onEnded = {
                        if (autoplayNextEpisode) {
                            nextEpisode?.let { playNextNow() }
                        }
                    },
                    onTracksChanged = { audio, subs, audioId, subId ->
                        audioTracks = audio
                        subtitleTracks = subs
                        if (!appliedTrackPreferences && (audio.isNotEmpty() || subs.isNotEmpty())) {
                            val preferredAudio = preferredAudioTrackId(audio, defaultAudioLanguage)
                            if (preferredAudio != null) {
                                vlcController.setAudioTrack(preferredAudio)
                                selectedAudioId = preferredAudio
                            } else {
                                selectedAudioId = audioId
                            }
                            val preferredSub = preferredSubtitleTrackId(subs, defaultSubtitlePreference)
                            if (defaultSubtitlePreference == DefaultSubtitlePreference.OFF) {
                                vlcController.setSubtitleTrack(null)
                                selectedSubtitleId = null
                            } else if (preferredSub != null) {
                                vlcController.setSubtitleTrack(preferredSub)
                                selectedSubtitleId = preferredSub
                            } else {
                                selectedSubtitleId = subId
                            }
                            appliedTrackPreferences = true
                        } else {
                            selectedAudioId = audioId
                            selectedSubtitleId = subId
                        }
                    },
                    onPlaybackError = { failure, detail ->
                        val label = when (failure) {
                            DesktopPlaybackFailure.VlcMissing ->
                                S(Strings.StringKey.PLAYBACK_ERROR_VLC_MISSING)
                            DesktopPlaybackFailure.VlcStart ->
                                S(Strings.StringKey.PLAYBACK_ERROR_VLC_START)
                            DesktopPlaybackFailure.StreamOpen ->
                                S(Strings.StringKey.PLAYBACK_ERROR_NETWORK)
                        }
                        error = if (detail.isNullOrBlank()) label else "$label\n$detail"
                    },
                    onMouseActivity = { peekControls() },
                    onVideoClick = { clickCount -> handleAwtVideoClick(clickCount) },
                )
                // SwingPanel/VLC heavyweight canvas paints above in-window Compose (incl. Popup).
                // Host controls in a modeless transparent DialogWindow owned by the app window.
                var overlayBoundsEpoch by remember { mutableStateOf(0) }
                DisposableEffect(hostWindow) {
                    val listener = object : ComponentAdapter() {
                        override fun componentResized(e: ComponentEvent?) {
                            overlayBoundsEpoch += 1
                        }

                        override fun componentMoved(e: ComponentEvent?) {
                            overlayBoundsEpoch += 1
                        }
                    }
                    hostWindow.addComponentListener(listener)
                    overlayBoundsEpoch += 1
                    onDispose { hostWindow.removeComponentListener(listener) }
                }
                // VLC's native video HWND often swallows AWT mouse events — poll as fallback.
                LaunchedEffect(hostWindow) {
                    var lastX = Int.MIN_VALUE
                    var lastY = Int.MIN_VALUE
                    while (true) {
                        delay(50)
                        val pointer = MouseInfo.getPointerInfo()?.location ?: continue
                        if (pointer.x == lastX && pointer.y == lastY) continue
                        lastX = pointer.x
                        lastY = pointer.y
                        val content = hostWindow.contentBoundsOrNull() ?: continue
                        if (content.contains(pointer)) peekControls()
                    }
                }
                DialogWindow(
                    visible = true,
                    onPreviewKeyEvent = { event ->
                        if (event.type != KeyEventType.KeyDown) return@DialogWindow false
                        handleKey(event.key)
                    },
                    onKeyEvent = { false },
                    create = {
                        ComposeDialog(
                            hostWindow,
                            Dialog.ModalityType.MODELESS,
                            hostWindow.graphicsConfiguration,
                        ).apply {
                            isUndecorated = true
                            isTransparent = true
                            isFocusable = true
                            isResizable = false
                        }
                    },
                    dispose = ComposeDialog::dispose,
                    update = { dialog ->
                        // Read epoch so Compose re-invokes update after move/resize.
                        @Suppress("UNUSED_EXPRESSION")
                        overlayBoundsEpoch
                        runCatching {
                            val content = hostWindow.contentBoundsOrNull() ?: return@runCatching
                            if (
                                dialog.x != content.x ||
                                dialog.y != content.y ||
                                dialog.width != content.width ||
                                dialog.height != content.height
                            ) {
                                dialog.setBounds(
                                    content.x,
                                    content.y,
                                    content.width,
                                    content.height,
                                )
                            }
                        }
                    },
                ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                // Alpha=1 so Windows hit-tests this layer (fully transparent = click-through).
                                .background(Color(0x01000000))
                                .onPointerEvent(PointerEventType.Move) { peekControls() }
                                .onPointerEvent(PointerEventType.Enter) { peekControls() }
                                .onPointerEvent(PointerEventType.Scroll) { event ->
                                    val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                    if (delta != 0f) {
                                        applyVolume(volumePercent + if (delta < 0f) VOLUME_STEP else -VOLUME_STEP)
                                    }
                                }
                                .combinedClickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = { toggleControlsFromClick() },
                                    onDoubleClick = {
                                        pendingVideoClick?.cancel()
                                        pendingVideoClick = null
                                        toggleFullscreen()
                                    },
                                ),
                        ) {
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
                                dismissControlsOnTap = false,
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
                                onBack = { leavePlayer() },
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
                                trailingTransport = {
                                    DesktopPlayerVolumeControl(
                                        volumePercent = volumePercent,
                                        muted = muted,
                                        onToggleMute = { toggleMute() },
                                        onVolumeChange = { applyVolume(it) },
                                    )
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
                    }
            }
            else -> Text(
                text = S(Strings.StringKey.ERROR_GENERIC),
                color = FinStreamColors.Accent,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}
