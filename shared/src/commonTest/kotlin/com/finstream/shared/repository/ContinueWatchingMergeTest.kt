package com.finstream.shared.repository

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContinueWatchingMergeTest {

    @Test
    fun keepPartialResumeWhenNextUpIsLaterEvenIfNew() {
        val resume = listOf(episode("e3", seriesId = "s1", season = 1, episode = 3, progressTicks = 4_000_000_000L))
        val nextUp = listOf(episode("e6", seriesId = "s1", season = 1, episode = 6))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("e3"), merged.map { it.id })
    }

    @Test
    fun keepPartialResumeWhenNextUpIsNotNew() {
        val resume = listOf(episode("e5", seriesId = "s1", season = 1, episode = 5, progressTicks = 4_000_000_000L))
        val nextUp = listOf(episode("e6", seriesId = "s1", season = 1, episode = 6))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("e5"), merged.map { it.id })
    }

    @Test
    fun appendNextUpForSeriesNotInResume() {
        val resume = listOf(movie("m1"))
        val nextUp = listOf(episode("s2e1", seriesId = "s1", season = 2, episode = 1))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("m1", "s2e1"), merged.map { it.id })
    }

    @Test
    fun showNextUpWhenResumeEpisodeIsFullyWatched() {
        val resume = listOf(
            episode(
                id = "e5",
                seriesId = "s1",
                season = 1,
                episode = 5,
                played = true,
                playedPercentage = 100.0,
                lastPlayedDate = "2026-06-01T12:00:00Z",
            ),
        )
        val nextUp = listOf(episode("e6", seriesId = "s1", season = 1, episode = 6))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("e6"), merged.map { it.id })
    }

    @Test
    fun substitutesNextUpAtCompletedEpisodeSlot() {
        val resume = listOf(
            movie("m1", lastPlayedDate = "2026-01-01T10:00:00Z"),
            episode(
                id = "e5",
                seriesId = "s1",
                season = 1,
                episode = 5,
                played = true,
                playedPercentage = 100.0,
                lastPlayedDate = "2026-06-01T12:00:00Z",
            ),
            movie("m2", lastPlayedDate = "2026-03-01T10:00:00Z"),
        )
        val nextUp = listOf(episode("e6", seriesId = "s1", season = 1, episode = 6))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("e6", "m2", "m1"), merged.map { it.id })
    }

    @Test
    fun substitutesNextUpAtFrontWhenCompletedEpisodeWasFirst() {
        val resume = listOf(
            episode(
                id = "e5",
                seriesId = "s1",
                season = 1,
                episode = 5,
                played = true,
                playedPercentage = 100.0,
                lastPlayedDate = "2026-06-01T12:00:00Z",
            ),
            movie("m1", lastPlayedDate = "2026-01-01T10:00:00Z"),
        )
        val nextUp = listOf(episode("e6", seriesId = "s1", season = 1, episode = 6))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("e6", "m1"), merged.map { it.id })
    }

    @Test
    fun sortsByLastPlayedDateAcrossResumeAndNextUp() {
        val resume = listOf(
            episode(
                id = "s1e3",
                seriesId = "s1",
                season = 1,
                episode = 3,
                progressTicks = 4_000_000_000L,
                lastPlayedDate = "2026-01-01T10:00:00Z",
            ),
            episode(
                id = "s2e5",
                seriesId = "s2",
                season = 1,
                episode = 5,
                played = true,
                playedPercentage = 100.0,
                lastPlayedDate = "2026-06-01T12:00:00Z",
            ),
        )
        val nextUp = listOf(episode("s2e6", seriesId = "s2", season = 1, episode = 6))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("s2e6", "s1e3"), merged.map { it.id })
    }

    @Test
    fun showNextUpForNewSeasonWhenNoPartialResume() {
        val resume = emptyList<MediaItem>()
        val nextUp = listOf(episode("s2e1", seriesId = "s1", season = 2, episode = 1))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("s2e1"), merged.map { it.id })
    }

    @Test
    fun includesMultiplePartialEpisodesFromSameSeries() {
        val resume = listOf(
            episode("s1e3", seriesId = "s1", season = 1, episode = 3, progressTicks = 1_000_000_000L),
            episode("s1e7", seriesId = "s1", season = 1, episode = 7, progressTicks = 2_000_000_000L),
        )
        val nextUp = listOf(episode("s1e8", seriesId = "s1", season = 1, episode = 8))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("s1e3", "s1e7"), merged.map { it.id })
    }

    @Test
    fun mergesTwoSeriesIndependently() {
        val resume = listOf(
            episode("s1e3", seriesId = "s1", season = 1, episode = 3, progressTicks = 1_000_000_000L),
            episode("s2e2", seriesId = "s2", season = 1, episode = 2, progressTicks = 1_000_000_000L),
        )
        val nextUp = listOf(
            episode("s1e6", seriesId = "s1", season = 1, episode = 6),
            episode("s2e5", seriesId = "s2", season = 1, episode = 5),
        )

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("s1e3", "s2e2"), merged.map { it.id })
    }

    @Test
    fun excludesFullyWatchedMovieFromResume() {
        val resume = listOf(
            movie("m1", progressTicks = 9_500_000_000L, playedPercentage = 100.0, played = true),
            movie("m2", progressTicks = 2_000_000_000L, playedPercentage = 20.0),
        )

        val merged = mergeContinueWatching(resume, emptyList())

        assertEquals(listOf("m2"), merged.map { it.id })
    }

    @Test
    fun keepsRewatchedMovieWithPlayedFlagAndMidProgress() {
        val resume = listOf(
            movie(
                id = "m1",
                progressTicks = 2_000_000_000L,
                playedPercentage = 20.0,
                played = true,
            ),
        )

        val merged = mergeContinueWatching(resume, emptyList())

        assertEquals(listOf("m1"), merged.map { it.id })
    }

    @Test
    fun keepsRewatchedEpisodeWithPlayedFlagAndMidProgress() {
        val resume = listOf(
            episode(
                id = "e3",
                seriesId = "s1",
                season = 1,
                episode = 3,
                progressTicks = 4_000_000_000L,
                played = true,
                playedPercentage = 40.0,
            ),
        )
        val nextUp = listOf(episode("e4", seriesId = "s1", season = 1, episode = 4))

        val merged = mergeContinueWatching(resume, nextUp)

        assertEquals(listOf("e3"), merged.map { it.id })
    }

    @Test
    fun hasPartialResume_trueForInProgressEpisode() {
        val item = episode("e1", seriesId = "s1", season = 1, episode = 1, progressTicks = 1_000_000_000L)

        assertTrue(item.hasPartialResume())
    }

    @Test
    fun hasPartialResume_falseForFullyWatchedEpisode() {
        val item = episode(
            id = "e1",
            seriesId = "s1",
            season = 1,
            episode = 1,
            played = true,
            playedPercentage = 100.0,
        )

        assertFalse(item.hasPartialResume())
    }

    @Test
    fun hasPartialResume_trueForRewatchWithPlayedFlag() {
        val item = episode(
            id = "e1",
            seriesId = "s1",
            season = 1,
            episode = 1,
            progressTicks = 1_000_000_000L,
            played = true,
            playedPercentage = 10.0,
        )

        assertTrue(item.hasPartialResume())
    }

    private fun episode(
        id: String,
        seriesId: String,
        season: Int,
        episode: Int,
        progressTicks: Long = 0L,
        played: Boolean = false,
        playedPercentage: Double? = if (progressTicks > 0) 40.0 else null,
        lastPlayedDate: String? = null,
    ) = MediaItem(
        id = id,
        name = "Episode $episode",
        type = JellyfinItemType.Episode,
        overview = null,
        productionYear = 2024,
        runTimeTicks = 10_000_000_000L,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = "Series",
        seriesId = seriesId,
        seasonName = null,
        indexNumber = episode,
        parentIndexNumber = season,
        playedPercentage = playedPercentage,
        playbackPositionTicks = progressTicks,
        isFavorite = false,
        played = played,
        lastPlayedDate = lastPlayedDate,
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

    private fun movie(
        id: String,
        progressTicks: Long = 2_000_000_000L,
        playedPercentage: Double? = 25.0,
        played: Boolean = false,
        lastPlayedDate: String? = null,
    ) = MediaItem(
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
        playedPercentage = playedPercentage,
        playbackPositionTicks = progressTicks,
        isFavorite = false,
        played = played,
        lastPlayedDate = lastPlayedDate,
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
