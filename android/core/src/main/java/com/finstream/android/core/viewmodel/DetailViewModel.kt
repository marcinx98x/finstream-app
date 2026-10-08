package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.TrailerSource
import com.finstream.shared.model.UserRatingState
import com.finstream.shared.model.buildContentMetadataParts
import com.finstream.shared.model.isFullyWatched
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.presentation.mergeEpisodePlaybackProgress
import com.finstream.shared.presentation.selectPreferredSeason
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.MovieDetailExtrasResolver
import com.finstream.shared.repository.filterSimilarExcludingCollection
import com.finstream.shared.repository.TrailerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SeriesDetailPanel {
    Hero,
    EpisodesMore,
}

enum class MovieDetailPanel {
    Hero,
    ExtrasMore,
}

sealed class SeriesSidebarSelection {
    data class Season(val seasonId: String) : SeriesSidebarSelection()
    data object Trailers : SeriesSidebarSelection()
    data object Collection : SeriesSidebarSelection()
    data object Similar : SeriesSidebarSelection()
}

sealed class MovieSidebarSelection {
    data object Trailers : MovieSidebarSelection()
    data object Collection : MovieSidebarSelection()
    data object Similar : MovieSidebarSelection()
}

data class SeriesPlayTarget(
    val episodeId: String,
    val startTicks: Long,
    val episode: MediaItem?,
)

data class DetailUiState(
    val isLoading: Boolean = true,
    val item: MediaItem? = null,
    val seasons: List<MediaItem> = emptyList(),
    val episodes: List<MediaItem> = emptyList(),
    val selectedSeasonId: String? = null,
    val seasonCompletion: Map<String, Boolean> = emptyMap(),
    val allSeriesEpisodes: List<MediaItem> = emptyList(),
    val collectionTitle: String? = null,
    val collectionItems: List<MediaItem> = emptyList(),
    val similar: List<MediaItem> = emptyList(),
    val isLoadingMovieExtras: Boolean = false,
    val isLoadingSeriesMetadata: Boolean = false,
    val trailerSource: TrailerSource? = null,
    val seriesPanel: SeriesDetailPanel = SeriesDetailPanel.Hero,
    val sidebarSelection: SeriesSidebarSelection? = null,
    val moviePanel: MovieDetailPanel = MovieDetailPanel.Hero,
    val movieSidebarSelection: MovieSidebarSelection? = null,
    /** Episode opened from Continue Watching / deep link; hero mark-watched targets this only. */
    val focusEpisodeId: String? = null,
    val error: String? = null,
)

