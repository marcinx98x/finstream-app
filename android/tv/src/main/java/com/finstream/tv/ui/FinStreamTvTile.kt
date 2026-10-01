package com.finstream.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.finstream.designsystem.components.FinStreamMetadataLine
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.designsystem.components.BrowseTileSynopsis
import com.finstream.designsystem.components.BrowseTileBadgeLayer
import com.finstream.designsystem.components.CompactTileRibbonOverlay
import com.finstream.designsystem.components.Top10RankImage
import com.finstream.designsystem.components.TileBadgeScale
import com.finstream.designsystem.components.TilePosterLogoOverlay
import com.finstream.designsystem.components.TileTitleLogoSize
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.components.rememberTvFocusState
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.CompactTileRibbon
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.resolveCompactTileRibbon
import com.finstream.shared.model.resolveTileFocusBadges
import com.finstream.shared.model.isFullyWatched
import com.finstream.shared.model.partialPlaybackProgress

@Composable
fun FinStreamTvTile(
    item: MediaItem,
    backdropUrl: String?,
    posterUrl: String?,
    logoUrl: String?,
    metadataParts: List<String>,
    progress: Float?,
    resolveTrailer: suspend (String) -> com.finstream.shared.model.PreviewClipSource?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    newEpisodeSeriesIds: Set<String> = emptySet(),
    showNewEpisodeBadge: Boolean = true,
    isLeadSlot: Boolean = false,
    forceCompact: Boolean = false,
    /** When false, tile is display-only (FinStream tail tiles under a fixed lead focus). */
    focusEnabled: Boolean = true,
    top10RankLabel: String? = null,
    top10Rank: Int? = null,
    isBrowseTargetRow: Boolean = false,
    browseTargetItemId: String? = null,
) {
    val focusState = rememberTvFocusState()
    val isFocused = focusState.isFocused
    val localFocusRequester = remember { FocusRequester() }
    val effectiveFocusRequester = focusRequester ?: localFocusRequester
    val previewController = LocalTrailerPreviewController.current
    val browseMetrics = LocalTvBrowseTileMetrics.current
    val expandPoster = !forceCompact && (isLeadSlot || isFocused)
    val isCompactTile = forceCompact || (!isLeadSlot && !isFocused)
    // Lead slot keeps chrome/trailer even across brief focus blips while content rotates under it.
    val showFocusedChrome = !forceCompact && (isFocused || (isLeadSlot && isBrowseTargetRow))
    val keepTrailerActive = showFocusedChrome ||
        (isBrowseTargetRow && browseTargetItemId == item.id && !forceCompact)

    val hero = buildFocusedBrowseHero(
        item = item,
        backdropUrl = backdropUrl,
        posterUrl = posterUrl,
        logoUrl = logoUrl,
        metadataParts = metadataParts,
    )

    BrowseBackdropOnFocus(
        isFocused = showFocusedChrome,
        hero = hero,
    )

    val trailerState = rememberTileTrailerPreviewState(
        active = previewController != null && keepTrailerActive,
        itemId = item.id,
        resolveTrailer = resolveTrailer,
    )

    // Lead slot is always large while the category is active — no width tween on row switch.
    val imageWidth = if (expandPoster) {
        browseMetrics.focusedWidth
    } else {
        browseMetrics.compactWidth
    }
    val tileProgress = progress ?: item.partialPlaybackProgress()
    val top10Lookup = LocalTop10RankLookup.current
    val compactRibbon = remember(item, newEpisodeSeriesIds, showNewEpisodeBadge, top10Lookup) {
        resolveCompactTileRibbon(
            item = item,
            top10 = top10Lookup,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            labels = Strings.compactTileRibbonLabels(),
            showNewContentBadges = showNewEpisodeBadge,
        )
    }
    val effectiveTop10RankLabel = top10RankLabel
        ?: (compactRibbon as? CompactTileRibbon.Top10)?.label
    val focusBadges = resolveTileFocusBadges(
        item = item,
        newEpisodeSeriesIds = newEpisodeSeriesIds,
        showNewEpisodeBadge = showNewEpisodeBadge,
        top10RankLabel = effectiveTop10RankLabel,
        labelFor = Strings::tileFocusBadgeLabel,
        newContentLabels = Strings.compactTileRibbonLabels(),
    )
    val trailerOwnerId = item.id
    val trailerActuallyPlaying = keepTrailerActive && trailerState.isPlaying
    // Keep poster + focus border until playback actually starts (not merely when URL is resolved).
    val hidePosterForTrailer = trailerActuallyPlaying
    val showPosterOverlay = keepTrailerActive && !trailerActuallyPlaying

    LaunchedEffect(keepTrailerActive, trailerOwnerId) {
        if (!keepTrailerActive) {
            previewController?.clearTileTrailerOverlay(trailerOwnerId)
        }
    }

    // Lead L/P swaps item.id under the same focused tile — kill previous trailer immediately.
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
        // New lead item, clip not ready yet — do not leave the previous title's player up.
        if (clip == null || trailerState.trailerItemIdForItemId != trailerOwnerId) {
            previewController.clearTileTrailerOverlay(trailerOwnerId)
            return@SideEffect
        }
        val position = coordinates.positionInRoot()
        val baseWidth = coordinates.size.width.toFloat()
        val baseHeight = coordinates.size.height.toFloat()
        previewController.setTileTrailerOverlay(
            trailerOwnerId,
            BrowseTileTrailerOverlay(
                ownerId = trailerOwnerId,
                trailerItemId = clip.playbackItemId,
                title = hero.title,
                logoUrl = hero.logoUrl,
                leftPx = position.x,
                topPx = position.y,
                widthPx = baseWidth,
                heightPx = baseHeight,
                focusBadges = focusBadges,
                progress = tileProgress,
                compactRibbon = compactRibbon,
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

    val activationModifier = if (focusEnabled) {
        Modifier.focusableClickable(
            onClick = onClick,
            interactionSource = focusState.interactionSource,
            onFocusChanged = { focused ->
                focusState.isFocused = focused
                onFocusChanged?.invoke(focused)
            },
        )
    } else {
        Modifier
    }

    val rankImageHeight = browseMetrics.compactHeight * 0.75f
    val rankAreaWidth = if (top10Rank != null) rankImageHeight * 0.65f else 0.dp
    val totalTileWidth = imageWidth + rankAreaWidth

    Column(
        modifier = modifier
            .width(totalTileWidth)
            .graphicsLayer { clip = false },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(browseMetrics.compactHeight),
        ) {
            if (top10Rank != null) {
                Top10RankImage(
                    rank = top10Rank,
                    height = rankImageHeight,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }

            Box(
                modifier = Modifier
                    .align(if (top10Rank != null) Alignment.TopEnd else Alignment.TopStart)
                    .width(imageWidth)
                    .fillMaxHeight()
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
                    .then(
                        if (focusEnabled) {
                            Modifier
                                .focusRequester(effectiveFocusRequester)
                                .then(
                                    if (focusPropertiesBlock != null) {
                                        Modifier.focusProperties(focusPropertiesBlock)
                                    } else {
                                        Modifier
                                    },
                                )
                                .then(activationModifier)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (!hidePosterForTrailer) {
                    val imageUrl = if (expandPoster) {
                        backdropUrl ?: posterUrl
                    } else {
                        posterUrl ?: backdropUrl
                    }

                    if (imageUrl != null) {
                        val context = LocalContext.current
                        val density = LocalDensity.current
                        val decodeW = with(density) { imageWidth.roundToPx().coerceAtLeast(1) }
                        val decodeH = with(density) {
                            browseMetrics.compactHeight.roundToPx().coerceAtLeast(1)
                        }
                        AsyncImage(
                            model = remember(imageUrl, decodeW, decodeH) {
                                ImageRequest.Builder(context)
                                    .data(imageUrl)
                                    .size(decodeW, decodeH)
                                    .build()
                            },
                            contentDescription = hero.title,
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

                if (showPosterOverlay) {
                    TilePosterLogoOverlay(
                        title = hero.title,
                        logoUrl = hero.logoUrl,
                        size = TileTitleLogoSize.Focused,
                    )
                } else if (!expandPoster && logoUrl != null) {
                    TilePosterLogoOverlay(
                        title = hero.title,
                        logoUrl = logoUrl,
                        size = TileTitleLogoSize.Compact,
                        showTextFallback = false,
                    )
                }

                if (!hidePosterForTrailer) {
                    if (!showFocusedChrome) {
                        CompactTileRibbonOverlay(
                            ribbon = compactRibbon,
                            scale = TileBadgeScale.Tv,
                        )
                    }
                    BrowseTileBadgeLayer(
                        badges = focusBadges,
                        badgeScale = TileBadgeScale.Tv,
                        showWatchAgainOnly = !showFocusedChrome && item.isFullyWatched() && !isCompactTile,
                        watchAgainLabel = S(Strings.StringKey.WATCH_AGAIN),
                        showFocusBadges = showFocusedChrome,
                    )
                    PosterPlaybackIndicator(progress = tileProgress)
                }
            }
        }

        // Always reserve details height so sibling rows do not jump when focus moves.
        val overlapExtra = browseMetrics.rowSpacing + browseMetrics.compactWidth / 4f
        val density = LocalDensity.current
        Column(
            modifier = Modifier
                .height(FinStreamDimens.TvBrowseDetailsHeight)
                .graphicsLayer {
                    clip = false
                    alpha = if (showFocusedChrome) 1f else 0f
                }
                .layout { measurable, constraints ->
                    val contentWidthPx = with(density) { (imageWidth + overlapExtra).roundToPx() }
                    val offsetPx = with(density) { rankAreaWidth.roundToPx() }
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = contentWidthPx, maxWidth = contentWidthPx)
                    )
                    layout(constraints.maxWidth, placeable.height) {
                        placeable.placeRelative(offsetPx, 0)
                    }
                }
                .padding(top = 8.dp),
        ) {
            FinStreamMetadataLine(
                parts = metadataParts,
                color = FinStreamColors.TextPrimary,
                maxLines = 1,
                reserveSpaceWhenEmpty = true,
            )
            BrowseTileSynopsis(
                overview = item.overview,
                minLines = 2,
                reserveSpaceWhenEmpty = true,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
