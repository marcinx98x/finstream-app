package com.finstream.shared.model

import com.finstream.shared.i18n.AppLanguage
import com.finstream.shared.i18n.Strings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MediaMetadataFormattingTest {

    private var previousLanguage = AppLanguage.POLISH

    @BeforeTest
    fun setUp() {
        previousLanguage = Strings.language
        Strings.language = AppLanguage.POLISH
    }

    @AfterTest
    fun tearDown() {
        Strings.language = previousLanguage
    }

    @Test
    fun formatsMovieLine() {
        val item = sampleItem(
            type = JellyfinItemType.Movie,
            genres = listOf("Horror", "Thriller"),
            year = 2025,
            runTimeTicks = (2L * 60 + 26) * 600_000_000L,
            officialRating = "18+",
        )
        assertEquals(
            listOf("Film", "Horror", "2025", "2h 26m", "18+"),
            buildContentMetadataParts(item),
        )
    }

    @Test
    fun formatsSeriesLineWithSeasonCount() {
        val item = sampleItem(
            type = JellyfinItemType.Series,
            genres = listOf("Sci-Fi"),
            year = 2025,
            officialRating = "16+",
            childCount = 76,
        )
        assertEquals(
            listOf("Serial", "Sci-Fi", "2025", "5 Sezonów", "16+"),
            buildContentMetadataParts(item, seriesSeasonCount = 5),
        )
    }

    @Test
    fun omitsSeasonCountWhenOnlyChildCountPresent() {
        val item = sampleItem(
            type = JellyfinItemType.Series,
            genres = listOf("Sci-Fi"),
            year = 2025,
            officialRating = "16+",
            childCount = 76,
        )
        assertEquals(
            listOf("Serial", "Sci-Fi", "2025", "16+"),
            buildContentMetadataParts(item),
        )
    }

    @Test
    fun formatsEpisodeLineUsingSeriesGenres() {
        val item = sampleItem(
            type = JellyfinItemType.Episode,
            genres = emptyList(),
            officialRating = "13+",
            parentIndexNumber = 1,
            indexNumber = 13,
        )
        assertEquals(
            listOf("S1E13", "Sci-Fi", "13+"),
            buildContentMetadataParts(item, seriesGenres = listOf("Sci-Fi")),
        )
    }

    @Test
    fun formatsEpisodeLineWithYearAndRuntime() {
        val item = sampleItem(
            type = JellyfinItemType.Episode,
            genres = listOf("Drama"),
            year = 2024,
            runTimeTicks = 45L * 600_000_000L,
            officialRating = "16+",
            parentIndexNumber = 1,
            indexNumber = 8,
        )
        assertEquals(
            listOf("S1E8", "Drama", "2024", "45m", "16+"),
            buildContentMetadataParts(item),
        )
    }

    @Test
    fun omitsMissingFields() {
        val item = sampleItem(type = JellyfinItemType.Movie)
        assertEquals(listOf("Film"), buildContentMetadataParts(item))
    }

    @Test
    fun formatRuntimeHoursMinutes() {
        assertEquals("2h 26m", formatRuntimeHoursMinutes((2L * 60 + 26) * 600_000_000L))
        assertEquals("45m", formatRuntimeHoursMinutes(45L * 600_000_000L))
        assertEquals("1h", formatRuntimeHoursMinutes(60L * 600_000_000L))
        assertNull(formatRuntimeHoursMinutes(null))
    }

    @Test
    fun polishSeasonCountPlural() {
        assertEquals("1 Sezon", formatSeasonCountLabel(1))
        assertEquals("2 Sezony", formatSeasonCountLabel(2))
        assertEquals("5 Sezonów", formatSeasonCountLabel(5))
        assertEquals("12 Sezonów", formatSeasonCountLabel(12))
        assertEquals("22 Sezony", formatSeasonCountLabel(22))
    }

    private fun sampleItem(
        type: JellyfinItemType,
        genres: List<String> = emptyList(),
        year: Int? = null,
        runTimeTicks: Long? = null,
        officialRating: String? = null,
        childCount: Int? = null,
        parentIndexNumber: Int? = null,
        indexNumber: Int? = null,
    ) = MediaItem(
        id = "item-1",
        name = "Item",
        type = type,
        overview = null,
        productionYear = year,
        runTimeTicks = runTimeTicks,
        officialRating = officialRating,
        genres = genres,
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = null,
        seriesId = null,
        seasonName = null,
        indexNumber = indexNumber,
        parentIndexNumber = parentIndexNumber,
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
        childCount = childCount,
        mediaSources = emptyList(),
    )
}
