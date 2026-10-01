package com.finstream.shared.repository

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.TmdbMediaKind
import com.finstream.shared.model.TmdbRankedEntry
import com.finstream.shared.model.tmdbIdOf
import com.finstream.shared.repository.filterSimilarExcludingCollection
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MovieDetailExtrasResolverTest {
    @Test
    fun resolveSimilar_filtersCollectionBeforeThresholdCheck() = runTest {
        val current = movie("current")
        val collection = listOf(movie("col-1"), movie("col-2"), movie("col-3"), movie("col-4"))
        val jellyfinSimilar = collection + listOf(movie("rec-1"), movie("rec-2"), movie("rec-3"))
        val resolver = MovieDetailExtrasResolver(
            jellyfinApiClient = com.finstream.shared.api.JellyfinApiClient(
                com.finstream.shared.network.createHttpClient(),
            ),
        )
        val session = com.finstream.shared.session.ServerSession(
            serverUrl = "http://localhost",
            accessToken = "token",
            user = com.finstream.shared.model.UserDto(id = "user", name = "Test"),
            deviceId = "device",
            clientName = "FinStream",
            deviceName = "Test",
            clientVersion = "1.0",
        )

        val result = resolver.resolveSimilar(
            session = session,
            item = current,
            jellyfinSimilar = jellyfinSimilar,
            collectionItems = collection,
        )

        assertEquals(listOf("rec-1", "rec-2", "rec-3"), result.map { it.id })
    }

    @Test
    fun filteredJellyfinBelowThreshold_whenCollectionDominates() {
        val collection = listOf(movie("c1"), movie("c2"), movie("c3"), movie("c4"))
        val jellyfin = collection + movie("solo")
        val filtered = filterSimilarExcludingCollection(jellyfin, collection)
        assertEquals(1, filtered.size)
        assertTrue(filtered.size < MovieDetailExtrasResolver.MIN_SIMILAR_ITEMS)
    }

    @Test
    fun tmdbIdOf_returnsTrimmedProviderId() {
        val item = movie("movie-1", tmdbId = "  12345  ")

        assertEquals("12345", tmdbIdOf(item))
    }

    @Test
    fun tmdbIdOf_returnsNullWhenMissing() {
        assertNull(tmdbIdOf(movie("movie-1")))
    }

    @Test
    fun similarMatchPreservesTmdbOrder() {
        val current = movie("current", tmdbId = "100")
        val first = movie("first", tmdbId = "101")
        val second = movie("second", tmdbId = "202")
        val index = mapOf(
            "movie:101" to first,
            "movie:202" to second,
            "movie:100" to current,
        )
        val ranked = listOf(
            TmdbRankedEntry(101, TmdbMediaKind.Movie),
            TmdbRankedEntry(202, TmdbMediaKind.Movie),
            TmdbRankedEntry(999, TmdbMediaKind.Movie),
        )

        val matched = Top10Resolver.matchRankedEntries(
            ranked = ranked,
            index = index,
            itemType = JellyfinItemType.Movie,
            limit = MovieDetailExtrasResolver.SIMILAR_LIMIT,
        )

        assertEquals(listOf("first", "second"), matched.map { it.id })
    }

    @Test
    fun recommendationsExcludeCollectionDuplicates() {
        val current = movie("current", tmdbId = "100")
        val inCollection = movie("collection-part", tmdbId = "202")
        val recommended = movie("recommended", tmdbId = "303")
        val index = mapOf(
            "movie:202" to inCollection,
            "movie:303" to recommended,
            "movie:100" to current,
        )
        val ranked = listOf(
            TmdbRankedEntry(202, TmdbMediaKind.Movie),
            TmdbRankedEntry(303, TmdbMediaKind.Movie),
        )

        val matched = Top10Resolver.matchRankedEntries(
            ranked = ranked,
            index = index,
            itemType = JellyfinItemType.Movie,
            limit = MovieDetailExtrasResolver.SIMILAR_LIMIT,
        ).filter { it.id != current.id && it.id !in setOf(inCollection.id) }

        assertEquals(listOf("recommended"), matched.map { it.id })
    }

    private fun movie(
        id: String,
        tmdbId: String? = null,
    ) = MediaItem(
        id = id,
        name = id,
        type = JellyfinItemType.Movie,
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
        providerIds = tmdbId?.let { mapOf("Tmdb" to it) }.orEmpty(),
    )
}
