package com.finstream.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals

class DetailNavigationTest {
    @Test
    fun episodeResolvesToSeriesWithSeason() {
        val episode = sampleEpisode(parentIndexNumber = 2)

        val target = episode.resolveDetailNavigationTarget()

        assertEquals("series-1", target.itemId)
        assertEquals(2, target.preferredSeasonNumber)
        assertEquals("ep-1", target.focusEpisodeId)
    }

    @Test
    fun movieKeepsOwnId() {
        val movie = sampleMovie()

        val target = movie.resolveDetailNavigationTarget()

        assertEquals("movie-1", target.itemId)
        assertEquals(null, target.preferredSeasonNumber)
        assertEquals(null, target.focusEpisodeId)
    }

    private fun sampleEpisode(parentIndexNumber: Int) = MediaItem(
        id = "ep-1",
        name = "Pilot",
        type = JellyfinItemType.Episode,
        overview = null,
        productionYear = 2024,
        runTimeTicks = null,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = "Test Series",
        seriesId = "series-1",
        seasonName = null,
        indexNumber = 5,
        parentIndexNumber = parentIndexNumber,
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

    private fun sampleMovie() = MediaItem(
        id = "movie-1",
        name = "Film",
        type = JellyfinItemType.Movie,
        overview = null,
        productionYear = 2024,
        runTimeTicks = null,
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
