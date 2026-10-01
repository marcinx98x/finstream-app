package com.finstream.shared.presentation

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.SearchHint
import com.finstream.shared.repository.LibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SearchController(
    private val libraryRepository: LibraryRepository,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var hintsJob: Job? = null
    private var resultsJob: Job? = null
    private var genreJob: Job? = null
    private var nextSearchStartIndex = 0
    private var loadMoreInFlight = false

    init {
        loadGenres()
    }

    fun loadGenres() {
        scope.launch {
            _uiState.value = _uiState.value.copy(isLoadingGenres = true)
            runCatching { libraryRepository.getBrowseGenres() }
                .onSuccess { genres ->
                    _uiState.value = _uiState.value.copy(genres = genres, isLoadingGenres = false)
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoadingGenres = false)
                }
        }
    }

    fun selectGenre(genre: String) {
        genreJob?.cancel()
        genreJob = scope.launch {
            _uiState.value = _uiState.value.copy(selectedGenre = genre, isSearching = true)
            runCatching { libraryRepository.browseByGenre(genre) }
                .onSuccess { results ->
                    _uiState.value = _uiState.value.copy(isSearching = false, genreResults = results)
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isSearching = false, genreResults = emptyList())
                }
        }
    }

    fun updateQuery(query: String) {
        _uiState.value = _uiState.value.copy(
            query = query,
            selectedGenre = null,
            genreResults = emptyList(),
            suggestions = emptyList(),
        )
        searchJob?.cancel()
        hintsJob?.cancel()
        genreJob?.cancel()

        if (query.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                results = emptyList(),
                isSearching = false,
                hasMoreResults = false,
                totalResultCount = 0,
                suggestions = emptyList(),
            )
            nextSearchStartIndex = 0
            return
        }

        hintsJob = scope.launch {
            delay(200)
            val hints = runCatching { libraryRepository.searchHints(query) }.getOrDefault(emptyList())
            _uiState.value = _uiState.value.copy(
                suggestions = SearchResultRanker.rankedByTitle(hints, query) { it.name },
            )
        }

        if (query.length < 2) {
            _uiState.value = _uiState.value.copy(
                results = emptyList(),
                isSearching = false,
                hasMoreResults = false,
                totalResultCount = 0,
            )
            nextSearchStartIndex = 0
            return
        }

        searchJob = scope.launch {
            delay(300)
            fetchSearchResults(query, reset = true)
        }
    }

    fun selectSuggestion(hint: SearchHint): String? {
        return when (hint.type) {
            JellyfinItemType.Movie.apiValue, JellyfinItemType.Series.apiValue -> hint.itemId
            else -> {
                applyQuery(hint.name)
                null
            }
        }
    }

    fun loadMoreSearchResults() {
        val state = _uiState.value
        if (state.query.isBlank() || !state.hasMoreResults || state.isSearching || state.isLoadingMoreResults || loadMoreInFlight) {
            return
        }
        loadMoreInFlight = true
        scope.launch {
            _uiState.value = state.copy(isLoadingMoreResults = true)
            runCatching {
                libraryRepository.searchPaged(state.query, startIndex = nextSearchStartIndex)
            }
                .onSuccess { page ->
                    nextSearchStartIndex += page.items.size
                    val merged = SearchResultRanker.rankedByTitle(
                        (state.results + page.items).distinctBy { it.id },
                        state.query,
                    ) { it.name }
                    _uiState.value = state.copy(
                        results = merged,
                        totalResultCount = page.totalCount,
                        hasMoreResults = page.hasMore,
                        isLoadingMoreResults = false,
                    )
                }
                .onFailure {
                    _uiState.value = state.copy(isLoadingMoreResults = false)
                }
            loadMoreInFlight = false
        }
    }

    fun displayedResults(): List<com.finstream.shared.model.MediaItem> {
        val state = _uiState.value
        return if (state.query.length >= 2) state.results else state.genreResults
    }

    fun posterUrl(item: com.finstream.shared.model.MediaItem): String? = libraryRepository.posterUrl(item)

    private fun applyQuery(query: String) {
        _uiState.value = _uiState.value.copy(
            query = query,
            selectedGenre = null,
            genreResults = emptyList(),
        )
        hintsJob?.cancel()
        resultsJob?.cancel()
        genreJob?.cancel()
        if (query.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                suggestions = emptyList(),
                results = emptyList(),
                isSearching = false,
                hasMoreResults = false,
                totalResultCount = 0,
            )
            nextSearchStartIndex = 0
            return
        }
        hintsJob = scope.launch {
            delay(200)
            val hints = runCatching { libraryRepository.searchHints(query) }.getOrDefault(emptyList())
            _uiState.value = _uiState.value.copy(
                suggestions = SearchResultRanker.rankedByTitle(hints, query) { it.name },
            )
        }
        resultsJob = scope.launch {
            delay(200)
            fetchSearchResults(query, reset = true)
        }
    }

    private suspend fun fetchSearchResults(query: String, reset: Boolean) {
        if (reset) {
            nextSearchStartIndex = 0
            _uiState.value = _uiState.value.copy(isSearching = true)
        }
        runCatching {
            var startIndex = 0
            val merged = mutableListOf<com.finstream.shared.model.MediaItem>()
            var totalCount = 0
            var hasMore = true
            while (hasMore) {
                val page = libraryRepository.searchPaged(query, startIndex = startIndex)
                if (page.items.isEmpty()) break
                merged.addAll(page.items)
                totalCount = page.totalCount
                hasMore = page.hasMore
                startIndex += page.items.size
            }
            merged.distinctBy { it.id }.let { items ->
                SearchResultRanker.rankedByTitle(items, query) { it.name }
            } to totalCount
        }
            .onSuccess { (results, totalCount) ->
                nextSearchStartIndex = results.size
                _uiState.value = _uiState.value.copy(
                    isSearching = false,
                    results = results,
                    totalResultCount = totalCount,
                    hasMoreResults = false,
                )
            }
            .onFailure {
                _uiState.value = _uiState.value.copy(isSearching = false, results = emptyList())
            }
    }
}
