package com.finstream.shared.presentation

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import kotlin.test.Test
import kotlin.test.assertEquals

class EpisodeProgressMergeTest {

    @Test
    fun returnsRefreshedSeasonWhenAllEpisodesEmpty() {
        val refreshed = listOf(episode("e1", ticks = 500L))
        assertEquals(refreshed, mergeEpisodePlaybackProgress(emptyList(), refreshed))
    }

    @Test
    fun mergesProgressIntoExistingAllEpisodesList() {
        val all = listOf(
            episode("e1", ticks = 0L),
            episode("e2", ticks = 0L),
            episode("e3", ticks = 0L),
        )
        val refreshed = listOf(
            episode("e2", ticks = 1_200_000_000L, playedPercentage = 12.0),
        )
        val merged = mergeEpisodePlaybackProgress(all, refreshed)
        assertEquals(0L, merged[0].playbackPositionTicks)
        assertEquals(1_200_000_000L, merged[1].playbackPositionTicks)
        assertEquals(12.0, merged[1].playedPercentage)
        assertEquals(0L, merged[2].playbackPositionTicks)
    }

    @Test
    fun keepsEpisodesNotInRefreshedSeasonUntouched() {
        val all = listOf(episode("e1", ticks = 100L), episode("e9", ticks = 900L))
        val refreshed = listOf(episode("e1", ticks = 200L))
        val merged = mergeEpisodePlaybackProgress(all, refreshed)
        assertEquals(200L, merged[0].playbackPositionTicks)
        assertEquals(900L, merged[1].playbackPositionTicks)
    }

    private fun episode(
        id: String,
        ticks: Long,
        playedPercentage: Double? = null,
    ) = MediaItem(
        id = id,
        name = id,
        type = JellyfinItemType.Episode,
        overview = null,
        productionYear = null,
        runTimeTicks = 10_000_000_000L,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = "Series",
        seriesId = "series-1",
        seasonName = null,
        indexNumber = 1,
        parentIndexNumber = 1,
        playedPercentage = playedPercentage,
        playbackPositionTicks = ticks,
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
