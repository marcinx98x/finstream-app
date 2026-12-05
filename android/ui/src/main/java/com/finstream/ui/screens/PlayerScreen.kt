package com.finstream.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.finstream.ui.player.DisplayModeMatcher
import com.finstream.ui.player.EngineTrackSelection
import com.finstream.ui.player.ExoPlaybackEngine
import com.finstream.ui.player.MpvPlaybackEngine
import com.finstream.ui.player.PlaybackEngine
import com.finstream.ui.player.PlaybackEngineListener
import com.finstream.android.core.playback.AudioLevelingPreference
import com.finstream.android.core.playback.PlaybackFailure
import com.finstream.android.core.viewmodel.ActivePlaybackEngine
import com.finstream.android.core.viewmodel.PlayerViewModel
import com.finstream.android.core.viewmodel.SkipSegmentType
import com.finstream.android.core.viewmodel.TracksPickerMode
import com.finstream.designsystem.components.FinStreamBingeBreakOverlay
import com.finstream.designsystem.components.FinStreamNextEpisodeOverlay
import com.finstream.designsystem.components.FinStreamPlayerLoading
import com.finstream.designsystem.components.FinStreamPlayerOverlay
import com.finstream.designsystem.components.FinStreamSkipSegmentsOverlay
import com.finstream.designsystem.components.FinStreamTracksMenu
import com.finstream.designsystem.components.PlayerTracksPickerMode
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.ui.components.PlayerImmersiveSystemUiEffect
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun PlayerScreen(
    itemId: String,
    startTicks: Long,
    onBack: () -> Unit,
    useTvLayout: Boolean = false,
    useTouchInteraction: Boolean = false,
    enablePictureInPicture: Boolean = false,
    directStreamUrl: String? = null,
    directStreamTitle: String? = null,
    viewModel: PlayerViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val tracksUiOpen = if (useTvLayout) {
        state.tracksPickerMode != TracksPickerMode.None
    } else {
        state.showTracksMenu
    }
    val context = LocalContext.current
    val view = LocalView.current
    val playPauseFocusRequester = remember { FocusRequester() }
    val progressFocusRequester = remember { FocusRequester() }
    val playerSurfaceFocusRequester = remember { FocusRequester() }
    val tracksFocusRequester = remember { FocusRequester() }
    val backFocusRequester = remember { FocusRequester() }
    val restartFocusRequester = remember { FocusRequester() }
    val nextEpisodeButtonFocusRequester = remember { FocusRequester() }
    val audioChipFocusRequester = remember { FocusRequester() }
    val subtitlesChipFocusRequester = remember { FocusRequester() }
    val tracksMenuFocusRequester = remember { FocusRequester() }
    val tracksSubtitlesFocusRequester = remember { FocusRequester() }
    val tracksOkFocusRequester = remember { FocusRequester() }
    val skipIntroFocusRequester = remember { FocusRequester() }
    val skipRecapFocusRequester = remember { FocusRequester() }
    val skipOutroFocusRequester = remember { FocusRequester() }
    val skipCreditsFocusRequester = remember { FocusRequester() }
    val bingeContinueFocusRequester = remember { FocusRequester() }

    LaunchedEffect(itemId, startTicks, directStreamUrl, directStreamTitle) {
        viewModel.setMpvSupported(MpvPlaybackEngine.isSupported)
        if (directStreamUrl != null) {
            viewModel.loadDirectUrl(directStreamUrl, directStreamTitle.orEmpty())
        } else {
            viewModel.load(itemId, startTicks)
        }
    }

    LaunchedEffect(enablePictureInPicture, state.stream?.itemId, state.isPaused) {
        if (!enablePictureInPicture) {
            com.finstream.android.core.pip.PhonePipSession.active = false
            return@LaunchedEffect
        }
        com.finstream.android.core.pip.PhonePipSession.aspectRatio = android.util.Rational(16, 9)
        com.finstream.android.core.pip.PhonePipSession.active =
            state.stream != null && !state.isPaused
    }

    DisposableEffect(enablePictureInPicture) {
        onDispose {
            if (enablePictureInPicture) {
                com.finstream.android.core.pip.PhonePipSession.active = false
            }
        }
    }

    val trackApplyState = rememberUpdatedState(
        TrackApplyParams(
            audioTracks = state.audioTracks,
            subtitleTracks = state.subtitleTracks,
            selectedAudioIndex = state.selectedAudioIndex,
            selectedSubtitleIndex = state.selectedSubtitleIndex,
            subtitlesDisabled = state.subtitlesDisabled,
            hasSidecarSubtitles = state.subtitleVttUrl != null,
            isDirectStream = state.isDirectStream,
            tracksGeneration = state.tracksGeneration,
        ),
    )

    var resumeSeekPending by remember { mutableStateOf(false) }
    val resumeSeekPendingState = rememberUpdatedState(resumeSeekPending)

    val videoContainer = remember {
        FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.BLACK)
        }
    }

    val audioLevelingPreference: AudioLevelingPreference = koinInject()
    val audioLeveling by audioLevelingPreference.mode.collectAsState()
    val allowInsecureCertificates = remember {
        runCatching {
            org.koin.core.context.GlobalContext.get()
                .get<com.finstream.shared.session.SessionManager>()
                .currentSession()
                ?.allowInsecureCertificates == true
        }.getOrDefault(false)
    }
    val engine: PlaybackEngine = remember(state.activeEngine, allowInsecureCertificates) {
        when (state.activeEngine) {
            ActivePlaybackEngine.Mpv -> MpvPlaybackEngine(context, audioLeveling)
            ActivePlaybackEngine.Exo -> ExoPlaybackEngine(
                context = context,
                audioLeveling = audioLeveling,
                allowInsecureCertificates = allowInsecureCertificates,
            )
        }
    }

    LaunchedEffect(engine, audioLeveling) {
        engine.setAudioLeveling(audioLeveling)
    }

    DisposableEffect(engine) {
        engine.attach(videoContainer)
        engine.listener = object : PlaybackEngineListener {
            override fun onReady() {
                viewModel.onEngineReady()
                if (!resumeSeekPendingState.value) return
                val targetMs = viewModel.pendingResumeTargetMs()
                if (targetMs > 0L && engine.currentPositionMs < targetMs - 500L) {
                    engine.seekTo(targetMs)
                    viewModel.lockResumeSeek()
                }
                resumeSeekPending = false
            }

            override fun onEnded() {
                viewModel.onPlaybackEnded()
            }

            override fun onPlayingChanged(isPlaying: Boolean) {
                viewModel.setPaused(!isPlaying)
            }

            override fun onError(failure: PlaybackFailure) {
                viewModel.onPlaybackError(failure)
            }

            override fun onTracksAvailable() {
                val params = trackApplyState.value
                if (params.isDirectStream) return
                engine.applyTracks(params.toSelection(), force = false)
            }
        }
        onDispose {
            engine.listener = null
            engine.release()
        }
    }

    fun applyTracksFromState(force: Boolean = false) {
        if (state.isDirectStream || state.stream == null) return
        engine.applyTracks(trackApplyState.value.toSelection(), force = force)
    }

    fun togglePlayPauseWithExo() {
        val shouldPlay = viewModel.togglePlayPause()
        if (shouldPlay) engine.play() else engine.pause()
    }

    fun resumePlaybackWithExo() {
        val wasPaused = viewModel.uiState.value.isPaused
        viewModel.resumePlayback()
        if (wasPaused) engine.play()
    }

    fun pausePlaybackWithExo() {
        if (viewModel.uiState.value.isPaused) return
        engine.pause()
        viewModel.pausePlayback()
    }

    val tvMediaKeyModifier = if (
        useTvLayout &&
        !state.isLoading &&
        state.error == null &&
        !tracksUiOpen
    ) {
        Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.MediaPlayPause -> {
                    togglePlayPauseWithExo()
                    true
                }
                Key.MediaPlay -> {
                    resumePlaybackWithExo()
                    true
                }
                Key.MediaPause -> {
                    pausePlaybackWithExo()
                    true
                }
                else -> false
            }
        }
    } else {
        Modifier
    }

    var exitingPlayer by remember { mutableStateOf(false) }
    fun exitPlayer() {
        if (exitingPlayer) return
        exitingPlayer = true
        viewModel.onPlayerLeaving()
        com.finstream.android.core.pip.PhonePipSession.active = false
        engine.pause()
        val duration = engine.durationMs.takeIf { it > 0 } ?: state.durationMs
        viewModel.onPositionChanged(
            positionMs = engine.currentPositionMs,
            durationMs = duration,
            bufferedProgress = state.bufferedProgress,
        )
        viewModel.flushPlaybackProgressAsync()
        onBack()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, engine) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                // Home / app switch: pause audio so TV/phone does not keep playing in background
                // (unless phone PiP is active).
                val inPip = com.finstream.android.core.pip.PhonePipSession.active
                if (!inPip) {
                    engine.pause()
                    viewModel.pausePlayback()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.exitAfterPlaybackEnd) {
        if (!state.exitAfterPlaybackEnd) return@LaunchedEffect
        viewModel.consumeExitAfterPlaybackEnd()
        exitPlayer()
    }

    BackHandler {
        when {
            tracksUiOpen -> {
                if (useTvLayout) {
                    viewModel.closeTracksPicker()
                } else {
                    viewModel.toggleTracksMenu()
                }
            }
            state.isScrubbing -> viewModel.cancelScrub()
            viewModel.isNextEpisodeAutoplayPending() -> viewModel.cancelNextEpisodeAutoplay()
            useTouchInteraction -> exitPlayer()
            state.showControls -> viewModel.hideControls()
            else -> exitPlayer()
        }
    }

    // Phones render on variable-refresh panels; only the TV app drives an HDMI sink.
    val matchesDisplayRefreshRate = useTvLayout && !useTouchInteraction
    DisposableEffect(matchesDisplayRefreshRate) {
        onDispose {
            if (matchesDisplayRefreshRate) {
                (context as? Activity)?.let { DisplayModeMatcher.restore(it) }
            }
        }
    }

    LaunchedEffect(
        engine,
        state.stream?.url,
        state.stream?.itemId,
        state.streamReloadToken,
        state.subtitleVttUrl,
        state.isLoading,
    ) {
        if (state.isLoading) return@LaunchedEffect
        val stream = state.stream ?: return@LaunchedEffect
        // Bind to the ViewModel's active item, not nav itemId: in-player binge advances the
        // stream while TvScreen.Player / route args stay on the first episode. load() clears
        // stream sync before fetching, so a stale previous film cannot reach here.
        val activeItemId = viewModel.activePlaybackItemId()
        if (stream.itemId.isNotEmpty() && stream.itemId != activeItemId) return@LaunchedEffect
        if (matchesDisplayRefreshRate && state.matchFrameRate) {
            val activity = context as? Activity
            val videoStream = state.session?.mediaSource?.mediaStreams
                ?.firstOrNull { it.type.equals("Video", ignoreCase = true) }
            val fps = videoStream?.realFrameRate ?: videoStream?.averageFrameRate
            val display = activity?.let { DisplayModeMatcher.currentDisplay(it) }
            if (activity != null && display != null && fps != null) {
                DisplayModeMatcher.pickMode(display, fps)?.let { mode ->
                    DisplayModeMatcher.applyAndAwait(activity, mode)
                }
            }
        }
        val pendingResumeTargetMs = viewModel.pendingResumeTargetMs()
        // Use intended start from the ViewModel load, never live positionMs — a stale Exo EOF
        // poll can land between loadPlayback and this bind and would seek the new item to the end.
        val startPositionMs = if (pendingResumeTargetMs > 0L) {
            pendingResumeTargetMs
        } else {
            viewModel.intendedStartPositionMs()
        }
        engine.load(
            stream.url,
            startPositionMs.coerceAtLeast(0L),
            state.subtitleVttUrl,
            stream.authorizationHeader,
        )
        viewModel.onEngineMediaBound()
        if (pendingResumeTargetMs > 0L) {
            resumeSeekPending = true
            viewModel.lockResumeSeek()
        } else {
            resumeSeekPending = false
        }
        viewModel.setPaused(false)
    }

    LaunchedEffect(state.tracksGeneration) {
        if (state.tracksGeneration == 0 || state.isDirectStream || state.stream == null) return@LaunchedEffect
        applyTracksFromState(force = true)
    }

    LaunchedEffect(engine) {
        while (true) {
            val uiState = viewModel.uiState.value
            val pollIntervalMs = if (
                uiState.showControls &&
                !(if (useTvLayout) {
                    uiState.tracksPickerMode != TracksPickerMode.None
                } else {
                    uiState.showTracksMenu
                })
            ) {
                150L
            } else {
                500L
            }
            kotlinx.coroutines.delay(pollIntervalMs)
            val freshState = viewModel.uiState.value
            val duration = engine.durationMs.takeIf { it > 0 } ?: freshState.durationMs
            val buffered = if (duration > 0) {
                engine.bufferedPositionMs.toFloat() / duration.toFloat()
            } else {
                0f
            }
            viewModel.onPositionChanged(
                positionMs = engine.currentPositionMs,
                durationMs = duration,
                bufferedProgress = buffered,
            )
        }
    }

    LaunchedEffect(state.showTracksMenu) {
        if (!useTvLayout && state.showTracksMenu) {
            kotlinx.coroutines.delay(50)
            if (runCatching { tracksMenuFocusRequester.requestFocus() }.isFailure) {
                runCatching { tracksSubtitlesFocusRequester.requestFocus() }
            }
        }
    }

    LaunchedEffect(
        state.showControls,
        tracksUiOpen,
        state.isLoading,
        state.isScrubbing,
        state.showSkipIntro,
        state.showSkipRecap,
        state.showSkipOutro,
        state.showNextEpisodeOverlay,
        state.showBingeBreakPrompt,
    ) {
        if (!useTvLayout || state.isLoading || state.isScrubbing) return@LaunchedEffect
        if (tracksUiOpen) return@LaunchedEffect
        val skipVisible = state.showSkipIntro || state.showSkipRecap || state.showSkipOutro
        kotlinx.coroutines.delay(50)
        if (state.showBingeBreakPrompt) {
            runCatching { bingeContinueFocusRequester.requestFocus() }
        } else if (state.showNextEpisodeOverlay) {
            runCatching { skipCreditsFocusRequester.requestFocus() }
        } else if (state.showControls) {
            if (!skipVisible) {
                // Keep focus on the surface so Play does not show a focus ring after OK.
                runCatching { playerSurfaceFocusRequester.requestFocus() }
            }
        } else if (skipVisible) {
            when {
                state.showSkipIntro -> runCatching { skipIntroFocusRequester.requestFocus() }
                state.showSkipRecap -> runCatching { skipRecapFocusRequester.requestFocus() }
                state.showSkipOutro -> runCatching { skipOutroFocusRequester.requestFocus() }
            }
        } else {
            runCatching { playerSurfaceFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(state.showSkipIntro, state.showSkipRecap, state.showSkipOutro, state.showNextEpisodeOverlay, state.showBingeBreakPrompt) {
        if (!useTvLayout) return@LaunchedEffect
        if (tracksUiOpen) return@LaunchedEffect
        kotlinx.coroutines.delay(50)
        when {
            state.showBingeBreakPrompt -> runCatching { bingeContinueFocusRequester.requestFocus() }
            state.showNextEpisodeOverlay -> runCatching { skipCreditsFocusRequester.requestFocus() }
            state.showSkipIntro -> runCatching { skipIntroFocusRequester.requestFocus() }
            state.showSkipRecap -> runCatching { skipRecapFocusRequester.requestFocus() }
            state.showSkipOutro -> runCatching { skipOutroFocusRequester.requestFocus() }
        }
    }

    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val progress = if (state.durationMs > 0) {
        state.positionMs.toFloat() / state.durationMs.toFloat()
    } else {
        0f
    }

    val skipSegmentVisible = (state.showSkipIntro || state.showSkipRecap || state.showSkipOutro) &&
        !state.showNextEpisodeOverlay &&
        !state.showBingeBreakPrompt &&
        !tracksUiOpen &&
        !state.isLoading

    val nextEpisodeOverlayVisible = state.showNextEpisodeOverlay &&
        !state.showBingeBreakPrompt &&
        !tracksUiOpen &&
        !state.isLoading

    val bingeBreakOverlayVisible = state.showBingeBreakPrompt &&
        !tracksUiOpen &&
        !state.isLoading

    val firstSkipFocusRequester = when {
        useTvLayout && state.showSkipIntro -> skipIntroFocusRequester
        useTvLayout && state.showSkipRecap -> skipRecapFocusRequester
        useTvLayout && state.showSkipOutro -> skipOutroFocusRequester
        else -> null
    }

    val controlsVisible = state.showControls &&
        !state.isLoading &&
        (useTvLayout || !state.showTracksMenu)

    val usePhonePlayerChrome = useTouchInteraction

    if (usePhonePlayerChrome) {
        val activity = context as? Activity
        DisposableEffect(activity) {
            val previousOrientation = activity?.requestedOrientation
                ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            onDispose {
                activity?.requestedOrientation = previousOrientation
            }
        }
        PlayerImmersiveSystemUiEffect(statusBarVisible = false)
    }

    val statusBarInset = 0.dp
    val navigationBarInset = 0.dp

    // When audio/subs chips or skip pills are focused, L/R must not seek.
    var trackChipFocusCount by remember { mutableIntStateOf(0) }
    var skipPillFocusCount by remember { mutableIntStateOf(0) }
    val blockRootSeek = trackChipFocusCount > 0 || skipPillFocusCount > 0
    var pendingFocusAudioEpoch by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.showControls) {
        if (!state.showControls) trackChipFocusCount = 0
    }
    LaunchedEffect(pendingFocusAudioEpoch, state.showControls, state.isLoading) {
        if (pendingFocusAudioEpoch == 0) return@LaunchedEffect
        if (!state.showControls || state.isLoading) return@LaunchedEffect
        kotlinx.coroutines.delay(50)
        val moved = runCatching { audioChipFocusRequester.requestFocus() }.isSuccess ||
            runCatching { subtitlesChipFocusRequester.requestFocus() }.isSuccess
        if (!moved) {
            runCatching { playPauseFocusRequester.requestFocus() }
        }
    }

    // Root L/R seek when overlay hidden or focus is on surface/transport (not track chips).
    val tvRootSeekModifier = if (
        useTvLayout &&
        !state.isLoading &&
        state.error == null &&
        !tracksUiOpen
    ) {
        Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (blockRootSeek) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionLeft -> {
                    engine.seekTo(viewModel.seekBy(-10_000L))
                    true
                }
                Key.DirectionRight -> {
                    engine.seekTo(viewModel.seekBy(10_000L))
                    true
                }
                else -> false
            }
        }
    } else {
        Modifier
    }

    val tvInputModifier = if (
        useTvLayout &&
        !state.isLoading &&
        state.error == null &&
        !tracksUiOpen
    ) {
        Modifier
            .focusRequester(playerSurfaceFocusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                if (tracksUiOpen) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (state.isPaused) {
                            togglePlayPauseWithExo()
                        } else {
                            engine.pause()
                            viewModel.pauseAndShowControls()
                        }
                        true
                    }
                    Key.DirectionDown -> {
                        if (!state.showControls) return@onKeyEvent false
                        // Play has no focus ring — skip it and land on the audio/subs row.
                        val movedToChip = runCatching {
                            audioChipFocusRequester.requestFocus()
                        }.isSuccess || runCatching {
                            subtitlesChipFocusRequester.requestFocus()
                        }.isSuccess
                        if (!movedToChip) {
                            runCatching { playPauseFocusRequester.requestFocus() }
                        }
                        true
                    }
                    Key.DirectionUp -> {
                        if (!state.showControls) return@onKeyEvent false
                        val skipVisible =
                            state.showSkipIntro || state.showSkipRecap || state.showSkipOutro
                        when {
                            skipVisible && state.showSkipIntro ->
                                runCatching { skipIntroFocusRequester.requestFocus() }
                            skipVisible && state.showSkipRecap ->
                                runCatching { skipRecapFocusRequester.requestFocus() }
                            skipVisible && state.showSkipOutro ->
                                runCatching { skipOutroFocusRequester.requestFocus() }
                            else ->
                                runCatching { progressFocusRequester.requestFocus() }
                        }
                        true
                    }
                    else -> false
                }
            }
    } else {
        Modifier
    }

    val enableTapToToggleControls = !useTvLayout || useTouchInteraction
    val tapToShowControlsModifier = if (
        enableTapToToggleControls &&
        !state.showControls &&
        !tracksUiOpen
    ) {
        Modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = viewModel::toggleControls,
        )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background)
            .then(tvMediaKeyModifier)
            .then(tvRootSeekModifier),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(tvInputModifier)
                .then(tapToShowControlsModifier),
        ) {
            // The surface stays mounted across reloads and engine swaps; unmounting it would tear
            // down the video surface and make every fallback flash black.
            AndroidView(
                factory = { videoContainer },
                modifier = Modifier.fillMaxSize(),
            )
            when {
                state.isLoading -> FinStreamPlayerLoading()
                state.error != null -> Text(
                    text = state.error ?: S(Strings.StringKey.ERROR_GENERIC),
                    color = FinStreamColors.Accent,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        if (useTvLayout && state.seekHintSeconds != null && !state.isLoading) {
            val hint = state.seekHintSeconds!!
            val hintText = if (hint > 0) "+${hint}s" else "${hint}s"
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(FinStreamColors.Surface.copy(alpha = 0.85f), CircleShape)
                    .padding(horizontal = 28.dp, vertical = 16.dp),
            ) {
                Text(
                    text = hintText,
                    color = FinStreamColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                )
            }
        }

        FinStreamSkipSegmentsOverlay(
            visible = skipSegmentVisible,
            showSkipIntro = state.showSkipIntro,
            showSkipRecap = state.showSkipRecap,
            showSkipOutro = state.showSkipOutro,
            skipIntroLabel = S(Strings.StringKey.SKIP_INTRO),
            skipRecapLabel = S(Strings.StringKey.SKIP_RECAP),
            skipCreditsLabel = S(Strings.StringKey.SKIP_CREDITS),
            onSkipIntro = { viewModel.skipSegment(SkipSegmentType.Intro)?.let { engine.seekTo(it) } },
            onSkipRecap = { viewModel.skipSegment(SkipSegmentType.Recap)?.let { engine.seekTo(it) } },
            onSkipOutro = { viewModel.skipSegment(SkipSegmentType.Outro)?.let { engine.seekTo(it) } },
            useTvLayout = useTvLayout,
            progressFocusRequester = if (controlsVisible && useTvLayout && !useTouchInteraction) {
                progressFocusRequester
            } else {
                null
            },
            tracksFocusRequester = if (controlsVisible && useTvLayout) audioChipFocusRequester else null,
            skipIntroFocusRequester = if (useTvLayout) skipIntroFocusRequester else null,
            skipRecapFocusRequester = if (useTvLayout) skipRecapFocusRequester else null,
            skipOutroFocusRequester = if (useTvLayout) skipOutroFocusRequester else null,
            onNavigateDownToChrome = if (useTvLayout) {
                {
                    if (controlsVisible) {
                        runCatching { audioChipFocusRequester.requestFocus() }.isSuccess ||
                            runCatching { subtitlesChipFocusRequester.requestFocus() }.isSuccess ||
                            runCatching { playPauseFocusRequester.requestFocus() }.isSuccess
                    } else {
                        viewModel.showControls()
                        pendingFocusAudioEpoch++
                        true
                    }
                }
            } else {
                null
            },
            onSkipPillFocusChanged = if (useTvLayout) {
                { focused ->
                    if (focused) {
                        skipPillFocusCount++
                    } else if (skipPillFocusCount > 0) {
                        skipPillFocusCount--
                    }
                }
            } else {
                null
            },
        )

        FinStreamNextEpisodeOverlay(
            visible = nextEpisodeOverlayVisible,
            nextEpisodeSubtitleLine = state.nextEpisodeSubtitleLine,
            nextEpisodeImageUrl = state.nextEpisodeImageUrl,
            countdownSeconds = state.nextEpisodeCountdownSeconds,
            nextEpisodeInLabel = S(Strings.StringKey.NEXT_EPISODE_IN),
            skipCreditsLabel = S(Strings.StringKey.SKIP_CREDITS),
            onSkipCredits = { viewModel.skipCreditsToEnd()?.let { engine.seekTo(it) } },
            useTvLayout = useTvLayout,
            skipCreditsFocusRequester = if (useTvLayout) skipCreditsFocusRequester else null,
        )

        FinStreamBingeBreakOverlay(
            visible = bingeBreakOverlayVisible,
            title = S(Strings.StringKey.BINGE_BREAK_TITLE),
            message = S(Strings.StringKey.BINGE_BREAK_MESSAGE),
            continueLabel = S(Strings.StringKey.BINGE_CONTINUE),
            onConfirm = viewModel::confirmBingeContinue,
            useTvLayout = useTvLayout,
            continueFocusRequester = if (useTvLayout) bingeContinueFocusRequester else null,
        )

        FinStreamPlayerOverlay(
            visible = controlsVisible,
            titleLine = state.titleLine,
            subtitleLine = state.subtitleLine,
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            progress = progress,
            bufferedProgress = state.bufferedProgress,
            isPaused = state.isPaused,
            isScrubbing = state.isScrubbing,
            scrubPreviewFraction = state.scrubPreviewFraction,
            scrubPreviewPositionMs = state.scrubPreviewPositionMs,
            scrubPreviewFrame = state.scrubPreviewFrame,
            playLabel = S(Strings.StringKey.PLAY),
            pauseLabel = S(Strings.StringKey.PAUSE),
            audioSubtitlesLabel = S(Strings.StringKey.AUDIO_SUBTITLES),
            onTogglePlayPause = { togglePlayPauseWithExo() },
            onOpenTracksMenu = viewModel::toggleTracksMenu,
            onScrubStart = viewModel::beginScrub,
            onScrubPreview = viewModel::scrubPreview,
            onScrubCommit = { fraction ->
                val duration = engine.durationMs.takeIf { it > 0 } ?: state.durationMs
                if (duration <= 0L) {
                    viewModel.cancelScrub()
                    return@FinStreamPlayerOverlay
                }
                val positionMs = viewModel.commitScrub(fraction)
                engine.seekTo(positionMs)
            },
            onSeekToFraction = { fraction ->
                val duration = engine.durationMs.takeIf { it > 0 } ?: state.durationMs
                if (duration <= 0L) return@FinStreamPlayerOverlay
                val positionMs = viewModel.commitScrub(fraction)
                engine.seekTo(positionMs)
            },
            onSeekBackward = {
                engine.seekTo(viewModel.seekBy(-10_000L))
            },
            onSeekForward = {
                engine.seekTo(viewModel.seekBy(10_000L))
            },
            // TV D-pad L/R is live ±10s at root; do not enter scrub-commit mode on the progress bar.
            onScrubStep = null,
            onTvScrubCommit = if (useTvLayout) {
                {
                    val positionMs = viewModel.commitScrub()
                    engine.seekTo(positionMs)
                }
            } else {
                null
            },
            useTvLayout = useTvLayout,
            enableTouchScrubbing = useTouchInteraction,
            onTvDismissControls = {
                if (useTvLayout || useTouchInteraction) {
                    viewModel.hideControls()
                }
            },
            progressFocusRequester = if (useTvLayout && !useTouchInteraction) progressFocusRequester else null,
            playPauseFocusRequester = if (useTvLayout) playPauseFocusRequester else null,
            tracksFocusRequester = if (useTvLayout) null else tracksFocusRequester,
            firstSkipFocusRequester = if (skipSegmentVisible) firstSkipFocusRequester else null,
            logoUrl = if (useTvLayout) null else state.logoUrl,
            tracksPickerMode = when (state.tracksPickerMode) {
                TracksPickerMode.Audio -> PlayerTracksPickerMode.Audio
                TracksPickerMode.Subtitles -> PlayerTracksPickerMode.Subtitles
                TracksPickerMode.None -> PlayerTracksPickerMode.None
            },
            currentAudioLabel = state.currentAudioLabel,
            currentSubtitleLabel = state.currentSubtitleLabel,
            showNextEpisodeButton = state.hasNextEpisode,
            subtitlesOffLabel = S(Strings.StringKey.SUBTITLES_OFF),
            audioTracks = state.audioTracks.map { it.index to it.label },
            subtitleTracks = state.subtitleTracks.map { it.index to it.label },
            selectedAudioIndex = state.selectedAudioIndex,
            selectedSubtitleIndex = state.selectedSubtitleIndex,
            subtitlesDisabled = state.subtitlesDisabled,
            onBack = ::exitPlayer,
            onRestart = {
                viewModel.restartFromBeginning()
                engine.seekTo(0)
            },
            onNextEpisode = {
                viewModel.playNextEpisodeNow(skipBingeCheck = true)
            },
            onOpenAudioPicker = viewModel::openAudioPicker,
            onOpenSubtitlesPicker = viewModel::openSubtitlesPicker,
            onApplyAudio = viewModel::applyAudioTrack,
            onApplySubtitle = viewModel::applySubtitleTrack,
            backFocusRequester = if (useTvLayout) backFocusRequester else null,
            restartFocusRequester = if (useTvLayout) restartFocusRequester else null,
            nextEpisodeFocusRequester = if (useTvLayout && state.hasNextEpisode) {
                nextEpisodeButtonFocusRequester
            } else {
                null
            },
            audioChipFocusRequester = if (useTvLayout) audioChipFocusRequester else null,
            subtitlesChipFocusRequester = if (useTvLayout) subtitlesChipFocusRequester else null,
            onTrackChipFocusChanged = if (useTvLayout) {
                { focused ->
                    if (focused) {
                        trackChipFocusCount++
                    } else if (trackChipFocusCount > 0) {
                        trackChipFocusCount--
                    }
                }
            } else {
                null
            },
            statusBarTopPadding = statusBarInset,
            navigationBarBottomPadding = navigationBarInset,
        )

        if (!useTvLayout && state.showTracksMenu) {
            FinStreamTracksMenu(
                audioTracks = state.audioTracks.map { it.index to it.label },
                subtitleTracks = state.subtitleTracks.map { it.index to it.label },
                pendingAudioIndex = state.pendingAudioIndex,
                pendingSubtitleIndex = state.pendingSubtitleIndex,
                audioLabel = S(Strings.StringKey.AUDIO),
                subtitlesLabel = S(Strings.StringKey.SUBTITLES),
                okLabel = S(Strings.StringKey.OK),
                subtitlesOffLabel = S(Strings.StringKey.SUBTITLES_OFF),
                onSelectAudio = viewModel::setPendingAudio,
                onSelectSubtitle = viewModel::setPendingSubtitle,
                onConfirm = viewModel::confirmTracksMenu,
                useTvLayout = false,
                audioFirstFocusRequester = tracksMenuFocusRequester,
            )
        }
    }
}

private data class TrackApplyParams(
    val audioTracks: List<com.finstream.shared.model.PlayerAudioTrack>,
    val subtitleTracks: List<com.finstream.shared.model.PlayerSubtitleTrack>,
    val selectedAudioIndex: Int?,
    val selectedSubtitleIndex: Int?,
    val subtitlesDisabled: Boolean,
    val hasSidecarSubtitles: Boolean,
    val isDirectStream: Boolean,
    val tracksGeneration: Int,
)

private fun TrackApplyParams.toSelection() = EngineTrackSelection(
    audioTracks = audioTracks,
    subtitleTracks = subtitleTracks,
    selectedAudioIndex = selectedAudioIndex,
    selectedSubtitleIndex = selectedSubtitleIndex,
    subtitlesDisabled = subtitlesDisabled,
    hasSidecarSubtitles = hasSidecarSubtitles,
)
