package com.finstream.shared.repository

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.LocalTrailer
import com.finstream.shared.model.MediaItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrailerRepositoryTest {

    @Test
    fun localTrailerSearchItemIdsForEpisodeChecksEpisodeThenSeries() {
        val item = episode(id = "episode-1", seriesId = "series-1")

        assertEquals(
            listOf("episode-1", "series-1"),
            localTrailerSearchItemIds(item),
        )
    }

    @Test
    fun localTrailerSearchItemIdsForMovieChecksOnlyMovie() {
        val item = movie(id = "movie-1")

        assertEquals(listOf("movie-1"), localTrailerSearchItemIds(item))
    }

    @Test
    fun firstLocalTrailerPrefersEarlierLists() {
        val episodeTrailer = LocalTrailer(itemId = "trailer-episode", title = "Episode trailer")
        val seriesTrailer = LocalTrailer(itemId = "trailer-series", title = "Series trailer")

        assertEquals(
            episodeTrailer,
            firstLocalTrailer(emptyList(), listOf(episodeTrailer), listOf(seriesTrailer)),
        )
        assertEquals(
            seriesTrailer,
            firstLocalTrailer(emptyList(), emptyList(), listOf(seriesTrailer)),
        )
        assertNull(firstLocalTrailer(emptyList(), emptyList()))
    }

    @Test
    fun cacheKeyUsesItemId() {
        val item = movie(id = "movie-42")

        assertEquals("movie-42", cacheKeyFor(item))
    }

    private fun episode(
        id: String,
        seriesId: String,
        played: Boolean = false,
        positionTicks: Long = 0L,
        runTimeTicks: Long = 10_000_000_000L,
        playedPercentage: Double? = null,
    ) = MediaItem(
        id = id,
        name = "Episode",
        type = JellyfinItemType.Episode,
        overview = null,
        productionYear = 2024,
        runTimeTicks = runTimeTicks,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = "Series",
        seriesId = seriesId,
        seasonName = null,
        indexNumber = 1,
        parentIndexNumber = 1,
        playedPercentage = playedPercentage,
        playbackPositionTicks = positionTicks,
        isFavorite = false,
        played = played,
        imageTags = emptyMap(),
        backdropImageTags = emptyList(),
        parentBackdropItemId = null,
        parentBackdropImageTags = emptyList(),
        parentLogoItemId = null,
        parentLogoImageTag = null,
        parentPrimaryImageItemId = null,
        parentPrimaryImageTag = null,
        seriesPrimaryImageTag = null,
        childCount = null,
        mediaSources = emptyList(),
    )

    private fun movie(id: String) = MediaItem(
        id = id,
        name = "Movie",
        type = JellyfinItemType.Movie,
        overview = null,
        productionYear = 2024,
        runTimeTicks = 10_000_000_000L,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = null,
        seriesId = null,
        seasonName = null,
        indexNumber = null,
        parentIndexNumber = null,
        playedPercentage = null,
        playbackPositionTicks = 0L,
        isFavorite = false,
        played = false,
        imageTags = emptyMap(),
        backdropImageTags = emptyList(),
        parentBackdropItemId = null,
        parentBackdropImageTags = emptyList(),
        parentLogoItemId = null,
        parentLogoImageTag = null,
        parentPrimaryImageItemId = null,
        parentPrimaryImageTag = null,
        seriesPrimaryImageTag = null,
        childCount = null,
        mediaSources = emptyList(),
    )
}
