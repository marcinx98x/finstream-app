package com.finstream.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.Instant

class NewEpisodeTest {

    private val now = Instant.parse("2026-06-06T12:00:00Z")

    @Test
    fun episodeAdded13DaysAgo_unwatched_isNewEpisode() {
        val item = sampleEpisode(dateCreated = daysBefore(now, 13), played = false)
        assertTrue(item.isNewEpisode(now = now))
    }

    @Test
    fun episodeAdded15DaysAgo_isNotNewEpisode() {
        val item = sampleEpisode(dateCreated = daysBefore(now, 15), played = false)
        assertFalse(item.isNewEpisode(now = now))
    }

    @Test
    fun watchedEpisode_isNotNewEpisode() {
        val item = sampleEpisode(dateCreated = daysBefore(now, 1), played = true)
        assertFalse(item.isNewEpisode(now = now))
    }

    @Test
    fun missingDateCreated_isNotNewEpisode() {
        val item = sampleEpisode(dateCreated = null, played = false)
        assertFalse(item.isNewEpisode(now = now))
    }

    @Test
    fun seriesInNewEpisodeSet_showsBadge() {
        val series = sampleSeries(id = "series-1")
        assertTrue(series.showsNewEpisodeBadge(setOf("series-1")))
    }

    @Test
    fun movie_neverShowsNewEpisodeBadge() {
        val movie = sampleMovie()
        assertFalse(movie.showsNewEpisodeBadge(setOf("series-1")))
    }

    @Test
    fun newSeriesBadge_requiresRecentLibraryAndPremiere() {
        val fresh = sampleSeries(id = "s-new", dateCreated = daysBefore(now, 2), premiereDate = daysBefore(now, 30))
        assertTrue(fresh.isNewSeriesForBadge(now = now))

        val oldShowRescanned = sampleSeries(
            id = "s-old",
            dateCreated = daysBefore(now, 2),
            premiereDate = daysBefore(now, 400),
        )
        assertFalse(oldShowRescanned.isNewSeriesForBadge(now = now))

        val libraryStale = sampleSeries(
            id = "s-stale",
            dateCreated = daysBefore(now, 20),
            premiereDate = daysBefore(now, 10),
        )
        assertFalse(libraryStale.isNewSeriesForBadge(now = now))
    }

    @Test
    fun moviePremiered89DaysAgo_isNewByPremiere() {
        val movie = sampleMovie(premiereDate = daysBefore(now, 89))
        assertTrue(movie.isNewByPremiere(now = now))
    }

    @Test
    fun moviePremiered91DaysAgo_isNotNewByPremiere() {
        val movie = sampleMovie(premiereDate = daysBefore(now, 91))
        assertFalse(movie.isNewByPremiere(now = now))
    }

    @Test
    fun newMoviesForBrowse_filtersByPremiereAndSortsDescending() {
        val older = sampleMovie(id = "m-old", premiereDate = daysBefore(now, 10))
        val newer = sampleMovie(id = "m-new", premiereDate = daysBefore(now, 2))
        val stale = sampleMovie(id = "m-stale", premiereDate = daysBefore(now, 120))
        val result = listOf(older, newer, stale).newMoviesForNewAndHotBrowse(now = now)
        assertEquals(listOf("m-new", "m-old"), result.map { it.id })
    }

    @Test
    fun newEpisodesForBrowse_picksFirstUnwatchedFromNewSeason() {
        val episodes = listOf(
            sampleEpisode(
                id = "s5e1",
                seriesId = "series-1",
                premiereDate = daysBefore(now, 7),
                played = false,
                parentIndexNumber = 5,
                indexNumber = 1,
            ),
            sampleEpisode(
                id = "s5e2",
                seriesId = "series-1",
                premiereDate = daysBefore(now, 5),
                played = false,
                parentIndexNumber = 5,
                indexNumber = 2,
            ),
        )
        val result = episodes.newEpisodesForNewAndHotBrowse(now = now)
        assertEquals(listOf("s5e1"), result.map { it.id })
    }

