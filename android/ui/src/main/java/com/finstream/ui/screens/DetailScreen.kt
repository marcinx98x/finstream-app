package com.finstream.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.finstream.android.core.viewmodel.DetailUiState
import com.finstream.android.core.viewmodel.DetailViewModel
import com.finstream.android.core.viewmodel.MovieDetailPanel
import com.finstream.android.core.viewmodel.MovieSidebarSelection
import com.finstream.android.core.viewmodel.SeriesDetailPanel
import com.finstream.android.core.viewmodel.SeriesSidebarSelection
import com.finstream.designsystem.components.ContentRow
import com.finstream.designsystem.components.MovieExtraItemRow
import com.finstream.designsystem.components.MovieSidebarItem
import com.finstream.designsystem.components.FinStreamMovieExtrasPanel
import com.finstream.designsystem.components.FinStreamSeriesEpisodesPanel
import com.finstream.designsystem.components.FinStreamButtonIcon
import com.finstream.designsystem.components.FinStreamDownloadIcon
import com.finstream.designsystem.components.FinStreamPlayIcon
import com.finstream.designsystem.components.FinStreamTvDetailHero
import com.finstream.designsystem.components.FinStreamTvEpisodeRow
import com.finstream.designsystem.components.PosterItem
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.ui.components.CastIconButton
import com.finstream.ui.components.phoneSystemBarsPadding
import com.finstream.designsystem.components.FinStreamDetailHeader
import com.finstream.designsystem.components.SeriesSidebarSeasonItem
import com.finstream.designsystem.components.SeriesTrailerTile
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.UserRatingState
import com.finstream.shared.model.formatEpisodeCode
import com.finstream.shared.model.isFullyWatched
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.model.TrailerSource
import com.finstream.designsystem.components.FinStreamButtonIconContent
import com.finstream.ui.components.JellyfinTrailerPlayback
import com.finstream.ui.components.MobileDetailHeroMedia
import com.finstream.ui.components.rememberJellyfinTrailerPlayback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.androidx.compose.koinViewModel
import androidx.compose.runtime.rememberCoroutineScope
import com.finstream.android.core.download.DownloadRepository
import com.finstream.android.core.download.DownloadStatus
import com.finstream.android.core.download.progressLabel

