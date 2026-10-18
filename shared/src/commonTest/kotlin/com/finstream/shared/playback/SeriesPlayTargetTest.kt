package com.finstream.shared.playback

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SeriesPlayTargetTest {

    @Test
    fun emptyListReturnsEmptyTarget() {
        val target = resolveSeriesPlayTarget(emptyList())
        assertEquals("", target.episodeId)
        assertEquals(0L, target.startTicks)
        assertNull(target.episode)
    }

    @Test
    fun prefersPartialProgressEpisode() {
        val episodes = listOf(
            episode("e1", season = 1, ep = 1, played = true),
            episode("e2", season = 1, ep = 2, progressTicks = 4_000_000_000L, playedPercentage = 40.0),
            episode("e3", season = 1, ep = 3),
        )
        val target = resolveSeriesPlayTarget(episodes)
        assertEquals("e2", target.episodeId)
        assertEquals(4_000_000_000L, target.startTicks)
    }

    @Test
    fun prefersFirstUnwatchedWhenNoPartial() {
        val episodes = listOf(
            episode("e1", season = 1, ep = 1, played = true),
            episode("e2", season = 1, ep = 2, played = true),
            episode("e3", season = 1, ep = 3),
        )
        val target = resolveSeriesPlayTarget(episodes)
        assertEquals("e3", target.episodeId)
        assertEquals(0L, target.startTicks)
    }

    @Test
    fun fallsBackToFirstWhenAllWatched() {
        val episodes = listOf(
            episode("e1", season = 1, ep = 1, played = true),
            episode("e2", season = 1, ep = 2, played = true),
        )
        val target = resolveSeriesPlayTarget(episodes)
        assertEquals("e1", target.episodeId)
        assertEquals(0L, target.startTicks)
    }

    private fun episode(
        id: String,
        season: Int,
        ep: Int,
        progressTicks: Long = 0L,
        played: Boolean = false,
        playedPercentage: Double? = if (progressTicks > 0) 40.0 else null,
    ) = MediaItem(
        id = id,
        name = "Episode $ep",
        type = JellyfinItemType.Episode,
        overview = null,
        productionYear = 2024,
        runTimeTicks = 10_000_000_000L,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = "Series",
        seriesId = "s1",
        seasonName = null,
        indexNumber = ep,
        parentIndexNumber = season,
        playedPercentage = playedPercentage,
        playbackPositionTicks = progressTicks,
        isFavorite = false,
        played = played,
        lastPlayedDate = null,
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
