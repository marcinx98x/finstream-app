package com.finstream.shared.repository

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.UserDto
import com.finstream.shared.network.createHttpClient
import com.finstream.shared.session.ServerSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BoxSetIndexTest {
    @Test
    fun findCollectionForMovie_returnsLargestContainingCollection() = runTest {
        val boxSetIndex = BoxSetIndex(apiClient = JellyfinApiClient(createHttpClient()))
        val pie1 = movie("pie-1")
        val pie2 = movie("pie-2")
        val pie3 = movie("pie-3")
        boxSetIndex.primeCache(
            userId = "user-1",
            candidates = listOf(
                CollectionCandidate("small", "Small", listOf(pie1, movie("other"))),
                CollectionCandidate("pie", "American Pie", listOf(pie1, pie2, pie3)),
            ),
        )

        val result = boxSetIndex.findCollectionForMovie(testSession(), "pie-2")

        assertEquals("American Pie", result?.title)
        assertEquals(listOf("pie-1", "pie-2", "pie-3"), result?.items?.map { it.id })
    }

    @Test
    fun findCollectionForMovie_returnsNullWhenMovieNotInAnyCollection() = runTest {
        val boxSetIndex = BoxSetIndex(apiClient = JellyfinApiClient(createHttpClient()))
        boxSetIndex.primeCache(
            userId = "user-1",
            candidates = listOf(
                CollectionCandidate("pie", "American Pie", listOf(movie("pie-1"), movie("pie-2"))),
            ),
        )

        val result = boxSetIndex.findCollectionForMovie(testSession(), "missing")

        assertNull(result)
    }

    private fun testSession() = ServerSession(
        serverUrl = "http://localhost",
        accessToken = "token",
        user = UserDto(id = "user-1", name = "Test"),
        deviceId = "device",
        clientName = "FinStream",
        deviceName = "Test",
        clientVersion = "1.0",
    )

    private fun movie(id: String) = MediaItem(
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