    @Test
    fun newEpisodesForBrowse_skipsWatchedFirstEpisodeAndShowsNextUnwatched() {
        val episodes = listOf(
            sampleEpisode(
                id = "s5e1",
                seriesId = "series-1",
                premiereDate = daysBefore(now, 7),
                played = true,
                parentIndexNumber = 5,
                indexNumber = 1,
            ),
            sampleEpisode(
                id = "s5e2",
                seriesId = "series-1",
                premiereDate = daysBefore(now, 5),
                played = false,
                parentIndexNumber = 5,
                indexNumber = 2,
            ),
        )
        val result = episodes.newEpisodesForNewAndHotBrowse(now = now)
        assertEquals(listOf("s5e2"), result.map { it.id })
    }

    @Test
    fun newEpisodesForBrowse_excludesOldSeasonImportedToServerRecently() {
        val episodes = listOf(
            sampleEpisode(
                id = "s1e1",
                seriesId = "series-1",
                premiereDate = daysBefore(now, 400),
                dateCreated = daysBefore(now, 1),
                played = false,
                parentIndexNumber = 1,
                indexNumber = 1,
            ),
        )
        val result = episodes.newEpisodesForNewAndHotBrowse(now = now)
        assertTrue(result.isEmpty())
    }

    @Test
    fun newEpisodesForBrowse_includesMultipleSeries() {
        val ep1 = sampleEpisode(
            id = "s1e1",
            seriesId = "series-1",
            premiereDate = daysBefore(now, 2),
            played = false,
        )
        val ep2 = sampleEpisode(
            id = "s2e1",
            seriesId = "series-2",
            premiereDate = daysBefore(now, 3),
            played = false,
        )
        val result = listOf(ep1, ep2).newEpisodesForNewAndHotBrowse(now = now)
        assertEquals(listOf("s1e1", "s2e1"), result.map { it.id })
    }

    @Test
    fun newEpisodesForBrowse_picksLowestNewSeasonNumber() {
        val season3 = sampleEpisode(
            id = "s3e1",
            seriesId = "series-1",
            premiereDate = daysBefore(now, 10),
            played = false,
            parentIndexNumber = 3,
            indexNumber = 1,
        )
        val season5 = sampleEpisode(
            id = "s5e1",
            seriesId = "series-1",
            premiereDate = daysBefore(now, 5),
            played = false,
            parentIndexNumber = 5,
            indexNumber = 1,
        )
        val result = listOf(season5, season3).newEpisodesForNewAndHotBrowse(now = now)
        assertEquals(listOf("s3e1"), result.map { it.id })
    }

    private fun daysBefore(from: Instant, days: Long): String {
        val created = Instant.fromEpochMilliseconds(
            from.toEpochMilliseconds() - days * 24L * 60L * 60L * 1000L,
        )
        return created.toString()
    }

    private fun sampleEpisode(
        dateCreated: String? = null,
        played: Boolean,
        id: String = "episode-1",
        seriesId: String = "series-1",
        parentIndexNumber: Int = 1,
        indexNumber: Int = 1,
        premiereDate: String? = daysBefore(now, 1),
    ) = MediaItem(
        id = id,
        name = "Episode $indexNumber",
        type = JellyfinItemType.Episode,
        overview = null,
        productionYear = 2024,
        runTimeTicks = null,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = "Test Series",
        seriesId = seriesId,
        seasonName = null,
        indexNumber = indexNumber,
        parentIndexNumber = parentIndexNumber,
        playedPercentage = null,
        playbackPositionTicks = 0L,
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
        dateCreated = dateCreated,
        premiereDate = premiereDate,
    )

    private fun sampleSeries(
        id: String,
        dateCreated: String? = null,
        premiereDate: String? = null,
    ) = MediaItem(
        id = id,
        name = "Test Series",
        type = JellyfinItemType.Series,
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
        premiereDate = premiereDate,
    )

    private fun sampleMovie(
        id: String = "movie-1",
        premiereDate: String? = daysBefore(now, 1),
    ) = MediaItem(
        id = id,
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
        dateCreated = null,
        premiereDate = premiereDate,
    )
}
