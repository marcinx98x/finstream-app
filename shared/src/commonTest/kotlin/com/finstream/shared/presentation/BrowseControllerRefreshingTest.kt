package com.finstream.shared.presentation

import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertEquals

class BrowseControllerRefreshingTest {
    @Test
    fun browseUiStateAfterPartial_setsRefreshingFlag() {
        val partial = sampleHomeData(rowCount = 1)

        val state = browseUiStateAfterPartial(partial)

        assertEquals(true, state.isRefreshing)
        assertFalse(state.isLoading)
        assertEquals(partial, state.data)
    }

    @Test
    fun browseUiStateAfterPartial_keepsRefreshingTrueAfterTier2Partial() {
        val tier1 = sampleHomeData(rowCount = 1)
        val tier2 = sampleHomeData(rowCount = 3)

        val afterTier1 = browseUiStateAfterPartial(tier1)
        val afterTier2 = browseUiStateAfterPartial(tier2)

        assertEquals(true, afterTier1.isRefreshing)
        assertEquals(true, afterTier2.isRefreshing)
        assertEquals(tier1, afterTier1.data)
        assertEquals(tier2, afterTier2.data)
    }

    private fun sampleHomeData(rowCount: Int): HomeScreenData = HomeScreenData(
        heroItem = null,
        heroCarouselItems = emptyList(),
        rows = List(rowCount) { index ->
            ContentRow(
                id = "row-$index",
                titleKey = "row_$index",
                items = listOf(sampleItem("item-$index")),
            )
        },
        newEpisodeSeriesIds = emptySet(),
    )

    private fun sampleItem(id: String): MediaItem = MediaItem(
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
        providerIds = emptyMap(),
    )
}
