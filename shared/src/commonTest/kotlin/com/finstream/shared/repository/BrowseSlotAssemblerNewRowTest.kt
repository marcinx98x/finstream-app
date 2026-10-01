package com.finstream.shared.repository

import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.settings.AppBrowseRowKind
import com.finstream.shared.settings.BrowseCategorySlot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrowseSlotAssemblerNewRowTest {
    @Test
    fun homeNewMergesMoviesAndSeriesByPremiereDate() {
        val parts = HomeBrowseParts(
            newMovies = listOf(
                item("m1", JellyfinItemType.Movie, "2020-01-01"),
                item("m2", JellyfinItemType.Movie, "2024-06-01"),
            ),
            newSeries = listOf(
                item("s1", JellyfinItemType.Series, "2023-01-01"),
            ),
        )
        val rows = BrowseSlotAssembler.rowsFromHomeSlots(
            slots = listOf(BrowseCategorySlot(AppBrowseRowKind.New)),
            parts = parts,
        )
        assertEquals(1, rows.size)
        assertEquals("row_new", rows[0].titleKey)
        assertEquals(listOf("m2", "s1", "m1"), rows[0].items.map { it.id })
    }

    @Test
    fun typeBrowseKeepsNewAndRecentlyAddedSeparate() {
        val parts = BrowseTypeRowParts(
            newByPremiere = listOf(item("n1", JellyfinItemType.Movie, "2024-01-01")),
            latest = listOf(item("r1", JellyfinItemType.Movie, "2020-01-01")),
        )
        val rows = BrowseSlotAssembler.rowsFromTypeBrowseSlots(
            section = BrowseSection.Movies,
            slots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.NewMovies),
                BrowseCategorySlot(AppBrowseRowKind.RecentlyAdded),
            ),
            parts = parts,
        )
        assertEquals(2, rows.size)
        assertEquals("row_new_movies", rows[0].titleKey)
        assertEquals("row_recently_added", rows[1].titleKey)
        assertEquals(listOf("n1"), rows[0].items.map { it.id })
        assertEquals(listOf("r1"), rows[1].items.map { it.id })
        assertTrue(rows.none { it.titleKey == "row_new" })
    }

    @Test
    fun homeEmitsEmptyShellsForConfiguredSlots() {
        val rows = BrowseSlotAssembler.rowsFromHomeSlots(
            slots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.ContinueWatching),
                BrowseCategorySlot(AppBrowseRowKind.Top10),
                BrowseCategorySlot(AppBrowseRowKind.New),
            ),
            parts = HomeBrowseParts(),
        )
        assertEquals(3, rows.size)
        assertTrue(rows.all { it.items.isEmpty() })
        assertEquals("continue_watching", rows[0].id)
        assertEquals("top_10_home", rows[1].id)
        assertEquals("new", rows[2].id)
    }

    @Test
    fun eachGenreAutoSlotEmitsOneRow() {
        val genreRows = listOf(
            ContentRow("genre_Horror", "Horror", listOf(item("h1", JellyfinItemType.Movie, "2024-01-01"))),
            ContentRow("genre_Action", "Action", listOf(item("a1", JellyfinItemType.Movie, "2024-01-01"))),
        )
        val rows = BrowseSlotAssembler.rowsFromHomeSlots(
            slots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
                BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
                BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
            ),
            parts = HomeBrowseParts(genreRows = genreRows),
        )
        assertEquals(3, rows.size)
        assertEquals(listOf("Horror", "Action", "row_genre_auto"), rows.map { it.titleKey })
        assertEquals("genre_Horror", rows[0].id)
        assertEquals("genre_Action", rows[1].id)
        assertEquals("genre_auto_2", rows[2].id)
        assertTrue(rows[2].items.isEmpty())
    }

    @Test
    fun genreAutoSkipsExplicitGenreDuplicates() {
        val genreRows = listOf(
            ContentRow("genre_Horror", "Horror", listOf(item("h1", JellyfinItemType.Movie, "2024-01-01"))),
            ContentRow("genre_Action", "Action", listOf(item("a1", JellyfinItemType.Movie, "2024-01-01"))),
        )
        val rows = BrowseSlotAssembler.rowsFromHomeSlots(
            slots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.Genre, genreName = "Horror"),
                BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
            ),
            parts = HomeBrowseParts(genreRows = genreRows),
            resolvedGenreRows = mapOf(
                0 to ContentRow("genre_Horror", "Horror", listOf(item("h2", JellyfinItemType.Movie, "2023-01-01"))),
            ),
        )
        assertEquals(2, rows.size)
        assertEquals("Horror", rows[0].titleKey)
        assertEquals("Action", rows[1].titleKey)
    }

    @Test
    fun duplicateCollectionSlotsEmitOnce() {
        val collection = ContentRow(
            id = "box-1",
            titleKey = "Marvel",
            items = listOf(
                item("m1", JellyfinItemType.Movie, "2020-01-01"),
                item("m2", JellyfinItemType.Movie, "2021-01-01"),
            ),
            displayTitle = "Marvel",
        )
        val rows = BrowseSlotAssembler.rowsFromHomeSlots(
            slots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.Collection, collectionName = "Marvel"),
                BrowseCategorySlot(AppBrowseRowKind.Collection, collectionName = "Marvel"),
            ),
            parts = HomeBrowseParts(),
            resolvedCollectionRows = mapOf(0 to collection, 1 to collection),
        )
        assertEquals(1, rows.size)
        assertEquals("box-1", rows[0].id)
    }

    @Test
    fun unresolvedCollectionEmitsEmptyShell() {
        val rows = BrowseSlotAssembler.rowsFromHomeSlots(
            slots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.Collection, collectionName = "Missing Box"),
            ),
            parts = HomeBrowseParts(),
            resolvedCollectionRows = emptyMap(),
        )
        assertEquals(1, rows.size)
        assertEquals("collection_slot_0", rows[0].id)
        assertEquals("Missing Box", rows[0].titleKey)
        assertTrue(rows[0].items.isEmpty())
    }

    private fun item(id: String, type: JellyfinItemType, premiereDate: String): MediaItem =
        MediaItem(
            id = id,
            name = id,
            type = type,
            overview = null,
            productionYear = 2024,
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