@Composable
fun DetailScreen(
    itemId: String,
    preferredSeasonNumber: Int? = null,
    focusEpisodeId: String? = null,
    restoreEpisodesPanel: Boolean? = null,
    playbackRefreshKey: Int = 0,
    onBack: () -> Unit,
    onPlay: (String, Long) -> Unit,
    onDetailNavigate: (itemId: String, preferredSeasonNumber: Int?) -> Unit,
    onWatchTrailer: (TrailerSource, String) -> Unit = { _, _ -> },
    useTvLayout: Boolean = false,
    usePillActionButtons: Boolean = false,
    viewModel: DetailViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val horizontalPadding = if (useTvLayout) FinStreamDimens.NavContentPadding else FinStreamDimens.ScreenPadding

    LaunchedEffect(itemId, preferredSeasonNumber, focusEpisodeId, restoreEpisodesPanel) {
        viewModel.load(itemId, preferredSeasonNumber, focusEpisodeId, restoreEpisodesPanel)
    }

    LaunchedEffect(playbackRefreshKey) {
        if (playbackRefreshKey > 0) {
            viewModel.refreshPlaybackProgress()
        }
    }

    if (useTvLayout && viewModel.isTvDetailSubPanelOpen()) {
        BackHandler {
            when (state.item?.type) {
                JellyfinItemType.Series -> viewModel.closeSeriesEpisodesPanel()
                JellyfinItemType.Movie -> viewModel.closeMovieExtrasPanel()
                else -> Unit
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        when {
            state.isLoading && state.item == null -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = FinStreamColors.Accent,
            )
            state.item != null -> {
                if (useTvLayout) {
                    DetailContentTv(
                        state = state,
                        viewModel = viewModel,
                        horizontalPadding = horizontalPadding,
                        onPlay = onPlay,
                        onWatchTrailer = onWatchTrailer,
                        onDetailNavigate = onDetailNavigate,
                    )
                } else {
                    DetailContentMobile(
                        state = state,
                        viewModel = viewModel,
                        horizontalPadding = horizontalPadding,
                        onBack = onBack,
                        onPlay = onPlay,
                        onWatchTrailer = onWatchTrailer,
                        onDetailNavigate = onDetailNavigate,
                        usePillActionButtons = usePillActionButtons,
                    )
                    val item = state.item!!
                    val (playItemId, startTicks) = resolveDetailPlayTarget(item, state, viewModel)
                    CastIconButton(
                        itemId = playItemId,
                        startTicks = startTicks,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(FinStreamColors.Background.copy(alpha = 0.6f)),
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = state.error ?: S(Strings.StringKey.ERROR_GENERIC),
                        color = FinStreamColors.Accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailContentTv(
    state: DetailUiState,
    viewModel: DetailViewModel,
    horizontalPadding: Dp,
    onPlay: (String, Long) -> Unit,
    onWatchTrailer: (TrailerSource, String) -> Unit,
    onDetailNavigate: (itemId: String, preferredSeasonNumber: Int?) -> Unit,
) {
    val item = state.item ?: return
    if (item.type == JellyfinItemType.Series) {
        when (state.seriesPanel) {
            SeriesDetailPanel.Hero -> DetailContentTvSeriesHero(
                state = state,
                viewModel = viewModel,
                horizontalPadding = horizontalPadding,
                onPlay = onPlay,
                onOpenEpisodesMore = { viewModel.openEpisodesPanel(item.id) },
            )
            SeriesDetailPanel.EpisodesMore -> DetailContentTvSeriesEpisodes(
                state = state,
                viewModel = viewModel,
                horizontalPadding = horizontalPadding,
                onPlay = onPlay,
                onWatchTrailer = onWatchTrailer,
                onDetailNavigate = onDetailNavigate,
            )
        }
        return
    }

    DetailContentTvMovie(
        state = state,
        viewModel = viewModel,
        horizontalPadding = horizontalPadding,
        onPlay = onPlay,
        onWatchTrailer = onWatchTrailer,
        onDetailNavigate = onDetailNavigate,
    )
}

@Composable
private fun DetailContentTvMovie(
    state: DetailUiState,
    viewModel: DetailViewModel,
    horizontalPadding: Dp,
    onPlay: (String, Long) -> Unit,
    onWatchTrailer: (TrailerSource, String) -> Unit,
    onDetailNavigate: (itemId: String, preferredSeasonNumber: Int?) -> Unit,
) {
    when (state.moviePanel) {
        MovieDetailPanel.Hero -> DetailContentTvMovieHero(
            state = state,
            viewModel = viewModel,
            horizontalPadding = horizontalPadding,
            onPlay = onPlay,
            onOpenExtrasMore = viewModel::openMovieExtrasPanel,
        )
        MovieDetailPanel.ExtrasMore -> DetailContentTvMovieExtras(
            state = state,
            viewModel = viewModel,
            horizontalPadding = horizontalPadding,
            onWatchTrailer = onWatchTrailer,
            onDetailNavigate = onDetailNavigate,
        )
    }
}

@Composable
private fun DetailContentTvSeriesHero(
    state: DetailUiState,
    viewModel: DetailViewModel,
    horizontalPadding: Dp,
    onPlay: (String, Long) -> Unit,
    onOpenEpisodesMore: () -> Unit,
) {
    val item = state.item ?: return
    val playTarget = viewModel.resolveSeriesPlayTargetDetailed(state.allSeriesEpisodes)
    val playItemId = playTarget.episodeId.ifBlank { item.id }
    val startTicks = playTarget.startTicks
    val playFocusRequester = remember { FocusRequester() }
    val episodesMoreFocusRequester = remember { FocusRequester() }
    val favoriteFocusRequester = remember { FocusRequester() }
    val ratingLikeFocusRequester = remember { FocusRequester() }
    val ratingWatchedFocusRequester = remember { FocusRequester() }

    LaunchedEffect(item.id) {
        runCatching { playFocusRequester.requestFocus() }
    }

    FinStreamTvDetailHero(
        title = viewModel.detailTitle(item),
        overview = item.overview,
        castLine = viewModel.castLine(item),
        backdropUrl = viewModel.backdropUrl(item),
        logoUrl = viewModel.logoUrl(item),
        metadataParts = viewModel.seriesMetadataParts(item),
        playLabel = viewModel.resolveSeriesPlayLabel(state.allSeriesEpisodes),
        favoriteLabel = if (item.isFavorite) {
            S(Strings.StringKey.FAVORITE_REMOVE)
        } else {
            S(Strings.StringKey.FAVORITE_ADD)
        },
        secondaryActionLabel = S(Strings.StringKey.EPISODES_AND_MORE),
        secondaryActionIcon = FinStreamButtonIcon.EpisodesMore,
        onSecondaryAction = onOpenEpisodesMore,
        isFavorite = item.isFavorite,
        userRatingState = item.userRatingState,
        isPlayed = viewModel.heroIsPlayed(),
        onPlay = { onPlay(playItemId, startTicks) },
        onToggleFavorite = viewModel::toggleFavorite,
        onUserRatingSelected = viewModel::setUserRating,
        onTogglePlayed = viewModel::togglePlayed,
        contentPaddingStart = horizontalPadding,
        playFocusRequester = playFocusRequester,
        secondaryFocusRequester = episodesMoreFocusRequester,
        favoriteFocusRequester = favoriteFocusRequester,
        ratingLikeFocusRequester = ratingLikeFocusRequester,
        ratingWatchedFocusRequester = ratingWatchedFocusRequester,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun DetailContentTvSeriesEpisodes(
    state: DetailUiState,
    viewModel: DetailViewModel,
    horizontalPadding: Dp,
    onPlay: (String, Long) -> Unit,
    onWatchTrailer: (TrailerSource, String) -> Unit,
    onDetailNavigate: (itemId: String, preferredSeasonNumber: Int?) -> Unit,
) {
    val item = state.item ?: return
    val showSeasonSidebar = state.seasons.size > 1
    val trailersSelected = state.sidebarSelection is SeriesSidebarSelection.Trailers
    val collectionSelected = state.sidebarSelection is SeriesSidebarSelection.Collection
    val similarSelected = state.sidebarSelection is SeriesSidebarSelection.Similar
    val trailerSource = state.trailerSource
    val showTrailersEntry = trailerSource != null
    val showCollectionEntry = viewModel.showSeriesCollectionSidebar(state)
    val showSimilarEntry = viewModel.showSeriesSimilarSidebar(state)

    val allEpisodes = viewModel.flatSeriesEpisodes(state)
    val episodeIds = remember(allEpisodes) { allEpisodes.map { it.id } }

    val seasonFocusRequesters = remember(state.seasons.map { it.id }) {
        List(state.seasons.size) { FocusRequester() }
    }
    val trailersFocusRequester = remember { FocusRequester() }
    val collectionFocusRequester = remember { FocusRequester() }
    val similarFocusRequester = remember { FocusRequester() }
    val trailerTileFocusRequester = remember { FocusRequester() }
    val leadEpisodeFocusRequester = remember { FocusRequester() }
    val collectionFocusRequesters = remember(state.collectionItems.map { it.id }) {
        List(state.collectionItems.size) { FocusRequester() }
    }
    val similarFocusRequesters = remember(state.similar.map { it.id }) {
        List(state.similar.size) { FocusRequester() }
    }
    val episodeTailListState = rememberLazyListState()

    var focusedEpisodeIndex by remember { mutableIntStateOf(0) }
    var focusedEpisodeId by remember(item.id, state.focusEpisodeId) {
        mutableStateOf(state.focusEpisodeId)
    }
    var initializedEpisodeFocus by remember(item.id) { mutableStateOf(false) }

    val selectedSeasonIndex = state.seasons.indexOfFirst { it.id == state.selectedSeasonId }
    val selectedSeasonFocusRequester = seasonFocusRequesters.getOrNull(selectedSeasonIndex)
    val leftSidebarFocusRequester = when {
        trailersSelected && showTrailersEntry -> trailersFocusRequester
        collectionSelected && showCollectionEntry -> collectionFocusRequester
        similarSelected -> similarFocusRequester
        showSeasonSidebar -> selectedSeasonFocusRequester ?: seasonFocusRequesters.firstOrNull()
        showTrailersEntry -> trailersFocusRequester
        showCollectionEntry -> collectionFocusRequester
        showSimilarEntry -> similarFocusRequester
        else -> null
    }

    fun jumpToEpisodeIndex(index: Int) {
        if (allEpisodes.isEmpty()) return
        val coerced = index.coerceIn(0, allEpisodes.lastIndex)
        focusedEpisodeIndex = coerced
        focusedEpisodeId = allEpisodes[coerced].id
        viewModel.seasonIdForEpisode(allEpisodes[coerced], state)?.let { seasonId ->
            if (seasonId != state.selectedSeasonId ||
                state.sidebarSelection !is SeriesSidebarSelection.Season
            ) {
                viewModel.highlightSeason(seasonId)
            }
        }
    }

    // Preserve lead episode across partial → full allSeriesEpisodes load; init to play target.
    LaunchedEffect(state.seriesPanel, episodeIds) {
        if (state.seriesPanel != SeriesDetailPanel.EpisodesMore) {
            initializedEpisodeFocus = false
            return@LaunchedEffect
        }
        if (allEpisodes.isEmpty()) return@LaunchedEffect
        val keepId = focusedEpisodeId
        if (keepId != null) {
            val keepIndex = allEpisodes.indexOfFirst { it.id == keepId }
            if (keepIndex >= 0) {
                focusedEpisodeIndex = keepIndex
            } else if (!initializedEpisodeFocus) {
                jumpToEpisodeIndex(viewModel.indexOfPlayTarget(allEpisodes))
                initializedEpisodeFocus = true
            }
        } else {
            jumpToEpisodeIndex(viewModel.indexOfPlayTarget(allEpisodes))
            initializedEpisodeFocus = true
        }
    }

    LaunchedEffect(focusedEpisodeIndex, episodeIds, state.seriesPanel, trailersSelected, collectionSelected, similarSelected) {
        // Sync sidebar highlight when lead rotates (Up/Down / season jump).
        if (state.seriesPanel != SeriesDetailPanel.EpisodesMore) return@LaunchedEffect
        if (trailersSelected || collectionSelected || similarSelected) return@LaunchedEffect
        val episode = allEpisodes.getOrNull(focusedEpisodeIndex) ?: return@LaunchedEffect
        focusedEpisodeId = episode.id
        viewModel.seasonIdForEpisode(episode, state)?.let { seasonId ->
            if (seasonId != state.selectedSeasonId) {
                viewModel.highlightSeason(seasonId)
            }
        }
        episodeTailListState.scrollToItem(0)
    }

    LaunchedEffect(
        state.seriesPanel,
        episodeIds,
        state.collectionItems.map { it.id },
        state.similar.map { it.id },
        trailersSelected,
        collectionSelected,
        similarSelected,
    ) {
        if (state.seriesPanel != SeriesDetailPanel.EpisodesMore) return@LaunchedEffect
        delay(80)
        when {
            collectionSelected && state.collectionItems.isNotEmpty() -> {
                runCatching { collectionFocusRequesters.first().requestFocus() }
            }
            similarSelected && state.similar.isNotEmpty() -> {
                runCatching { similarFocusRequesters.first().requestFocus() }
            }
            trailersSelected && showTrailersEntry -> {
                runCatching { trailerTileFocusRequester.requestFocus() }
            }
            allEpisodes.isNotEmpty() && !similarSelected && !collectionSelected && !trailersSelected -> {
                runCatching { leadEpisodeFocusRequester.requestFocus() }
            }
            showSeasonSidebar -> {
                runCatching {
                    (selectedSeasonFocusRequester ?: seasonFocusRequesters.firstOrNull())?.requestFocus()
                }
            }
            showTrailersEntry -> {
                runCatching { trailersFocusRequester.requestFocus() }
            }
            showCollectionEntry -> {
                runCatching { collectionFocusRequester.requestFocus() }
            }
            showSimilarEntry -> {
                runCatching { similarFocusRequester.requestFocus() }
            }
        }
    }

    LaunchedEffect(trailersSelected) {
        if (trailersSelected && showTrailersEntry) {
            delay(80)
            runCatching { trailerTileFocusRequester.requestFocus() }
        }
    }

    FinStreamSeriesEpisodesPanel(
        title = viewModel.detailTitle(item),
        logoUrl = viewModel.logoUrl(item),
        metadataParts = viewModel.seriesMetadataParts(item),
        seasons = state.seasons.map { season ->
            val completed = state.seasonCompletion[season.id] == true
            SeriesSidebarSeasonItem(
                id = season.id,
                label = viewModel.seasonLabel(season),
                episodeCountLabel = S(Strings.StringKey.SEASON_EPISODE_COUNT)
                    .format(viewModel.episodeCountForSeason(season)),
                completed = completed,
            )
        },
        showSeasonSidebar = showSeasonSidebar,
        selectedSidebarSeasonId = state.selectedSeasonId,
        trailersSelected = trailersSelected,
        trailersLabel = S(Strings.StringKey.TRAILERS_AND_MORE),
        trailersCountLabel = S(Strings.StringKey.TRAILERS_COUNT).format(1),
        showTrailersEntry = showTrailersEntry,
        collectionSelected = collectionSelected,
        collectionLabel = collectionRowTitle(state.collectionTitle),
        collectionCountLabel = S(Strings.StringKey.SERIES_COLLECTION_COUNT).format(state.collectionItems.size),
        showCollectionEntry = showCollectionEntry,
        similarSelected = similarSelected,
        similarLabel = S(Strings.StringKey.SIMILAR_AND_MORE),
        similarCountLabel = S(Strings.StringKey.SIMILAR_COUNT).format(state.similar.size),
        showSimilarEntry = showSimilarEntry,
        onSeasonSelected = { seasonId ->
            viewModel.highlightSeason(seasonId)
            jumpToEpisodeIndex(viewModel.firstEpisodeIndexForSeason(allEpisodes, seasonId))
            runCatching { leadEpisodeFocusRequester.requestFocus() }
        },
        onSeasonTogglePlayed = viewModel::toggleSeasonPlayed,
        onTrailersSelected = viewModel::selectTrailersSidebar,
        onCollectionSelected = viewModel::selectSeriesCollectionSidebar,
        onSimilarSelected = viewModel::selectSeriesSimilarSidebar,
        contentPaddingStart = horizontalPadding,
        seasonFocusRequesters = seasonFocusRequesters,
        trailersFocusRequester = if (showTrailersEntry) trailersFocusRequester else null,
        collectionFocusRequester = if (showCollectionEntry) collectionFocusRequester else null,
        similarFocusRequester = if (showSimilarEntry) similarFocusRequester else null,
        firstEpisodeFocusRequester = leadEpisodeFocusRequester,
        firstCollectionFocusRequester = collectionFocusRequesters.firstOrNull(),
        firstSimilarFocusRequester = similarFocusRequesters.firstOrNull(),
        trailerTileFocusRequester = if (showTrailersEntry) trailerTileFocusRequester else null,
        episodesContent = {
            if (allEpisodes.isEmpty() && !state.isLoading) {
                Text(
                    text = S(Strings.StringKey.NO_EPISODES),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FinStreamColors.TextMuted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else if (allEpisodes.isNotEmpty()) {
                val leadIndex = focusedEpisodeIndex.coerceIn(0, allEpisodes.lastIndex)
                val leadEpisode = allEpisodes[leadIndex]
                val tailEpisodes = allEpisodes.drop(leadIndex + 1)

                Column(modifier = Modifier.fillMaxSize()) {
                    FinStreamTvEpisodeRow(
                        title = leadEpisode.name,
                        overview = leadEpisode.overview,
                        runtimeLabel = viewModel.episodeMetadataParts(leadEpisode)
                            .joinToString(" · ")
                            .ifBlank { null },
                        imageUrl = viewModel.episodeImageUrl(leadEpisode),
                        progress = leadEpisode.partialPlaybackProgress(),
                        watched = leadEpisode.isFullyWatched(),
                        onClick = {
                            onPlay(leadEpisode.id, leadEpisode.resumePlaybackTicks())
                        },
                        onToggleWatched = { viewModel.toggleEpisodePlayed(leadEpisode.id) },
                        horizontalPadding = 0.dp,
                        focusRequester = leadEpisodeFocusRequester,
                        isLeadSlot = true,
                        focusPropertiesBlock = {
                            leftSidebarFocusRequester?.let { left = it }
                        },
                        modifier = Modifier.onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionUp -> {
                                    if (leadIndex > 0) {
                                        jumpToEpisodeIndex(leadIndex - 1)
                                    }
                                    true
                                }
                                Key.DirectionDown -> {
                                    if (leadIndex < allEpisodes.lastIndex) {
                                        jumpToEpisodeIndex(leadIndex + 1)
                                    }
                                    true
                                }
                                else -> false
                            }
                        },
                    )

                    LazyColumn(
                        state = episodeTailListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        itemsIndexed(
                            items = tailEpisodes,
                            key = { _, episode -> episode.id },
                        ) { _, episode ->
                            FinStreamTvEpisodeRow(
                                title = episode.name,
                                overview = episode.overview,
                                runtimeLabel = viewModel.episodeMetadataParts(episode)
                                    .joinToString(" · ")
                                    .ifBlank { null },
                                imageUrl = viewModel.episodeImageUrl(episode),
                                progress = episode.partialPlaybackProgress(),
                                watched = episode.isFullyWatched(),
                                onClick = { onPlay(episode.id, episode.resumePlaybackTicks()) },
                                onToggleWatched = { viewModel.toggleEpisodePlayed(episode.id) },
                                horizontalPadding = 0.dp,
                                focusEnabled = false,
                            )
                        }
                    }
                }
            }
        },
        trailerContent = trailerSource?.let { source ->
            {
                SeriesTrailerTile(
                    title = S(Strings.StringKey.WATCH_TRAILER),
                    backdropUrl = viewModel.backdropUrl(item),
                    onClick = { onWatchTrailer(source, item.name) },
                    focusRequester = trailerTileFocusRequester,
                    focusPropertiesBlock = {
                        left = trailersFocusRequester
                    },
                )
            }
        },
        collectionContent = {
            if (state.collectionItems.isEmpty()) {
                Text(
                    text = S(Strings.StringKey.COLLECTION),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FinStreamColors.TextMuted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(
                        items = state.collectionItems,
                        key = { _, collectionItem -> collectionItem.id },
                    ) { index, collectionItem ->
                        val itemFocus = collectionFocusRequesters.getOrElse(index) { FocusRequester() }
                        MovieExtraItemRow(
                            title = collectionItem.name,
                            imageUrl = viewModel.posterUrl(collectionItem),
                            progress = collectionItem.partialPlaybackProgress(),
                            onClick = { onDetailNavigate(collectionItem.id, null) },
                            focusRequester = itemFocus,
                            focusPropertiesBlock = {
                                leftSidebarFocusRequester?.let { left = it }
                                collectionFocusRequesters.getOrNull(index - 1)?.let { up = it }
                                collectionFocusRequesters.getOrNull(index + 1)?.let { down = it }
                            },
                        )
                    }
                }
            }
        },
        similarContent = {
            if (state.similar.isEmpty()) {
                Text(
                    text = S(Strings.StringKey.SIMILAR),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FinStreamColors.TextMuted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(
                        items = state.similar,
                        key = { _, similarItem -> similarItem.id },
                    ) { index, similarItem ->
                        val itemFocus = similarFocusRequesters.getOrElse(index) { FocusRequester() }
                        MovieExtraItemRow(
                            title = similarItem.name,
                            imageUrl = viewModel.posterUrl(similarItem),
                            progress = similarItem.partialPlaybackProgress(),
                            onClick = { onDetailNavigate(similarItem.id, null) },
                            focusRequester = itemFocus,
                            focusPropertiesBlock = {
                                leftSidebarFocusRequester?.let { left = it }
                                similarFocusRequesters.getOrNull(index - 1)?.let { up = it }
                                similarFocusRequesters.getOrNull(index + 1)?.let { down = it }
                            },
                        )
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun DetailContentTvMovieHero(
    state: DetailUiState,
    viewModel: DetailViewModel,
    horizontalPadding: Dp,
    onPlay: (String, Long) -> Unit,
    onOpenExtrasMore: () -> Unit,
) {
    val item = state.item ?: return
    val (playItemId, startTicks) = resolveDetailPlayTarget(item, state, viewModel)
    val playFocusRequester = remember { FocusRequester() }
    val extrasMoreFocusRequester = remember { FocusRequester() }
    val favoriteFocusRequester = remember { FocusRequester() }
    val ratingLikeFocusRequester = remember { FocusRequester() }
    val ratingWatchedFocusRequester = remember { FocusRequester() }

    LaunchedEffect(item.id) {
        runCatching { playFocusRequester.requestFocus() }
    }

    FinStreamTvDetailHero(
        title = viewModel.detailTitle(item),
        overview = item.overview,
        castLine = viewModel.castLine(item),
        backdropUrl = viewModel.backdropUrl(item),
        logoUrl = viewModel.logoUrl(item),
        metadataParts = viewModel.metadataParts(item),
        playLabel = if (startTicks > 0) S(Strings.StringKey.RESUME) else S(Strings.StringKey.PLAY),
        favoriteLabel = if (item.isFavorite) {
            S(Strings.StringKey.FAVORITE_REMOVE)
        } else {
            S(Strings.StringKey.FAVORITE_ADD)
        },
        secondaryActionLabel = S(Strings.StringKey.TRAILERS_AND_MORE_ENTRY),
        secondaryActionIcon = FinStreamButtonIcon.EpisodesMore,
        onSecondaryAction = onOpenExtrasMore,
        isFavorite = item.isFavorite,
        userRatingState = item.userRatingState,
        isPlayed = viewModel.heroIsPlayed(),
        onPlay = { onPlay(playItemId, startTicks) },
        onToggleFavorite = viewModel::toggleFavorite,
        onUserRatingSelected = viewModel::setUserRating,
        onTogglePlayed = viewModel::togglePlayed,
        contentPaddingStart = horizontalPadding,
        playFocusRequester = playFocusRequester,
        secondaryFocusRequester = extrasMoreFocusRequester,
        favoriteFocusRequester = favoriteFocusRequester,
        ratingLikeFocusRequester = ratingLikeFocusRequester,
        ratingWatchedFocusRequester = ratingWatchedFocusRequester,
        modifier = Modifier.fillMaxSize(),
    )
}

private const val MOVIE_SIDEBAR_TRAILERS = "trailers"
private const val MOVIE_SIDEBAR_COLLECTION = "collection"
private const val MOVIE_SIDEBAR_SIMILAR = "similar"

@Composable
private fun DetailContentTvMovieExtras(
    state: DetailUiState,
    viewModel: DetailViewModel,
    horizontalPadding: Dp,
    onWatchTrailer: (TrailerSource, String) -> Unit,
    onDetailNavigate: (itemId: String, preferredSeasonNumber: Int?) -> Unit,
) {
    val item = state.item ?: return
    val trailerSource = state.trailerSource
    val showTrailers = viewModel.showMovieTrailersSidebar(state)
    val showCollection = viewModel.showMovieCollectionSidebar(state)
    val showSimilar = viewModel.showMovieSimilarSidebar(state)
    val trailersSelected = state.movieSidebarSelection is MovieSidebarSelection.Trailers
    val collectionSelected = state.movieSidebarSelection is MovieSidebarSelection.Collection
    val similarSelected = state.movieSidebarSelection is MovieSidebarSelection.Similar

    val sidebarItems = buildList {
        if (showTrailers) {
            add(
                MovieSidebarItem(
                    id = MOVIE_SIDEBAR_TRAILERS,
                    label = S(Strings.StringKey.TRAILERS_AND_MORE),
                    subtitle = S(Strings.StringKey.TRAILERS_COUNT).format(1),
                ),
            )
        }
        if (showCollection) {
            add(
                MovieSidebarItem(
                    id = MOVIE_SIDEBAR_COLLECTION,
                    label = collectionRowTitle(state.collectionTitle),
                    subtitle = S(Strings.StringKey.COLLECTION_COUNT).format(state.collectionItems.size),
                ),
            )
        }
        if (showSimilar) {
            add(
                MovieSidebarItem(
                    id = MOVIE_SIDEBAR_SIMILAR,
                    label = S(Strings.StringKey.SIMILAR_AND_MORE),
                    subtitle = S(Strings.StringKey.SIMILAR_COUNT).format(state.similar.size),
                ),
            )
        }
    }

    val selectedItemId = when (state.movieSidebarSelection) {
        MovieSidebarSelection.Trailers -> MOVIE_SIDEBAR_TRAILERS
        MovieSidebarSelection.Collection -> MOVIE_SIDEBAR_COLLECTION
        MovieSidebarSelection.Similar -> MOVIE_SIDEBAR_SIMILAR
        null -> sidebarItems.firstOrNull()?.id
    }

    val sidebarFocusRequesters = remember(sidebarItems.map { it.id }) {
        List(sidebarItems.size) { FocusRequester() }
    }
    val trailerTileFocusRequester = remember { FocusRequester() }
    val contentFocusRequesters = remember(
        state.collectionItems.map { it.id },
        state.similar.map { it.id },
        state.movieSidebarSelection,
    ) {
        when (state.movieSidebarSelection) {
            MovieSidebarSelection.Collection -> List(state.collectionItems.size) { FocusRequester() }
            MovieSidebarSelection.Similar -> List(state.similar.size) { FocusRequester() }
            else -> emptyList()
        }
    }

    val selectedSidebarIndex = sidebarItems.indexOfFirst { it.id == selectedItemId }
    val leftSidebarFocusRequester = sidebarFocusRequesters.getOrNull(selectedSidebarIndex)

    LaunchedEffect(state.moviePanel, sidebarItems.map { it.id }, state.movieSidebarSelection) {
        if (state.moviePanel != MovieDetailPanel.ExtrasMore) return@LaunchedEffect
        delay(80)
        when {
            trailersSelected && showTrailers -> {
                runCatching { trailerTileFocusRequester.requestFocus() }
            }
            collectionSelected && state.collectionItems.isNotEmpty() -> {
                runCatching { contentFocusRequesters.first().requestFocus() }
            }
            similarSelected && state.similar.isNotEmpty() -> {
                runCatching { contentFocusRequesters.first().requestFocus() }
            }
            sidebarFocusRequesters.isNotEmpty() -> {
                runCatching {
                    (leftSidebarFocusRequester ?: sidebarFocusRequesters.first()).requestFocus()
                }
            }
        }
    }

    LaunchedEffect(state.movieSidebarSelection) {
        delay(80)
        when (state.movieSidebarSelection) {
            MovieSidebarSelection.Trailers -> if (showTrailers) {
                runCatching { trailerTileFocusRequester.requestFocus() }
            }
            MovieSidebarSelection.Collection -> if (state.collectionItems.isNotEmpty()) {
                runCatching { contentFocusRequesters.first().requestFocus() }
            }
            MovieSidebarSelection.Similar -> if (state.similar.isNotEmpty()) {
                runCatching { contentFocusRequesters.first().requestFocus() }
            }
            null -> Unit
        }
    }

    FinStreamMovieExtrasPanel(
        title = viewModel.detailTitle(item),
        logoUrl = viewModel.logoUrl(item),
        metadataParts = viewModel.metadataParts(item),
        sidebarItems = sidebarItems,
        selectedItemId = selectedItemId,
        isLoading = state.isLoadingMovieExtras && sidebarItems.isEmpty(),
        onItemSelected = { id ->
            when (id) {
                MOVIE_SIDEBAR_TRAILERS -> viewModel.selectMovieTrailersSidebar()
                MOVIE_SIDEBAR_COLLECTION -> viewModel.selectMovieCollectionSidebar()
                MOVIE_SIDEBAR_SIMILAR -> viewModel.selectMovieSimilarSidebar()
            }
        },
        contentPaddingStart = horizontalPadding,
        sidebarFocusRequesters = sidebarFocusRequesters,
        firstContentFocusRequester = when {
            trailersSelected && showTrailers -> trailerTileFocusRequester
            collectionSelected -> contentFocusRequesters.firstOrNull()
            similarSelected -> contentFocusRequesters.firstOrNull()
            else -> null
        },
        content = {
            when (state.movieSidebarSelection) {
                MovieSidebarSelection.Trailers -> {
                    trailerSource?.let { source ->
                        SeriesTrailerTile(
                            title = S(Strings.StringKey.WATCH_TRAILER),
                            backdropUrl = viewModel.backdropUrl(item),
                            onClick = { onWatchTrailer(source, item.name) },
                            focusRequester = trailerTileFocusRequester,
                            focusPropertiesBlock = {
                                leftSidebarFocusRequester?.let { left = it }
                            },
                        )
                    }
                }
                MovieSidebarSelection.Collection -> {
                    if (state.collectionItems.isEmpty() && !state.isLoadingMovieExtras) {
                        Text(
                            text = S(Strings.StringKey.COLLECTION),
                            style = MaterialTheme.typography.bodyLarge,
                            color = FinStreamColors.TextMuted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(
                                items = state.collectionItems,
                                key = { _, collectionItem -> collectionItem.id },
                            ) { index, collectionItem ->
                                val itemFocus = contentFocusRequesters.getOrElse(index) { FocusRequester() }
                                MovieExtraItemRow(
                                    title = collectionItem.name,
                                    imageUrl = viewModel.posterUrl(collectionItem),
                                    progress = collectionItem.partialPlaybackProgress(),
                                    onClick = { onDetailNavigate(collectionItem.id, null) },
                                    focusRequester = itemFocus,
                                    focusPropertiesBlock = {
                                        leftSidebarFocusRequester?.let { left = it }
                                        contentFocusRequesters.getOrNull(index - 1)?.let { up = it }
                                        contentFocusRequesters.getOrNull(index + 1)?.let { down = it }
                                    },
                                )
                            }
                        }
                    }
                }
                MovieSidebarSelection.Similar -> {
                    if (state.similar.isEmpty() && !state.isLoadingMovieExtras) {
                        Text(
                            text = S(Strings.StringKey.SIMILAR),
                            style = MaterialTheme.typography.bodyLarge,
                            color = FinStreamColors.TextMuted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(
                                items = state.similar,
                                key = { _, similarItem -> similarItem.id },
                            ) { index, similarItem ->
                                val itemFocus = contentFocusRequesters.getOrElse(index) { FocusRequester() }
                                MovieExtraItemRow(
                                    title = similarItem.name,
                                    imageUrl = viewModel.posterUrl(similarItem),
                                    progress = similarItem.partialPlaybackProgress(),
                                    onClick = { onDetailNavigate(similarItem.id, null) },
                                    focusRequester = itemFocus,
                                    focusPropertiesBlock = {
                                        leftSidebarFocusRequester?.let { left = it }
                                        contentFocusRequesters.getOrNull(index - 1)?.let { up = it }
                                        contentFocusRequesters.getOrNull(index + 1)?.let { down = it }
                                    },
                                )
                            }
                        }
                    }
                }
                null -> Unit
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailContentMobile(
    state: DetailUiState,
    viewModel: DetailViewModel,
    horizontalPadding: Dp,
    onBack: () -> Unit,
    onPlay: (String, Long) -> Unit,
    onWatchTrailer: (TrailerSource, String) -> Unit,
    onDetailNavigate: (itemId: String, preferredSeasonNumber: Int?) -> Unit,
    usePillActionButtons: Boolean = false,
) {
    val item = state.item ?: return
    val (playItemId, startTicks) = resolveDetailPlayTarget(item, state, viewModel)
    val trailerItemId = state.trailerSource?.trailerItemId

    var showTrailer by remember(trailerItemId) { mutableStateOf(!trailerItemId.isNullOrBlank()) }
    var muted by remember(trailerItemId) { mutableStateOf(true) }
    val activeTrailerId = trailerItemId.takeIf { showTrailer && !it.isNullOrBlank() }

    val playback = rememberJellyfinTrailerPlayback(
        trailerItemId = activeTrailerId,
        muted = muted,
        onPlayingChanged = {},
        onPlaybackEnded = { showTrailer = false },
        onError = { showTrailer = false },
    )

    Box(modifier = Modifier.fillMaxSize().phoneSystemBarsPadding()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = FinStreamDimens.ScreenPadding),
        ) {
            item {
                DetailHeader(
                    state = state,
                    viewModel = viewModel,
                    horizontalPadding = horizontalPadding,
                    useTvLayout = false,
                    playItemId = playItemId,
                    startTicks = startTicks,
                    onPlay = onPlay,
                    onWatchTrailer = onWatchTrailer,
                    onDetailNavigate = onDetailNavigate,
                    playFocusRequester = null,
                    usePillActionButtons = usePillActionButtons,
                    trailerPlayback = playback,
                    trailerMuted = muted,
                    onTrailerToggleMute = { muted = !muted },
                )
            }
        if (item.type == JellyfinItemType.Series) {
            val showEpisodeSection = state.seasons.isNotEmpty() || state.episodes.isNotEmpty()
            val showSeasonSelector = state.seasons.size > 1
            if (showEpisodeSection) {
                item {
                    Text(
                        text = S(Strings.StringKey.EPISODES),
                        style = MaterialTheme.typography.titleLarge,
                        color = FinStreamColors.TextPrimary,
                        modifier = Modifier.padding(
                            start = horizontalPadding,
                            top = FinStreamDimens.RowSpacing,
                            bottom = 8.dp,
                        ),
                    )
                    if (showSeasonSelector) {
                        val selectedSeason = state.seasons.firstOrNull { it.id == state.selectedSeasonId }
                        Row(
                            modifier = Modifier
                                .padding(horizontal = horizontalPadding, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.seasons.forEach { season ->
                                    val completed = state.seasonCompletion[season.id] == true
                                    val selected = season.id == state.selectedSeasonId
                                    val label = buildString {
                                        if (completed) append("✓ ")
                                        append(viewModel.seasonShortLabel(season))
                                    }
                                    MobileSeasonChip(
                                        text = label,
                                        selected = selected,
                                        completed = completed,
                                        onClick = { viewModel.selectSeason(item.id, season.id) },
                                    )
                                }
                            }
                            selectedSeason?.let { season ->
                                val completed = state.seasonCompletion[season.id] == true
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(FinStreamColors.ButtonSecondary)
                                        .clickable { viewModel.toggleSeasonPlayed(season.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FinStreamButtonIconContent(
                                        icon = if (completed) {
                                            FinStreamButtonIcon.EyeOff
                                        } else {
                                            FinStreamButtonIcon.Eye
                                        },
                                        tint = FinStreamColors.TextPrimary,
                                        size = 22.dp,
                                    )
                                }
                            }
                        }
                    }
                }
                items(state.episodes, key = { "${state.selectedSeasonId}_${it.id}" }) { episode ->
                    MobileEpisodeRow(
                        episodeName = "${episode.indexNumber ?: "?"}. ${episode.name}",
                        durationLabel = viewModel.episodeMetadataParts(episode)
                            .joinToString(" · ")
                            .ifBlank { null },
                        overview = episode.overview?.takeIf { it.isNotBlank() },
                        imageUrl = viewModel.episodeImageUrl(episode)
                            ?: viewModel.backdropUrl(episode),
                        progress = episode.partialPlaybackProgress(),
                        watched = episode.isFullyWatched(),
                        horizontalPadding = horizontalPadding,
                        onClick = { onPlay(episode.id, episode.resumePlaybackTicks()) },
                        onToggleWatched = { viewModel.toggleEpisodePlayed(episode.id) },
                        onDownloadClick = {
                            // Handled inside row via repository inject for download state.
                        },
                        episodeId = episode.id,
                    )
                }
            } else if (!state.isLoading) {
                item {
                    Text(
                        text = S(Strings.StringKey.NO_EPISODES),
                        style = MaterialTheme.typography.bodyLarge,
                        color = FinStreamColors.TextMuted,
                        modifier = Modifier.padding(
                            start = horizontalPadding,
                            top = FinStreamDimens.RowSpacing,
                        ),
                    )
                }
            }
        }
        if (item.type == JellyfinItemType.Series && state.collectionItems.size >= 2) {
            item {
                ContentRow(
                    title = collectionRowTitle(state.collectionTitle),
                    items = state.collectionItems.map {
                        PosterItem(
                            id = it.id,
                            title = it.name,
                            imageUrl = viewModel.posterUrl(it),
                            progress = it.partialPlaybackProgress(),
                        )
                    },
                    onItemClick = { onDetailNavigate(it.id, null) },
                    contentPaddingStart = horizontalPadding,
                    modifier = Modifier.padding(vertical = FinStreamDimens.RowSpacing),
                )
            }
        }
        if (item.type == JellyfinItemType.Movie) {
            val showCollectionSection = state.collectionItems.size >= 2
            val showSimilarSection = state.similar.isNotEmpty()
            val showMovieExtrasLoading = state.isLoadingMovieExtras && !showCollectionSection && !showSimilarSection
            val showSimilarLoading = state.isLoadingMovieExtras && !showSimilarSection
            if (showMovieExtrasLoading) {
                item {
                    MovieExtrasLoadingRow(horizontalPadding = horizontalPadding)
                }
            }
            if (showCollectionSection) {
            item {
                ContentRow(
                    title = collectionRowTitle(state.collectionTitle),
                    items = state.collectionItems.map {
                        PosterItem(
                            id = it.id,
                            title = it.name,
                            imageUrl = viewModel.posterUrl(it),
                            progress = it.partialPlaybackProgress(),
                        )
                    },
                    onItemClick = { onDetailNavigate(it.id, null) },
                    contentPaddingStart = horizontalPadding,
                    modifier = Modifier.padding(vertical = FinStreamDimens.RowSpacing),
                )
            }
        }
        if (showSimilarLoading && showCollectionSection) {
            item {
                MovieExtrasLoadingRow(
                    horizontalPadding = horizontalPadding,
                    label = S(Strings.StringKey.SIMILAR),
                )
            }
        }
        if (showSimilarSection) {
            item {
                ContentRow(
                    title = S(Strings.StringKey.SIMILAR),
                    items = state.similar.map {
                        PosterItem(
                            id = it.id,
                            title = it.name,
                            imageUrl = viewModel.posterUrl(it),
                            progress = it.partialPlaybackProgress(),
                        )
                    },
                    onItemClick = { onDetailNavigate(it.id, null) },
                    contentPaddingStart = horizontalPadding,
                    modifier = Modifier.padding(vertical = FinStreamDimens.RowSpacing),
                )
            }
        }
        }
        }
    }
}

@Composable
private fun MovieExtrasLoadingRow(
    horizontalPadding: Dp,
    label: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(vertical = FinStreamDimens.RowSpacing),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(
            color = FinStreamColors.Accent,
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
        )
        Text(
            text = label ?: S(Strings.StringKey.LOADING),
            style = MaterialTheme.typography.bodyMedium,
            color = FinStreamColors.TextMuted,
        )
    }
}

private fun collectionRowTitle(title: String?): String =
    title?.takeIf { it.isNotBlank() } ?: S(Strings.StringKey.COLLECTION)

private fun resolveDetailPlayTarget(
    item: MediaItem,
    state: DetailUiState,
    viewModel: DetailViewModel,
): Pair<String, Long> = when (item.type) {
    JellyfinItemType.Series -> {
        val (episodeId, ticks) = viewModel.resolveSeriesPlayTarget(state.allSeriesEpisodes)
        if (episodeId.isBlank()) item.id to 0L else episodeId to ticks
    }
    else -> item.id to item.resumePlaybackTicks()
}

@Composable
private fun DetailHeader(
    state: DetailUiState,
    viewModel: DetailViewModel,
    horizontalPadding: Dp,
    useTvLayout: Boolean,
    playItemId: String,
    startTicks: Long,
    onPlay: (String, Long) -> Unit,
    onWatchTrailer: (TrailerSource, String) -> Unit,
    onDetailNavigate: (itemId: String, preferredSeasonNumber: Int?) -> Unit,
    playFocusRequester: FocusRequester?,
    favoriteFocusRequester: FocusRequester? = null,
    contentBelowFocusRequester: FocusRequester? = null,
    backdropHeight: Dp = FinStreamDimens.DetailBackdropHeightTv,
    onHeroActionFocused: (() -> Unit)? = null,
    onHeroMoveDown: (() -> Boolean)? = null,
    usePillActionButtons: Boolean = false,
    trailerPlayback: JellyfinTrailerPlayback? = null,
    trailerMuted: Boolean = true,
    onTrailerToggleMute: () -> Unit = {},
) {
    val item = state.item ?: return
    val trailerSource = state.trailerSource
    val downloadRepository: DownloadRepository = koinInject()
    val downloadEntries by downloadRepository.entries.collectAsState()
    val canDownload by downloadRepository.canDownload.collectAsState()
    val scope = rememberCoroutineScope()
    val downloadTargetId = when (item.type) {
        JellyfinItemType.Movie -> item.id
        JellyfinItemType.Series -> when {
            playItemId.isNotBlank() && playItemId != item.id -> playItemId
            else -> state.episodes.firstOrNull()?.id.orEmpty()
        }
        else -> item.id
    }
    val targetDownload = downloadEntries.firstOrNull { it.itemId == downloadTargetId }
    val showDownloadAction = !useTvLayout && (
        canDownload ||
            targetDownload?.status == DownloadStatus.Done ||
            targetDownload?.status == DownloadStatus.Downloading ||
            targetDownload?.status == DownloadStatus.Queued
        )
    val downloadEpisode = if (item.type == JellyfinItemType.Series && downloadTargetId.isNotBlank()) {
        state.allSeriesEpisodes.firstOrNull { it.id == downloadTargetId }
            ?: state.episodes.firstOrNull { it.id == downloadTargetId }
    } else {
        null
    }
    val downloadLabelText = when {
        !showDownloadAction -> null
        targetDownload?.status == DownloadStatus.Downloading ->
            targetDownload.progressLabel()
        targetDownload?.status == DownloadStatus.Done ->
            S(Strings.StringKey.REMOVE_DOWNLOAD)
        downloadEpisode != null ->
            formatEpisodeCode(downloadEpisode)?.let { "${S(Strings.StringKey.DOWNLOAD)} $it" }
                ?: S(Strings.StringKey.DOWNLOAD)
        else -> S(Strings.StringKey.DOWNLOAD)
    }
    FinStreamDetailHeader(
        title = viewModel.detailTitle(item),
        subtitle = viewModel.detailSubtitle(item),
        overview = item.overview,
        castLine = viewModel.castLine(item),
        backdropUrl = viewModel.backdropUrl(item),
        logoUrl = viewModel.logoUrl(item),
        metadataParts = viewModel.metadataParts(item),
        playLabel = if (startTicks > 0) S(Strings.StringKey.RESUME) else S(Strings.StringKey.PLAY),
        playFromStartLabel = S(Strings.StringKey.PLAY_FROM_START),
        favoriteLabel = if (useTvLayout) {
            if (item.isFavorite) {
                S(Strings.StringKey.FAVORITE_REMOVE)
            } else {
                S(Strings.StringKey.FAVORITE_ADD)
            }
        } else {
            S(Strings.StringKey.MY_LIST)
        },
        trailerLabel = if (useTvLayout) {
            trailerSource?.let { S(Strings.StringKey.WATCH_TRAILER) }
        } else {
            null
        },
        seriesLabel = null,
        onPlay = { onPlay(playItemId, startTicks) },
        onPlayFromStart = { onPlay(playItemId, 0) },
        onSeriesClick = null,
        onFavorite = viewModel::toggleFavorite,
        onTrailer = if (useTvLayout) {
            trailerSource?.let { source -> { onWatchTrailer(source, item.name) } }
        } else {
            null
        },
        useTvSizing = useTvLayout,
        contentPaddingStart = horizontalPadding,
        playFocusRequester = playFocusRequester,
        favoriteFocusRequester = favoriteFocusRequester,
        contentBelowFocusRequester = contentBelowFocusRequester,
        backdropHeight = backdropHeight,
        onHeroActionFocused = onHeroActionFocused,
        onHeroMoveDown = onHeroMoveDown,
        usePillActionButtons = usePillActionButtons,
        showPlayFromStart = startTicks > 0,
        isFavorite = item.isFavorite,
        rateLabel = if (!useTvLayout) S(Strings.StringKey.I_LIKE_THIS) else null,
        onUserRatingSelected = if (!useTvLayout) viewModel::setUserRating else null,
        isLiked = item.userRatingState == UserRatingState.Like,
        isPlayed = viewModel.heroIsPlayed(),
        watchedLabel = if (!useTvLayout) {
            if (viewModel.heroIsPlayed()) {
                S(Strings.StringKey.MARK_UNWATCHED)
            } else {
                S(Strings.StringKey.MARK_WATCHED)
            }
        } else {
            null
        },
        onTogglePlayed = if (!useTvLayout) viewModel::togglePlayed else null,
        downloadLabel = downloadLabelText,
        onDownload = if (showDownloadAction) {
            {
                scope.launch {
                    when (item.type) {
                        JellyfinItemType.Movie -> downloadRepository.toggleDownload(item.id)
                        JellyfinItemType.Series -> {
                            val episodeId = downloadTargetId.ifBlank { return@launch }
                            downloadRepository.toggleDownload(episodeId)
                        }
                        else -> downloadRepository.enqueueItem(item.id)
                    }
                }
            }
        } else {
            null
        },
        downloadSeasonLabel = if (showDownloadAction && canDownload && item.type == JellyfinItemType.Series) {
            state.seasons.firstOrNull { it.id == state.selectedSeasonId }
                ?.let { viewModel.seasonLabel(it) }
                ?.let { "${S(Strings.StringKey.DOWNLOAD)} $it" }
        } else {
            null
        },
        onDownloadSeason = if (showDownloadAction && canDownload && item.type == JellyfinItemType.Series &&
            state.seasons.any { it.id == state.selectedSeasonId }
        ) {
            {
                scope.launch {
                    val seasonId = state.selectedSeasonId ?: return@launch
                    downloadRepository.enqueueSeason(item.id, seasonId)
                }
            }
        } else {
            null
        },
        heroMedia = if (!useTvLayout) {
            {
                MobileDetailHeroMedia(
                    title = viewModel.detailTitle(item),
                    backdropUrl = viewModel.backdropUrl(item),
                    playback = trailerPlayback,
                    muted = trailerMuted,
                    onToggleMute = onTrailerToggleMute,
                    renderPlayerInHero = true,
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun MobileEpisodeRow(
    episodeName: String,
    durationLabel: String? = null,
    overview: String? = null,
    imageUrl: String? = null,
    progress: Float? = null,
    watched: Boolean = false,
    horizontalPadding: Dp,
    onClick: () -> Unit,
    episodeId: String,
    onToggleWatched: (() -> Unit)? = null,
    onDownloadClick: () -> Unit = {},
) {
    val downloadRepository: DownloadRepository = koinInject()
    val entries by downloadRepository.entries.collectAsState()
    val canDownload by downloadRepository.canDownload.collectAsState()
    val entry = entries.firstOrNull { it.itemId == episodeId }
    val showEpisodeDownload = canDownload ||
        entry?.status == DownloadStatus.Done ||
        entry?.status == DownloadStatus.Downloading ||
        entry?.status == DownloadStatus.Queued
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 140.dp, height = 78.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(FinStreamColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                if (imageUrl != null) {
                    coil3.compose.AsyncImage(
                        model = imageUrl,
                        contentDescription = episodeName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                FinStreamPlayIcon(
                    size = 28.dp,
                    tint = FinStreamColors.TextPrimary,
                )
                if (watched) {
                    PosterPlaybackIndicator(progress = 0.99f)
                } else {
                    PosterPlaybackIndicator(progress = progress)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episodeName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = FinStreamColors.TextPrimary,
                    maxLines = 2,
                )
                if (durationLabel != null) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = FinStreamColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (entry != null && entry.status == DownloadStatus.Done) {
                    Text(
                        text = S(Strings.StringKey.REMOVE_DOWNLOAD),
                        style = MaterialTheme.typography.labelSmall,
                        color = FinStreamColors.TextSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                } else if (entry != null) {
                    Text(
                        text = entry.progressLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = FinStreamColors.TextSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (onToggleWatched != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(FinStreamColors.ButtonSecondary)
                        .clickable(onClick = onToggleWatched),
                    contentAlignment = Alignment.Center,
                ) {
                    FinStreamButtonIconContent(
                        icon = if (watched) FinStreamButtonIcon.EyeOff else FinStreamButtonIcon.Eye,
                        tint = FinStreamColors.TextPrimary,
                        size = 22.dp,
                    )
                }
            }
            if (showEpisodeDownload) {
                FinStreamDownloadIcon(
                    size = 28.dp,
                    tint = if (entry?.status == DownloadStatus.Done) {
                        FinStreamColors.Accent
                    } else {
                        FinStreamColors.TextPrimary
                    },
                    modifier = Modifier.clickable {
                        scope.launch {
                            downloadRepository.toggleDownload(episodeId)
                            onDownloadClick()
                        }
                    },
                )
            }
        }
        if (!overview.isNullOrBlank()) {
            Text(
                text = overview,
                style = MaterialTheme.typography.bodySmall,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun MobileSeasonChip(
    text: String,
    selected: Boolean,
    completed: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(
                if (selected) FinStreamColors.SurfaceChip else FinStreamColors.Surface,
            )
            .focusableClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                completed -> FinStreamColors.TextMuted
                selected -> FinStreamColors.TextPrimary
                else -> FinStreamColors.TextSecondary
            },
        )
    }
}
