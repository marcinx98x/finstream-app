package com.finstream.shared.presentation

import com.finstream.shared.repository.LibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CatalogController(
    private val libraryRepository: LibraryRepository,
    private val catalogType: CatalogType,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(CatalogUiState(isLoading = true))
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private var nextStartIndex = 0
    private var loadMoreInFlight = false

    init {
        loadInitial()
    }

    fun loadInitial() {
        scope.launch {
            _uiState.value = CatalogUiState(isLoading = true)
            nextStartIndex = 0
            runCatching {
                val page = libraryRepository.loadCatalogPage(
                    includeItemTypes = catalogType.includeItemTypes,
                    startIndex = 0,
                )
                val newEpisodeSeriesIds = if (catalogType == CatalogType.Series) {
                    libraryRepository.loadNewEpisodeSeriesIds()
                } else {
                    emptySet()
                }
                page to newEpisodeSeriesIds
            }
                .onSuccess { (page, newEpisodeSeriesIds) ->
                    nextStartIndex = page.items.size
                    _uiState.value = CatalogUiState(
                        items = page.items,
                        totalCount = page.totalCount,
                        hasMore = page.hasMore,
                        newEpisodeSeriesIds = newEpisodeSeriesIds,
                    )
                }
                .onFailure { error ->
                    _uiState.value = CatalogUiState(error = error.message)
                }
        }
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (!state.hasMore || state.isLoading || state.isLoadingMore || loadMoreInFlight) return

        loadMoreInFlight = true
        scope.launch {
            _uiState.value = state.copy(isLoadingMore = true)
            runCatching {
                libraryRepository.loadCatalogPage(
                    includeItemTypes = catalogType.includeItemTypes,
                    startIndex = nextStartIndex,
                )
            }
                .onSuccess { page ->
                    nextStartIndex += page.items.size
                    val merged = (state.items + page.items).distinctBy { it.id }
                    _uiState.value = state.copy(
                        items = merged,
                        totalCount = page.totalCount,
                        hasMore = page.hasMore,
                        isLoadingMore = false,
                    )
                }
                .onFailure { error ->
                    _uiState.value = state.copy(isLoadingMore = false, error = error.message)
                }
            loadMoreInFlight = false
        }
    }

    fun posterUrl(item: com.finstream.shared.model.MediaItem): String? = libraryRepository.posterUrl(item)
}
