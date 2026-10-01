package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.shared.model.MediaItem
import com.finstream.shared.presentation.CatalogController
import com.finstream.shared.presentation.CatalogType
import com.finstream.shared.presentation.CatalogUiState
import com.finstream.shared.repository.LibraryRepository

class CatalogViewModel(
    libraryRepository: LibraryRepository,
    catalogType: CatalogType,
) : ViewModel() {
    private val controller = CatalogController(libraryRepository, catalogType, viewModelScope)

    val uiState = controller.uiState

    fun loadInitial() = controller.loadInitial()

    fun loadNextPage() = controller.loadNextPage()

    fun posterUrl(item: MediaItem): String? = controller.posterUrl(item)

    fun backdropUrl(item: MediaItem): String? = libraryRepository.backdropUrl(item)

    fun logoUrl(item: MediaItem): String? = libraryRepository.logoUrl(item)

    private val libraryRepository = libraryRepository
}
