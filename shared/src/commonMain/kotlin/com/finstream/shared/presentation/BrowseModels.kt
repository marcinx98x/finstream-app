package com.finstream.shared.presentation

import com.finstream.shared.model.HomeScreenData
import kotlinx.serialization.Serializable

@Serializable
enum class BrowseSection {
    Home,
    Movies,
    Series,
    MyList,
    NewAndHot,
}

data class HomeUiState(
    val isLoading: Boolean = true,
    val data: HomeScreenData? = null,
    val error: String? = null,
    val isRefreshing: Boolean = false,
)

typealias BrowseSectionDataLoader = suspend (
    BrowseSection,
    suspend (HomeScreenData) -> Unit,
) -> HomeScreenData
