package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.designsystem.components.PosterItem
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.buildContentMetadataParts
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.isRecentlyAddedToLibrary
import com.finstream.shared.model.showsNewEpisodeBadge
import com.finstream.shared.presentation.HomeUiState
import com.finstream.shared.presentation.patchHomeScreenDataForFavoriteChange
import com.finstream.shared.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadHome()
        viewModelScope.launch {
            libraryRepository.favoriteChanges.collect { change ->
                val current = _uiState.value.data ?: return@collect
                _uiState.value = _uiState.value.copy(
                    data = patchHomeScreenDataForFavoriteChange(current, change),
                )
            }
        }
    }

    fun loadHome() {
        viewModelScope.launch {
            _uiState.value = HomeUiState(isLoading = true)
            runCatching { libraryRepository.loadHomeScreen() }
                .onSuccess { data ->
                    _uiState.value = HomeUiState(isLoading = false, data = data)
                }
                .onFailure { error ->
                    _uiState.value = HomeUiState(
                        isLoading = false,
                        error = error.message,
                    )
                }
        }
    }

    fun posterUrl(item: MediaItem): String? = libraryRepository.posterUrl(item)
    fun backdropUrl(item: MediaItem): String? = libraryRepository.backdropUrl(item)
    fun logoUrl(item: MediaItem): String? = libraryRepository.logoUrl(item)

    fun continueWatchingImageUrl(item: MediaItem): String? =
        libraryRepository.continueWatchingImageUrl(item)

    fun progressFor(item: MediaItem): Float? = item.partialPlaybackProgress()

    fun toPosterItem(
        item: MediaItem,
        newEpisodeSeriesIds: Set<String> = emptySet(),
        enableNewEpisodeBadge: Boolean = true,
    ): PosterItem = PosterItem(
        id = item.id,
        title = item.name,
        imageUrl = posterUrl(item),
        progress = progressFor(item),
        recentlyAdded = item.isRecentlyAddedToLibrary(),
        newEpisode = enableNewEpisodeBadge && item.showsNewEpisodeBadge(newEpisodeSeriesIds),
    )

    fun toContinueWatchingPosterItem(
        item: MediaItem,
        newEpisodeSeriesIds: Set<String> = emptySet(),
        enableNewEpisodeBadge: Boolean = true,
    ): PosterItem = PosterItem(
        id = item.id,
        title = item.name,
        imageUrl = continueWatchingImageUrl(item),
        progress = progressFor(item),
        recentlyAdded = item.isRecentlyAddedToLibrary(),
        newEpisode = enableNewEpisodeBadge && item.showsNewEpisodeBadge(newEpisodeSeriesIds),
    )

    fun rowTitle(row: ContentRow): String = Strings.rowDisplayTitle(row)

    fun rowTitle(titleKey: String): String = Strings.rowTitle(titleKey)

    fun metadataParts(item: MediaItem): List<String> = buildContentMetadataParts(item)
}
