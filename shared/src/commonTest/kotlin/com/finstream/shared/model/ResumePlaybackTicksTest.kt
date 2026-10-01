package com.finstream.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResumePlaybackTicksTest {

    @Test
    fun usesPlaybackPositionTicksWhenPresent() {
        val item = sampleItem(playbackPositionTicks = 600_000_000L, playedPercentage = 10.0)
        assertEquals(600_000_000L, item.resumePlaybackTicks())
        assertTrue(item.shouldShowResume())
    }

    @Test
    fun derivesTicksFromPlayedPercentageWhenPositionMissing() {
        val runtime = 10_000_000_000L
        val item = sampleItem(
            runTimeTicks = runtime,
            playbackPositionTicks = 0L,
            playedPercentage = 50.0,
        )
        assertEquals(5_000_000_000L, item.resumePlaybackTicks())
        assertTrue(item.shouldShowResume())
    }

    @Test
    fun fullyWatchedWithoutMidProgressReturnsZero() {
        val item = sampleItem(
            playbackPositionTicks = 0L,
            playedPercentage = 100.0,
            played = true,
        )
        assertEquals(0L, item.resumePlaybackTicks())
        assertFalse(item.shouldShowResume())
    }

    @Test
    fun rewatchWithPlayedFlagKeepsPosition() {
        val item = sampleItem(
            playbackPositionTicks = 600_000_000L,
            playedPercentage = 10.0,
            played = true,
        )
        assertEquals(600_000_000L, item.resumePlaybackTicks())
        assertTrue(item.shouldShowResume())
    }

    @Test
    fun nearEndProgressReturnsZero() {
        val item = sampleItem(
            playbackPositionTicks = 9_600_000_000L,
            playedPercentage = 96.0,
            played = true,
        )
        assertEquals(0L, item.resumePlaybackTicks())
        assertFalse(item.shouldShowResume())
    }

    @Test
    fun noProgressReturnsZero() {
        val item = sampleItem()
        assertEquals(0L, item.resumePlaybackTicks())
        assertFalse(item.shouldShowResume())
    }

    private fun sampleItem(
        runTimeTicks: Long? = 10_000_000_000L,
        playbackPositionTicks: Long = 0L,
        playedPercentage: Double? = null,
        played: Boolean = false,
    ) = MediaItem(
        id = "item-1",
        name = "Item",
        type = JellyfinItemType.Movie,
        overview = null,
        productionYear = 2024,
        runTimeTicks = runTimeTicks,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = null,
        seriesId = null,
        seasonName = null,
        indexNumber = null,
        parentIndexNumber = null,
        playedPercentage = playedPercentage,
        playbackPositionTicks = playbackPositionTicks,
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
}
