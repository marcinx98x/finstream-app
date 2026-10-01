package com.finstream.shared.presentation

import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.SearchHint

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val isLoadingMoreResults: Boolean = false,
    val results: List<MediaItem> = emptyList(),
    val hasMoreResults: Boolean = false,
    val totalResultCount: Int = 0,
    val suggestions: List<SearchHint> = emptyList(),
    val genres: List<String> = emptyList(),
    val selectedGenre: String? = null,
    val genreResults: List<MediaItem> = emptyList(),
    val isLoadingGenres: Boolean = false,
)
