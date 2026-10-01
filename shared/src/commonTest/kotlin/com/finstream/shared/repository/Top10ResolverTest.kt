package com.finstream.shared.repository

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.TmdbMediaKind
import com.finstream.shared.model.TmdbRankedEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Top10ResolverTest {
    @Test
    fun matchRankedEntriesPreservesTmdbOrder() {
        val movie101 = mediaItem("101", JellyfinItemType.Movie, "101")
        val movie202 = mediaItem("202", JellyfinItemType.Movie, "202")
        val index = Top10Resolver.buildTmdbIdIndex(listOf(movie101, movie202))
        val ranked = listOf(
            TmdbRankedEntry(101, TmdbMediaKind.Movie),
            TmdbRankedEntry(202, TmdbMediaKind.Movie),
            TmdbRankedEntry(303, TmdbMediaKind.Movie),
        )

        val result = Top10Resolver.matchRankedEntries(ranked, index, JellyfinItemType.Movie)

        assertEquals(listOf(movie101, movie202), result)
    }

    @Test
    fun matchRankedEntriesFiltersByItemType() {
        val movie = mediaItem("movie-1", JellyfinItemType.Movie, "101")
        val series = mediaItem("series-1", JellyfinItemType.Series, "202")
        val index = Top10Resolver.buildTmdbIdIndex(listOf(movie, series))
        val ranked = listOf(
            TmdbRankedEntry(101, TmdbMediaKind.Movie),
            TmdbRankedEntry(202, TmdbMediaKind.Tv),
        )

        val moviesOnly = Top10Resolver.matchRankedEntries(ranked, index, JellyfinItemType.Movie)
        val seriesOnly = Top10Resolver.matchRankedEntries(ranked, index, JellyfinItemType.Series)

        assertEquals(listOf(movie), moviesOnly)
        assertEquals(listOf(series), seriesOnly)
    }

    @Test
    fun matchRankedEntriesReturnsEmptyWhenNoLibraryMatches() {
        val ranked = listOf(TmdbRankedEntry(999, TmdbMediaKind.Movie))

        val result = Top10Resolver.matchRankedEntries(ranked, emptyMap(), JellyfinItemType.Movie)

        assertTrue(result.isEmpty())
    }

    @Test
    fun buildTmdbIdIndexUsesCompositeKeys() {
        val movie = mediaItem("movie-1", JellyfinItemType.Movie, "101")
        val series = mediaItem("series-1", JellyfinItemType.Series, "202")

        val index = Top10Resolver.buildTmdbIdIndex(listOf(movie, series))

        assertEquals(movie, index["movie:101"])
        assertEquals(series, index["tv:202"])
    }

    @Test
    fun sameNumericTmdbId_movieAndSeries_doNotCrossMatch() {
        val movie = mediaItem("movie-1", JellyfinItemType.Movie, "550")
        val series = mediaItem("series-1", JellyfinItemType.Series, "550")
        val index = Top10Resolver.buildTmdbIdIndex(listOf(movie, series))

        assertEquals(movie, index["movie:550"])
        assertEquals(series, index["tv:550"])

        val movieMatch = Top10Resolver.matchRankedEntries(
            ranked = listOf(TmdbRankedEntry(550, TmdbMediaKind.Movie)),
            index = index,
            itemType = null,
        )
        val seriesMatch = Top10Resolver.matchRankedEntries(
            ranked = listOf(TmdbRankedEntry(550, TmdbMediaKind.Tv)),
            index = index,
            itemType = null,
        )

        assertEquals(listOf(movie), movieMatch)
        assertEquals(listOf(series), seriesMatch)
    }

    @Test
    fun homeMixedNullItemType_matchesByMediaKind() {
        val movie = mediaItem("m1", JellyfinItemType.Movie, "10")
        val series = mediaItem("s1", JellyfinItemType.Series, "20")
        val index = Top10Resolver.buildTmdbIdIndex(listOf(movie, series))
        val ranked = listOf(
            TmdbRankedEntry(10, TmdbMediaKind.Movie),
            TmdbRankedEntry(20, TmdbMediaKind.Tv),
        )

        val result = Top10Resolver.matchRankedEntries(ranked, index, itemType = null)

        assertEquals(listOf(movie, series), result)
    }

    @Test
    fun mergeDistinctById_padsTowardTen() {
        val tmdb = (1..5).map { mediaItem("tmdb-$it", JellyfinItemType.Movie, "$it") }
        val jellyfin = (3..12).map { mediaItem("jf-$it", JellyfinItemType.Movie, "${100 + it}") }
        val merged = (tmdb + jellyfin).distinctBy { it.id }.take(Top10Resolver.TOP10_LIMIT)
        assertEquals(10, merged.size)
        assertEquals(tmdb.map { it.id }, merged.take(5).map { it.id })
    }

    private fun mediaItem(id: String, type: JellyfinItemType, tmdbId: String): MediaItem =
        MediaItem(
            id = id,
            name = "Title $id",
            type = type,
            overview = null,
            productionYear = 2024,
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
            providerIds = mapOf("Tmdb" to tmdbId),
        )
}
