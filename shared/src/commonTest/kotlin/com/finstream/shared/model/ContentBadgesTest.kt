package com.finstream.shared.model

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContentBadgesTest {

    private val now = Clock.System.now()
    private val newContentLabels = CompactTileRibbonLabels(
        newEpisode = "Nowy odcinek",
        newSeason = "Nowy Sezon",
        newSeries = "Nowy serial",
        top10MoviesFormat = "nr.%d Filmy",
        top10SeriesFormat = "nr.%d Seriale",
    )

    @Test
    fun loveSupersedesLikeAndAward() {
        val item = sampleMovie(communityRating = 9f)
        val badges = resolve(item)
        assertEquals(listOf(TileFocusBadgeKind.YouWillLove), badges.map { it.kind })
    }

    @Test
    fun awardWhenRatingHighButNotLove() {
        val item = sampleMovie(communityRating = 8.2f)
        val badges = resolve(item)
        assertEquals(listOf(TileFocusBadgeKind.AwardWinning), badges.map { it.kind })
    }

    @Test
    fun watchAgainOnlyWhenFullyWatched() {
        val item = sampleMovie(played = true)
        val badges = resolve(item)
        assertTrue(badges.any { it.kind == TileFocusBadgeKind.WatchAgain })
    }

    @Test
    fun maxThreeBadges() {
        val item = sampleMovie(
            communityRating = 9f,
            played = true,
            people = listOf(
                actor("Tom Hanks"),
                actor("Actor Two"),
                actor("Actor Three"),
                actor("Actor Four"),
                actor("Actor Five"),
            ),
        )
        val badges = resolve(item, top10RankLabel = "#1 Filmy")
        assertEquals(3, badges.size)
        assertEquals(
            listOf(TileFocusBadgeKind.Top10, TileFocusBadgeKind.WatchAgain, TileFocusBadgeKind.YouWillLove),
            badges.map { it.kind },
        )
    }

    @Test
    fun watchAgainRetainedWithHighRating() {
        val item = sampleMovie(communityRating = 9f, played = true)
        val badges = resolve(item, top10RankLabel = "#1 Filmy")
        assertTrue(badges.any { it.kind == TileFocusBadgeKind.WatchAgain })
        assertTrue(badges.any { it.kind == TileFocusBadgeKind.YouWillLove })
    }

    @Test
    fun stellarCastOnlyForWhitelistedActor() {
        val item = sampleMovie(
            people = List(10) { index -> actor("Unknown Actor $index") },
        )
        val badges = resolve(item)
        assertFalse(badges.any { it.kind == TileFocusBadgeKind.StellarCast })
    }

    @Test
    fun stellarCastMatchesNormalizedName() {
        val item = sampleMovie(people = listOf(actor("Robert Downey, Jr.")))
        val badges = resolve(item, showNewEpisodeBadge = false)
        assertEquals(listOf(TileFocusBadgeKind.StellarCast), badges.map { it.kind })
    }

    @Test
    fun libraryRecentButNotNewSeries_hasNoOstatnioDodane() {
        val item = sampleSeries(
            dateCreated = daysBefore(20),
            premiereDate = daysBefore(40),
        )
        assertTrue(item.isRecentlyAddedToLibrary(now = now))
        assertFalse(item.isNewSeriesForBadge(now = now))
        val badges = resolve(item)
        assertFalse(badges.any { it.kind == TileFocusBadgeKind.RecentlyAdded })
        assertFalse(badges.any { it.label == "Ostatnio dodane" || it.label == "Nowy serial" })
    }

    @Test
    fun newEpisodeFocusBadgeUsesNewEpisodeLabel() {
        val item = sampleEpisode(dateCreated = daysBefore(2))
        val badges = resolve(item)
        val badge = badges.first { it.kind == TileFocusBadgeKind.NewEpisode }
        assertEquals("Nowy odcinek", badge.label)
    }

    @Test
    fun newSeasonFocusBadgeUsesNewSeasonLabel() {
        val item = sampleSeries(id = "s1", dateCreated = daysBefore(100), premiereDate = daysBefore(400))
        val badges = resolve(item, newEpisodeSeriesIds = setOf("s1"))
        val badge = badges.first { it.kind == TileFocusBadgeKind.NewEpisode }
        assertEquals("Nowy Sezon", badge.label)
    }

    @Test
    fun newSeriesFocusBadgeUsesMegaphoneKindAndNewSeriesLabel() {
        val item = sampleSeries(
            dateCreated = daysBefore(2),
            premiereDate = daysBefore(30),
        )
        val badges = resolve(item)
        val badge = badges.first { it.kind == TileFocusBadgeKind.RecentlyAdded }
        assertEquals("Nowy serial", badge.label)
    }

    @Test
    fun top10SuppressesNewContentBadge() {
        val item = sampleEpisode(dateCreated = daysBefore(1))
        val badges = resolve(item, top10RankLabel = "nr.1 Seriale")
        assertTrue(badges.any { it.kind == TileFocusBadgeKind.Top10 })
        assertFalse(badges.any { it.kind == TileFocusBadgeKind.NewEpisode })
    }

    @Test
    fun resolveNewContentFocusBadge_nullForMovie() {
        val item = sampleMovie(dateCreated = daysBefore(1))
        assertNull(resolveNewContentFocusBadge(item, emptySet(), newContentLabels))
    }

    private fun resolve(
        item: MediaItem,
        newEpisodeSeriesIds: Set<String> = emptySet(),
        showNewEpisodeBadge: Boolean = true,
        top10RankLabel: String? = null,
    ): List<TileFocusBadge> = resolveTileFocusBadges(
        item = item,
        newEpisodeSeriesIds = newEpisodeSeriesIds,
        showNewEpisodeBadge = showNewEpisodeBadge,
        top10RankLabel = top10RankLabel,
        labelFor = ::label,
        newContentLabels = newContentLabels,
    )

    private fun label(kind: TileFocusBadgeKind): String = kind.name

    private fun actor(name: String): PersonDto =
        PersonDto(id = name, name = name, role = "Actor", type = "Actor")

    private fun daysBefore(days: Long): String {
        val created = Instant.fromEpochMilliseconds(
            now.toEpochMilliseconds() - days * 24L * 60L * 60L * 1000L,
        )
        return created.toString()
    }

    private fun sampleMovie(
        communityRating: Float? = null,
        played: Boolean = false,
        people: List<PersonDto> = emptyList(),
        dateCreated: String? = null,
    ): MediaItem = MediaItem(
        id = "movie-1",
        name = "Test Movie",
        type = JellyfinItemType.Movie,
        overview = null,
        productionYear = 2024,
        runTimeTicks = null,
        officialRating = null,
        communityRating = communityRating,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = people,
        seriesName = null,
        seriesId = null,
        seasonName = null,
        indexNumber = null,
        parentIndexNumber = null,
        playedPercentage = if (played) 100.0 else null,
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
    )

    private fun sampleSeries(
        id: String = "series-1",
        dateCreated: String? = null,
        premiereDate: String? = null,
    ): MediaItem = MediaItem(
        id = id,
        name = "Test Series",
        type = JellyfinItemType.Series,
        overview = null,
        productionYear = 2024,
        premiereDate = premiereDate,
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
        dateCreated = dateCreated,
    )

    private fun sampleEpisode(dateCreated: String?): MediaItem = MediaItem(
        id = "ep-1",
        name = "Episode 1",
        type = JellyfinItemType.Episode,
        overview = null,
        productionYear = 2024,
        runTimeTicks = null,
        officialRating = null,
        communityRating = null,
        genres = emptyList(),
        productionLocations = emptyList(),
        people = emptyList(),
        seriesName = "Series",
        seriesId = "s1",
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
    )
}