class DetailViewModel(
    private val libraryRepository: LibraryRepository,
    private val trailerRepository: TrailerRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    fun refreshPlaybackProgress() {
        val current = _uiState.value
        val itemId = current.item?.id ?: return
        viewModelScope.launch {
            runCatching {
                val freshItem = libraryRepository.getItem(itemId)
                if (_uiState.value.item?.id != itemId) return@launch
                var newState = _uiState.value.copy(item = freshItem)
                if (freshItem.type == JellyfinItemType.Series && newState.selectedSeasonId != null) {
                    val refreshedSeasonEpisodes = loadEpisodesForSeason(
                        seriesId = itemId,
                        seasonId = newState.selectedSeasonId,
                        cachedAllEpisodes = null,
                    )
                    val updatedAll = mergeEpisodePlaybackProgress(
                        newState.allSeriesEpisodes,
                        refreshedSeasonEpisodes,
                    )
                    newState = newState.copy(
                        episodes = refreshedSeasonEpisodes,
                        allSeriesEpisodes = updatedAll,
                        seasonCompletion = if (newState.isLoadingSeriesMetadata) {
                            newState.seasonCompletion
                        } else {
                            buildSeasonCompletion(newState.seasons, updatedAll)
                        },
                    )
                }
                _uiState.value = newState
            }
        }
    }

    fun load(
        itemId: String,
        preferredSeasonNumber: Int? = null,
        focusEpisodeId: String? = null,
        restoreEpisodesPanel: Boolean? = null,
    ) {
        viewModelScope.launch {
            val previousItemId = _uiState.value.item?.id
            val previousPanel = _uiState.value.seriesPanel
            _uiState.value = DetailUiState(isLoading = true)
            runCatching {
                var item = libraryRepository.getItem(itemId)
                var seasonNumber = preferredSeasonNumber
                var resolvedFocusEpisodeId = focusEpisodeId?.takeIf { it.isNotBlank() }
                if (item.type == JellyfinItemType.Episode) {
                    resolvedFocusEpisodeId = resolvedFocusEpisodeId ?: item.id
                    val seriesId = item.seriesId?.takeIf { it.isNotBlank() }
                        ?: error("Episode is not linked to a series")
                    seasonNumber = seasonNumber ?: item.parentIndexNumber
                    item = libraryRepository.getItem(seriesId)
                }
                val resolvedItemId = item.id
                if (item.type == JellyfinItemType.Series) {
                    val fastResult = loadSeriesEpisodesFast(resolvedItemId, seasonNumber)
                    val seriesPanel = when (restoreEpisodesPanel) {
                        true -> SeriesDetailPanel.EpisodesMore
                        false -> SeriesDetailPanel.Hero
                        null -> if (
                            previousPanel == SeriesDetailPanel.EpisodesMore &&
                            previousItemId != null &&
                            (previousItemId == resolvedItemId || previousItemId == itemId)
                        ) {
                            SeriesDetailPanel.EpisodesMore
                        } else {
                            SeriesDetailPanel.Hero
                        }
                    }
                    DetailUiState(
                        isLoading = false,
                        isLoadingSeriesMetadata = true,
                        item = item,
                        seasons = fastResult.seasons,
                        episodes = fastResult.episodes,
                        selectedSeasonId = fastResult.selectedSeasonId,
                        seasonCompletion = emptyMap(),
                        allSeriesEpisodes = fastResult.allEpisodes,
                        seriesPanel = seriesPanel,
                        sidebarSelection = fastResult.selectedSeasonId?.let { SeriesSidebarSelection.Season(it) },
                        focusEpisodeId = resolvedFocusEpisodeId,
                    )
                } else {
                    DetailUiState(
                        isLoading = false,
                        item = item,
                        moviePanel = MovieDetailPanel.Hero,
                    )
                }
            }.onSuccess { state ->
                _uiState.value = state
                state.item?.let { item ->
                    if (item.type == JellyfinItemType.Series) {
                        loadTrailer(item.id, item)
                        loadSeriesEpisodesFull(item.id, state.seasons)
                        loadSimilar(item.id)
                        loadSeriesCollection(item)
                    } else {
                        if (item.type == JellyfinItemType.Movie) {
                            loadMovieExtras(item.id, item)
                            loadTrailer(item.id, item)
                        }
                    }
                }
            }.onFailure { error ->
                _uiState.value = DetailUiState(isLoading = false, error = error.message)
            }
        }
    }

    private fun loadSeriesEpisodesFull(seriesId: String, seasons: List<MediaItem>) {
        viewModelScope.launch {
            runCatching {
                val allEpisodes = sortEpisodes(libraryRepository.getEpisodes(seriesId, null))
                if (_uiState.value.item?.id != seriesId) return@launch
                _uiState.value = _uiState.value.copy(
                    allSeriesEpisodes = allEpisodes,
                    seasonCompletion = buildSeasonCompletion(seasons, allEpisodes),
                    isLoadingSeriesMetadata = false,
                )
            }.onFailure {
                if (_uiState.value.item?.id == seriesId) {
                    _uiState.value = _uiState.value.copy(isLoadingSeriesMetadata = false)
                }
            }
        }
    }

    private fun loadMovieExtras(itemId: String, item: MediaItem) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoadingMovieExtras = true,
                collectionTitle = null,
                collectionItems = emptyList(),
                similar = emptyList(),
            )
            runCatching {
                libraryRepository.loadMovieDetailExtras(item) { collectionRow ->
                    if (_uiState.value.item?.id == itemId) {
                        _uiState.value = _uiState.value.copy(
                            collectionTitle = collectionRow?.title,
                            collectionItems = collectionRow?.items.orEmpty(),
                        )
                    }
                }
            }.onSuccess { result ->
                if (_uiState.value.item?.id == itemId) {
                    _uiState.value = _uiState.value.copy(
                        collectionTitle = result.collectionTitle,
                        collectionItems = result.collectionItems,
                        similar = result.similar,
                        isLoadingMovieExtras = false,
                    )
                }
            }.onFailure {
                if (_uiState.value.item?.id == itemId) {
                    _uiState.value = _uiState.value.copy(isLoadingMovieExtras = false)
                }
            }
        }
    }

    private fun loadTrailer(itemId: String, item: MediaItem) {
        viewModelScope.launch {
            val trailerSource = runCatching {
                trailerRepository.resolveTrailer(item)
            }.getOrNull()
            if (_uiState.value.item?.id == itemId) {
                _uiState.value = _uiState.value.copy(trailerSource = trailerSource)
            }
        }
    }

    private fun loadSimilar(itemId: String) {
        viewModelScope.launch {
            runCatching {
                libraryRepository.getSimilar(itemId).take(MovieDetailExtrasResolver.SIMILAR_LIMIT)
            }.onSuccess { similar ->
                if (_uiState.value.item?.id == itemId) {
                    val filtered = filterSimilarExcludingCollection(
                        similar,
                        _uiState.value.collectionItems,
                    )
                    _uiState.value = _uiState.value.copy(similar = filtered)
                }
            }
        }
    }

    private fun loadSeriesCollection(item: MediaItem) {
        viewModelScope.launch {
            runCatching {
                libraryRepository.getSeriesCollectionRow(item)
            }.onSuccess { row ->
                if (_uiState.value.item?.id == item.id) {
                    val collectionItems = row?.items.orEmpty()
                    _uiState.value = _uiState.value.copy(
                        collectionTitle = row?.title,
                        collectionItems = collectionItems,
                        similar = filterSimilarExcludingCollection(
                            _uiState.value.similar,
                            collectionItems,
                        ),
                    )
                }
            }
        }
    }

    fun selectSeason(seriesId: String, seasonId: String) {
        viewModelScope.launch {
            val state = _uiState.value
            val cachedAll = state.allSeriesEpisodes.takeUnless { state.isLoadingSeriesMetadata }
            val episodes = loadEpisodesForSeason(seriesId, seasonId, cachedAll)
            _uiState.value = _uiState.value.copy(
                selectedSeasonId = seasonId,
                episodes = episodes,
                sidebarSelection = SeriesSidebarSelection.Season(seasonId),
            )
        }
    }

    fun openEpisodesPanel(seriesId: String) {
        val state = _uiState.value
        val seasonId = state.selectedSeasonId ?: state.seasons.firstOrNull()?.id
        _uiState.value = state.copy(
            seriesPanel = SeriesDetailPanel.EpisodesMore,
            sidebarSelection = when {
                seasonId != null -> SeriesSidebarSelection.Season(seasonId)
                state.trailerSource != null -> SeriesSidebarSelection.Trailers
                else -> null
            },
        )
        if (seasonId != null && state.episodes.isEmpty()) {
            selectSeason(seriesId, seasonId)
        }
    }

    fun openSeriesSimilarPanel(seriesId: String) {
        _uiState.value = _uiState.value.copy(
            seriesPanel = SeriesDetailPanel.EpisodesMore,
            sidebarSelection = SeriesSidebarSelection.Similar,
        )
    }

    fun openMovieSimilarPanel() {
        _uiState.value = _uiState.value.copy(
            moviePanel = MovieDetailPanel.ExtrasMore,
            movieSidebarSelection = MovieSidebarSelection.Similar,
        )
    }

    /** TV Episodes panel: highlight season without reloading / filtering the flat episode list. */
    fun highlightSeason(seasonId: String) {
        _uiState.value = _uiState.value.copy(
            selectedSeasonId = seasonId,
            sidebarSelection = SeriesSidebarSelection.Season(seasonId),
        )
    }

    fun selectSidebarSeason(seriesId: String, seasonId: String) {
        highlightSeason(seasonId)
    }

    /** Flat list for TV lead-slot: all seasons when available, else current season episodes. */
    fun flatSeriesEpisodes(state: DetailUiState = _uiState.value): List<MediaItem> =
        state.allSeriesEpisodes.ifEmpty { state.episodes }

    fun indexOfPlayTarget(allEpisodes: List<MediaItem>): Int {
        if (allEpisodes.isEmpty()) return 0
        val targetId = resolveSeriesPlayTargetDetailed(allEpisodes).episode?.id ?: return 0
        return allEpisodes.indexOfFirst { it.id == targetId }.coerceAtLeast(0)
    }

    fun firstEpisodeIndexForSeason(allEpisodes: List<MediaItem>, seasonId: String): Int {
        if (allEpisodes.isEmpty()) return 0
        val seasonNumber = when {
            isVirtualSeasonId(seasonId) -> seasonNumberFromVirtualId(seasonId)
            else -> _uiState.value.seasons.find { it.id == seasonId }?.indexNumber
        } ?: return 0
        val index = allEpisodes.indexOfFirst { it.parentIndexNumber == seasonNumber }
        return if (index >= 0) index else 0
    }

    fun seasonIdForEpisode(episode: MediaItem, state: DetailUiState = _uiState.value): String? {
        val seasonNumber = episode.parentIndexNumber ?: return state.selectedSeasonId
        return state.seasons.firstOrNull { it.indexNumber == seasonNumber }?.id
            ?: state.selectedSeasonId
    }

    fun selectTrailersSidebar() {
        _uiState.value = _uiState.value.copy(sidebarSelection = SeriesSidebarSelection.Trailers)
    }

    fun selectSeriesCollectionSidebar() {
        _uiState.value = _uiState.value.copy(sidebarSelection = SeriesSidebarSelection.Collection)
    }

    fun selectSeriesSimilarSidebar() {
        _uiState.value = _uiState.value.copy(sidebarSelection = SeriesSidebarSelection.Similar)
    }

    fun showSeriesCollectionSidebar(state: DetailUiState = _uiState.value): Boolean =
        state.collectionItems.size >= 2

    fun showSeriesSimilarSidebar(state: DetailUiState = _uiState.value): Boolean = true

    fun openMovieExtrasPanel() {
        val state = _uiState.value
        _uiState.value = state.copy(
            moviePanel = MovieDetailPanel.ExtrasMore,
            movieSidebarSelection = preferredMovieSidebarSelection(state),
        )
    }

    fun closeSeriesEpisodesPanel() {
        if (_uiState.value.seriesPanel == SeriesDetailPanel.EpisodesMore) {
            _uiState.value = _uiState.value.copy(seriesPanel = SeriesDetailPanel.Hero)
        }
    }

    fun closeMovieExtrasPanel() {
        if (_uiState.value.moviePanel == MovieDetailPanel.ExtrasMore) {
            _uiState.value = _uiState.value.copy(moviePanel = MovieDetailPanel.Hero)
        }
    }

    fun isTvDetailSubPanelOpen(): Boolean {
        val state = _uiState.value
        val item = state.item ?: return false
        return when (item.type) {
            JellyfinItemType.Series -> state.seriesPanel == SeriesDetailPanel.EpisodesMore
            JellyfinItemType.Movie -> state.moviePanel == MovieDetailPanel.ExtrasMore
            else -> false
        }
    }

    fun selectMovieTrailersSidebar() {
        _uiState.value = _uiState.value.copy(movieSidebarSelection = MovieSidebarSelection.Trailers)
    }

    fun selectMovieCollectionSidebar() {
        _uiState.value = _uiState.value.copy(movieSidebarSelection = MovieSidebarSelection.Collection)
    }

    fun selectMovieSimilarSidebar() {
        _uiState.value = _uiState.value.copy(movieSidebarSelection = MovieSidebarSelection.Similar)
    }

    fun showMovieCollectionSidebar(state: DetailUiState = _uiState.value): Boolean =
        state.collectionItems.size >= 2

    fun showMovieSimilarSidebar(state: DetailUiState = _uiState.value): Boolean = true

    fun showMovieTrailersSidebar(state: DetailUiState = _uiState.value): Boolean =
        state.trailerSource != null

    private fun preferredMovieSidebarSelection(state: DetailUiState): MovieSidebarSelection? = when {
        showMovieTrailersSidebar(state) -> MovieSidebarSelection.Trailers
        showMovieCollectionSidebar(state) -> MovieSidebarSelection.Collection
        showMovieSimilarSidebar(state) -> MovieSidebarSelection.Similar
        else -> null
    }

    fun episodeCountForSeason(season: MediaItem): Int {
        val state = _uiState.value
        val seasonNumber = season.indexNumber
        if (seasonNumber != null && state.allSeriesEpisodes.isNotEmpty()) {
            val count = state.allSeriesEpisodes.count { it.parentIndexNumber == seasonNumber }
            if (count > 0) return count
        }
        if (season.id == state.selectedSeasonId) {
            return state.episodes.size
        }
        return season.childCount ?: 0
    }

    fun seriesMetadataParts(item: MediaItem): List<String> {
        return buildContentMetadataParts(
            item = item,
            seriesSeasonCount = _uiState.value.seasons.size.takeIf { it > 0 },
        )
    }

    fun episodeMetadataParts(episode: MediaItem, series: MediaItem? = _uiState.value.item): List<String> =
        buildContentMetadataParts(
            item = episode,
            seriesGenres = series?.genres?.takeIf { it.isNotEmpty() },
        )

    fun resolveSeriesPlayTargetDetailed(allEpisodes: List<MediaItem>): SeriesPlayTarget {
        if (allEpisodes.isEmpty()) return SeriesPlayTarget("", 0L, null)
        allEpisodes.firstOrNull { it.partialPlaybackProgress() != null }?.let { episode ->
            return SeriesPlayTarget(episode.id, episode.resumePlaybackTicks(), episode)
        }
        allEpisodes.firstOrNull { !it.isFullyWatched() }?.let { episode ->
            return SeriesPlayTarget(episode.id, 0L, episode)
        }
        val first = allEpisodes.first()
        return SeriesPlayTarget(first.id, 0L, first)
    }

    fun resolveSeriesPlayLabel(allEpisodes: List<MediaItem>): String {
        val target = resolveSeriesPlayTargetDetailed(allEpisodes)
        val episode = target.episode
        if (episode == null) return Strings.get(Strings.StringKey.PLAY)
        val seasonNumber = episode.parentIndexNumber ?: 1
        val episodeNumber = episode.indexNumber ?: 1
        return if (target.startTicks > 0) {
            Strings.get(Strings.StringKey.RESUME_EPISODE).format(seasonNumber, episodeNumber)
        } else {
            Strings.get(Strings.StringKey.PLAY_EPISODE).format(seasonNumber, episodeNumber)
        }
    }

    fun resolveSeriesPlayTarget(allEpisodes: List<MediaItem>): Pair<String, Long> {
        val target = resolveSeriesPlayTargetDetailed(allEpisodes)
        return target.episodeId to target.startTicks
    }

    fun toggleFavorite() {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            runCatching {
                libraryRepository.toggleFavorite(item.id, item.isFavorite, item)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(item = item.copy(isFavorite = !item.isFavorite))
            }
        }
    }

    fun setUserRating(state: UserRatingState) {
        val item = _uiState.value.item ?: return
        val nextState = if (item.userRatingState == state) UserRatingState.None else state
        viewModelScope.launch {
            runCatching {
                libraryRepository.setUserRating(item.id, nextState)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(item = item.copy(userRatingState = nextState))
            }
        }
    }

    fun heroIsPlayed(): Boolean {
        val state = _uiState.value
        val item = state.item ?: return false
        val focusId = state.focusEpisodeId
        if (item.type == JellyfinItemType.Series && focusId != null) {
            val episode = state.allSeriesEpisodes.find { it.id == focusId }
                ?: state.episodes.find { it.id == focusId }
            return episode?.isFullyWatched() == true
        }
        return item.isFullyWatched()
    }

    fun togglePlayed() {
        val state = _uiState.value
        val item = state.item ?: return
        val focusId = state.focusEpisodeId
        if (item.type == JellyfinItemType.Series && focusId != null) {
            toggleEpisodePlayed(focusId)
            return
        }
        val currentlyPlayed = item.isFullyWatched()
        viewModelScope.launch {
            runCatching {
                libraryRepository.togglePlayed(item.id, currentlyPlayed)
            }.onSuccess {
                val updatedItem = item.withPlayedState(!currentlyPlayed)
                var newState = _uiState.value.copy(item = updatedItem)
                if (updatedItem.type == JellyfinItemType.Series) {
                    val markPlayed = !currentlyPlayed
                    val updatedAll = newState.allSeriesEpisodes.map { it.withPlayedState(markPlayed) }
                    val updatedEpisodes = newState.episodes.map { it.withPlayedState(markPlayed) }
                    val updatedSeasons = newState.seasons.map { it.withPlayedState(markPlayed) }
                    newState = newState.copy(
                        episodes = updatedEpisodes,
                        allSeriesEpisodes = updatedAll,
                        seasons = updatedSeasons,
                        seasonCompletion = buildSeasonCompletion(updatedSeasons, updatedAll),
                    )
                }
                _uiState.value = newState
            }
        }
    }

    fun toggleEpisodePlayed(episodeId: String) {
        val current = _uiState.value
        val episode = current.episodes.find { it.id == episodeId }
            ?: current.allSeriesEpisodes.find { it.id == episodeId }
            ?: return
        val currentlyPlayed = episode.isFullyWatched()
        viewModelScope.launch {
            runCatching {
                libraryRepository.togglePlayed(episodeId, currentlyPlayed)
            }.onSuccess {
                val markPlayed = !currentlyPlayed
                val updatedEpisode = episode.withPlayedState(markPlayed)
                val updatedEpisodes = current.episodes.map {
                    if (it.id == episodeId) updatedEpisode else it
                }
                val updatedAll = current.allSeriesEpisodes.map {
                    if (it.id == episodeId) updatedEpisode else it
                }
                _uiState.value = current.copy(
                    episodes = updatedEpisodes,
                    allSeriesEpisodes = updatedAll,
                    seasonCompletion = buildSeasonCompletion(current.seasons, updatedAll),
                )
            }
        }
    }

    fun toggleSeasonPlayed(seasonId: String) {
        val current = _uiState.value
        val season = current.seasons.find { it.id == seasonId } ?: return
        val seasonNumber = season.indexNumber
        val seasonEpisodes = if (seasonNumber != null) {
            current.allSeriesEpisodes.filter { it.parentIndexNumber == seasonNumber }
        } else {
            emptyList()
        }
        val currentlyPlayed = when {
            seasonEpisodes.isNotEmpty() -> seasonEpisodes.all { it.isFullyWatched() }
            else -> season.isFullyWatched()
        }
        val apiItemId = if (isVirtualSeasonId(seasonId)) {
            // Virtual seasons have no Jellyfin id — toggle each episode instead.
            null
        } else {
            seasonId
        }
        viewModelScope.launch {
            runCatching {
                if (apiItemId != null) {
                    libraryRepository.togglePlayed(apiItemId, currentlyPlayed)
                } else {
                    for (ep in seasonEpisodes) {
                        libraryRepository.togglePlayed(ep.id, currentlyPlayed)
                    }
                }
            }.onSuccess {
                val markPlayed = !currentlyPlayed
                val updatedSeasons = current.seasons.map {
                    if (it.id == seasonId) it.withPlayedState(markPlayed) else it
                }
                val updatedAll = current.allSeriesEpisodes.map { ep ->
                    if (seasonNumber != null && ep.parentIndexNumber == seasonNumber) {
                        ep.withPlayedState(markPlayed)
                    } else {
                        ep
                    }
                }
                val updatedEpisodes = current.episodes.map { ep ->
                    if (seasonNumber != null && ep.parentIndexNumber == seasonNumber) {
                        ep.withPlayedState(markPlayed)
                    } else {
                        ep
                    }
                }
                _uiState.value = current.copy(
                    seasons = updatedSeasons,
                    episodes = updatedEpisodes,
                    allSeriesEpisodes = updatedAll,
                    seasonCompletion = buildSeasonCompletion(updatedSeasons, updatedAll),
                )
            }
        }
    }

    private fun MediaItem.withPlayedState(played: Boolean): MediaItem = copy(
        played = played,
        playbackPositionTicks = if (played) runTimeTicks ?: playbackPositionTicks else 0L,
        playedPercentage = if (played) 100.0 else null,
    )

    fun posterUrl(item: MediaItem): String? = libraryRepository.posterUrl(item)
    fun episodeImageUrl(episode: MediaItem): String? = posterUrl(episode)
    fun backdropUrl(item: MediaItem): String? = libraryRepository.backdropUrl(item, 1080)
    fun logoUrl(item: MediaItem): String? = libraryRepository.logoUrl(item)

    fun seasonLabel(season: MediaItem): String =
        season.indexNumber?.let { "${Strings.get(Strings.StringKey.SEASON)} $it" }
            ?: season.name.ifBlank { "?" }

    fun seasonShortLabel(season: MediaItem): String =
        season.indexNumber?.let { "S$it" }
            ?: season.name.ifBlank { "?" }

    fun detailTitle(item: MediaItem): String = when (item.type) {
        JellyfinItemType.Episode -> item.seriesName?.takeIf { it.isNotBlank() } ?: item.name
        else -> item.name
    }

    fun detailSubtitle(item: MediaItem): String? {
        if (item.type != JellyfinItemType.Episode) return null
        val season = item.parentIndexNumber
        val episode = item.indexNumber
        val code = if (season != null && episode != null) {
            Strings.get(Strings.StringKey.SEASON_EPISODE).format(season, episode)
        } else {
            null
        }
        return when {
            code != null && item.name.isNotBlank() -> "$code · ${item.name}"
            code != null -> code
            else -> item.name.takeIf { it.isNotBlank() }
        }
    }

    fun seriesNavigationTarget(item: MediaItem): String? =
        item.seriesId?.takeIf { it.isNotBlank() && item.type == JellyfinItemType.Episode }

    fun episodeSeriesSeasonNumber(item: MediaItem): Int? =
        item.parentIndexNumber?.takeIf { item.type == JellyfinItemType.Episode }

    fun castLine(item: MediaItem): String? {
        val names = item.people.mapNotNull { it.name }.take(3)
        if (names.isEmpty()) return null
        return "${Strings.get(Strings.StringKey.CAST)}: ${names.joinToString(", ")}"
    }

    fun metadataParts(item: MediaItem): List<String> = buildContentMetadataParts(
        item = item,
        seriesSeasonCount = when (item.type) {
            JellyfinItemType.Series -> _uiState.value.seasons.size.takeIf { it > 0 }
            else -> null
        },
        seriesGenres = when (item.type) {
            JellyfinItemType.Episode -> _uiState.value.item
                ?.takeIf { it.type == JellyfinItemType.Series }
                ?.genres
                ?.takeIf { it.isNotEmpty() }
            else -> null
        },
    )

    private data class SeriesLoadResult(
        val seasons: List<MediaItem>,
        val episodes: List<MediaItem>,
        val selectedSeasonId: String?,
        val seasonCompletion: Map<String, Boolean>,
        val allEpisodes: List<MediaItem>,
    )

    private suspend fun loadSeriesEpisodesFast(
        seriesId: String,
        preferredSeasonNumber: Int?,
    ): SeriesLoadResult {
        val seasons = sortSeasons(libraryRepository.getSeasons(seriesId))
        if (seasons.isNotEmpty()) {
            val selectedSeason = selectPreferredSeason(seasons, preferredSeasonNumber) ?: seasons.first()
            val episodes = sortEpisodes(libraryRepository.getEpisodes(seriesId, selectedSeason.id))
            return SeriesLoadResult(
                seasons = seasons,
                episodes = episodes,
                selectedSeasonId = selectedSeason.id,
                seasonCompletion = emptyMap(),
                allEpisodes = episodes,
            )
        }

        val allEpisodes = sortEpisodes(libraryRepository.getEpisodes(seriesId, null))
        if (allEpisodes.isEmpty()) {
            return SeriesLoadResult(emptyList(), emptyList(), null, emptyMap(), emptyList())
        }

        val seasonNumbers = allEpisodes.mapNotNull { it.parentIndexNumber }.distinct().sorted()
        if (seasonNumbers.size > 1) {
            val virtualSeasons = seasonNumbers.map(::virtualSeason)
            val targetSeasonNumber = preferredSeasonNumber?.takeIf { it in seasonNumbers }
                ?: seasonNumbers.first()
            val selectedSeasonId = virtualSeasonId(targetSeasonNumber)
            val episodes = allEpisodes.filter { it.parentIndexNumber == targetSeasonNumber }
            return SeriesLoadResult(
                seasons = virtualSeasons,
                episodes = episodes,
                selectedSeasonId = selectedSeasonId,
                seasonCompletion = emptyMap(),
                allEpisodes = episodes,
            )
        }

        return SeriesLoadResult(emptyList(), allEpisodes, null, emptyMap(), allEpisodes)
    }

    private suspend fun episodesForSeason(
        season: MediaItem,
        cachedAllEpisodes: List<MediaItem>?,
        seriesId: String,
    ): List<MediaItem> {
        if (isVirtualSeasonId(season.id)) {
            val seasonNumber = season.indexNumber ?: return emptyList()
            val all = cachedAllEpisodes ?: sortEpisodes(libraryRepository.getEpisodes(seriesId, null))
            return all.filter { it.parentIndexNumber == seasonNumber }
        }
        if (cachedAllEpisodes != null && season.indexNumber != null) {
            val filtered = cachedAllEpisodes.filter { it.parentIndexNumber == season.indexNumber }
            if (filtered.isNotEmpty()) return filtered
        }
        return sortEpisodes(libraryRepository.getEpisodes(seriesId, season.id))
    }

    private fun buildSeasonCompletion(
        seasons: List<MediaItem>,
        allEpisodes: List<MediaItem>,
    ): Map<String, Boolean> = seasons.associate { season ->
        val seasonNumber = season.indexNumber
        val episodes = if (seasonNumber != null) {
            allEpisodes.filter { it.parentIndexNumber == seasonNumber }
        } else {
            emptyList()
        }
        val completed = when {
            episodes.isNotEmpty() -> episodes.all { it.isFullyWatched() }
            else -> season.played
        }
        season.id to completed
    }

    private suspend fun loadEpisodesForSeason(
        seriesId: String,
        seasonId: String,
        cachedAllEpisodes: List<MediaItem>? = null,
    ): List<MediaItem> {
        if (isVirtualSeasonId(seasonId)) {
            val seasonNumber = seasonNumberFromVirtualId(seasonId) ?: return emptyList()
            val all = cachedAllEpisodes ?: sortEpisodes(libraryRepository.getEpisodes(seriesId, null))
            return sortEpisodes(all.filter { it.parentIndexNumber == seasonNumber })
        }
        val season = _uiState.value.seasons.find { it.id == seasonId }
        if (season != null && cachedAllEpisodes != null) {
            return episodesForSeason(season, cachedAllEpisodes, seriesId)
        }
        return sortEpisodes(libraryRepository.getEpisodes(seriesId, seasonId))
    }

    private fun sortSeasons(seasons: List<MediaItem>): List<MediaItem> =
        seasons.sortedBy { it.indexNumber ?: Int.MAX_VALUE }

    private fun sortEpisodes(episodes: List<MediaItem>): List<MediaItem> =
        episodes.sortedWith(
            compareBy<MediaItem> { it.parentIndexNumber ?: Int.MAX_VALUE }
                .thenBy { it.indexNumber ?: Int.MAX_VALUE },
        )

    private fun virtualSeasonId(seasonNumber: Int): String = "virtual:$seasonNumber"

    private fun isVirtualSeasonId(seasonId: String): Boolean = seasonId.startsWith("virtual:")

    private fun seasonNumberFromVirtualId(seasonId: String): Int? =
        seasonId.removePrefix("virtual:").toIntOrNull()

    private fun virtualSeason(seasonNumber: Int): MediaItem = MediaItem(
        id = virtualSeasonId(seasonNumber),
        name = "",
        type = JellyfinItemType.Season,
        overview = null,
        productionYear = null,
        runTimeTicks = null,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = null,
        seriesId = null,
        seasonName = null,
        indexNumber = seasonNumber,
        parentIndexNumber = null,
        playedPercentage = null,
        playbackPositionTicks = 0L,
        isFavorite = false,
        played = false,
        imageTags = emptyMap(),
        backdropImageTags = emptyList(),
        parentBackdropItemId = null,
        parentBackdropImageTags = emptyList(),
        parentLogoItemId = null,
        parentLogoImageTag = null,
        parentPrimaryImageItemId = null,
        parentPrimaryImageTag = null,
        seriesPrimaryImageTag = null,
        childCount = null,
        mediaSources = emptyList(),
    )
}
