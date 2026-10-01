package com.finstream.tv.ui

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.BrowseTileSynopsis
import com.finstream.designsystem.components.CompactTileRibbonOverlay
import com.finstream.designsystem.components.FinStreamMetadataLine
import com.finstream.designsystem.components.FinStreamProgressBar
import com.finstream.designsystem.components.TileBadgeScale
import com.finstream.designsystem.components.TilePosterLogoOverlay
import com.finstream.designsystem.components.TileTitleLogoSize
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.components.rememberTvFocusState
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.CompactTileRibbon
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.resolveCompactTileRibbon

@Composable
fun FinStreamContinueWatchingCard(
    itemId: String,
    heroTitle: String,
    overview: String?,
    backdropUrl: String?,
    imageUrl: String?,
    logoUrl: String?,
    metadataParts: List<String>,
    playbackPositionTicks: Long,
    primaryLine: String,
    timeLeftLine: String?,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    item: MediaItem? = null,
    newEpisodeSeriesIds: Set<String> = emptySet(),
    resolveTrailer: (suspend (String) -> com.finstream.shared.model.PreviewClipSource?)? = null,
    isBrowseTargetRow: Boolean = false,
    browseTargetItemId: String? = null,
) {
    val focusState = rememberTvFocusState()
    val isFocused = focusState.isFocused
    val browseMetrics = LocalTvBrowseTileMetrics.current
    val localFocusRequester = remember { FocusRequester() }
    val effectiveFocusRequester = focusRequester ?: localFocusRequester
    val previewController = LocalTrailerPreviewController.current
    val top10Lookup = LocalTop10RankLookup.current
    val compactRibbon = remember(item, newEpisodeSeriesIds, top10Lookup) {
        val media = item ?: return@remember null
        resolveCompactTileRibbon(
            item = media,
            top10 = top10Lookup,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            labels = Strings.compactTileRibbonLabels(),
            showNewContentBadges = true,
        )
    }

    val keepTrailerActive = isFocused ||
        (isBrowseTargetRow && browseTargetItemId == itemId)
    val showFocusedChrome = isFocused || keepTrailerActive

    BrowseBackdropOnFocus(
        isFocused = showFocusedChrome,
        hero = FocusedBrowseHero(
            itemId = itemId,
            title = heroTitle,
            overview = overview,
            backdropUrl = backdropUrl ?: imageUrl,
            logoUrl = logoUrl,
            metadataParts = metadataParts,
            playbackPositionTicks = playbackPositionTicks,
        ),
    )

    val trailerState = rememberTileTrailerPreviewState(
        active = previewController != null && resolveTrailer != null && keepTrailerActive,
        itemId = itemId,
        resolveTrailer = resolveTrailer ?: { null },
    )
    val trailerOwnerId = itemId
    val trailerActuallyPlaying = keepTrailerActive && trailerState.isPlaying
    val hidePosterForTrailer = trailerActuallyPlaying
    // Avoid endless "starting" blink when resolve finished with no clip (e.g. movie without LocalTrailer).
    val showPosterOverlay = keepTrailerActive &&
        !trailerActuallyPlaying &&
        (trailerState.previewClip != null || !trailerState.trailerResolveFinished)

    LaunchedEffect(keepTrailerActive, trailerOwnerId) {
        if (!keepTrailerActive) {
            previewController?.clearTileTrailerOverlay(trailerOwnerId)
        }
    }

    DisposableEffect(trailerOwnerId) {
        onDispose {
            previewController?.clearTileTrailerOverlay(trailerOwnerId)
        }
    }

    SideEffect {
        if (keepTrailerActive) {
            previewController?.setTileTrailerPlayingCallback(trailerOwnerId, trailerState::onPlayingChanged)
            previewController?.setTileTrailerEndedCallback(trailerOwnerId, trailerState::onTrailerEnded)
        } else {
            previewController?.setTileTrailerPlayingCallback(trailerOwnerId, null)
            previewController?.setTileTrailerEndedCallback(trailerOwnerId, null)
            previewController?.clearTileTrailerOverlay(trailerOwnerId)
        }
    }

    var posterCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    SideEffect {
        val coordinates = posterCoordinates
        val clip = trailerState.previewClip
        if (!keepTrailerActive || coordinates == null || previewController == null) {
            return@SideEffect
        }
        if (clip == null || trailerState.trailerItemIdForItemId != trailerOwnerId) {
            previewController.clearTileTrailerOverlay(trailerOwnerId)
            return@SideEffect
        }
        val position = coordinates.positionInRoot()
        previewController.setTileTrailerOverlay(
            trailerOwnerId,
            BrowseTileTrailerOverlay(
                ownerId = trailerOwnerId,
                trailerItemId = clip.playbackItemId,
                title = heroTitle,
                logoUrl = logoUrl,
                leftPx = position.x,
                topPx = position.y,
                widthPx = coordinates.size.width.toFloat(),
                heightPx = coordinates.size.height.toFloat(),
                progress = progress,
                compactRibbon = compactRibbon,
                continueWatchingStyle = true,
                startPositionTicks = clip.startPositionTicks,
                maxDurationMs = clip.maxDurationMs,
                reportPlayback = clip.reportPlayback,
            ),
        )
    }

    DisposableEffect(keepTrailerActive, trailerOwnerId) {
        onDispose {
            previewController?.clearTileTrailerOverlay(trailerOwnerId)
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (showFocusedChrome) FinStreamDimens.PosterFocusScale else 1f,
        animationSpec = snap(),
        label = "cwCardScale",
    )

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .width(browseMetrics.continueWatchingWidth)
                .height(browseMetrics.continueWatchingHeight)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
                .onGloballyPositioned { coordinates ->
                    posterCoordinates = coordinates
                }
                .then(
                    if (showFocusedChrome && !trailerActuallyPlaying) {
                        Modifier.border(
                            2.dp,
                            FinStreamColors.TextPrimary,
                            RoundedCornerShape(FinStreamDimens.TileCorner),
                        )
                    } else {
                        Modifier
                    },
                )
                .focusRequester(effectiveFocusRequester)
                .then(if (focusPropertiesBlock != null) Modifier.focusProperties(focusPropertiesBlock) else Modifier)
                .focusableClickable(
                    onClick = onClick,
                    interactionSource = focusState.interactionSource,
                    onFocusChanged = { focused ->
                        focusState.isFocused = focused
                        onFocusChanged?.invoke(focused)
                    },
                ),
        ) {
            if (!hidePosterForTrailer) {
                if (imageUrl != null) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = primaryLine,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(FinStreamColors.SurfaceElevated),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                )
            }

            if (!hidePosterForTrailer && progress != null && progress in 0.01..0.99) {
                FinStreamProgressBar(
                    progress = progress,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            if (showPosterOverlay) {
                TilePosterLogoOverlay(
                    title = heroTitle,
                    logoUrl = logoUrl,
                    size = TileTitleLogoSize.Focused,
                )
            } else if (!hidePosterForTrailer && logoUrl != null) {
                TilePosterLogoOverlay(
                    title = heroTitle,
                    logoUrl = logoUrl,
                    size = TileTitleLogoSize.Compact,
                    showTextFallback = false,
                )
            }

            if (!hidePosterForTrailer && !showFocusedChrome) {
                CompactTileRibbonOverlay(
                    ribbon = compactRibbon,
                    scale = TileBadgeScale.Tv,
                    bottomExtraPadding = if (progress != null && progress in 0.01..0.99) 10.dp else 0.dp,
                )
            }
        }

        // Always reserve details height so sibling rows do not jump when focus moves.
        Column(
            modifier = Modifier
                .width(FinStreamDimens.ContinueWatchingCardWidth)
                .height(FinStreamDimens.TvBrowseDetailsHeight)
                .graphicsLayer { alpha = if (showFocusedChrome) 1f else 0f }
                .padding(top = 6.dp),
        ) {
            FinStreamMetadataLine(
                parts = metadataParts,
                color = FinStreamColors.TextPrimary,
                maxLines = 1,
                reserveSpaceWhenEmpty = true,
            )
            BrowseTileSynopsis(
                overview = overview,
                minLines = 2,
                reserveSpaceWhenEmpty = true,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Text(
            text = primaryLine,
            color = FinStreamColors.TextSecondary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .width(FinStreamDimens.ContinueWatchingCardWidth)
                .padding(top = 6.dp),
        )

        if (timeLeftLine != null) {
            Text(
                text = timeLeftLine,
                color = FinStreamColors.TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(FinStreamDimens.ContinueWatchingCardWidth),
            )
        }
    }
}
