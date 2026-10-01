package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.SearchHint
import com.finstream.shared.presentation.SearchController
import com.finstream.shared.presentation.SearchUiState
import com.finstream.shared.repository.LibraryRepository

class SearchViewModel(
    libraryRepository: LibraryRepository,
) : ViewModel() {
    private val controller = SearchController(libraryRepository, viewModelScope)

    val uiState = controller.uiState

    fun loadGenres() = controller.loadGenres()

    fun selectGenre(genre: String) = controller.selectGenre(genre)

    fun updateQuery(query: String) = controller.updateQuery(query)

    fun appendToQuery(char: Char) = controller.updateQuery(uiState.value.query + char)

    fun deleteLastChar() {
        val query = uiState.value.query
        if (query.isNotEmpty()) controller.updateQuery(query.dropLast(1))
    }

    fun selectSuggestion(hint: SearchHint): String? = controller.selectSuggestion(hint)

    fun loadMoreSearchResults() = controller.loadMoreSearchResults()

    fun posterUrl(item: MediaItem): String? = controller.posterUrl(item)

    fun backdropUrl(item: MediaItem): String? = libraryRepository.backdropUrl(item)

    fun logoUrl(item: MediaItem): String? = libraryRepository.logoUrl(item)

    fun displayedResults(): List<MediaItem> = controller.displayedResults()

    fun displayedResultsForMobile(): List<MediaItem> = controller.displayedResults()

    private val libraryRepository = libraryRepository
}
