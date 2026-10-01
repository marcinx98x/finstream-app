package com.finstream.shared.repository

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CollectionDetailSortTest {

    @Test
    fun sortCollectionMovies_ordersByPremiereDateThenYearThenName() {
        val items = listOf(
            movie("c", premiereDate = "2010-05-01", year = 2010),
            movie("a", premiereDate = "2008-01-01", year = 2008),
            movie("b", premiereDate = null, year = 2009),
        )

        val sorted = sortCollectionMovies(items)

        assertEquals(listOf("a", "c", "b"), sorted.map { it.id })
    }

    @Test
    fun pickBestMovieCollection_prefersLargestCollectionWithAtLeastTwoItems() {
        val result = pickBestMovieCollection(
            listOf(
                CollectionCandidate("small", "Small", listOf(movie("1"), movie("2"))),
                CollectionCandidate("big", "Marvel", listOf(movie("a"), movie("b"), movie("c"))),
            ),
        )

        assertEquals("Marvel", result?.title)
        assertEquals(3, result?.items?.size)
    }

    @Test
    fun pickBestMovieCollection_returnsNullWhenOnlySingletonCollections() {
        val result = pickBestMovieCollection(
            listOf(
                CollectionCandidate("solo", "Solo", listOf(movie("only"))),
            ),
        )

        assertNull(result)
    }

    @Test
    fun filterSimilarExcludingCollection_removesDuplicates() {
        val collection = listOf(movie("shared"), movie("other"))
        val similar = listOf(movie("shared"), movie("new"))

        val filtered = filterSimilarExcludingCollection(similar, collection)

        assertEquals(listOf("new"), filtered.map { it.id })
    }

    @Test
    fun filterSimilarExcludingCollection_keepsAllWhenCollectionEmpty() {
        val similar = listOf(movie("a"), movie("b"))

        val filtered = filterSimilarExcludingCollection(similar, emptyList())

        assertEquals(listOf("a", "b"), filtered.map { it.id })
    }

    @Test
    fun filterBoxSetCandidatesContainingMovie_keepsOnlyRelevantCollections() {
        val candidates = listOf(
            CollectionCandidate("other", "Other", listOf(movie("a"), movie("b"))),
            CollectionCandidate("pie", "American Pie", listOf(movie("pie-1"), movie("pie-2"), movie("pie-3"))),
            CollectionCandidate("solo", "Solo", listOf(movie("pie-1"))),
        )

        val filtered = filterBoxSetCandidatesContainingMovie("pie-2", candidates)

        assertEquals(listOf("pie"), filtered.map { it.id })
    }

    @Test
    fun buildBoxSetCollectionCandidates_onlyLoadsMembershipHits() {
        val boxSets = listOf(
            "miss" to "Miss",
            "pie" to "American Pie",
            "other" to "Other Saga",
        )
        val itemsByBoxSet = mapOf(
            "pie" to listOf(movie("pie-1"), movie("pie-2"), movie("pie-3")),
            "other" to listOf(movie("x"), movie("y")),
        )

        val candidates = buildBoxSetCollectionCandidates(
            movieId = "pie-2",
            boxSets = boxSets,
            containsMovie = setOf("pie"),
            itemsByBoxSetId = itemsByBoxSet,
        )

        assertEquals(listOf("pie"), candidates.map { it.id })
        assertEquals(3, candidates.single().items.size)
    }

    @Test
    fun buildTmdbMovieCollectionRow_includesCurrentAndSortsOldestFirst() {
        val current = movie("hp2", premiereDate = "2002-11-15", year = 2002)
        val matched = listOf(
            movie("hp3", premiereDate = "2004-06-04", year = 2004),
            movie("hp1", premiereDate = "2001-11-16", year = 2001),
        )

        val row = buildTmdbMovieCollectionRow(
            title = "Harry Potter Collection",
            currentMovie = current,
            matchedParts = matched,
        )

        assertEquals("Harry Potter Collection", row?.title)
        assertEquals(listOf("hp1", "hp2", "hp3"), row?.items?.map { it.id })
    }

    @Test
    fun buildTmdbMovieCollectionRow_doesNotDuplicateCurrentMovie() {
        val current = movie("hp1", premiereDate = "2001-11-16", year = 2001)
        val matched = listOf(
            current,
            movie("hp2", premiereDate = "2002-11-15", year = 2002),
        )

        val row = buildTmdbMovieCollectionRow(
            title = "Harry Potter Collection",
            currentMovie = current,
            matchedParts = matched,
        )

        assertEquals(listOf("hp1", "hp2"), row?.items?.map { it.id })
    }

    @Test
    fun buildTmdbMovieCollectionRow_returnsNullWhenFewerThanTwoLibraryTitles() {
        val current = movie("solo", premiereDate = "2020-01-01", year = 2020)

        val row = buildTmdbMovieCollectionRow(
            title = "Solo Collection",
            currentMovie = current,
            matchedParts = emptyList(),
        )

        assertNull(row)
    }

    @Test
    fun buildTmdbMovieCollectionRow_worksForSeriesUniverses() {
        val current = series("got", premiereDate = "2011-04-17", year = 2011)
        val matched = listOf(
            series("hotd", premiereDate = "2022-08-21", year = 2022),
        )

        val row = buildTmdbMovieCollectionRow(
            title = "Game of Thrones Universe",
            currentMovie = current,
            matchedParts = matched,
        )

        assertEquals("Game of Thrones Universe", row?.title)
        assertEquals(listOf("got", "hotd"), row?.items?.map { it.id })
    }

    @Test
    fun pickBestOfficialSeriesList_requiresAtLeastTwoLibraryHits() {
        val result = pickBestOfficialSeriesList(
            currentItemId = "got",
            lists = listOf(
                OfficialSeriesList(1, "Solo", seriesTvdbIds = listOf(121361)),
            ),
            tvdbToItemId = mapOf(121361 to "got"),
        )

        assertNull(result)
    }

    @Test
    fun pickBestOfficialSeriesList_prefersMoreLibraryHitsThenSmallerList() {
        val result = pickBestOfficialSeriesList(
            currentItemId = "tvd",
            lists = listOf(
                OfficialSeriesList(
                    listId = 10,
                    title = "Huge dump",
                    seriesTvdbIds = listOf(1, 2, 3, 4, 5, 6, 7, 8),
                ),
                OfficialSeriesList(
                    listId = 20,
                    title = "The Vampire Diaries Universe",
                    seriesTvdbIds = listOf(111, 222, 333),
                ),
                OfficialSeriesList(
                    listId = 30,
                    title = "Same hits but bigger list",
                    seriesTvdbIds = listOf(111, 222, 333, 999, 1000),
                ),
            ),
            tvdbToItemId = mapOf(
                111 to "tvd",
                222 to "originals",
                333 to "legacies",
            ),
        )

        assertEquals(20, result?.listId)
        assertEquals("The Vampire Diaries Universe", result?.title)
        assertEquals(listOf("tvd", "originals", "legacies"), result?.itemIds)
    }

    @Test
    fun pickBestOfficialSeriesList_matchesTwoSpinoffsWithoutOriginalSeries() {
        val result = pickBestOfficialSeriesList(
            currentItemId = "hotd",
            lists = listOf(
                OfficialSeriesList(
                    listId = 7038,
                    title = "Game of Thrones Franchise",
                    seriesTvdbIds = listOf(121361, 351333, 399433),
                ),
            ),
            tvdbToItemId = mapOf(
                351333 to "hotd",
                399433 to "knight",
            ),
        )

        assertEquals(7038, result?.listId)
        assertEquals("Game of Thrones Franchise", result?.title)
        assertEquals(listOf("hotd", "knight"), result?.itemIds)
    }

    private fun series(
        id: String,
        premiereDate: String? = null,
        year: Int? = null,
    ) = movie(id, premiereDate, year).copy(type = JellyfinItemType.Series)

    private fun movie(
        id: String,
        premiereDate: String? = null,
        year: Int? = null,
    ) = MediaItem(
        id = id,
        name = id,
        type = JellyfinItemType.Movie,
        overview = null,
        productionYear = year,
        premiereDate = premiereDate,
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
    )
}
