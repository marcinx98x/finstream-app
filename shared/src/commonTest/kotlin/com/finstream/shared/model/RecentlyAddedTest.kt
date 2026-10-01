package com.finstream.shared.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.Instant

class RecentlyAddedTest {

    private val now = Instant.parse("2026-06-06T12:00:00Z")

    @Test
    fun movieAdded29DaysAgo_isRecentlyAdded() {
        val item = sampleMovie(dateCreated = daysBefore(now, 29))
        assertTrue(item.isRecentlyAddedToLibrary(now = now))
    }

    @Test
    fun movieAdded31DaysAgo_isNotRecentlyAdded() {
        val item = sampleMovie(dateCreated = daysBefore(now, 31))
        assertFalse(item.isRecentlyAddedToLibrary(now = now))
    }

    @Test
    fun episode_isNeverRecentlyAdded() {
        val item = sampleMovie(dateCreated = daysBefore(now, 1))
            .copy(type = JellyfinItemType.Episode)
        assertFalse(item.isRecentlyAddedToLibrary(now = now))
    }

    @Test
    fun missingDateCreated_isNotRecentlyAdded() {
        val item = sampleMovie(dateCreated = null)
        assertFalse(item.isRecentlyAddedToLibrary(now = now))
    }

    private fun daysBefore(from: Instant, days: Long): String {
        val created = Instant.fromEpochMilliseconds(
            from.toEpochMilliseconds() - days * 24L * 60L * 60L * 1000L,
        )
        return created.toString()
    }

    private fun sampleMovie(dateCreated: String?) = MediaItem(
        id = "movie-1",
        name = "Test Movie",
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
        dateCreated = dateCreated,
    )
}
