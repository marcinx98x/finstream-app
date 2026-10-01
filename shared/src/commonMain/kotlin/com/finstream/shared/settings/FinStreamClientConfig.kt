package com.finstream.shared.settings

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/**
 * Payload from FinStream Jellyfin plugin `GET /FinStream/BrowseConfig`.
 * Layout only — TMDB API key stays on the server.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class FinStreamClientConfig(
    @JsonNames("HomeSlots")
    val homeSlots: List<BrowseCategorySlot> = defaultHomeSlots(),
    @JsonNames("MoviesSlots")
    val moviesSlots: List<BrowseCategorySlot> = defaultMoviesSlots(),
    @JsonNames("SeriesSlots")
    val seriesSlots: List<BrowseCategorySlot> = defaultSeriesSlots(),
) {
    fun toBrowseTabConfiguration(): BrowseTabConfiguration =
        BrowseTabConfiguration(
            homeSlots = homeSlots,
            moviesSlots = moviesSlots,
            seriesSlots = seriesSlots,
        )
}

/**
 * Ordered Jellyfin item ids from `GET /FinStream/Top10` or `GET /FinStream/MovieSimilar`.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class FinStreamIdListResponse(
    @JsonNames("Scope")
    val scope: String? = null,
    @JsonNames("UpdatedAt")
    val updatedAt: String? = null,
    @JsonNames("ItemIds")
    val itemIds: List<String> = emptyList(),
)

/**
 * Franchise collection from `GET /FinStream/MovieCollection` or `GET /FinStream/SeriesCollection`.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class FinStreamMovieCollectionResponse(
    @JsonNames("Title")
    val title: String = "",
    @JsonNames("ItemIds")
    val itemIds: List<String> = emptyList(),
)

/**
 * Library genres merged by the plugin, from `GET /FinStream/Genres`.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class FinStreamGenreCatalogResponse(
    @JsonNames("Genres")
    val genres: List<FinStreamGenreGroup> = emptyList(),
)

/**
 * One merged genre. [names] are the Jellyfin genre names present in the library (query these);
 * [aliases] are every known spelling, used to resolve saved names.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class FinStreamGenreGroup(
    @JsonNames("Key")
    val key: String = "",
    @JsonNames("DisplayName")
    val displayName: String = "",
    @JsonNames("Labels")
    val labels: Map<String, String> = emptyMap(),
    @JsonNames("Names")
    val names: List<String> = emptyList(),
    @JsonNames("Aliases")
    val aliases: List<String> = emptyList(),
    @JsonNames("MovieCount")
    val movieCount: Int = 0,
    @JsonNames("SeriesCount")
    val seriesCount: Int = 0,
    @JsonNames("Matched")
    val matched: Boolean = false,
)

/**
 * Result of fetching Top 10 from the FinStream plugin.
 * [Available] means HTTP 2xx (list may be empty — do not use CommunityRating fallback).
 * [Unavailable] means no plugin / network / parse error — hide Top 10 (never CommunityRating).
 */
sealed class FinStreamTop10Fetch {
    data class Available(val response: FinStreamIdListResponse) : FinStreamTop10Fetch()
    data object Unavailable : FinStreamTop10Fetch()
}
