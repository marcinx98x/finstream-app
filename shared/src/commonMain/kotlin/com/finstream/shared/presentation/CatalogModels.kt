package com.finstream.shared.presentation

import com.finstream.shared.model.ALL_MOVIES_ROW_ID
import com.finstream.shared.model.ALL_SERIES_ROW_ID
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem

enum class CatalogType {
    Movies,
    Series,
    ;

    val includeItemTypes: String
        get() = when (this) {
            Movies -> "Movie"
            Series -> "Series"
        }

    val jellyfinItemType: JellyfinItemType
        get() = when (this) {
            Movies -> JellyfinItemType.Movie
            Series -> JellyfinItemType.Series
        }

    val titleKey: String
        get() = when (this) {
            Movies -> "row_all_movies"
            Series -> "row_all_series"
        }

    companion object {
        fun fromRowId(rowId: String): CatalogType? = when (rowId) {
            ALL_MOVIES_ROW_ID -> Movies
            ALL_SERIES_ROW_ID -> Series
            else -> null
        }
    }
}

data class CatalogUiState(
    val items: List<MediaItem> = emptyList(),
    val totalCount: Int = 0,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: String? = null,
    val newEpisodeSeriesIds: Set<String> = emptySet(),
)
