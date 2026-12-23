package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.playback.TrickplayFrame
import kotlinx.coroutines.delay

enum class PlayerTracksPickerMode {
    None,
    Audio,
    Subtitles,
}

@Composable
fun FinStreamSkipSegmentsOverlay(
    visible: Boolean,
    showSkipIntro: Boolean,
    showSkipRecap: Boolean,
    showSkipOutro: Boolean,
    skipIntroLabel: String,
    skipRecapLabel: String,
    skipCreditsLabel: String,
    onSkipIntro: () -> Unit,
    onSkipRecap: () -> Unit,
    onSkipOutro: () -> Unit,
    modifier: Modifier = Modifier,
    useTvLayout: Boolean = false,
    progressFocusRequester: FocusRequester? = null,
    tracksFocusRequester: FocusRequester? = null,
    skipIntroFocusRequester: FocusRequester? = null,
    skipRecapFocusRequester: FocusRequester? = null,
    skipOutroFocusRequester: FocusRequester? = null,
    /** Prefer this for Down (e.g. show controls + focus audio). Falls back to tracks/progress. */
    onNavigateDownToChrome: (() -> Boolean)? = null,
    onSkipPillFocusChanged: ((Boolean) -> Unit)? = null,
) {
    if (!visible) return
    if (!showSkipIntro && !showSkipRecap && !showSkipOutro) return

    fun navigateDown(): Boolean {
        if (onNavigateDownToChrome?.invoke() == true) return true
        val target = tracksFocusRequester ?: progressFocusRequester ?: return false
        runCatching { target.requestFocus() }
        return true
    }

    fun downFocusTarget(): FocusRequester? =
        tracksFocusRequester ?: progressFocusRequester

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(2f),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showSkipIntro) {
                FinStreamSkipSegmentPill(
                    text = skipIntroLabel,
                    onClick = onSkipIntro,
                    focusRequester = if (useTvLayout) skipIntroFocusRequester else null,
                    focusPropertiesBlock = if (useTvLayout) {
                        {
                            if (tracksFocusRequester != null) left = tracksFocusRequester
                            if (showSkipRecap && skipRecapFocusRequester != null) {
                                right = skipRecapFocusRequester
                            } else if (showSkipOutro && skipOutroFocusRequester != null) {
                                right = skipOutroFocusRequester
                            }
                            downFocusTarget()?.let { down = it }
                        }
                    } else {
                        null
                    },
                    onNavigateDown = if (useTvLayout) {{ navigateDown() }} else null,
                    onFocusChanged = onSkipPillFocusChanged,
                )
            }
            if (showSkipRecap) {
                FinStreamSkipSegmentPill(
                    text = skipRecapLabel,
                    onClick = onSkipRecap,
                    focusRequester = if (useTvLayout) skipRecapFocusRequester else null,
                    focusPropertiesBlock = if (useTvLayout) {
                        {
                            when {
                                showSkipIntro && skipIntroFocusRequester != null -> left = skipIntroFocusRequester
                                tracksFocusRequester != null -> left = tracksFocusRequester
                            }
                            if (showSkipOutro && skipOutroFocusRequester != null) {
                                right = skipOutroFocusRequester
                            }
                            downFocusTarget()?.let { down = it }
                        }
                    } else {
                        null
                    },
                    onNavigateDown = if (useTvLayout) {{ navigateDown() }} else null,
                    onFocusChanged = onSkipPillFocusChanged,
                )
            }
            if (showSkipOutro) {
                FinStreamSkipSegmentPill(
                    text = skipCreditsLabel,
                    onClick = onSkipOutro,
                    focusRequester = if (useTvLayout) skipOutroFocusRequester else null,
                    focusPropertiesBlock = if (useTvLayout) {
                        {
                            when {
                                showSkipRecap && skipRecapFocusRequester != null -> left = skipRecapFocusRequester
                                showSkipIntro && skipIntroFocusRequester != null -> left = skipIntroFocusRequester
                                tracksFocusRequester != null -> left = tracksFocusRequester
                            }
                            downFocusTarget()?.let { down = it }
                        }
                    } else {
                        null
                    },
                    onNavigateDown = if (useTvLayout) {{ navigateDown() }} else null,
                    onFocusChanged = onSkipPillFocusChanged,
                )
            }
        }
    }
}

@Composable
fun FinStreamNextEpisodeOverlay(
    visible: Boolean,
    nextEpisodeSubtitleLine: String,
    nextEpisodeImageUrl: String?,
    countdownSeconds: Int?,
    nextEpisodeInLabel: String,
    skipCreditsLabel: String,
    onSkipCredits: () -> Unit,
    modifier: Modifier = Modifier,
    useTvLayout: Boolean = false,
    skipCreditsFocusRequester: FocusRequester? = null,
) {
    if (!visible) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(2f),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .clip(RoundedCornerShape(FinStreamDimens.NavPillCorner))
                .background(FinStreamColors.Surface.copy(alpha = 0.92f))
                .border(1.dp, FinStreamColors.TextPrimary.copy(alpha = 0.35f), RoundedCornerShape(FinStreamDimens.NavPillCorner))
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!nextEpisodeImageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = nextEpisodeImageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(if (useTvLayout) 176.dp else 124.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(FinStreamColors.Background),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                if (countdownSeconds != null) {
                    Text(
                        text = "$nextEpisodeInLabel $countdownSeconds",
                        color = FinStreamColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
                if (nextEpisodeSubtitleLine.isNotBlank()) {
                    Text(
                        text = nextEpisodeSubtitleLine,
                        color = FinStreamColors.TextSecondary,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = if (useTvLayout) 320.dp else 240.dp),
                    )
                }
                FinStreamSkipSegmentPill(
                    text = skipCreditsLabel,
                    onClick = onSkipCredits,
                    focusRequester = if (useTvLayout) skipCreditsFocusRequester else null,
                )
            }
        }
    }
}

