package com.finstream.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

class CompactTileRibbonTest {

    private val labels = CompactTileRibbonLabels(
        newEpisode = "Nowy odcinek",
        newSeason = "Nowy Sezon",
        newSeries = "Nowy serial",
        top10MoviesFormat = "nr.%d Filmy",
        top10SeriesFormat = "nr.%d Seriale",
    )

    private val now = Clock.System.now()

    @Test
    fun top10BeatsNewSeriesBadge() {
        val series = series(id = "s1", recentlyAdded = true)
        val top10 = Top10RankLookup { id ->
            if (id == "s1") Top10RankInfo(6, JellyfinItemType.Series) else null
        }
        val ribbon = resolveCompactTileRibbon(
            item = series,
            top10 = top10,
            newEpisodeSeriesIds = emptySet(),
            labels = labels,
        )
        assertIs<CompactTileRibbon.Top10>(ribbon)
        assertEquals("nr.6 Seriale", ribbon.label)
    }

    @Test
    fun episodeInheritsSeriesTop10() {
        val episode = episode(id = "e1", seriesId = "s1", newEpisode = true)
        val top10 = Top10RankLookup { id ->
            if (id == "s1") Top10RankInfo(3, JellyfinItemType.Series) else null
        }
        val ribbon = resolveCompactTileRibbon(
            item = episode,
            top10 = top10,
            newEpisodeSeriesIds = emptySet(),
            labels = labels,
        )
        assertIs<CompactTileRibbon.Top10>(ribbon)
        assertEquals("nr.3 Seriale", ribbon.label)
    }

    @Test
    fun newEpisodeWhenNotTop10() {
        val episode = episode(id = "e1", seriesId = "s1", newEpisode = true)
        val ribbon = resolveCompactTileRibbon(
            item = episode,
            top10 = Top10RankLookup { null },
            newEpisodeSeriesIds = emptySet(),
            labels = labels,
        )
        assertEquals(CompactTileRibbon.Text("Nowy odcinek"), ribbon)
    }

    @Test
    fun newSeasonThenNewSeriesPriority() {
        val series = series(id = "s1", recentlyAdded = true, premiereDaysAgo = 30)
        assertEquals(
            CompactTileRibbon.Text("Nowy Sezon"),
            resolveCompactTileRibbon(
                item = series,
                top10 = null,
                newEpisodeSeriesIds = setOf("s1"),
                labels = labels,
            ),
        )
        assertEquals(
            CompactTileRibbon.Text("Nowy serial"),
            resolveCompactTileRibbon(
                item = series,
                top10 = null,
                newEpisodeSeriesIds = emptySet(),
                labels = labels,
            ),
        )
    }

    @Test
    fun oldPremiereWithFreshDateCreated_isNotNewSeries() {
        val series = series(id = "s1", recentlyAdded = true, premiereDaysAgo = 400)
        assertNull(
            resolveCompactTileRibbon(
                item = series,
                top10 = null,
                newEpisodeSeriesIds = emptySet(),
                labels = labels,
            ),
        )
    }

    @Test
    fun buildLookupFromTop10Rows() {
        val rows = listOf(
            ContentRow(
                id = "top_movies",
                titleKey = ROW_TOP_10_MOVIES,
                items = listOf(movie(id = "m1"), movie(id = "m2")),
            ),
            ContentRow(
                id = "top_series",
                titleKey = ROW_TOP_10_SERIES,
                items = listOf(series(id = "s1")),
            ),
        )
        val lookup = buildTop10RankLookup(rows)
        assertEquals(Top10RankInfo(2, JellyfinItemType.Movie), lookup.rankFor("m2"))
        assertEquals(Top10RankInfo(1, JellyfinItemType.Series), lookup.rankFor("s1"))
        assertNull(lookup.rankFor("missing"))
    }

    @Test
    fun buildLookupIgnoresHomeMixedTop10Row() {
        val rows = listOf(
            ContentRow(
                id = "top_home",
                titleKey = ROW_TOP_10,
                items = listOf(movie(id = "m1"), series(id = "s1")),
            ),
        )
        val lookup = buildTop10RankLookup(rows)
        assertNull(lookup.rankFor("m1"))
        assertNull(lookup.rankFor("s1"))
    }

    private fun daysBefore(days: Long): String {
        val created = Instant.fromEpochMilliseconds(
            now.toEpochMilliseconds() - days * 24L * 60L * 60L * 1000L,
        )
        return created.toString()
    }

    private fun movie(id: String) = sample(
        id = id,
        type = JellyfinItemType.Movie,
    )

    private fun series(
        id: String,
        recentlyAdded: Boolean = false,
        premiereDaysAgo: Long? = null,
    ) = sample(
        id = id,
        type = JellyfinItemType.Series,
        dateCreated = if (recentlyAdded) daysBefore(2) else null,
        premiereDate = premiereDaysAgo?.let { daysBefore(it) },
    )

    private fun episode(id: String, seriesId: String, newEpisode: Boolean) = sample(
        id = id,
        type = JellyfinItemType.Episode,
        seriesId = seriesId,
        dateCreated = if (newEpisode) daysBefore(2) else null,
    )

    private fun sample(
        id: String,
        type: JellyfinItemType,
        seriesId: String? = null,
        dateCreated: String? = null,
        premiereDate: String? = null,
    ) = MediaItem(
        id = id,
        name = "Item",
        type = type,
        overview = null,
        productionYear = 2024,
        runTimeTicks = 10_000_000_000L,
        officialRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = null,
        seriesId = seriesId,
        seasonName = null,
        indexNumber = 1,
        parentIndexNumber = 1,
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
}
