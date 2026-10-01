package com.finstream.shared.cache

import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.MediaSourceInfo
import com.finstream.shared.model.PersonDto
import com.finstream.shared.playback.TrickplayManifest
import com.finstream.shared.presentation.BrowseController
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.network.createHttpClient
import com.finstream.shared.repository.MovieDetailExtrasResolver
import com.finstream.shared.repository.BoxSetIndex
import com.finstream.shared.repository.MovieDetailExtrasLoader
import com.finstream.shared.repository.Top10Resolver
import com.finstream.shared.session.InMemorySessionManager
import com.finstream.shared.session.JellyfinClientConfig
import com.finstream.shared.session.SavedProfile
import com.finstream.shared.session.SavedServer
import com.finstream.shared.session.SessionStorage
import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.BrowseTabConfiguration
import com.finstream.shared.settings.CachedProfilePickerPromo
import com.finstream.shared.settings.DefaultAudioLanguage
import com.finstream.shared.settings.DefaultSubtitlePreference
import com.finstream.shared.settings.MaxPlaybackResolution
import com.finstream.shared.settings.PlaybackMode
import com.finstream.shared.settings.StoredPlaybackSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BrowseSnapshotMapperTest {
    @Test
    fun toDiskSnapshotStripsHeavyMediaItemFields() {
        val item = sampleHeavyMediaItem()
        val lite = item.toDiskSnapshot()

        assertEquals(emptyList(), lite.people)
        assertEquals(emptyList(), lite.mediaSources)
        assertEquals(emptyMap(), lite.trickplayManifests)
        assertEquals(emptyList(), lite.remoteTrailers)
        assertEquals(emptyMap(), lite.providerIds)
        assertEquals(emptyList(), lite.localTrailerIds)
        assertEquals(item.id, lite.id)
        assertEquals(item.imageTags, lite.imageTags)
    }

    @Test
    fun toDiskSnapshotAppliesToHomeScreenData() {
        val data = HomeScreenData(
            heroItem = sampleHeavyMediaItem(),
            heroCarouselItems = listOf(sampleHeavyMediaItem()),
            rows = listOf(
                ContentRow(
                    id = "row-1",
                    titleKey = "row_popular",
                    items = listOf(sampleHeavyMediaItem()),
                ),
            ),
            newEpisodeSeriesIds = setOf("series-1"),
        )

        val lite = data.toDiskSnapshot()
        assertNotNull(lite.heroItem)
        assertEquals(emptyList(), lite.heroItem?.mediaSources)
        assertEquals(emptyList(), lite.rows.single().items.single().people)
        assertEquals(setOf("series-1"), lite.newEpisodeSeriesIds)
    }

    private fun sampleHeavyMediaItem(): MediaItem = MediaItem(
        id = "movie-1",
        name = "Test Movie",
        type = JellyfinItemType.Movie,
        overview = "Overview",
        productionYear = 2024,
        runTimeTicks = 1_000_000L,
        officialRating = "PG-13",
        communityRating = 8.5f,
        genres = listOf("Action"),
        productionLocations = listOf("Poland"),
        people = listOf(PersonDto(id = "p1", name = "Actor", role = "Actor", type = "Actor")),
        seriesName = null,
        seriesId = null,
        seasonName = null,
        indexNumber = null,
        parentIndexNumber = null,
        playedPercentage = null,
        playbackPositionTicks = 0L,
        isFavorite = false,
        played = false,
        imageTags = mapOf("Primary" to "tag-1"),
        backdropImageTags = listOf("backdrop-1"),
        parentBackdropItemId = null,
        parentBackdropImageTags = emptyList(),
        parentLogoItemId = null,
        parentLogoImageTag = null,
        parentPrimaryImageItemId = null,
        parentPrimaryImageTag = null,
        seriesPrimaryImageTag = null,
        childCount = null,
        mediaSources = listOf(MediaSourceInfo(id = "ms1", container = "mkv", name = "Source")),
        remoteTrailers = emptyList(),
        localTrailerIds = listOf("trailer-1"),
        providerIds = mapOf("Tmdb" to "123"),
        trickplayManifests = mapOf(
            "ms1" to TrickplayManifest(
                resolutionWidth = 320,
                thumbWidthPx = 160,
                thumbHeightPx = 90,
                tileGridWidth = 2,
                tileGridHeight = 2,
                thumbnailCount = 10,
                intervalMs = 10_000,
            ),
        ),
    )
}

class BrowseSnapshotPersistenceTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun encodeForDiskReturnsSmallerPayloadThanFullMediaItem() {
        val item = MediaItem(
            id = "movie-1",
            name = "Test Movie",
            type = JellyfinItemType.Movie,
            overview = "Overview",
            productionYear = 2024,
            runTimeTicks = 1_000_000L,
            officialRating = "PG-13",
            communityRating = 8.5f,
            genres = listOf("Action"),
            productionLocations = listOf("Poland"),
            people = listOf(PersonDto(id = "p1", name = "Actor", role = "Actor", type = "Actor")),
            seriesName = null,
            seriesId = null,
            seasonName = null,
            indexNumber = null,
            parentIndexNumber = null,
            playedPercentage = null,
            playbackPositionTicks = 0L,
            isFavorite = false,
            played = false,
            imageTags = mapOf("Primary" to "tag-1"),
            backdropImageTags = listOf("backdrop-1"),
            parentBackdropItemId = null,
            parentBackdropImageTags = emptyList(),
            parentLogoItemId = null,
            parentLogoImageTag = null,
            parentPrimaryImageItemId = null,
            parentPrimaryImageTag = null,
            seriesPrimaryImageTag = null,
            childCount = null,
            mediaSources = listOf(MediaSourceInfo(id = "ms1", container = "mkv", name = "Source")),
            remoteTrailers = emptyList(),
            localTrailerIds = listOf("trailer-1"),
            providerIds = mapOf("Tmdb" to "123"),
            trickplayManifests = mapOf(
            "ms1" to TrickplayManifest(
                resolutionWidth = 320,
                thumbWidthPx = 160,
                thumbHeightPx = 90,
                tileGridWidth = 2,
                tileGridHeight = 2,
                thumbnailCount = 10,
                intervalMs = 10_000,
            ),
        ),
        )
        val data = HomeScreenData(
            heroItem = null,
            heroCarouselItems = listOf(item),
            rows = emptyList(),
            newEpisodeSeriesIds = emptySet(),
        )

        val fullEncoded = json.encodeToString(
            CachedBrowseSnapshot(data = data, savedAtMillis = 1L),
        )
        val liteEncoded = BrowseSnapshotPersistence.encodeForDisk(json, data, savedAtMillis = 1L)

        assertNotNull(liteEncoded)
        assertTrue(liteEncoded.length < fullEncoded.length)
    }

    @Test
    fun encodeForDiskSkipsOversizedPayload() {
        val hugeOverview = "x".repeat(BrowseSnapshotPersistence.MAX_JSON_CHARS)
        val data = HomeScreenData(
            heroItem = null,
            heroCarouselItems = listOf(
                MediaItem(
                    id = "movie-1",
                    name = "Huge",
                    type = JellyfinItemType.Movie,
                    overview = hugeOverview,
                    productionYear = null,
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
                ),
            ),
            rows = emptyList(),
            newEpisodeSeriesIds = emptySet(),
        )

        assertNull(BrowseSnapshotPersistence.encodeForDisk(json, data, savedAtMillis = 1L))
    }

    @Test
    fun persistSafelyClearsCacheWhenPutFails() = runTest {
        val cache = ThrowingOnPutSnapshotCache()
        val data = HomeScreenData(
            heroItem = null,
            heroCarouselItems = emptyList(),
            rows = emptyList(),
            newEpisodeSeriesIds = emptySet(),
        )

        BrowseSnapshotPersistence.persistSafely(
            cache = cache,
            userId = "user-1",
            section = BrowseSection.Home,
            data = data,
            savedAtMillis = 1L,
        )

        assertEquals(1, cache.putAttempts)
        assertEquals(1, cache.clearCallCount)
        assertEquals("user-1", cache.clearCalledWith)
    }
}

class BrowseControllerSnapshotTest {
    @Test
    fun clearBrowseCacheClearsDiskSnapshotForCurrentUser() = runBlocking {
        val cache = RecordingSnapshotCache()
        val job = SupervisorJob()
        val scope = CoroutineScope(job)
        try {
            val controller = BrowseController(
                libraryRepository = testLibraryRepository(),
                scope = scope,
                snapshotCache = cache,
                currentUserId = { "user-1" },
            )

            controller.clearBrowseCache()
            delay(50)

            assertEquals(1, cache.clearCallCount)
            assertEquals("user-1", cache.clearCalledWith)
        } finally {
            job.cancel()
        }
    }

    @Test
    fun staleFetchCompletingAfterClearDoesNotRepopulateCacheOrDisk() = runBlocking {
        val cache = RecordingPutSnapshotCache()
        val job = SupervisorJob()
        val scope = CoroutineScope(job)
        val gate = CompletableDeferred<Unit>()
        val staleData = HomeScreenData(
            heroItem = null,
            heroCarouselItems = emptyList(),
            rows = listOf(ContentRow(id = "stale", titleKey = "row_popular", items = emptyList())),
            newEpisodeSeriesIds = emptySet(),
        )
        try {
            val controller = BrowseController(
                libraryRepository = testLibraryRepository(),
                scope = scope,
                snapshotCache = cache,
                currentUserId = { "user-1" },
                sectionDataLoader = { _, _ ->
                    gate.await()
                    staleData
                },
            )

            controller.load(BrowseSection.Home)
            delay(50)
            // Zmiana konfiguracji (np. ustawienie "brak") czysci cache i inkrementuje generacje.
            controller.clearBrowseCache()
            // Dopiero teraz konczy sie stare pobranie - powinno zostac porzucone.
            gate.complete(Unit)
            delay(50)

            assertEquals(0, cache.putCallCount)
            assertTrue(controller.uiState.value.data?.rows?.any { it.id == "stale" } != true)
        } finally {
            job.cancel()
        }
    }

