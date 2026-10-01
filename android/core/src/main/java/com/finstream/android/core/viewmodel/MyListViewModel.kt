package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.shared.model.MediaItem
import com.finstream.shared.presentation.patchMyListItems
import com.finstream.shared.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MyListUiState(
    val isLoading: Boolean = true,
    val items: List<MediaItem> = emptyList(),
)

class MyListViewModel(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MyListUiState())
    val uiState: StateFlow<MyListUiState> = _uiState.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            libraryRepository.favoriteChanges.collect { change ->
                val current = _uiState.value
                if (current.isLoading) return@collect
                _uiState.value = current.copy(
                    items = patchMyListItems(current.items, change),
                )
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = MyListUiState(isLoading = true)
            val items = libraryRepository.getMyList()
            _uiState.value = MyListUiState(isLoading = false, items = items)
        }
    }

    fun posterUrl(item: MediaItem): String? = libraryRepository.posterUrl(item)
}
