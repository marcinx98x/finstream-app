package com.finstream.shared.settings

import com.finstream.shared.presentation.BrowseSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrowseTabConfigurationTest {
    @Test
    fun defaultHomeSlotsMatchCurrentBrowseLayout() {
        val slots = defaultHomeSlots()
        assertEquals(10, slots.size)
        assertEquals(AppBrowseRowKind.ContinueWatching, slots[0].kind)
        assertEquals(AppBrowseRowKind.None, slots[1].kind)
        assertEquals(AppBrowseRowKind.New, slots[6].kind)
        assertEquals(AppBrowseRowKind.GenreAuto, slots[9].kind)
        assertTrue(slots.none { it.kind == AppBrowseRowKind.Popular })
        assertTrue(slots.none { it.kind == AppBrowseRowKind.NewMovies })
        assertTrue(slots.none { it.kind == AppBrowseRowKind.NewSeries })
        assertTrue(slots.none { it.kind == AppBrowseRowKind.AllMovies })
        assertTrue(slots.none { it.kind == AppBrowseRowKind.AllSeries })
    }

    @Test
    fun defaultMoviesAndSeriesIncludeNewAndRecentlyAdded() {
        assertEquals(7, defaultMoviesSlots().size)
        assertEquals(7, defaultSeriesSlots().size)
        assertEquals(AppBrowseRowKind.NewMovies, defaultMoviesSlots()[2].kind)
        assertEquals(AppBrowseRowKind.RecentlyAdded, defaultMoviesSlots()[3].kind)
        assertEquals(AppBrowseRowKind.GenreAuto, defaultMoviesSlots()[6].kind)
        assertEquals(AppBrowseRowKind.NewSeries, defaultSeriesSlots()[2].kind)
        assertEquals(AppBrowseRowKind.RecentlyAdded, defaultSeriesSlots()[3].kind)
        assertTrue(defaultMoviesSlots().none { it.kind == AppBrowseRowKind.AllMovies })
        assertTrue(defaultMoviesSlots().none { it.kind == AppBrowseRowKind.MovieCollections })
        assertTrue(defaultSeriesSlots().none { it.kind == AppBrowseRowKind.AllSeries })
    }

    @Test
    fun migrateEmptyOrNoneOnlySlotsUseDefaults() {
        val empty = BrowseTabConfiguration(
            homeSlots = emptyList(),
            moviesSlots = emptyList(),
            seriesSlots = emptyList(),
        )
        val fromEmpty = migrateBrowseTabConfiguration(empty)
        assertEquals(defaultHomeSlots().map { it.kind }, fromEmpty.homeSlots.map { it.kind })
        assertEquals(defaultMoviesSlots().map { it.kind }, fromEmpty.moviesSlots.map { it.kind })
        assertEquals(defaultSeriesSlots().map { it.kind }, fromEmpty.seriesSlots.map { it.kind })

        val noneOnly = BrowseTabConfiguration(
            homeSlots = listOf(BrowseCategorySlot(AppBrowseRowKind.None)),
            moviesSlots = listOf(BrowseCategorySlot(AppBrowseRowKind.None)),
            seriesSlots = listOf(BrowseCategorySlot(AppBrowseRowKind.None)),
        )
        val fromNone = migrateBrowseTabConfiguration(noneOnly)
        assertEquals(defaultHomeSlots().map { it.kind }, fromNone.homeSlots.map { it.kind })
        assertEquals(defaultMoviesSlots().map { it.kind }, fromNone.moviesSlots.map { it.kind })
        assertEquals(defaultSeriesSlots().map { it.kind }, fromNone.seriesSlots.map { it.kind })
    }

    @Test
    fun migrateDropsAllMoviesAndAllSeriesSlots() {
        val legacy = BrowseTabConfiguration(
            homeSlots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.New),
                BrowseCategorySlot(AppBrowseRowKind.AllMovies),
                BrowseCategorySlot(AppBrowseRowKind.AllSeries),
            ),
            moviesSlots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.NewMovies),
                BrowseCategorySlot(AppBrowseRowKind.AllMovies),
            ),
            seriesSlots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.NewSeries),
                BrowseCategorySlot(AppBrowseRowKind.AllSeries),
            ),
        )
        val migrated = migrateBrowseTabConfiguration(legacy)
        assertEquals(listOf(AppBrowseRowKind.New), migrated.homeSlots.map { it.kind })
        assertEquals(listOf(AppBrowseRowKind.NewMovies), migrated.moviesSlots.map { it.kind })
        assertEquals(listOf(AppBrowseRowKind.NewSeries), migrated.seriesSlots.map { it.kind })
    }

    @Test
    fun pickerOptionsExcludeAllMoviesAndAllSeries() {
        listOf(BrowseSection.Home, BrowseSection.Movies, BrowseSection.Series).forEach { section ->
            val options = AppBrowseCategoryCatalog.pickerOptions(section)
            assertTrue(options.none { it.kind == AppBrowseRowKind.AllMovies })
            assertTrue(options.none { it.kind == AppBrowseRowKind.AllSeries })
            assertTrue(options.none { it.kind == AppBrowseRowKind.MovieCollections })
        }
    }

    @Test
    fun pickerOptionsIncludeNewKindsPerSection() {
        val home = AppBrowseCategoryCatalog.pickerOptions(BrowseSection.Home)
        assertTrue(home.any { it.kind == AppBrowseRowKind.New })
        assertTrue(home.none { it.kind == AppBrowseRowKind.NewMovies })
        assertTrue(home.none { it.kind == AppBrowseRowKind.NewSeries })

        val movies = AppBrowseCategoryCatalog.pickerOptions(BrowseSection.Movies)
        assertTrue(movies.any { it.kind == AppBrowseRowKind.NewMovies })
        assertTrue(movies.any { it.kind == AppBrowseRowKind.RecentlyAdded })
        assertTrue(movies.none { it.kind == AppBrowseRowKind.MovieCollections })
        assertTrue(movies.none { it.kind == AppBrowseRowKind.New })

        val series = AppBrowseCategoryCatalog.pickerOptions(BrowseSection.Series)
        assertTrue(series.any { it.kind == AppBrowseRowKind.NewSeries })
        assertTrue(series.any { it.kind == AppBrowseRowKind.RecentlyAdded })
    }

    @Test
    fun migrateHomeMergesNewMoviesAndNewSeriesIntoNew() {
        val legacy = BrowseTabConfiguration(
            homeSlots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.ContinueWatching),
                BrowseCategorySlot(AppBrowseRowKind.NewMovies),
                BrowseCategorySlot(AppBrowseRowKind.NewSeries),
                BrowseCategorySlot(AppBrowseRowKind.Polish),
            ),
        )
        val migrated = migrateBrowseTabConfiguration(legacy)
        assertEquals(
            listOf(
                AppBrowseRowKind.ContinueWatching,
                AppBrowseRowKind.New,
                AppBrowseRowKind.Country,
            ),
            migrated.homeSlots.map { it.kind },
        )
        assertEquals("poland", migrated.homeSlots[2].countryName)
    }

    @Test
    fun migratePolishSlotBecomesCountryPoland() {
        val legacy = BrowseTabConfiguration(
            homeSlots = listOf(BrowseCategorySlot(AppBrowseRowKind.Polish)),
            moviesSlots = listOf(BrowseCategorySlot(AppBrowseRowKind.Polish)),
            seriesSlots = listOf(BrowseCategorySlot(AppBrowseRowKind.Polish)),
        )
        val migrated = migrateBrowseTabConfiguration(legacy)
        assertTrue(migrated.homeSlots.all { it.kind == AppBrowseRowKind.Country && it.countryName == "poland" })
        assertTrue(migrated.moviesSlots.any { it.kind == AppBrowseRowKind.Country && it.countryName == "poland" })
        assertTrue(migrated.seriesSlots.any { it.kind == AppBrowseRowKind.Country && it.countryName == "poland" })
    }

    @Test
    fun countrySlotRequiresCountryName() {
        val incomplete = BrowseCategorySlot(kind = AppBrowseRowKind.Country, countryName = null)
        val complete = BrowseCategorySlot(kind = AppBrowseRowKind.Country, countryName = "united_kingdom")
        assertTrue(!incomplete.isComplete())
        assertTrue(complete.isComplete())
    }

    @Test
    fun migrateKeepsMultipleGenreAutoSlots() {
        val legacy = BrowseTabConfiguration(
            homeSlots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.Top10),
                BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
                BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
                BrowseCategorySlot(AppBrowseRowKind.Documentaries),
            ),
        )
        val migrated = migrateBrowseTabConfiguration(legacy)
        assertEquals(2, migrated.homeSlots.count { it.kind == AppBrowseRowKind.GenreAuto })
        assertEquals(
            listOf(
                AppBrowseRowKind.Top10,
                AppBrowseRowKind.GenreAuto,
                AppBrowseRowKind.GenreAuto,
                AppBrowseRowKind.Documentaries,
            ),
            migrated.homeSlots.map { it.kind },
        )
    }

    @Test
    fun collectionSlotRequiresCollectionName() {
        val incomplete = BrowseCategorySlot(kind = AppBrowseRowKind.Collection, collectionName = null)
        val complete = BrowseCategorySlot(kind = AppBrowseRowKind.Collection, collectionName = "Marvel")
        assertTrue(!incomplete.isComplete())
        assertTrue(complete.isComplete())
    }

    @Test
    fun migrateTypeSlotsDoesNotInventNewMovies() {
        val legacyMovies = BrowseTabConfiguration(
            moviesSlots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.Top10),
                BrowseCategorySlot(AppBrowseRowKind.RecentlyAdded),
                BrowseCategorySlot(AppBrowseRowKind.AllMovies),
            ),
        )
        val migrated = migrateBrowseTabConfiguration(legacyMovies)
        assertEquals(
            listOf(
                AppBrowseRowKind.Top10,
                AppBrowseRowKind.RecentlyAdded,
            ),
            migrated.moviesSlots.map { it.kind },
        )
        assertTrue(migrated.moviesSlots.none { it.kind == AppBrowseRowKind.NewMovies })
    }

    @Test
    fun migrateDropsMovieCollectionsSlots() {
        val legacy = BrowseTabConfiguration(
            moviesSlots = listOf(
                BrowseCategorySlot(AppBrowseRowKind.Top10),
                BrowseCategorySlot(AppBrowseRowKind.MovieCollections),
                BrowseCategorySlot(AppBrowseRowKind.GenreAuto),
            ),
        )
        val migrated = migrateBrowseTabConfiguration(legacy)
        assertEquals(
            listOf(AppBrowseRowKind.Top10, AppBrowseRowKind.GenreAuto),
            migrated.moviesSlots.map { it.kind },
        )
        assertTrue(migrated.moviesSlots.none { it.kind == AppBrowseRowKind.MovieCollections })
        assertTrue(migrated.moviesSlots.none { it.kind == AppBrowseRowKind.NewMovies })
    }

    @Test
    fun genreSlotRequiresGenreName() {
        val incomplete = BrowseCategorySlot(kind = AppBrowseRowKind.Genre, genreName = null)
        val complete = BrowseCategorySlot(kind = AppBrowseRowKind.Genre, genreName = "Action")
        assertTrue(!incomplete.isComplete())
        assertTrue(complete.isComplete())
    }
}
