package com.finstream.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackStatusTest {
    @Test
    fun sanitizeLaunchTicks_zerosNearEnd() {
        val item = episode(runtime = 10_000_000L, position = 0L)
        assertEquals(0L, sanitizeLaunchTicks(9_500_000L, item))
        assertEquals(0L, sanitizeLaunchTicks(9_000_000L, item))
        assertEquals(5_000_000L, sanitizeLaunchTicks(5_000_000L, item))
        assertEquals(0L, sanitizeLaunchTicks(0L, item))
    }

    @Test
    fun watchNextLaunchTicks_zerosFullyWatched() {
        val watched = episode(runtime = 10_000_000L, position = 9_800_000L, played = true)
        assertEquals(0L, watched.watchNextLaunchTicks())
    }

    @Test
    fun watchNextLaunchTicks_keepsMidProgress() {
        val mid = episode(runtime = 10_000_000L, position = 4_000_000L)
        assertEquals(4_000_000L, mid.watchNextLaunchTicks())
    }

    @Test
    fun hasActiveResumeProgress_trueForRewatchWithPlayedFlag() {
        val item = episode(
            runtime = 10_000_000L,
            position = 2_000_000L,
            played = true,
            playedPercentage = 20.0,
        )
        assertTrue(item.hasActiveResumeProgress())
        assertTrue(item.isFullyWatched())
        assertEquals(2_000_000L, item.resumePlaybackTicks())
    }

    @Test
    fun hasActiveResumeProgress_falseWhenFullyComplete() {
        val item = episode(
            runtime = 10_000_000L,
            position = 9_800_000L,
            played = true,
            playedPercentage = 100.0,
        )
        assertFalse(item.hasActiveResumeProgress())
        assertEquals(0L, item.resumePlaybackTicks())
    }

    private fun episode(
        runtime: Long,
        position: Long,
        played: Boolean = false,
        playedPercentage: Double? = null,
    ): MediaItem = MediaItem(
        id = "e1",
        name = "Ep",
        type = JellyfinItemType.Episode,
        overview = null,
        productionYear = 2024,
        runTimeTicks = runtime,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = "Series",
        seriesId = "s1",
        seasonName = null,
        indexNumber = 1,
        parentIndexNumber = 1,
        playedPercentage = playedPercentage,
        playbackPositionTicks = position,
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