@Composable
fun FinStreamBingeBreakOverlay(
    visible: Boolean,
    title: String,
    message: String,
    continueLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    useTvLayout: Boolean = false,
    continueFocusRequester: FocusRequester? = null,
) {
    if (!visible) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FinStreamColors.Background.copy(alpha = 0.88f))
            // Consume pointer events so a tap on Continue cannot fall through to the progress bar.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .zIndex(3f),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 48.dp)
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = title,
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
            )
            Text(
                text = message,
                color = FinStreamColors.TextSecondary,
                fontSize = 18.sp,
            )
            FinStreamSkipSegmentPill(
                text = continueLabel,
                onClick = onConfirm,
                focusRequester = if (useTvLayout) continueFocusRequester else null,
            )
        }
    }
}

@Composable
fun FinStreamScrubPreviewBubble(
    visible: Boolean,
    scrubFraction: Float,
    positionMs: Long,
    frame: TrickplayFrame?,
    modifier: Modifier = Modifier,
    bubbleWidth: androidx.compose.ui.unit.Dp = 240.dp,
) {
    if (!visible) return

    val density = LocalDensity.current
    val aspectRatio = frame?.let {
        it.thumbWidthPx.toFloat() / it.thumbHeightPx.toFloat()
    } ?: (16f / 9f)
    val shape = RoundedCornerShape(8.dp)

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
    ) {
        val barWidthPx = with(density) { maxWidth.toPx() }
        val bubbleWidthPx = with(density) { bubbleWidth.toPx() }
        val centerX = (scrubFraction.coerceIn(0f, 1f) * barWidthPx)
            .coerceIn(bubbleWidthPx / 2f, barWidthPx - bubbleWidthPx / 2f)
        val offsetX = with(density) { (centerX - bubbleWidthPx / 2f).toDp() }

        Column(
            modifier = Modifier
                .offset(x = offsetX)
                .width(bubbleWidth)
                .clip(shape)
                .background(FinStreamColors.Surface.copy(alpha = 0.95f))
                .border(1.dp, FinStreamColors.TextPrimary.copy(alpha = 0.35f), shape)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (frame != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .clip(RoundedCornerShape(4.dp))
                        .background(FinStreamColors.ProgressBackground),
                ) {
                    val scale = with(density) { bubbleWidth.toPx() } / frame.thumbWidthPx
                    AsyncImage(
                        model = frame.tileUrl,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .width(with(density) { (frame.tileImageWidthPx * scale).toDp() })
                            .aspectRatio(frame.tileImageWidthPx.toFloat() / frame.tileImageHeightPx)
                            .offset(
                                x = with(density) { (-frame.cropXPx * scale).toDp() },
                                y = with(density) { (-frame.cropYPx * scale).toDp() },
                            ),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Text(
                text = formatPlayerTime(positionMs),
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
fun FinStreamPlayerOverlay(
    visible: Boolean,
    titleLine: String,
    subtitleLine: String,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    bufferedProgress: Float,
    isPaused: Boolean,
    isScrubbing: Boolean = false,
    scrubPreviewFraction: Float? = null,
    scrubPreviewPositionMs: Long = 0L,
    scrubPreviewFrame: TrickplayFrame? = null,
    playLabel: String,
    pauseLabel: String,
    audioSubtitlesLabel: String,
    onTogglePlayPause: () -> Unit,
    onOpenTracksMenu: () -> Unit,
    onSeekToFraction: (Float) -> Unit,
    onScrubStart: () -> Unit = {},
    onScrubPreview: (Float) -> Unit = onSeekToFraction,
    onScrubCommit: (Float) -> Unit = onSeekToFraction,
    modifier: Modifier = Modifier,
    useTvLayout: Boolean = false,
    enableTouchScrubbing: Boolean = false,
    dismissControlsOnTap: Boolean = enableTouchScrubbing,
    onTvDismissControls: () -> Unit = {},
    onSeekBackward: () -> Unit = {},
    onSeekForward: () -> Unit = {},
    onScrubStep: ((Int) -> Unit)? = null,
    onTvScrubCommit: (() -> Unit)? = null,
    progressFocusRequester: FocusRequester? = null,
    playPauseFocusRequester: FocusRequester? = null,
    tracksFocusRequester: FocusRequester? = null,
    firstSkipFocusRequester: FocusRequester? = null,
    logoUrl: String? = null,
    tracksPickerMode: PlayerTracksPickerMode = PlayerTracksPickerMode.None,
    currentAudioLabel: String = "",
    currentSubtitleLabel: String = "",
    showNextEpisodeButton: Boolean = false,
    subtitlesOffLabel: String = "",
    audioTracks: List<Pair<Int, String>> = emptyList(),
    subtitleTracks: List<Pair<Int, String>> = emptyList(),
    selectedAudioIndex: Int? = null,
    selectedSubtitleIndex: Int? = null,
    subtitlesDisabled: Boolean = false,
    onBack: () -> Unit = {},
    onRestart: () -> Unit = {},
    onNextEpisode: () -> Unit = {},
    onOpenAudioPicker: () -> Unit = {},
    onOpenSubtitlesPicker: () -> Unit = {},
    onApplyAudio: (Int) -> Unit = {},
    onApplySubtitle: (Int?) -> Unit = {},
    backFocusRequester: FocusRequester? = null,
    restartFocusRequester: FocusRequester? = null,
    nextEpisodeFocusRequester: FocusRequester? = null,
    audioChipFocusRequester: FocusRequester? = null,
    subtitlesChipFocusRequester: FocusRequester? = null,
    onTrackChipFocusChanged: ((Boolean) -> Unit)? = null,
    statusBarTopPadding: Dp = 0.dp,
    navigationBarBottomPadding: Dp = 0.dp,
    trailingTransport: (@Composable () -> Unit)? = null,
) {
    if (!visible) return

    if (useTvLayout) {
        FinStreamPlayerOverlayTv(
            titleLine = titleLine,
            subtitleLine = subtitleLine,
            logoUrl = logoUrl,
            positionMs = positionMs,
            durationMs = durationMs,
            progress = progress,
            bufferedProgress = bufferedProgress,
            isPaused = isPaused,
            isScrubbing = isScrubbing,
            scrubPreviewFraction = scrubPreviewFraction,
            scrubPreviewPositionMs = scrubPreviewPositionMs,
            scrubPreviewFrame = scrubPreviewFrame,
            tracksPickerMode = tracksPickerMode,
            currentAudioLabel = currentAudioLabel,
            currentSubtitleLabel = currentSubtitleLabel,
            showNextEpisodeButton = showNextEpisodeButton,
            subtitlesOffLabel = subtitlesOffLabel,
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            selectedAudioIndex = selectedAudioIndex,
            selectedSubtitleIndex = selectedSubtitleIndex,
            subtitlesDisabled = subtitlesDisabled,
            onTogglePlayPause = onTogglePlayPause,
            onBack = onBack,
            onRestart = onRestart,
            onNextEpisode = onNextEpisode,
            onOpenAudioPicker = onOpenAudioPicker,
            onOpenSubtitlesPicker = onOpenSubtitlesPicker,
            onApplyAudio = onApplyAudio,
            onApplySubtitle = onApplySubtitle,
            onScrubStart = onScrubStart,
            onScrubPreview = onScrubPreview,
            onScrubCommit = onScrubCommit,
            onSeekBackward = onSeekBackward,
            onSeekForward = onSeekForward,
            onScrubStep = onScrubStep,
            onTvScrubCommit = onTvScrubCommit,
            enableTouchScrubbing = enableTouchScrubbing,
            dismissControlsOnTap = dismissControlsOnTap,
            onTvDismissControls = onTvDismissControls,
            progressFocusRequester = progressFocusRequester,
            playPauseFocusRequester = playPauseFocusRequester,
            backFocusRequester = backFocusRequester,
            restartFocusRequester = restartFocusRequester,
            nextEpisodeFocusRequester = nextEpisodeFocusRequester,
            audioChipFocusRequester = audioChipFocusRequester,
            subtitlesChipFocusRequester = subtitlesChipFocusRequester,
            onTrackChipFocusChanged = onTrackChipFocusChanged,
            firstSkipFocusRequester = firstSkipFocusRequester,
            statusBarTopPadding = statusBarTopPadding,
            navigationBarBottomPadding = navigationBarBottomPadding,
            trailingTransport = trailingTransport,
            modifier = modifier,
        )
        return
    }

    FinStreamPlayerOverlayMobile(
        titleLine = titleLine,
        subtitleLine = subtitleLine,
        positionMs = positionMs,
        durationMs = durationMs,
        progress = progress,
        bufferedProgress = bufferedProgress,
        isPaused = isPaused,
        playLabel = playLabel,
        pauseLabel = pauseLabel,
        audioSubtitlesLabel = audioSubtitlesLabel,
        onTogglePlayPause = onTogglePlayPause,
        onOpenTracksMenu = onOpenTracksMenu,
        onSeekToFraction = onSeekToFraction,
        onScrubStart = onScrubStart,
        onScrubPreview = onScrubPreview,
        onScrubCommit = onScrubCommit,
        enableTouchScrubbing = enableTouchScrubbing,
        dismissControlsOnTap = dismissControlsOnTap,
        onTvDismissControls = onTvDismissControls,
        playPauseFocusRequester = playPauseFocusRequester,
        tracksFocusRequester = tracksFocusRequester,
        statusBarTopPadding = statusBarTopPadding,
        navigationBarBottomPadding = navigationBarBottomPadding,
        modifier = modifier,
    )
}

@Composable
private fun FinStreamPlayerOverlayMobile(
    titleLine: String,
    subtitleLine: String,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    bufferedProgress: Float,
    isPaused: Boolean,
    playLabel: String,
    pauseLabel: String,
    audioSubtitlesLabel: String,
    onTogglePlayPause: () -> Unit,
    onOpenTracksMenu: () -> Unit,
    onSeekToFraction: (Float) -> Unit,
    onScrubStart: () -> Unit,
    onScrubPreview: (Float) -> Unit,
    onScrubCommit: (Float) -> Unit,
    enableTouchScrubbing: Boolean,
    dismissControlsOnTap: Boolean,
    onTvDismissControls: () -> Unit,
    playPauseFocusRequester: FocusRequester?,
    tracksFocusRequester: FocusRequester?,
    statusBarTopPadding: Dp = 0.dp,
    navigationBarBottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = 0.65f),
                            0.18f to Color.Transparent,
                            0.75f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.75f),
                        ),
                    ),
                )
                .then(
                    if (dismissControlsOnTap) {
                        Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onTvDismissControls,
                        )
                    } else {
                        Modifier
                    },
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(
                    start = FinStreamDimens.ScreenPadding,
                    end = FinStreamDimens.ScreenPadding,
                    top = 48.dp + statusBarTopPadding,
                ),
        ) {
            Text(
                text = titleLine,
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitleLine.isNotBlank()) {
                Text(
                    text = subtitleLine,
                    color = FinStreamColors.TextSecondary,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(1f)
                .padding(
                    start = FinStreamDimens.ScreenPadding,
                    end = FinStreamDimens.ScreenPadding,
                    bottom = 24.dp + navigationBarBottomPadding,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatPlayerTime(positionMs),
                    color = FinStreamColors.TextPrimary,
                    fontSize = 14.sp,
                )
                Text(
                    text = formatPlayerTime(durationMs),
                    color = FinStreamColors.TextSecondary,
                    fontSize = 14.sp,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            when {
                enableTouchScrubbing -> {
                    FinStreamTouchProgressBar(
                        progress = progress,
                        bufferedProgress = bufferedProgress,
                        onScrubStart = onScrubStart,
                        onScrubPreview = onScrubPreview,
                        onScrubCommit = onScrubCommit,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> {
                    FinStreamLayeredProgressBar(
                        progress = progress,
                        bufferedProgress = bufferedProgress,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeroPillButton(
                    text = if (isPaused) playLabel else pauseLabel,
                    onClick = onTogglePlayPause,
                    focusRequester = playPauseFocusRequester,
                )
                Spacer(modifier = Modifier.width(12.dp))
                HeroPillButton(
                    text = audioSubtitlesLabel,
                    onClick = onOpenTracksMenu,
                    focusRequester = tracksFocusRequester,
                )
            }
        }
    }
}

@Composable
private fun FinStreamPlayerOverlayTv(
    titleLine: String,
    subtitleLine: String,
    logoUrl: String?,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    bufferedProgress: Float,
    isPaused: Boolean,
    isScrubbing: Boolean,
    scrubPreviewFraction: Float?,
    scrubPreviewPositionMs: Long,
    scrubPreviewFrame: TrickplayFrame?,
    tracksPickerMode: PlayerTracksPickerMode,
    currentAudioLabel: String,
    currentSubtitleLabel: String,
    showNextEpisodeButton: Boolean,
    subtitlesOffLabel: String,
    audioTracks: List<Pair<Int, String>>,
    subtitleTracks: List<Pair<Int, String>>,
    selectedAudioIndex: Int?,
    selectedSubtitleIndex: Int?,
    subtitlesDisabled: Boolean,
    onTogglePlayPause: () -> Unit,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onNextEpisode: () -> Unit,
    onOpenAudioPicker: () -> Unit,
    onOpenSubtitlesPicker: () -> Unit,
    onApplyAudio: (Int) -> Unit,
    onApplySubtitle: (Int?) -> Unit,
    onScrubStart: () -> Unit,
    onScrubPreview: (Float) -> Unit,
    onScrubCommit: (Float) -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onScrubStep: ((Int) -> Unit)?,
    onTvScrubCommit: (() -> Unit)?,
    enableTouchScrubbing: Boolean,
    dismissControlsOnTap: Boolean,
    onTvDismissControls: () -> Unit,
    progressFocusRequester: FocusRequester?,
    playPauseFocusRequester: FocusRequester?,
    backFocusRequester: FocusRequester?,
    restartFocusRequester: FocusRequester?,
    nextEpisodeFocusRequester: FocusRequester?,
    audioChipFocusRequester: FocusRequester?,
    subtitlesChipFocusRequester: FocusRequester?,
    onTrackChipFocusChanged: ((Boolean) -> Unit)? = null,
    firstSkipFocusRequester: FocusRequester?,
    statusBarTopPadding: Dp = 0.dp,
    navigationBarBottomPadding: Dp = 0.dp,
    trailingTransport: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val displayProgress = if (isScrubbing && scrubPreviewFraction != null) {
        scrubPreviewFraction
    } else {
        progress
    }
    val displayPositionMs = if (isScrubbing) scrubPreviewPositionMs else positionMs
    val remainingMs = (durationMs - displayPositionMs).coerceAtLeast(0L)
    val audioPickerFocusRequesters = remember(audioTracks.size, tracksPickerMode) {
        List(audioTracks.size) { FocusRequester() }
    }
    val subtitlePickerFocusRequesters = remember(subtitleTracks.size, tracksPickerMode) {
        List(subtitleTracks.size + 1) { FocusRequester() }
    }

    LaunchedEffect(tracksPickerMode) {
        delay(50)
        when (tracksPickerMode) {
            PlayerTracksPickerMode.Audio -> {
                audioPickerFocusRequesters.firstOrNull()?.let { runCatching { it.requestFocus() } }
            }
            PlayerTracksPickerMode.Subtitles -> {
                subtitlePickerFocusRequesters.firstOrNull()?.let { runCatching { it.requestFocus() } }
            }
            PlayerTracksPickerMode.None -> Unit
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val horizontalPadding = maxWidth * 0.0375f
        val bottomPadding = maxHeight * 0.04f + navigationBarBottomPadding
        val topPadding = maxHeight * 0.03f + statusBarTopPadding
        val controlIconSize = maxWidth * 0.04032f
        val controlIconFocusRingSize = controlIconSize * 1.3f
        val transportSpacing = maxWidth * 0.008f
        val timeMinWidth = maxWidth * 0.05f
        val chipSpacing = maxWidth * 0.006f
        val titleFontSize = with(density) { (maxWidth * 0.0292f).toSp() }
        val subtitleFontSize = with(density) { (maxWidth * 0.0166f).toSp() }
        val timeFontSize = with(density) { (maxWidth * 0.0146f).toSp() }
        val topIconSpacing = maxWidth * 0.003f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = 0.65f),
                            0.18f to Color.Transparent,
                            0.75f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.75f),
                        ),
                    ),
                )
                .then(
                    if (dismissControlsOnTap) {
                        Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onTvDismissControls,
                        )
                    } else {
                        Modifier
                    },
                ),
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = topPadding,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(topIconSpacing)) {
                PlayerIconButton(
                    icon = FinStreamButtonIcon.Back,
                    onClick = onBack,
                    iconSize = controlIconSize,
                    focusRingSize = controlIconFocusRingSize,
                    focusRequester = backFocusRequester,
                    focusPropertiesBlock = {
                        restartFocusRequester?.let { right = it }
                        progressFocusRequester?.let { down = it }
                    },
                )
                PlayerIconButton(
                    icon = FinStreamButtonIcon.Restart,
                    onClick = onRestart,
                    iconSize = controlIconSize,
                    focusRingSize = controlIconFocusRingSize,
                    focusRequester = restartFocusRequester,
                    focusPropertiesBlock = {
                        backFocusRequester?.let { left = it }
                        if (showNextEpisodeButton) {
                            nextEpisodeFocusRequester?.let { right = it }
                        }
                        progressFocusRequester?.let { down = it }
                    },
                )
                if (showNextEpisodeButton) {
                    PlayerIconButton(
                        icon = FinStreamButtonIcon.NextEpisode,
                        onClick = onNextEpisode,
                        iconSize = controlIconSize,
                        focusRingSize = controlIconFocusRingSize,
                        focusRequester = nextEpisodeFocusRequester,
                        focusPropertiesBlock = {
                            restartFocusRequester?.let { left = it }
                            progressFocusRequester?.let { down = it }
                        },
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = titleLine,
                    color = FinStreamColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = titleFontSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitleLine.isNotBlank()) {
                    Text(
                        text = subtitleLine,
                        color = FinStreamColors.TextSecondary,
                        fontSize = subtitleFontSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = transportSpacing * 0.5f),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(1f)
                .padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    bottom = bottomPadding,
                ),
        ) {
            if (tracksPickerMode == PlayerTracksPickerMode.Audio) {
                PlayerTrackPickerRow(
                    items = audioTracks.map { (index, label) ->
                        PlayerTrackPickerItem(
                            label = label,
                            selected = index == selectedAudioIndex,
                            onClick = { onApplyAudio(index) },
                        )
                    },
                    focusRequesters = audioPickerFocusRequesters,
                    downFocusRequester = audioChipFocusRequester,
                    itemSpacing = chipSpacing,
                )
            } else if (tracksPickerMode == PlayerTracksPickerMode.Subtitles) {
                val subtitleItems = subtitleTracks.map { (index, label) ->
                    PlayerTrackPickerItem(
                        label = label,
                        selected = !subtitlesDisabled && index == selectedSubtitleIndex,
                        onClick = { onApplySubtitle(index) },
                    )
                } + PlayerTrackPickerItem(
                    label = subtitlesOffLabel,
                    selected = subtitlesDisabled,
                    onClick = { onApplySubtitle(null) },
                )
                PlayerTrackPickerRow(
                    items = subtitleItems,
                    focusRequesters = subtitlePickerFocusRequesters,
                    downFocusRequester = subtitlesChipFocusRequester,
                    itemSpacing = chipSpacing,
                )
            } else {
                if (isScrubbing && scrubPreviewFraction != null) {
                    FinStreamScrubPreviewBubble(
                        visible = true,
                        scrubFraction = scrubPreviewFraction,
                        positionMs = scrubPreviewPositionMs,
                        frame = scrubPreviewFrame,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerTransportButton(
                        icon = if (isPaused) FinStreamButtonIcon.Play else FinStreamButtonIcon.Pause,
                        onClick = onTogglePlayPause,
                        iconSize = controlIconSize,
                        focusRingSize = controlIconFocusRingSize,
                        focusRequester = playPauseFocusRequester,
                        focusPropertiesBlock = {
                            progressFocusRequester?.let { up = it }
                            audioChipFocusRequester?.let { down = it }
                        },
                        modifier = Modifier.padding(end = transportSpacing),
                    )

                    Text(
                        text = formatPlayerTime(displayPositionMs),
                        color = FinStreamColors.TextPrimary,
                        fontSize = timeFontSize,
                        modifier = Modifier
                            .widthIn(min = timeMinWidth)
                            .padding(end = transportSpacing),
                    )

                    when {
                        enableTouchScrubbing -> {
                            FinStreamTouchProgressBar(
                                progress = displayProgress,
                                bufferedProgress = bufferedProgress,
                                onScrubStart = onScrubStart,
                                onScrubPreview = onScrubPreview,
                                onScrubCommit = onScrubCommit,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        progressFocusRequester != null -> {
                            FinStreamTvProgressBar(
                                progress = displayProgress,
                                bufferedProgress = bufferedProgress,
                                modifier = Modifier.weight(1f),
                                focusRequester = progressFocusRequester,
                                isScrubbing = isScrubbing,
                                focusPropertiesBlock = {
                                    firstSkipFocusRequester?.let { up = it }
                                    (audioChipFocusRequester ?: playPauseFocusRequester)?.let { down = it }
                                },
                                onSeekBackward = onSeekBackward,
                                onSeekForward = onSeekForward,
                                onScrubStep = onScrubStep,
                                onScrubCommit = onTvScrubCommit,
                                onNavigateDown = {
                                    val target = audioChipFocusRequester ?: playPauseFocusRequester
                                    if (target != null) {
                                        runCatching { target.requestFocus() }
                                        true
                                    } else {
                                        false
                                    }
                                },
                            )
                        }
                        else -> {
                            FinStreamLayeredProgressBar(
                                progress = displayProgress,
                                bufferedProgress = bufferedProgress,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Text(
                        text = formatPlayerTime(remainingMs),
                        color = FinStreamColors.TextPrimary,
                        fontSize = timeFontSize,
                        modifier = Modifier
                            .widthIn(min = timeMinWidth)
                            .padding(start = transportSpacing),
                    )
                    trailingTransport?.invoke()
                }

                Spacer(modifier = Modifier.height(transportSpacing * 1.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(chipSpacing, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (currentAudioLabel.isNotBlank()) {
                        PlayerTrackChip(
                            label = currentAudioLabel,
                            onClick = onOpenAudioPicker,
                            focusRequester = audioChipFocusRequester,
                            focusPropertiesBlock = {
                                playPauseFocusRequester?.let { up = it }
                                subtitlesChipFocusRequester?.let { right = it }
                            },
                            onFocusChanged = onTrackChipFocusChanged,
                        )
                    }
                    if (currentSubtitleLabel.isNotBlank()) {
                        PlayerTrackChip(
                            label = currentSubtitleLabel,
                            onClick = onOpenSubtitlesPicker,
                            focusRequester = subtitlesChipFocusRequester,
                            focusPropertiesBlock = {
                                playPauseFocusRequester?.let { up = it }
                                audioChipFocusRequester?.let { left = it }
                            },
                            onFocusChanged = onTrackChipFocusChanged,
                        )
                    }
                }
            }
        }
    }
}

private data class PlayerTrackPickerItem(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun PlayerTransportButton(
    icon: FinStreamButtonIcon,
    onClick: () -> Unit,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    focusRingSize: Dp = iconSize * 1.3f,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = CircleShape

    Box(
        modifier = modifier
            .size(focusRingSize)
            .clip(shape)
            .background(Color.Transparent)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
            ),
        contentAlignment = Alignment.Center,
    ) {
        FinStreamButtonIconContent(
            icon = icon,
            tint = FinStreamColors.TextPrimary,
            size = iconSize,
        )
    }
}

@Composable
private fun PlayerIconButton(
    icon: FinStreamButtonIcon,
    onClick: () -> Unit,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    focusRingSize: Dp = iconSize * 1.3f,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = CircleShape

    Box(
        modifier = modifier
            .size(focusRingSize)
            .clip(shape)
            .background(
                if (isFocused) {
                    FinStreamColors.TextPrimary.copy(alpha = 0.2f)
                } else {
                    Color.Transparent
                },
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
            ),
        contentAlignment = Alignment.Center,
    ) {
        FinStreamButtonIconContent(
            icon = icon,
            tint = FinStreamColors.TextPrimary,
            size = iconSize,
        )
    }
}

@Composable
private fun PlayerTrackChip(
    label: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(FinStreamDimens.NavPillCorner)

    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (isFocused) {
                    FinStreamColors.TextPrimary.copy(alpha = 0.25f)
                } else {
                    FinStreamColors.Surface.copy(alpha = 0.75f)
                },
            )
            .border(
                width = 1.dp,
                color = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextPrimary.copy(alpha = 0.35f),
                shape = shape,
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
                onFocusChanged = onFocusChanged,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            color = FinStreamColors.TextPrimary,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerTrackPickerRow(
    items: List<PlayerTrackPickerItem>,
    focusRequesters: List<FocusRequester>,
    downFocusRequester: FocusRequester?,
    itemSpacing: Dp = 12.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val focusRequester = focusRequesters.getOrNull(index)
            val interactionSource = remember { MutableInteractionSource() }
            val isFocused by interactionSource.collectIsFocusedAsState()
            val shape = RoundedCornerShape(FinStreamDimens.NavPillCorner)

            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(
                        when {
                            item.selected -> FinStreamColors.TextPrimary
                            isFocused -> FinStreamColors.TextPrimary.copy(alpha = 0.25f)
                            else -> FinStreamColors.Surface.copy(alpha = 0.75f)
                        },
                    )
                    .border(
                        width = 1.dp,
                        color = if (isFocused || item.selected) {
                            FinStreamColors.TextPrimary
                        } else {
                            FinStreamColors.TextPrimary.copy(alpha = 0.35f)
                        },
                        shape = shape,
                    )
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .focusProperties {
                        focusRequesters.getOrNull(index - 1)?.let { left = it }
                        focusRequesters.getOrNull(index + 1)?.let { right = it }
                        downFocusRequester?.let { down = it }
                    }
                    .focusableClickable(
                        onClick = item.onClick,
                        interactionSource = interactionSource,
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = if (item.selected) "✓ ${item.label}" else item.label,
                    color = if (item.selected) FinStreamColors.Background else FinStreamColors.TextPrimary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun FinStreamSkipSegmentPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onNavigateDown: (() -> Boolean)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(FinStreamDimens.NavPillCorner)

    Box(
        modifier = modifier
            .clip(shape)
            .background(FinStreamColors.Surface.copy(alpha = 0.92f))
            .border(1.dp, FinStreamColors.TextPrimary.copy(alpha = 0.35f), shape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> onNavigateDown?.invoke() ?: false
                    else -> false
                }
            }
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
                onFocusChanged = onFocusChanged,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = FinStreamColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
    }
}

@Composable
fun FinStreamTracksMenu(
    audioTracks: List<Pair<Int, String>>,
    subtitleTracks: List<Pair<Int, String>>,
    pendingAudioIndex: Int?,
    pendingSubtitleIndex: Int?,
    audioLabel: String,
    subtitlesLabel: String,
    okLabel: String,
    subtitlesOffLabel: String,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int?) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    useTvLayout: Boolean = false,
    audioFirstFocusRequester: FocusRequester? = null,
    subtitlesFirstFocusRequester: FocusRequester? = null,
    okFocusRequester: FocusRequester? = null,
) {
    if (useTvLayout) {
        FinStreamTracksMenuTv(
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            pendingAudioIndex = pendingAudioIndex,
            pendingSubtitleIndex = pendingSubtitleIndex,
            audioLabel = audioLabel,
            subtitlesLabel = subtitlesLabel,
            okLabel = okLabel,
            subtitlesOffLabel = subtitlesOffLabel,
            onSelectAudio = onSelectAudio,
            onSelectSubtitle = onSelectSubtitle,
            onConfirm = onConfirm,
            modifier = modifier,
            audioFirstFocusRequester = audioFirstFocusRequester,
            subtitlesFirstFocusRequester = subtitlesFirstFocusRequester,
            okFocusRequester = okFocusRequester,
        )
    } else {
        FinStreamTracksMenuMobile(
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            pendingAudioIndex = pendingAudioIndex,
            pendingSubtitleIndex = pendingSubtitleIndex,
            audioLabel = audioLabel,
            subtitlesLabel = subtitlesLabel,
            okLabel = okLabel,
            subtitlesOffLabel = subtitlesOffLabel,
            onSelectAudio = onSelectAudio,
            onSelectSubtitle = onSelectSubtitle,
            onConfirm = onConfirm,
            modifier = modifier,
            audioFirstFocusRequester = audioFirstFocusRequester,
        )
    }
}

private enum class ExpandedTracksField {
    None,
    Audio,
    Subtitles,
}

private data class TrackDropdownOption(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun FinStreamTracksMenuTv(
    audioTracks: List<Pair<Int, String>>,
    subtitleTracks: List<Pair<Int, String>>,
    pendingAudioIndex: Int?,
    pendingSubtitleIndex: Int?,
    audioLabel: String,
    subtitlesLabel: String,
    okLabel: String,
    subtitlesOffLabel: String,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int?) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    audioFirstFocusRequester: FocusRequester? = null,
    subtitlesFirstFocusRequester: FocusRequester? = null,
    okFocusRequester: FocusRequester? = null,
) {
    FinStreamTracksMenuPanel(
        panelWidth = 400.dp,
        audioTracks = audioTracks,
        subtitleTracks = subtitleTracks,
        pendingAudioIndex = pendingAudioIndex,
        pendingSubtitleIndex = pendingSubtitleIndex,
        audioLabel = audioLabel,
        subtitlesLabel = subtitlesLabel,
        okLabel = okLabel,
        subtitlesOffLabel = subtitlesOffLabel,
        onSelectAudio = onSelectAudio,
        onSelectSubtitle = onSelectSubtitle,
        onConfirm = onConfirm,
        modifier = modifier,
        audioFirstFocusRequester = audioFirstFocusRequester,
        subtitlesFocusRequester = subtitlesFirstFocusRequester,
        okFocusRequester = okFocusRequester,
    )
}

@Composable
private fun FinStreamTracksMenuMobile(
    audioTracks: List<Pair<Int, String>>,
    subtitleTracks: List<Pair<Int, String>>,
    pendingAudioIndex: Int?,
    pendingSubtitleIndex: Int?,
    audioLabel: String,
    subtitlesLabel: String,
    okLabel: String,
    subtitlesOffLabel: String,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int?) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    audioFirstFocusRequester: FocusRequester? = null,
) {
    FinStreamTracksMenuPanel(
        panelWidth = 320.dp,
        audioTracks = audioTracks,
        subtitleTracks = subtitleTracks,
        pendingAudioIndex = pendingAudioIndex,
        pendingSubtitleIndex = pendingSubtitleIndex,
        audioLabel = audioLabel,
        subtitlesLabel = subtitlesLabel,
        okLabel = okLabel,
        subtitlesOffLabel = subtitlesOffLabel,
        onSelectAudio = onSelectAudio,
        onSelectSubtitle = onSelectSubtitle,
        onConfirm = onConfirm,
        modifier = modifier,
        audioFirstFocusRequester = audioFirstFocusRequester,
    )
}

@Composable
private fun FinStreamTracksMenuPanel(
    panelWidth: androidx.compose.ui.unit.Dp,
    audioTracks: List<Pair<Int, String>>,
    subtitleTracks: List<Pair<Int, String>>,
    pendingAudioIndex: Int?,
    pendingSubtitleIndex: Int?,
    audioLabel: String,
    subtitlesLabel: String,
    okLabel: String,
    subtitlesOffLabel: String,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int?) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    audioFirstFocusRequester: FocusRequester? = null,
    subtitlesFocusRequester: FocusRequester? = null,
    okFocusRequester: FocusRequester? = null,
) {
    val resolvedAudioFocus = audioFirstFocusRequester ?: remember { FocusRequester() }
    val resolvedSubtitlesFocus = subtitlesFocusRequester ?: remember { FocusRequester() }
    val resolvedOkFocus = okFocusRequester ?: remember { FocusRequester() }
    var expandedField by remember { mutableStateOf(ExpandedTracksField.None) }

    val audioValueText = audioTracks.firstOrNull { it.first == pendingAudioIndex }?.second
        ?: audioTracks.firstOrNull()?.second
        ?: "—"
    val subtitleValueText = if (pendingSubtitleIndex == null) {
        subtitlesOffLabel
    } else {
        subtitleTracks.firstOrNull { it.first == pendingSubtitleIndex }?.second ?: subtitlesOffLabel
    }

    PlatformBackHandler(enabled = expandedField != ExpandedTracksField.None) {
        when (expandedField) {
            ExpandedTracksField.Audio -> {
                expandedField = ExpandedTracksField.None
                resolvedAudioFocus.requestFocus()
            }
            ExpandedTracksField.Subtitles -> {
                expandedField = ExpandedTracksField.None
                resolvedSubtitlesFocus.requestFocus()
            }
            ExpandedTracksField.None -> Unit
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(2f)
            .background(Color.Black.copy(alpha = 0.50f)),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(panelWidth)
                .fillMaxSize()
                .background(FinStreamColors.SurfaceElevated.copy(alpha = 0.88f))
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                TracksDropdownField(
                    title = audioLabel,
                    valueText = audioValueText,
                    enabled = audioTracks.isNotEmpty(),
                    expanded = expandedField == ExpandedTracksField.Audio,
                    onExpand = { expandedField = ExpandedTracksField.Audio },
                    onCollapse = { expandedField = ExpandedTracksField.None },
                    onHeaderFocused = {
                        if (expandedField != ExpandedTracksField.Audio) {
                            expandedField = ExpandedTracksField.None
                        }
                    },
                    focusRequester = resolvedAudioFocus,
                    collapsedDownFocusRequester = resolvedSubtitlesFocus,
                    options = audioTracks.map { (index, label) ->
                        TrackDropdownOption(
                            label = label,
                            selected = index == pendingAudioIndex,
                            onClick = { onSelectAudio(index) },
                        )
                    },
                )

                Spacer(modifier = Modifier.height(16.dp))

                TracksDropdownField(
                    title = subtitlesLabel,
                    valueText = subtitleValueText,
                    enabled = true,
                    expanded = expandedField == ExpandedTracksField.Subtitles,
                    onExpand = { expandedField = ExpandedTracksField.Subtitles },
                    onCollapse = { expandedField = ExpandedTracksField.None },
                    onHeaderFocused = {
                        if (expandedField != ExpandedTracksField.Subtitles) {
                            expandedField = ExpandedTracksField.None
                        }
                    },
                    focusRequester = resolvedSubtitlesFocus,
                    collapsedUpFocusRequester = resolvedAudioFocus,
                    collapsedDownFocusRequester = resolvedOkFocus,
                    options = buildList {
                        add(
                            TrackDropdownOption(
                                label = subtitlesOffLabel,
                                selected = pendingSubtitleIndex == null,
                                onClick = { onSelectSubtitle(null) },
                            ),
                        )
                        subtitleTracks.forEach { (index, label) ->
                            add(
                                TrackDropdownOption(
                                    label = label,
                                    selected = index == pendingSubtitleIndex,
                                    onClick = { onSelectSubtitle(index) },
                                ),
                            )
                        }
                    },
                )
            }

            HeroPillButton(
                text = okLabel,
                onClick = onConfirm,
                modifier = Modifier.align(Alignment.End),
                focusRequester = resolvedOkFocus,
                focusPropertiesBlock = {
                    up = resolvedSubtitlesFocus
                },
            )
        }
    }
}

@Composable
private fun TracksDropdownField(
    title: String,
    valueText: String,
    enabled: Boolean,
    expanded: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    focusRequester: FocusRequester,
    options: List<TrackDropdownOption>,
    onHeaderFocused: () -> Unit = {},
    collapsedUpFocusRequester: FocusRequester? = null,
    collapsedDownFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(FinStreamDimens.CornerSmall)
    val optionFocusRequesters = remember(options.size) { List(options.size) { FocusRequester() } }
    val firstOptionFocusRequester = optionFocusRequesters.firstOrNull()
    val fieldSurfaceColor = FinStreamColors.Surface.copy(alpha = 0.85f)
    val fieldFocusedColor = FinStreamColors.SurfaceChip.copy(alpha = 0.92f)

    fun collapseAndFocusHeader() {
        onCollapse()
        focusRequester.requestFocus()
    }

    fun selectOption(option: TrackDropdownOption) {
        option.onClick()
        collapseAndFocusHeader()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = FinStreamColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (isFocused) fieldFocusedColor else fieldSurfaceColor)
                .then(
                    if (isFocused) {
                        Modifier.border(1.dp, FinStreamColors.TextPrimary, shape)
                    } else {
                        Modifier
                    },
                )
                .focusRequester(focusRequester)
                .focusProperties {
                    collapsedUpFocusRequester?.let { up = it }
                    when {
                        expanded && firstOptionFocusRequester != null -> down = firstOptionFocusRequester
                        collapsedDownFocusRequester != null -> down = collapsedDownFocusRequester
                    }
                }
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        onHeaderFocused()
                    }
                }
                .onKeyEvent { event ->
                    if (!enabled) return@onKeyEvent false
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when {
                        event.key == Key.DirectionDown && expanded && firstOptionFocusRequester != null -> {
                            firstOptionFocusRequester.requestFocus()
                            true
                        }
                        event.key == Key.Back && expanded -> {
                            collapseAndFocusHeader()
                            true
                        }
                        else -> false
                    }
                }
                .then(
                    if (enabled) {
                        Modifier.focusableClickable(
                            onClick = {
                                if (!expanded) {
                                    onExpand()
                                } else {
                                    firstOptionFocusRequester?.requestFocus()
                                }
                            },
                            interactionSource = interactionSource,
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = valueText,
                    color = if (enabled) FinStreamColors.TextPrimary else FinStreamColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (expanded) "▲" else "▼",
                    color = FinStreamColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(shape)
                    .background(FinStreamColors.Surface.copy(alpha = 0.85f))
                    .padding(vertical = 4.dp),
            ) {
                options.forEachIndexed { index, option ->
                    TrackMenuRow(
                        label = option.label,
                        selected = option.selected,
                        onClick = { selectOption(option) },
                        onBack = { collapseAndFocusHeader() },
                        focusRequester = optionFocusRequesters[index],
                        focusPropertiesBlock = {
                            up = if (index == 0) focusRequester else optionFocusRequesters[index - 1]
                            when {
                                index < options.lastIndex -> down = optionFocusRequesters[index + 1]
                                collapsedDownFocusRequester != null -> down = collapsedDownFocusRequester
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackMenuRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(FinStreamDimens.CornerSmall)
    val rowBackground = when {
        isFocused -> FinStreamColors.SurfaceChip.copy(alpha = 0.92f)
        selected -> FinStreamColors.Surface.copy(alpha = 0.65f)
        else -> Color.Transparent
    }
    val textColor = when {
        isFocused || selected -> FinStreamColors.TextPrimary
        else -> FinStreamColors.TextSecondary
    }
    val fontWeight = if (isFocused || selected) FontWeight.SemiBold else FontWeight.Normal

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(rowBackground)
            .then(
                if (isFocused) {
                    Modifier.border(1.dp, FinStreamColors.TextPrimary, shape)
                } else {
                    Modifier
                },
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when {
                    event.key == Key.Back -> {
                        onBack?.invoke()
                        true
                    }
                    else -> false
                }
            }
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = fontWeight,
            fontSize = 14.sp,
        )
    }
}

@Composable
fun FinStreamPlayerLoading(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = FinStreamColors.Accent)
    }
}

private fun formatPlayerTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}