    private fun testLibraryRepository(): LibraryRepository {
        val settings = object : AppSettingsStorage {
            override suspend fun getTmdbApiKey(): String = ""
            override suspend fun setTmdbApiKey(value: String) = Unit
            override suspend fun getPlaybackSettings(): StoredPlaybackSettings =
                StoredPlaybackSettings(
                    maxResolution = MaxPlaybackResolution.AUTO,
                    playbackMode = PlaybackMode.AUTO,
                    defaultAudioLanguage = DefaultAudioLanguage.POLISH,
                    defaultSubtitlePreference = DefaultSubtitlePreference.OFF,
                    autoplayNextEpisode = true,
                )
            override suspend fun setPlaybackSettings(settings: StoredPlaybackSettings) = Unit
            override suspend fun getBrowseTabConfiguration(userId: String): BrowseTabConfiguration? = null
            override suspend fun setBrowseTabConfiguration(userId: String, configuration: BrowseTabConfiguration) = Unit
            override suspend fun getProfilePickerPromo(serverUrl: String): CachedProfilePickerPromo? = null
            override suspend fun setProfilePickerPromo(promo: CachedProfilePickerPromo) = Unit
            override suspend fun getAppLanguageCode(): String = "pl"
            override suspend fun setAppLanguageCode(code: String) = Unit
        }
        val top10Resolver = Top10Resolver(
            jellyfinApiClient = JellyfinApiClient(createHttpClient()),
        )
        val sessionManager = InMemorySessionManager()
        val sessionStorage = object : SessionStorage {
            override suspend fun saveServer(server: SavedServer) = Unit
            override suspend fun getServer(): SavedServer? = null
            override suspend fun saveProfile(profile: SavedProfile) = Unit
            override suspend fun getProfiles(): List<SavedProfile> = emptyList()
            override suspend fun removeProfile(userId: String, serverUrl: String) = Unit
            override suspend fun saveLastActiveProfile(userId: String, serverUrl: String) = Unit
            override suspend fun getLastActiveProfileId(serverUrl: String): String? = null
            override suspend fun getDeviceId(): String = "test-device"
            override suspend fun saveAllowInsecureCertificates(allow: Boolean) = Unit
            override suspend fun getAllowInsecureCertificates(): Boolean = false
        }
        val authRepository = AuthRepository(
            apiClient = JellyfinApiClient(createHttpClient()),
            sessionManager = sessionManager,
            sessionStorage = sessionStorage,
            jellyfinClientConfig = JellyfinClientConfig(
                clientName = "test",
                deviceName = "test",
                clientVersion = "0",
            ),
            httpClientProvider = com.finstream.shared.network.HttpClientProvider(),
        )
        return LibraryRepository(
            apiClient = JellyfinApiClient(createHttpClient()),
            sessionManager = sessionManager,
            appSettingsStorage = settings,
            authRepository = authRepository,
            top10Resolver = top10Resolver,
            movieDetailExtrasResolver = MovieDetailExtrasResolver(
                jellyfinApiClient = JellyfinApiClient(createHttpClient()),
            ),
            boxSetIndex = BoxSetIndex(JellyfinApiClient(createHttpClient())),
            movieDetailExtrasLoader = MovieDetailExtrasLoader(
                apiClient = JellyfinApiClient(createHttpClient()),
                movieDetailExtrasResolver = MovieDetailExtrasResolver(
                    jellyfinApiClient = JellyfinApiClient(createHttpClient()),
                ),
            ),
        )
    }
}

private class RecordingSnapshotCache : BrowseSnapshotCache {
    var clearCallCount = 0
    var clearCalledWith: String? = null

    override suspend fun get(userId: String, section: BrowseSection): CachedBrowseSnapshot? = null

    override suspend fun put(
        userId: String,
        section: BrowseSection,
        data: HomeScreenData,
        savedAtMillis: Long,
    ) = Unit

    override suspend fun clear(userId: String?) {
        clearCallCount++
        clearCalledWith = userId
    }
}

private class RecordingPutSnapshotCache : BrowseSnapshotCache {
    var putCallCount = 0
    var clearCallCount = 0

    override suspend fun get(userId: String, section: BrowseSection): CachedBrowseSnapshot? = null

    override suspend fun put(
        userId: String,
        section: BrowseSection,
        data: HomeScreenData,
        savedAtMillis: Long,
    ) {
        putCallCount++
    }

    override suspend fun clear(userId: String?) {
        clearCallCount++
    }
}

private class ThrowingOnPutSnapshotCache : BrowseSnapshotCache {
    var putAttempts = 0
    var clearCallCount = 0
    var clearCalledWith: String? = null

    override suspend fun get(userId: String, section: BrowseSection): CachedBrowseSnapshot? = null

    override suspend fun put(
        userId: String,
        section: BrowseSection,
        data: HomeScreenData,
        savedAtMillis: Long,
    ) {
        putAttempts++
        throw IllegalStateException("disk write failed")
    }

    override suspend fun clear(userId: String?) {
        clearCallCount++
        clearCalledWith = userId
    }
}
