package com.finstream.shared.presentation

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import kotlin.test.Test
import kotlin.test.assertEquals

class SeriesSeasonSelectionTest {
    @Test
    fun selectPreferredSeason_usesPreferredSeasonNumberWhenPresent() {
        val seasons = listOf(
            season(id = "s1", index = 1),
            season(id = "s3", index = 3),
            season(id = "s2", index = 2),
        )

        val selected = selectPreferredSeason(seasons, preferredSeasonNumber = 3)

        assertEquals("s3", selected?.id)
    }

    @Test
    fun selectPreferredSeason_fallsBackToLowestSeasonIndex() {
        val seasons = listOf(
            season(id = "s2", index = 2),
            season(id = "s1", index = 1),
        )

        val selected = selectPreferredSeason(seasons, preferredSeasonNumber = null)

        assertEquals("s1", selected?.id)
    }

    @Test
    fun selectPreferredSeason_ignoresUnknownPreferredSeason() {
        val seasons = listOf(
            season(id = "s1", index = 1),
            season(id = "s2", index = 2),
        )

        val selected = selectPreferredSeason(seasons, preferredSeasonNumber = 9)

        assertEquals("s1", selected?.id)
    }

    private fun season(id: String, index: Int): MediaItem = MediaItem(
        id = id,
        name = "Season $index",
        type = JellyfinItemType.Season,
        overview = null,
        productionYear = null,
        premiereDate = null,
        runTimeTicks = null,
        officialRating = null,
        communityRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = null,
        seriesId = null,
        seasonName = null,
        indexNumber = index,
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
        providerIds = emptyMap(),
    )
}
