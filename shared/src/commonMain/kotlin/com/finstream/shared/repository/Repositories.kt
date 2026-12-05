package com.finstream.shared.repository

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.ALL_MOVIES_ROW_ID
import com.finstream.shared.model.ALL_SERIES_ROW_ID
import com.finstream.shared.model.ROW_TOP_10
import com.finstream.shared.model.ROW_TOP_10_MOVIES
import com.finstream.shared.model.ROW_TOP_10_SERIES
import com.finstream.shared.model.TOP_10_HOME_ROW_ID
import com.finstream.shared.model.TOP_10_MOVIES_ROW_ID
import com.finstream.shared.model.TOP_10_SERIES_ROW_ID
import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.CountryAliases
import com.finstream.shared.model.GenreAliases
import com.finstream.shared.model.GenreCatalog
import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.LocalTrailer
import com.finstream.shared.model.MediaItem
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.USER_RATING_LOVE_VALUE
import com.finstream.shared.model.UserRatingState
import com.finstream.shared.model.MediaSegment
import com.finstream.shared.model.MediaSourceInfo
import com.finstream.shared.model.MediaStream
import com.finstream.shared.model.MediaUrlInfo
import com.finstream.shared.model.PagedMediaItems
import com.finstream.shared.model.PlaybackSession
import com.finstream.shared.model.PlaybackStream
import com.finstream.shared.model.PlayMethod
import com.finstream.shared.model.TrailerPlaybackStrategy
import com.finstream.shared.model.PlayerAudioTrack
import com.finstream.shared.model.PlayerSubtitleTrack
import com.finstream.shared.model.SearchHint
import com.finstream.shared.model.toMediaItem
import com.finstream.shared.model.isNewEpisode
import com.finstream.shared.model.newEpisodesForNewAndHotBrowse
import com.finstream.shared.model.newMoviesForNewAndHotBrowse
import com.finstream.shared.presentation.SearchQueryExpander
import com.finstream.shared.session.ServerSession
import com.finstream.shared.session.SessionManager
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.playback.createPlatformDeviceProfile
import com.finstream.shared.playback.decoderSignature
import com.finstream.shared.playback.resolveSeriesPlayTarget
import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.AppBrowseCategoryCatalog
import com.finstream.shared.settings.AppBrowseRowKind
import com.finstream.shared.settings.BrowseCategorySlot
import com.finstream.shared.settings.BrowseTabConfiguration
import com.finstream.shared.settings.FinStreamMovieCollectionResponse
import com.finstream.shared.settings.defaultBrowseTabConfiguration
import com.finstream.shared.settings.effectiveCountryId
import com.finstream.shared.settings.genreLookup
import com.finstream.shared.settings.isComplete
import com.finstream.shared.settings.migrateBrowseTabConfiguration
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.settings.TrackLanguageMatcher
import com.finstream.shared.settings.PlaybackMode
import com.finstream.shared.settings.MaxPlaybackResolution
import kotlin.random.Random
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import com.finstream.shared.presentation.FavoriteChange
import com.finstream.shared.presentation.ItemPlaybackProgress
import com.finstream.shared.presentation.PlaybackProgressSnapshot

private enum class ResumeFilter {
    All,
    Series,
    Movies,
}

private const val TV_HOME_CONTINUE_LIMIT = 15
private const val TV_HOME_RECENTLY_ADDED_LIMIT = 20
private const val HOME_SHARED_SNAPSHOT_TTL_MS = 60_000L
private const val BROWSE_CONFIG_NETWORK_TTL_MS = 60_000L
private const val GENRE_CATALOG_TTL_MS = 10 * 60_000L
private const val GENRE_CATALOG_RETRY_MS = 60_000L

private fun List<BrowseCategorySlot>.needsKind(kind: AppBrowseRowKind): Boolean =
    any { it.isComplete() && it.kind == kind }

private fun List<BrowseCategorySlot>.countKind(kind: AppBrowseRowKind): Int =
    count { it.isComplete() && it.kind == kind }

private fun List<BrowseCategorySlot>.explicitGenreCanonicalKeys(): Set<String> =
    mapNotNull { slot ->
        if (slot.kind != AppBrowseRowKind.Genre) return@mapNotNull null
        GenreAliases.canonicalKey(slot.genreLookup() ?: return@mapNotNull null)
    }.toSet()

data class TvHomePublishData(
    val continueWatching: List<MediaItem>,
    val recentlyAdded: List<MediaItem>,
    val accessToken: String,
)

data class ProfilePickerPromo(
    val title: String,
    val backdropUrl: String?,
    val logoUrl: String? = null,
)

data class PlayablePlayback(
    val itemId: String,
    val startTicks: Long,
    val item: MediaItem,
)

data class ScreensaverSlide(
    val itemId: String,
    val title: String,
    val backdropUrl: String,
    val logoUrl: String?,
    val year: Int?,
    val genres: List<String>,
)

private fun isDocumentaryGenre(genre: String): Boolean =
    GenreAliases.isDocumentary(genre)

class LibraryRepository(
    private val apiClient: JellyfinApiClient,
    private val sessionManager: SessionManager,
    private val appSettingsStorage: AppSettingsStorage,
    private val authRepository: AuthRepository,
    private val top10Resolver: Top10Resolver,
    private val movieDetailExtrasResolver: MovieDetailExtrasResolver,
    private val boxSetIndex: BoxSetIndex,
    private val movieDetailExtrasLoader: MovieDetailExtrasLoader,
) {
    private val _favoriteChanges = MutableSharedFlow<FavoriteChange>(extraBufferCapacity = 8)
    val favoriteChanges: SharedFlow<FavoriteChange> = _favoriteChanges.asSharedFlow()

    private val _playbackProgressRefresh = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val playbackProgressRefresh: SharedFlow<String> = _playbackProgressRefresh.asSharedFlow()

    /** After playback is saved, refresh Continue Watching and tile progress without reloading rows. */
    fun requestPlaybackProgressRefresh(playedItemId: String) {
        if (playedItemId.isBlank()) return
        invalidateHomeSharedSnapshot()
        _playbackProgressRefresh.tryEmit(playedItemId)
    }

    suspend fun loadPlaybackProgressSnapshot(playedItemId: String): PlaybackProgressSnapshot? {
        val session = sessionManager.currentSession() ?: return null
        val resume = loadResumeItems(session)
        val nextUp = runCatching {
            apiClient.getNextUp(session).items.map { it.toMediaItem() }
        }.getOrElse { emptyList() }
        val played = playedItemId.takeIf { it.isNotBlank() }?.let { id ->
            runCatching { apiClient.getItem(session, id).toMediaItem() }.getOrNull()
        }
        val seriesItem = played?.seriesId?.takeIf { it.isNotBlank() }?.let { seriesId ->
            runCatching { apiClient.getItem(session, seriesId).toMediaItem() }.getOrNull()
        }
        val home = enrichEpisodeSeriesImages(session, mergeContinueWatching(resume, nextUp))
        val movies = mergeContinueWatching(filterResume(resume, ResumeFilter.Movies), emptyList())
        val series = enrichEpisodeSeriesImages(
            session,
            mergeContinueWatching(filterResume(resume, ResumeFilter.Series), nextUp),
        )
        val progressById = buildMap {
            for (item in resume + nextUp + listOfNotNull(played, seriesItem)) {
                put(
                    item.id,
                    ItemPlaybackProgress(
                        playbackPositionTicks = item.playbackPositionTicks,
                        playedPercentage = item.playedPercentage,
                        played = item.played,
                    ),
                )
            }
        }
        return PlaybackProgressSnapshot(
            homeContinueWatching = home,
            moviesContinueWatching = movies,
            seriesContinueWatching = series,
            progressById = progressById,
        )
    }

    private data class CachedHomeShared(
        val userId: String,
        val snapshot: HomeSharedSnapshot,
        val expiresAtMillis: Long,
    )

    private var homeSharedSnapshotCache: CachedHomeShared? = null
    private val homeSharedSnapshotMutex = Mutex()
    private val browseConfigRefreshMutex = Mutex()
    private var browseConfigNetworkCache: BrowseTabConfiguration? = null
    private var browseConfigNetworkUserId: String? = null
    private var browseConfigNetworkFetchedAtMs: Long = 0L
    private val genreCatalogMutex = Mutex()
    private var genreCatalogScope: String? = null
    private var genreCatalogFetchedAtMs: Long = 0L

    /** Clears Resume/NextUp/Latest shared cache so Watch Next / Home reload get fresh data. */
    fun invalidateHomeSharedSnapshot() {
        homeSharedSnapshotCache = null
    }

    private fun requireSession(): ServerSession =
        sessionManager.currentSession() ?: error("Not authenticated")

    /**
     * Lightweight check that Jellyfin is accepting requests again.
     * [timeoutMs] cuts the wait short of the client's 30s connect timeout.
     */
    suspend fun pingCurrentServer(timeoutMs: Long): Boolean {
        val session = sessionManager.currentSession() ?: return false
        val url = session.serverUrl.trim().trimEnd('/')
        if (url.isEmpty()) return false
        return try {
            withTimeout(timeoutMs) {
                apiClient.getPublicSystemInfo(url)
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    suspend fun cachedProfilePickerPromo(): ProfilePickerPromo? {
        val serverUrl = authRepository.getSavedServer()?.url ?: return null
        val cached = appSettingsStorage.getProfilePickerPromo(serverUrl) ?: return null
        return ProfilePickerPromo(
            title = cached.title,
            backdropUrl = cached.backdropUrl,
            logoUrl = cached.logoUrl,
        )
    }

    /**
     * Random movies and series with a backdrop. When the server is unreachable, [fallbackItems]
     * (typically from the browse snapshot cache) are used instead so the screensaver still has
     * pictures the image cache may already hold.
     */
    suspend fun loadScreensaverSlides(
        limit: Int = 30,
        fallbackItems: List<MediaItem> = emptyList(),
    ): List<ScreensaverSlide> {
        val session = sessionManager.currentSession() ?: return emptyList()
        val remote = runCatching {
            apiClient.getRandomBackdropItems(session, limit).items.map { it.toMediaItem() }
        }.getOrNull()
        val candidates = remote?.takeIf { it.isNotEmpty() }
            ?: fallbackItems.distinctBy { it.id }.shuffled().take(limit)
        return candidates
            .filter { it.type == JellyfinItemType.Movie || it.type == JellyfinItemType.Series }
            .filter { it.backdropImageTags.isNotEmpty() || it.parentBackdropImageTags.isNotEmpty() }
            .mapNotNull { item ->
                val backdrop = backdropUrl(item, height = 1080) ?: return@mapNotNull null
                ScreensaverSlide(
                    itemId = item.id,
                    title = item.name,
                    backdropUrl = backdrop,
                    logoUrl = logoUrl(item),
                    year = item.productionYear,
                    genres = item.genres.take(3),
                )
            }
    }

    suspend fun loadProfilePickerPromo(): ProfilePickerPromo? {
        val sessions = authRepository.sessionsForProfilePickerPromo()
        if (sessions.isEmpty()) return null
        for (session in sessions) {
            val latest = runCatching {
                apiClient.getLatestItems(session, limit = 10)
                    .map { it.toMediaItem() }
                    .filter { it.type == JellyfinItemType.Movie || it.type == JellyfinItemType.Series }
            }.getOrNull() ?: continue
            val item = latest.firstOrNull { candidate ->
                candidate.backdropImageTags.isNotEmpty() ||
                    candidate.parentBackdropImageTags.isNotEmpty() ||
                    candidate.imageTags.containsKey("Primary")
            } ?: continue
            // Image URLs must use the same session that fetched Latest (token in Authorization
            // for API; tag-based image URLs still need a valid server session context).
            val promo = ProfilePickerPromo(
                title = item.name,
                backdropUrl = profilePickerPromoImageUrl(session, item, height = 1080),
                logoUrl = profilePickerPromoLogoUrl(session, item),
            )
            runCatching {
                appSettingsStorage.setProfilePickerPromo(
                    com.finstream.shared.settings.CachedProfilePickerPromo(
                        serverUrl = session.serverUrl.trim().trimEnd('/'),
                        title = promo.title,
                        backdropUrl = promo.backdropUrl,
                        logoUrl = promo.logoUrl,
                    ),
                )
            }
            return promo
        }
        return null
    }

    private fun profilePickerPromoLogoUrl(
        session: ServerSession,
        item: MediaItem,
    ): String? {
        item.imageTags["Logo"]?.let { tag ->
            return apiClient.imageUrl(
                session = session,
                itemId = item.id,
                imageType = "Logo",
                maxWidth = 400,
                tag = tag,
            )
        }
        val logoItemId = item.parentLogoItemId ?: return null
        val logoTag = item.parentLogoImageTag ?: return null
        return apiClient.imageUrl(
            session = session,
            itemId = logoItemId,
            imageType = "Logo",
            maxWidth = 400,
            tag = logoTag,
        )
    }

    private fun profilePickerPromoImageUrl(
        session: ServerSession,
        item: MediaItem,
        height: Int,
    ): String? {
        val backdropTag = item.parentBackdropImageTags.firstOrNull()
            ?: item.backdropImageTags.firstOrNull()
        if (backdropTag != null) {
            val backdropItemId = item.parentBackdropItemId ?: item.id
            return apiClient.imageUrl(
                session = session,
                itemId = backdropItemId,
                imageType = "Backdrop",
                maxHeight = height,
                tag = backdropTag,
                quality = 85,
            )
        }
        val primaryTag = item.imageTags["Primary"] ?: return null
        return apiClient.imageUrl(
            session = session,
            itemId = item.id,
            imageType = "Primary",
            maxHeight = height,
            tag = primaryTag,
            quality = 85,
        )
    }

    private var finStreamPluginAvailable: Boolean? = null

    /**
     * True when the FinStream Jellyfin plugin is installed and reachable.
     * Null until the first probe / browse-config fetch in this process.
     */
    fun isFinStreamPluginAvailableCached(): Boolean? = finStreamPluginAvailable

    suspend fun refreshFinStreamPluginAvailability(): Boolean {
        val session = sessionManager.currentSession() ?: run {
            finStreamPluginAvailable = false
            return false
        }
        val available = apiClient.pingFinStreamPlugin(session)
        finStreamPluginAvailable = available
        return available
    }

    /**
     * Loads the plugin's merged genre catalog for the current server/user and installs it in
     * [GenreAliases]. On failure the previous catalog for the same server stays; a different
     * server falls back to the built-in alias table.
     */
    private suspend fun ensureGenreCatalog(session: ServerSession, forceRefresh: Boolean = false) {
        val scope = "${session.serverUrl}|${session.user.id}"
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        if (!forceRefresh && genreCatalogScope == scope && now - genreCatalogFetchedAtMs < GENRE_CATALOG_TTL_MS) {
            return
        }
        genreCatalogMutex.withLock {
            val lockedNow = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
            if (!forceRefresh && genreCatalogScope == scope && lockedNow - genreCatalogFetchedAtMs < GENRE_CATALOG_TTL_MS) {
                return
            }
            val sameScope = genreCatalogScope == scope
            val remote = if (finStreamPluginAvailable == false) {
                null
            } else {
                runCatching { apiClient.getFinStreamGenres(session, lang = "en") }.getOrNull()
            }
            when {
                remote != null -> GenreAliases.installCatalog(GenreCatalog(remote.genres))
                !sameScope -> GenreAliases.installCatalog(null)
            }
            genreCatalogScope = scope
            genreCatalogFetchedAtMs = if (remote != null) lockedNow else lockedNow - GENRE_CATALOG_TTL_MS + GENRE_CATALOG_RETRY_MS
        }
    }

    suspend fun getBrowseTabConfiguration(forceRefresh: Boolean = false): BrowseTabConfiguration {
        val session = requireSession()
        return coroutineScope {
            val catalogJob = async { runCatching { ensureGenreCatalog(session, forceRefresh) } }
            val configuration = fetchBrowseTabConfiguration(session, forceRefresh)
            catalogJob.await()
            configuration
        }
    }

    private suspend fun fetchBrowseTabConfiguration(
        session: ServerSession,
        forceRefresh: Boolean,
    ): BrowseTabConfiguration {
        val userId = session.user.id
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        if (
            !forceRefresh &&
            browseConfigNetworkUserId == userId &&
            browseConfigNetworkCache != null &&
            now - browseConfigNetworkFetchedAtMs < BROWSE_CONFIG_NETWORK_TTL_MS
        ) {
            return browseConfigNetworkCache!!
        }

        return browseConfigRefreshMutex.withLock {
            val lockedNow = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
            if (
                !forceRefresh &&
                browseConfigNetworkUserId == userId &&
                browseConfigNetworkCache != null &&
                lockedNow - browseConfigNetworkFetchedAtMs < BROWSE_CONFIG_NETWORK_TTL_MS
            ) {
                return@withLock browseConfigNetworkCache!!
            }

            val remote = runCatching { apiClient.getFinStreamBrowseConfig(session) }.getOrNull()
            val migrated = if (remote != null) {
                finStreamPluginAvailable = true
                migrateBrowseTabConfiguration(remote.toBrowseTabConfiguration()).also {
                    appSettingsStorage.setBrowseTabConfiguration(userId, it)
                }
            } else {
                if (finStreamPluginAvailable == null) {
                    finStreamPluginAvailable = apiClient.pingFinStreamPlugin(session)
                }
                val stored = appSettingsStorage.getBrowseTabConfiguration(userId)
                    ?: defaultBrowseTabConfiguration()
                migrateBrowseTabConfiguration(stored).also { migratedStored ->
                    if (migratedStored != stored) {
                        appSettingsStorage.setBrowseTabConfiguration(userId, migratedStored)
                    }
                }
            }
            browseConfigNetworkCache = migrated
            browseConfigNetworkUserId = userId
            browseConfigNetworkFetchedAtMs = lockedNow
            migrated
        }
    }

    /** Local/default layout only — no network. Prefer this for first browse paint. */
    suspend fun getBrowseTabConfigurationCached(): BrowseTabConfiguration {
        val session = requireSession()
        val userId = session.user.id
        val stored = appSettingsStorage.getBrowseTabConfiguration(userId)
            ?: return defaultBrowseTabConfiguration()
        return migrateBrowseTabConfiguration(stored)
    }

    /**
     * Persists browse layout locally. No-op for callers when the FinStream plugin
     * manages layout on the server (UI should block edits in that case).
     */
    suspend fun saveBrowseTabConfiguration(configuration: BrowseTabConfiguration) {
        if (finStreamPluginAvailable == true || refreshFinStreamPluginAvailability()) {
            return
        }
        val userId = requireSession().user.id
        appSettingsStorage.setBrowseTabConfiguration(userId, configuration)
    }

    suspend fun getBrowseGenreNames(section: BrowseSection): List<String> {
        val session = requireSession()
        val includeItemTypes = AppBrowseCategoryCatalog.includeItemTypesForGenres(section)
        ensureGenreCatalog(session)
        GenreAliases.currentCatalog()?.let { catalog ->
            val wantsMovies = includeItemTypes.contains("Movie")
            val wantsSeries = includeItemTypes.contains("Series")
            val keys = catalog.groupsFor(includeMovies = wantsMovies, includeSeries = wantsSeries).map { it.key }
            return keys
                .map { GenreAliases.displayName(it, Strings.language) }
                .distinct()
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        }
        val raw = runCatching {
            val pageSize = 500
            var startIndex = 0
            val names = linkedSetOf<String>()
            while (true) {
                val page = apiClient.getGenres(
                    session = session,
                    includeItemTypes = includeItemTypes,
                    startIndex = startIndex,
                    limit = pageSize,
                )
                val batch = page.items.mapNotNull { it.name?.trim()?.takeIf { name -> name.isNotEmpty() } }
                if (batch.isEmpty()) break
                names.addAll(batch)
                startIndex += batch.size
                if (startIndex >= page.totalRecordCount || batch.size < pageSize) break
            }
            names.toList()
        }.getOrElse { emptyList() }
        return GenreAliases.localizeAndDedupe(raw, Strings.language)
    }

    /** All Jellyfin genres available for browse/search (Movie + Series). */
    suspend fun getBrowseGenres(): List<String> =
        getBrowseGenreNames(BrowseSection.Home)

    private suspend fun resolveGenreRowsForSlots(
        session: ServerSession,
        slots: List<BrowseCategorySlot>,
        includeItemTypes: String,
    ): Map<Int, ContentRow> = coroutineScope {
        slots.mapIndexed { index, slot ->
            async {
                if (slot.kind != AppBrowseRowKind.Genre) return@async null
                val lookup = slot.genreLookup() ?: return@async null
                val title = slot.genreName?.trim()?.takeIf { it.isNotEmpty() } ?: lookup
                val row = runCatching {
                    loadSingleGenreRow(session, lookup, title, includeItemTypes)
                }.getOrNull()
                row?.let { index to it }
            }
        }.awaitAll().filterNotNull().toMap()
    }

    private suspend fun resolveCountryRowsForSlots(
        session: ServerSession,
        slots: List<BrowseCategorySlot>,
        includeItemTypes: String,
    ): Map<Int, ContentRow> {
        val countrySlots = slots.mapIndexedNotNull { index, slot ->
            val countryId = slot.effectiveCountryId() ?: return@mapIndexedNotNull null
            index to countryId
        }
        if (countrySlots.isEmpty()) return emptyMap()

        val candidates = runCatching {
            loadItemsWithProductionLocations(session, includeItemTypes)
        }.getOrElse { emptyList() }

        return countrySlots.mapNotNull { (index, countryId) ->
            val items = candidates
                .filter { CountryAliases.matches(it.productionLocations, countryId) }
                .distinctBy { it.id }
                .sortedWith(
                    compareByDescending<MediaItem> { it.productionYear ?: 0 }
                        .thenBy { it.name },
                )
                .take(30)
            if (items.isEmpty()) return@mapNotNull null
            index to ContentRow(
                id = "country_$countryId",
                titleKey = CountryAliases.rowTitleKey(countryId),
                items = items,
            )
        }.toMap()
    }

    private suspend fun resolveCollectionRowsForSlots(
        session: ServerSession,
        slots: List<BrowseCategorySlot>,
    ): Map<Int, ContentRow> {
        val collectionSlots = slots.mapIndexedNotNull { index, slot ->
            if (slot.kind != AppBrowseRowKind.Collection) return@mapIndexedNotNull null
            val name = slot.collectionName?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapIndexedNotNull null
            index to name
        }
        if (collectionSlots.isEmpty()) return emptyMap()

        val boxSets = runCatching {
            loadAllBoxSets(session)
        }.getOrElse { emptyList() }
        if (boxSets.isEmpty()) return emptyMap()

        return collectionSlots.mapNotNull { (index, requestedName) ->
            val match = matchBoxSetByName(boxSets, requestedName) ?: return@mapNotNull null
            val items = runCatching {
                apiClient.getCollectionItems(session, match.id).items.map { it.toMediaItem() }
            }.getOrElse { emptyList() }
            if (items.size < 2) return@mapNotNull null
            index to ContentRow(
                id = match.id,
                titleKey = match.name,
                items = items.take(48),
                displayTitle = match.name,
            )
        }.toMap()
    }

    private data class BoxSetRef(val id: String, val name: String)

    private suspend fun loadAllBoxSets(session: ServerSession): List<BoxSetRef> {
        val results = mutableListOf<BoxSetRef>()
        var startIndex = 0
        val pageSize = 100
        while (startIndex < 500) {
            val page = apiClient.getBoxSets(session, limit = pageSize, startIndex = startIndex)
            if (page.items.isEmpty()) break
            page.items.forEach { dto ->
                results.add(BoxSetRef(id = dto.id, name = dto.name))
            }
            startIndex += pageSize
            if (page.items.size < pageSize) break
        }
        return results
    }

    private fun matchBoxSetByName(boxSets: List<BoxSetRef>, requestedName: String): BoxSetRef? {
        val needle = requestedName.trim().lowercase()
        if (needle.isEmpty()) return null
        boxSets.firstOrNull { it.name.trim().lowercase() == needle }?.let { return it }
        return boxSets.firstOrNull { it.name.trim().lowercase().contains(needle) }
            ?: boxSets.firstOrNull { needle.contains(it.name.trim().lowercase()) && it.name.isNotBlank() }
    }

    private suspend fun loadSingleGenreRow(
        session: ServerSession,
        genre: String,
        title: String,
        includeItemTypes: String,
    ): ContentRow? {
        val items = fetchItemsByGenreAliases(
            session = session,
            genre = genre,
            limit = 48,
            includeItemTypes = includeItemTypes,
        )
        if (items.isEmpty()) return null
        return ContentRow("genre_$title", title, items)
    }

    private fun HomeRowParts.toHomeBrowseParts(): HomeBrowseParts = HomeBrowseParts(
        resume = resume,
        favorites = favorites,
        becauseWatchedRow = becauseWatchedRow,
        popular = popular,
        top10HomeRow = top10HomeRow,
        topRated = topRated,
        uhdRow = uhdRow,
        newMovies = newMovies,
        newSeries = newSeries,
        documentaryRow = documentaryRow,
        genreRows = genreRows,
        allMoviesRow = allMoviesRow,
        allSeriesRow = allSeriesRow,
    )

    private fun TypeBrowseParts.toAssemblerParts(): BrowseTypeRowParts = BrowseTypeRowParts(
            resume = resume,
            top10Row = top10Row,
            latest = latest,
            newByPremiere = newByPremiere,
            documentaryRow = documentaryRow,
            genreRows = genreRows,
            catalogRow = catalogRow,
    )

    private suspend fun loadResumeItems(session: ServerSession): List<MediaItem> =
        apiClient.getResumeItems(session).items.map { it.toMediaItem() }

    private fun filterResume(items: List<MediaItem>, filter: ResumeFilter): List<MediaItem> =
        when (filter) {
            ResumeFilter.All -> items
            ResumeFilter.Series -> items.filter { it.type == JellyfinItemType.Episode }
            ResumeFilter.Movies -> items.filter { it.type == JellyfinItemType.Movie }
        }

    private fun episodeNeedsSeriesImageEnrichment(item: MediaItem): Boolean =
        item.type == JellyfinItemType.Episode &&
            item.seriesId != null &&
            item.parentBackdropImageTags.isEmpty() &&
            item.parentPrimaryImageTag.isNullOrBlank() &&
            item.seriesPrimaryImageTag.isNullOrBlank()

    private fun episodeNeedsSeriesMetadataEnrichment(item: MediaItem): Boolean =
        item.type == JellyfinItemType.Episode &&
            item.seriesId != null &&
            (
                item.genres.isEmpty() ||
                    item.officialRating.isNullOrBlank() ||
                    item.seriesName.isNullOrBlank() ||
                    item.productionYear == null
                )

    private fun episodeNeedsSeriesEnrichment(item: MediaItem): Boolean =
        episodeNeedsSeriesImageEnrichment(item) || episodeNeedsSeriesMetadataEnrichment(item)

    private suspend fun enrichEpisodeSeriesImages(
        session: ServerSession,
        items: List<MediaItem>,
    ): List<MediaItem> = coroutineScope {
        val seriesIds = items
            .filter { episodeNeedsSeriesEnrichment(it) }
            .mapNotNull { it.seriesId }
            .distinct()
        if (seriesIds.isEmpty()) return@coroutineScope items

        val seriesById = seriesIds
            .map { id ->
                async {
                    id to runCatching { apiClient.getItem(session, id).toMediaItem() }.getOrNull()
                }
            }
            .awaitAll()
            .toMap()

        items.map { item ->
            if (!episodeNeedsSeriesEnrichment(item)) return@map item
            val series = item.seriesId?.let { seriesById[it] } ?: return@map item
            val seriesPrimaryTag = series.imageTags["Primary"]
            item.copy(
                parentBackdropItemId = item.parentBackdropItemId ?: series.id,
                parentBackdropImageTags = item.parentBackdropImageTags.ifEmpty { series.backdropImageTags },
                parentPrimaryImageItemId = item.parentPrimaryImageItemId ?: series.id,
                parentPrimaryImageTag = item.parentPrimaryImageTag ?: seriesPrimaryTag,
                seriesPrimaryImageTag = item.seriesPrimaryImageTag ?: seriesPrimaryTag,
                genres = item.genres.ifEmpty { series.genres },
                officialRating = item.officialRating?.takeIf { it.isNotBlank() } ?: series.officialRating,
                seriesName = item.seriesName?.takeIf { it.isNotBlank() } ?: series.name,
                productionYear = item.productionYear ?: series.productionYear,
            )
        }
    }

    private suspend fun loadContinueWatchingItems(
        session: ServerSession,
        filter: ResumeFilter,
    ): List<MediaItem> = coroutineScope {
        val resume = async { filterResume(loadResumeItems(session), filter) }
        val nextUp = async {
            if (filter == ResumeFilter.Movies) {
                emptyList()
            } else {
                apiClient.getNextUp(session).items.map { it.toMediaItem() }
            }
        }
        val merged = mergeContinueWatching(resume.await(), nextUp.await())
        enrichEpisodeSeriesImages(session, merged)
    }

    private data class HomeSharedSnapshot(
        val resume: List<MediaItem>,
        val nextUp: List<MediaItem>,
        val latestItems: List<MediaItem>,
    )

    private data class HomeRowParts(
        val resume: List<MediaItem>,
        val favorites: List<MediaItem> = emptyList(),
        val recentlyWatched: List<MediaItem> = emptyList(),
        val becauseWatchedRow: ContentRow? = null,
        val popular: List<MediaItem> = emptyList(),
        val top10HomeRow: ContentRow? = null,
        val topRated: List<MediaItem> = emptyList(),
        val uhdRow: ContentRow? = null,
        val newMovies: List<MediaItem> = emptyList(),
        val newSeries: List<MediaItem> = emptyList(),
        val documentaryRow: ContentRow? = null,
        val genreRows: List<ContentRow> = emptyList(),
        val allMoviesRow: ContentRow? = null,
        val allSeriesRow: ContentRow? = null,
    )

    private suspend fun fetchHomeSharedSnapshot(session: ServerSession): HomeSharedSnapshot {
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        homeSharedSnapshotCache?.let { cached ->
            if (cached.userId == session.user.id && now < cached.expiresAtMillis) {
                return cached.snapshot
            }
        }
        return homeSharedSnapshotMutex.withLock {
            val lockedNow = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
            homeSharedSnapshotCache?.let { cached ->
                if (cached.userId == session.user.id && lockedNow < cached.expiresAtMillis) {
                    return@withLock cached.snapshot
                }
            }
            val snapshot = coroutineScope {
                val resumeDeferred = async {
                    runCatching { loadResumeItems(session) }.getOrElse { emptyList() }
                }
                val nextUpDeferred = async {
                    runCatching {
                        apiClient.getNextUp(session).items.map { it.toMediaItem() }
                    }.getOrElse { emptyList() }
                }
                val latestDeferred = async {
                    runCatching {
                        apiClient.getLatestItems(session, limit = 30).map { it.toMediaItem() }
                    }.getOrElse { emptyList() }
                }
                HomeSharedSnapshot(
                    resume = resumeDeferred.await(),
                    nextUp = nextUpDeferred.await(),
                    latestItems = latestDeferred.await(),
                )
            }
            homeSharedSnapshotCache = CachedHomeShared(
                userId = session.user.id,
                snapshot = snapshot,
                expiresAtMillis = lockedNow + HOME_SHARED_SNAPSHOT_TTL_MS,
            )
            snapshot
        }
    }

    private fun resolveNewEpisodeSeriesIdsFromSnapshot(snapshot: HomeSharedSnapshot): Set<String> =
        (snapshot.nextUp + snapshot.latestItems)
            .filter { it.isNewEpisode() }
            .mapNotNull { it.seriesId }
            .toSet()

    private fun resolveNewEpisodeSeriesIdsFromNextUp(nextUp: List<MediaItem>): Set<String> =
        nextUp.filter { it.isNewEpisode() }.mapNotNull { it.seriesId }.toSet()

    private suspend fun resolveNewEpisodeSeriesIds(session: ServerSession): Set<String> =
        resolveNewEpisodeSeriesIdsFromSnapshot(fetchHomeSharedSnapshot(session))

    private fun heroCarouselFromLatest(latestItems: List<MediaItem>, limit: Int = 6): List<MediaItem> =
        latestItems
            .filter { it.type == JellyfinItemType.Movie || it.type == JellyfinItemType.Series }
            .distinctBy { it.id }
            .take(limit)

    private fun genresFromLatest(latestItems: List<MediaItem>): List<String> =
        latestItems.take(30).flatMap { it.genres }.distinct().take(12)

    private fun assembleHomeRows(
        parts: HomeRowParts,
        slots: List<BrowseCategorySlot>,
        resolvedGenreRows: Map<Int, ContentRow>,
        resolvedCountryRows: Map<Int, ContentRow>,
        resolvedCollectionRows: Map<Int, ContentRow>,
    ): List<ContentRow> = BrowseSlotAssembler.rowsFromHomeSlots(
        slots = slots,
        parts = parts.toHomeBrowseParts(),
        resolvedGenreRows = resolvedGenreRows,
        resolvedCountryRows = resolvedCountryRows,
        resolvedCollectionRows = resolvedCollectionRows,
    )

    private fun homeScreenDataFromParts(
        parts: HomeRowParts,
        heroCarousel: List<MediaItem>,
        newEpisodeSeriesIds: Set<String>,
        slots: List<BrowseCategorySlot>,
        resolvedGenreRows: Map<Int, ContentRow>,
        resolvedCountryRows: Map<Int, ContentRow>,
        resolvedCollectionRows: Map<Int, ContentRow>,
    ): HomeScreenData = HomeScreenData(
        heroItem = null,
        heroCarouselItems = heroCarousel,
        rows = assembleHomeRows(
            parts,
            slots,
            resolvedGenreRows,
            resolvedCountryRows,
            resolvedCollectionRows,
        ),
        newEpisodeSeriesIds = newEpisodeSeriesIds,
    )

    suspend fun loadNewEpisodeSeriesIds(): Set<String> {
        val session = requireSession()
        return resolveNewEpisodeSeriesIds(session)
    }

    private fun MutableList<ContentRow>.addContinueWatchingRow(items: List<MediaItem>) {
        if (items.isNotEmpty()) {
            add(ContentRow("continue_watching", "row_continue_watching", items))
        }
    }

    private suspend fun scanItemsWithProductionLocations(
        session: ServerSession,
        includeItemTypes: String,
        perTypeLimit: Int,
    ): List<MediaItem> {
        val results = mutableListOf<MediaItem>()
        var startIndex = 0
        val pageSize = 100
        val maxScan = 150

        while (results.size < perTypeLimit && startIndex < maxScan) {
            val page = apiClient.getItemsPage(
                session = session,
                includeItemTypes = includeItemTypes,
                startIndex = startIndex,
                limit = pageSize,
                sortBy = "ProductionYear",
                sortOrder = "Descending",
            )
            if (page.items.isEmpty()) break

            page.items
                .map { it.toMediaItem() }
                .forEach { item ->
                    if (results.size < perTypeLimit && results.none { it.id == item.id }) {
                        results.add(item)
                    }
                }

            startIndex += pageSize
            if (page.items.size < pageSize) break
        }

        return results
    }

    private suspend fun loadItemsWithProductionLocations(
        session: ServerSession,
        includeItemTypes: String,
        limitPerType: Int = 60,
    ): List<MediaItem> {
        val types = includeItemTypes.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return types.flatMap { type ->
            scanItemsWithProductionLocations(session, type, perTypeLimit = limitPerType)
        }.distinctBy { it.id }
    }

    private suspend fun loadDocumentaryRow(
        session: ServerSession,
        includeItemTypes: String,
        rowId: String,
        limit: Int = 30,
    ): ContentRow? {
        // One OR query across every documentary spelling, so a small "Documentary" set never hides
        // a larger "Dokumentalne" one.
        val items = fetchItemsByGenreAliases(
            session = session,
            genre = "Documentary",
            limit = limit,
            includeItemTypes = includeItemTypes,
            sortBy = "DateCreated",
            sortOrder = "Descending",
        ).take(limit)
        if (items.isEmpty()) return null
        return ContentRow(rowId, "row_documentaries", items)
    }

    private suspend fun loadUhdRow(
        session: ServerSession,
        rowId: String = "uhd_home",
        limit: Int = 30,
    ): ContentRow? {
        val items = apiClient.getUhdItems(session, limit = limit)
            .items
            .map { it.toMediaItem() }
            .filter { it.type == JellyfinItemType.Movie || it.type == JellyfinItemType.Series }
        if (items.isEmpty()) return null
        return ContentRow(rowId, "row_uhd", items)
    }

    private suspend fun loadTop10Row(
        session: ServerSession,
        apiType: String,
        itemType: JellyfinItemType?,
        rowId: String,
        titleKey: String,
    ): ContentRow? {
        val items = runCatching {
            top10Resolver.resolve(
                session = session,
                includeItemTypes = apiType,
                itemType = itemType,
            )
        }.getOrElse { error ->
            println("[FinStream] Top10 row=$rowId failed: ${error.message}")
            emptyList()
        }
        if (items.size < Top10Resolver.MIN_TOP10_ITEMS) return null
        return ContentRow(rowId, titleKey, items)
    }

    suspend fun loadHomeScreen(
        onPartial: suspend (HomeScreenData) -> Unit = {},
    ): HomeScreenData = coroutineScope {
        val session = requireSession()
        // Await plugin layout before need* / fetches — fire-and-forget left stale need flags.
        val homeSlots = runCatching {
            getBrowseTabConfiguration(forceRefresh = true).homeSlots
        }.getOrElse {
            getBrowseTabConfigurationCached().homeSlots
        }

        var parts = HomeRowParts(resume = emptyList())
        var resolvedGenreRows: Map<Int, ContentRow> = emptyMap()
        var resolvedCountryRows: Map<Int, ContentRow> = emptyMap()
        var resolvedCollectionRows: Map<Int, ContentRow> = emptyMap()
        var heroCarousel: List<MediaItem> = emptyList()
        var newEpisodeSeriesIds: Set<String> = emptySet()
        val emitMutex = Mutex()
        suspend fun emitPartial(update: (() -> Unit)? = null) {
            emitMutex.withLock {
                update?.invoke()
                onPartial(
                    homeScreenDataFromParts(
                        parts,
                        heroCarousel,
                        newEpisodeSeriesIds,
                        homeSlots,
                        resolvedGenreRows,
                        resolvedCountryRows,
                        resolvedCollectionRows,
                    ),
                )
            }
        }
        emitPartial()

        val needTopRated = homeSlots.needsKind(AppBrowseRowKind.TopRated)
        val needNew = homeSlots.needsKind(AppBrowseRowKind.New) ||
            homeSlots.needsKind(AppBrowseRowKind.NewMovies) ||
            homeSlots.needsKind(AppBrowseRowKind.NewSeries)
        val needMyList = homeSlots.needsKind(AppBrowseRowKind.MyList)
        val needBecause = homeSlots.needsKind(AppBrowseRowKind.BecauseYouWatched)
        val needCountrySlots = homeSlots.any { it.effectiveCountryId() != null }
        val needCollectionSlots = homeSlots.any {
            it.kind == AppBrowseRowKind.Collection && it.isComplete()
        }
        val needDocs = homeSlots.needsKind(AppBrowseRowKind.Documentaries)
        val needUhd = homeSlots.needsKind(AppBrowseRowKind.Uhd)
        val needTop10 = homeSlots.needsKind(AppBrowseRowKind.Top10)
        val needAllMovies = homeSlots.needsKind(AppBrowseRowKind.AllMovies)
        val needAllSeries = homeSlots.needsKind(AppBrowseRowKind.AllSeries)
        val needGenreSlots = homeSlots.any { it.kind == AppBrowseRowKind.Genre && it.isComplete() }
        val needGenreAuto = homeSlots.needsKind(AppBrowseRowKind.GenreAuto)

        val sharedDeferred = async { fetchHomeSharedSnapshot(session) }
        val topRatedDeferred = if (needTopRated) {
            async {
                runCatching {
                    apiClient.getTopRatedItems(session).items.map { it.toMediaItem() }
                }.getOrElse { emptyList() }
            }
        } else {
            null
        }
        val newMoviesDeferred = if (needNew) {
            async {
                runCatching {
                    apiClient.getItemsByType(
                        session,
                        includeItemTypes = "Movie",
                        sortBy = "PremiereDate",
                        limit = 20,
                    )
                        .items
                        .map { it.toMediaItem() }
                        .filter { it.type == JellyfinItemType.Movie }
                }.getOrElse { emptyList() }
            }
        } else {
            null
        }
        val newSeriesDeferred = if (needNew) {
            async {
                runCatching {
                    apiClient.getItemsByType(
                        session,
                        includeItemTypes = "Series",
                        sortBy = "PremiereDate",
                        limit = 20,
                    )
                        .items
                        .map { it.toMediaItem() }
                        .filter { it.type == JellyfinItemType.Series }
                }.getOrElse { emptyList() }
            }
        } else {
            null
        }
        val favoritesDeferred = if (needMyList) {
            async {
                runCatching {
                    apiClient.getFavorites(session, limit = 20).items.map { it.toMediaItem() }
                }.getOrElse { emptyList() }
            }
        } else {
            null
        }
        val recentlyWatchedDeferred = if (needBecause) {
            async {
                runCatching {
                    apiClient.getRecentlyWatched(session, limit = 1).items.map { it.toMediaItem() }
                }.getOrElse { emptyList() }
            }
        } else {
            null
        }
        val resolvedCountryRowsDeferred = if (needCountrySlots) {
            async {
                runCatching {
                    resolveCountryRowsForSlots(session, homeSlots, "Movie,Series")
                }.getOrElse { emptyMap() }
            }
        } else {
            null
        }
        val resolvedCollectionRowsDeferred = if (needCollectionSlots) {
            async {
                runCatching {
                    resolveCollectionRowsForSlots(session, homeSlots)
                }.getOrElse { emptyMap() }
            }
        } else {
            null
        }
        val documentaryDeferred = if (needDocs) {
            async {
                runCatching { loadDocumentaryRow(session, "Movie,Series", "documentaries_home") }.getOrNull()
            }
        } else {
            null
        }
        val uhdDeferred = if (needUhd) {
            async { runCatching { loadUhdRow(session) }.getOrNull() }
        } else {
            null
        }
        val top10HomeDeferred = if (needTop10) {
            async {
                runCatching {
                    loadTop10Row(
                        session = session,
                        apiType = "Movie,Series",
                        itemType = null,
                        rowId = TOP_10_HOME_ROW_ID,
                        titleKey = ROW_TOP_10,
                    )
                }.getOrNull()
            }
        } else {
            null
        }
        val allMoviesDeferred = if (needAllMovies) {
            async {
                runCatching {
                    buildAllCatalogEntryRow("Movie", JellyfinItemType.Movie, ALL_MOVIES_ROW_ID, "row_all_movies")
                }.getOrNull()
            }
        } else {
            null
        }
        val allSeriesDeferred = if (needAllSeries) {
            async {
                runCatching {
                    buildAllCatalogEntryRow("Series", JellyfinItemType.Series, ALL_SERIES_ROW_ID, "row_all_series")
                }.getOrNull()
            }
        } else {
            null
        }
        val resolvedGenreRowsDeferred = if (needGenreSlots) {
            async { resolveGenreRowsForSlots(session, homeSlots, "Movie,Series") }
        } else {
            null
        }

        val shared = sharedDeferred.await()
        val rawContinueWatching = mergeContinueWatching(
            filterResume(shared.resume, ResumeFilter.All),
            shared.nextUp,
        )
        heroCarousel = heroCarouselFromLatest(shared.latestItems)
        newEpisodeSeriesIds = resolveNewEpisodeSeriesIdsFromSnapshot(shared)

        val topRated = topRatedDeferred?.await().orEmpty()
        val newMovies = newMoviesDeferred?.await().orEmpty()
        val newSeries = newSeriesDeferred?.await().orEmpty()
        // Tier-1: CW + hero without waiting for per-series enrich.
        emitPartial {
            parts = parts.copy(
                resume = rawContinueWatching,
                topRated = topRated,
                newMovies = newMovies,
                newSeries = newSeries,
            )
        }

        // Enrich CW posters in background; patch when ready.
        launch {
            val enriched = enrichEpisodeSeriesImages(session, rawContinueWatching)
            if (enriched != rawContinueWatching) {
                emitPartial { parts = parts.copy(resume = enriched) }
            }
        }

        val fillJobs = mutableListOf<kotlinx.coroutines.Deferred<Unit>>()

        if (needGenreAuto) {
            val genreAutoCount = homeSlots.countKind(AppBrowseRowKind.GenreAuto)
            val excludedGenreKeys = homeSlots.explicitGenreCanonicalKeys()
            val genreSeeds = genresFromLatest(shared.latestItems)
                .filterNot { isDocumentaryGenre(it) }
                .filterNot { GenreAliases.canonicalKey(it) in excludedGenreKeys }
                .distinctBy { GenreAliases.canonicalKey(it) }
                .take(genreAutoCount)
            fillJobs += async {
                val rows = buildHomeGenreRowsIncremental(session, genreSeeds, maxRows = genreAutoCount) { row ->
                    emitPartial { parts = parts.copy(genreRows = parts.genreRows + row) }
                }
                emitPartial { parts = parts.copy(genreRows = rows) }
                Unit
            }
        }
        if (resolvedGenreRowsDeferred != null) {
            fillJobs += async {
                val resolved = resolvedGenreRowsDeferred.await()
                emitPartial { resolvedGenreRows = resolved }
            }
        }
        if (resolvedCountryRowsDeferred != null) {
            fillJobs += async {
                val resolved = resolvedCountryRowsDeferred.await()
                emitPartial { resolvedCountryRows = resolved }
            }
        }
        if (resolvedCollectionRowsDeferred != null) {
            fillJobs += async {
                val resolved = resolvedCollectionRowsDeferred.await()
                emitPartial { resolvedCollectionRows = resolved }
            }
        }
        if (top10HomeDeferred != null) {
            fillJobs += async {
                val row = top10HomeDeferred.await()
                emitPartial { parts = parts.copy(top10HomeRow = row) }
            }
        }
        if (uhdDeferred != null) {
            fillJobs += async {
                val row = uhdDeferred.await()
                emitPartial { parts = parts.copy(uhdRow = row) }
            }
        }
        if (favoritesDeferred != null) {
            fillJobs += async {
                val favorites = favoritesDeferred.await()
                emitPartial { parts = parts.copy(favorites = favorites) }
            }
        }
        if (recentlyWatchedDeferred != null) {
            fillJobs += async {
                val recentlyWatched = recentlyWatchedDeferred.await()
                emitPartial { parts = parts.copy(recentlyWatched = recentlyWatched) }
                val seed = recentlyWatched.firstOrNull() ?: return@async
                val becauseWatchedRow = runCatching {
                    val similar = apiClient.getSimilar(session, seed.id).items.map { it.toMediaItem() }
                    if (similar.isEmpty()) {
                        null
                    } else {
                        ContentRow(
                            id = "because_watched_${seed.id}",
                            titleKey = "row_because_watched",
                            items = similar,
                            displayTitle = Strings.get(Strings.StringKey.BECAUSE_YOU_WATCHED).format(seed.name),
                        )
                    }
                }.getOrNull()
                emitPartial { parts = parts.copy(becauseWatchedRow = becauseWatchedRow) }
            }
        }
        if (documentaryDeferred != null) {
            fillJobs += async {
                val row = documentaryDeferred.await()
                emitPartial { parts = parts.copy(documentaryRow = row) }
            }
        }
        if (allMoviesDeferred != null) {
            fillJobs += async {
                val row = allMoviesDeferred.await()
                emitPartial { parts = parts.copy(allMoviesRow = row) }
            }
        }
        if (allSeriesDeferred != null) {
            fillJobs += async {
                val row = allSeriesDeferred.await()
                emitPartial { parts = parts.copy(allSeriesRow = row) }
            }
        }

        fillJobs.awaitAll()
        val fullData = homeScreenDataFromParts(
            parts,
            heroCarousel,
            newEpisodeSeriesIds,
            homeSlots,
            resolvedGenreRows,
            resolvedCountryRows,
            resolvedCollectionRows,
        )
        onPartial(fullData)
        fullData
    }

    private suspend fun loadHeroCarouselItems(
        session: ServerSession,
        limit: Int = 6,
    ): List<MediaItem> {
        return apiClient.getLatestItems(session, limit = limit * 3)
            .map { it.toMediaItem() }
            .filter { it.type == JellyfinItemType.Movie || it.type == JellyfinItemType.Series }
            .distinctBy { it.id }
            .take(limit)
    }

    private suspend fun buildHomeGenreRowsIncremental(
        session: ServerSession,
        genres: List<String>,
        maxRows: Int,
        onRow: suspend (ContentRow) -> Unit = {},
    ): List<ContentRow> = coroutineScope {
        val selected = genres
            .filterNot { isDocumentaryGenre(it) }
            .take(maxRows)
        selected
            .map { genre ->
                async {
                    val items = fetchItemsByGenreAliases(session, genre, limit = 30)
                    val row = if (items.isEmpty()) null else ContentRow("genre_$genre", genre, items)
                    row?.also { onRow(it) }
                }
            }
            .awaitAll()
            .filterNotNull()
    }

    suspend fun loadMyListScreen(
        onPartial: suspend (HomeScreenData) -> Unit = {},
    ): HomeScreenData = coroutineScope {
        val session = requireSession()
        val resumeDeferred = async { loadContinueWatchingItems(session, ResumeFilter.All) }
        val favoritesDeferred = async {
            apiClient.getFavorites(session).items.map { it.toMediaItem() }
        }
        val recentlyWatchedDeferred = async {
            apiClient.getRecentlyWatched(session).items.map { it.toMediaItem() }
        }

        val rows = mutableListOf<ContentRow>()
        suspend fun emit() {
            onPartial(HomeScreenData(heroItem = null, rows = rows.toList(), newEpisodeSeriesIds = emptySet()))
        }

        rows.addContinueWatchingRow(resumeDeferred.await())
        emit()

        val favorites = favoritesDeferred.await()
        if (favorites.isNotEmpty()) {
            rows.add(ContentRow("my_list", "row_my_list", favorites))
            emit()
        }

        val recentlyWatched = recentlyWatchedDeferred.await()
        if (recentlyWatched.isNotEmpty()) {
            rows.add(ContentRow("recently_watched", "row_recently_watched", recentlyWatched))
            emit()
        }

        HomeScreenData(heroItem = null, rows = rows.toList(), newEpisodeSeriesIds = emptySet())
    }

    suspend fun browseByGenre(genre: String, includeItemTypes: String = "Movie,Series"): List<MediaItem> {
        val session = requireSession()
        ensureGenreCatalog(session)
        val genres = genreQueryValue(genre) ?: return emptyList()
        return fetchAllPagesForGenre(session, genres, includeItemTypes).distinctBy { it.id }
    }

    /** Pipe-joined Jellyfin `Genres` filter (OR) for every library spelling of [genre]; null when none. */
    private fun genreQueryValue(genre: String): String? =
        GenreAliases.aliasesFor(genre)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.contains('|') }
            .distinct()
            .takeIf { it.isNotEmpty() }
            ?.joinToString("|")

    private suspend fun fetchAllPagesForGenre(
        session: ServerSession,
        genre: String,
        includeItemTypes: String,
    ): List<MediaItem> {
        val pageSize = 100
        var startIndex = 0
        val all = mutableListOf<MediaItem>()
        while (true) {
            val page = runCatching {
                apiClient.getItemsByGenre(
                    session = session,
                    genre = genre,
                    limit = pageSize,
                    startIndex = startIndex,
                    includeItemTypes = includeItemTypes,
                )
            }.getOrNull() ?: break
            if (page.items.isEmpty()) break
            all.addAll(page.items.map { it.toMediaItem() })
            val fetched = startIndex + page.items.size
            if (page.items.size < pageSize || fetched >= page.totalRecordCount) break
            startIndex += pageSize
        }
        return all
    }

    private suspend fun fetchItemsByGenreAliases(
        session: ServerSession,
        genre: String,
        limit: Int,
        includeItemTypes: String = "Movie,Series",
        sortBy: String = "Random",
        sortOrder: String = "Ascending",
    ): List<MediaItem> {
        val genres = genreQueryValue(genre) ?: return emptyList()
        return runCatching {
            apiClient.getItemsByGenre(
                session = session,
                genre = genres,
                limit = limit,
                includeItemTypes = includeItemTypes,
                sortBy = sortBy,
                sortOrder = sortOrder,
            ).items.map { it.toMediaItem() }
        }.getOrElse { emptyList() }.distinctBy { it.id }
    }

    suspend fun loadGenreBrowseRows(genre: String, limitPerRow: Int = 24): List<ContentRow> {
        val session = requireSession()
        ensureGenreCatalog(session)
        data class GenreRowSpec(
            val id: String,
            val titleKey: String,
            val includeItemTypes: String,
            val sortBy: String,
            val sortOrder: String,
        )
        val specs = listOf(
            GenreRowSpec("genre_new_movies", "row_genre_new_movies", "Movie", "PremiereDate", "Descending"),
            GenreRowSpec("genre_new_series", "row_genre_new_series", "Series", "PremiereDate", "Descending"),
            GenreRowSpec(
                "genre_recently_added_movies",
                "row_genre_recently_added_movies",
                "Movie",
                "DateCreated",
                "Descending",
            ),
            GenreRowSpec(
                "genre_recently_added_series",
                "row_genre_recently_added_series",
                "Series",
                "DateCreated",
                "Descending",
            ),
            GenreRowSpec("genre_recommended_movies", "row_genre_recommended_movies", "Movie", "Random", "Ascending"),
            GenreRowSpec("genre_recommended_series", "row_genre_recommended_series", "Series", "Random", "Ascending"),
            GenreRowSpec(
                "genre_top_rated_movies",
                "row_genre_top_rated_movies",
                "Movie",
                "CommunityRating",
                "Descending",
            ),
            GenreRowSpec(
                "genre_top_rated_series",
                "row_genre_top_rated_series",
                "Series",
                "CommunityRating",
                "Descending",
            ),
        )
        return coroutineScope {
            specs.map { spec ->
                async {
                    val items = fetchItemsByGenreAliases(
                        session = session,
                        genre = genre,
                        limit = limitPerRow,
                        includeItemTypes = spec.includeItemTypes,
                        sortBy = spec.sortBy,
                        sortOrder = spec.sortOrder,
                    ).take(limitPerRow)
                    if (items.isEmpty()) null
                    else ContentRow(
                        id = "${spec.id}_$genre",
                        titleKey = spec.titleKey,
                        items = items,
                    )
                }
            }.awaitAll().filterNotNull()
        }
    }

    private suspend fun loadNewAndHotMovies(session: ServerSession): List<MediaItem> =
        runCatching {
            apiClient.getItemsByType(
                session = session,
                includeItemTypes = "Movie",
                sortBy = "PremiereDate",
                sortOrder = "Descending",
                limit = 100,
            ).items
                .map { it.toMediaItem() }
                .newMoviesForNewAndHotBrowse(limit = 40)
        }.getOrElse { emptyList() }

    private suspend fun loadNewAndHotEpisodes(session: ServerSession): List<MediaItem> {
        val episodes = runCatching {
            apiClient.getItemsByType(
                session = session,
                includeItemTypes = "Episode",
                sortBy = "PremiereDate",
                sortOrder = "Descending",
                limit = 200,
            ).items
                .map { it.toMediaItem() }
                .newEpisodesForNewAndHotBrowse(limit = 30)
        }.getOrElse { emptyList() }
        return enrichEpisodeSeriesImages(session, episodes)
    }

    suspend fun loadNewAndHotScreen(
        onPartial: suspend (HomeScreenData) -> Unit = {},
    ): HomeScreenData = coroutineScope {
        val session = requireSession()
        val newMoviesDeferred = async { loadNewAndHotMovies(session) }
        val newEpisodesDeferred = async { loadNewAndHotEpisodes(session) }

        val rows = mutableListOf<ContentRow>()
        suspend fun emit() {
            onPartial(HomeScreenData(heroItem = null, rows = rows.toList(), newEpisodeSeriesIds = emptySet()))
        }

        val newMovies = newMoviesDeferred.await()
        if (newMovies.isNotEmpty()) {
            rows.add(ContentRow("new_and_hot_added", "row_new_and_hot_added", newMovies))
            emit()
        }

        val enrichedNewEpisodes = newEpisodesDeferred.await()
        if (enrichedNewEpisodes.isNotEmpty()) {
            rows.add(ContentRow("new_and_hot_episodes", "row_new_and_hot_episodes", enrichedNewEpisodes))
            emit()
        }

        HomeScreenData(heroItem = null, rows = rows.toList(), newEpisodeSeriesIds = emptySet())
    }

    suspend fun loadMoviesBrowse(
        onPartial: suspend (HomeScreenData) -> Unit = {},
    ): HomeScreenData {
        val session = requireSession()
        return buildTypeBrowse(
            session = session,
            section = BrowseSection.Movies,
            itemType = JellyfinItemType.Movie,
            apiType = "Movie",
            resumeFilter = ResumeFilter.Movies,
            onPartial = onPartial,
        )
    }

    suspend fun loadSeriesBrowse(
        onPartial: suspend (HomeScreenData) -> Unit = {},
    ): HomeScreenData {
        val session = requireSession()
        return buildTypeBrowse(
            session = session,
            section = BrowseSection.Series,
            itemType = JellyfinItemType.Series,
            apiType = "Series",
            resumeFilter = ResumeFilter.Series,
            onPartial = onPartial,
        )
    }

    private data class TypeBrowseParts(
        val resume: List<MediaItem> = emptyList(),
        val top10Row: ContentRow? = null,
        val latest: List<MediaItem> = emptyList(),
        val newByPremiere: List<MediaItem> = emptyList(),
        val documentaryRow: ContentRow? = null,
        val genreRows: List<ContentRow> = emptyList(),
        val catalogRow: ContentRow? = null,
    )

    private fun typeBrowseDataFromParts(
        section: BrowseSection,
        parts: TypeBrowseParts,
        newEpisodeSeriesIds: Set<String>,
        slots: List<BrowseCategorySlot>,
        resolvedGenreRows: Map<Int, ContentRow>,
        resolvedCountryRows: Map<Int, ContentRow>,
        resolvedCollectionRows: Map<Int, ContentRow>,
    ): HomeScreenData = HomeScreenData(
        heroItem = null,
        rows = BrowseSlotAssembler.rowsFromTypeBrowseSlots(
            section = section,
            slots = slots,
            parts = parts.toAssemblerParts(),
            resolvedGenreRows = resolvedGenreRows,
            resolvedCountryRows = resolvedCountryRows,
            resolvedCollectionRows = resolvedCollectionRows,
        ),
        newEpisodeSeriesIds = newEpisodeSeriesIds,
    )

    private suspend fun resolveNewEpisodeSeriesIdsLight(session: ServerSession): Set<String> =
        runCatching {
            apiClient.getNextUp(session).items
                .map { it.toMediaItem() }
                .filter { it.isNewEpisode() }
                .mapNotNull { it.seriesId }
                .toSet()
        }.getOrElse { emptySet() }

    private suspend fun buildTypeBrowse(
        session: ServerSession,
        section: BrowseSection,
        itemType: JellyfinItemType,
        apiType: String,
        resumeFilter: ResumeFilter,
        onPartial: suspend (HomeScreenData) -> Unit = {},
    ): HomeScreenData = coroutineScope {
        // Await plugin layout before need* / fetches — fire-and-forget left stale need flags.
        val browseSlots = runCatching {
            getBrowseTabConfiguration(forceRefresh = true).slotsFor(section)
        }.getOrElse {
            getBrowseTabConfigurationCached().slotsFor(section)
        }

        var parts = TypeBrowseParts()
        var resolvedGenreRows: Map<Int, ContentRow> = emptyMap()
        var resolvedCountryRows: Map<Int, ContentRow> = emptyMap()
        var resolvedCollectionRows: Map<Int, ContentRow> = emptyMap()
        var newEpisodeSeriesIds: Set<String> = emptySet()
        val emitMutex = Mutex()
        suspend fun emitPartial(update: (() -> Unit)? = null) {
            emitMutex.withLock {
                update?.invoke()
                onPartial(
                    typeBrowseDataFromParts(
                        section = section,
                        parts = parts,
                        newEpisodeSeriesIds = newEpisodeSeriesIds,
                        slots = browseSlots,
                        resolvedGenreRows = resolvedGenreRows,
                        resolvedCountryRows = resolvedCountryRows,
                        resolvedCollectionRows = resolvedCollectionRows,
                    ),
                )
            }
        }
        emitPartial()

        val needCountrySlots = browseSlots.any { it.effectiveCountryId() != null }
        val needCollectionSlots = browseSlots.any {
            it.kind == AppBrowseRowKind.Collection && it.isComplete()
        }
        val needDocs = browseSlots.needsKind(AppBrowseRowKind.Documentaries)
        val needTop10 = browseSlots.needsKind(AppBrowseRowKind.Top10)
        val needNew = browseSlots.needsKind(AppBrowseRowKind.NewMovies) ||
            browseSlots.needsKind(AppBrowseRowKind.NewSeries)
        val needRecently = browseSlots.needsKind(AppBrowseRowKind.RecentlyAdded)
        val needGenreSlots = browseSlots.any { it.kind == AppBrowseRowKind.Genre && it.isComplete() }
        val needGenreAuto = browseSlots.needsKind(AppBrowseRowKind.GenreAuto)
        val needCatalog = browseSlots.needsKind(AppBrowseRowKind.AllMovies) ||
            browseSlots.needsKind(AppBrowseRowKind.AllSeries)
        val needCw = browseSlots.needsKind(AppBrowseRowKind.ContinueWatching)

        val resumeBundleDeferred = async {
            if (needCw) {
                coroutineScope {
                    val resume = async { filterResume(loadResumeItems(session), resumeFilter) }
                    val nextUp = async {
                        if (resumeFilter == ResumeFilter.Movies) {
                            emptyList()
                        } else {
                            runCatching {
                                apiClient.getNextUp(session).items.map { it.toMediaItem() }
                            }.getOrElse { emptyList() }
                        }
                    }
                    val resumeItems = resume.await()
                    val nextUpItems = nextUp.await()
                    Triple(
                        mergeContinueWatching(resumeItems, nextUpItems),
                        nextUpItems,
                        resolveNewEpisodeSeriesIdsFromNextUp(nextUpItems),
                    )
                }
            } else {
                val nextUpItems = if (resumeFilter == ResumeFilter.Movies) {
                    emptyList()
                } else {
                    runCatching {
                        apiClient.getNextUp(session).items.map { it.toMediaItem() }
                    }.getOrElse { emptyList() }
                }
                Triple(
                    emptyList<MediaItem>(),
                    nextUpItems,
                    resolveNewEpisodeSeriesIdsFromNextUp(nextUpItems),
                )
            }
        }
        val latestDeferred = if (needRecently || needGenreAuto) {
            async {
                apiClient.getItemsByType(session, includeItemTypes = apiType, limit = 24)
                    .items
                    .map { it.toMediaItem() }
                    .filter { it.type == itemType }
            }
        } else {
            null
        }
        val newByPremiereDeferred = if (needNew) {
            async {
                runCatching {
                    apiClient.getItemsByType(
                        session,
                        includeItemTypes = apiType,
                        sortBy = "PremiereDate",
                        limit = 20,
                    )
                        .items
                        .map { it.toMediaItem() }
                        .filter { it.type == itemType }
                }.getOrElse { emptyList() }
            }
        } else {
            null
        }
        val resolvedCountryRowsDeferred = if (needCountrySlots) {
            async {
                runCatching {
                    resolveCountryRowsForSlots(session, browseSlots, apiType)
                }.getOrElse { emptyMap() }
            }
        } else {
            null
        }
        val resolvedCollectionRowsDeferred = if (needCollectionSlots) {
            async {
                runCatching {
                    resolveCollectionRowsForSlots(session, browseSlots)
                }.getOrElse { emptyMap() }
            }
        } else {
            null
        }
        val documentaryDeferred = if (needDocs) {
            async { loadDocumentaryRow(session, apiType, "documentaries_$apiType") }
        } else {
            null
        }
        val top10Deferred = if (needTop10) {
            async {
                loadTop10Row(
                    session = session,
                    apiType = apiType,
                    itemType = itemType,
                    rowId = if (itemType == JellyfinItemType.Movie) TOP_10_MOVIES_ROW_ID else TOP_10_SERIES_ROW_ID,
                    titleKey = if (itemType == JellyfinItemType.Movie) ROW_TOP_10_MOVIES else ROW_TOP_10_SERIES,
                )
            }
        } else {
            null
        }
        val resolvedGenreRowsDeferred = if (needGenreSlots) {
            async { resolveGenreRowsForSlots(session, browseSlots, apiType) }
        } else {
            null
        }

        val (rawResume, _, idsFromNextUp) = resumeBundleDeferred.await()
        newEpisodeSeriesIds = idsFromNextUp
        val latest = latestDeferred?.await().orEmpty()
        val newByPremiere = newByPremiereDeferred?.await().orEmpty()
        emitPartial {
            parts = parts.copy(
                resume = rawResume,
                latest = latest,
                newByPremiere = newByPremiere,
            )
        }

        if (needCw && rawResume.isNotEmpty()) {
            launch {
                val enriched = enrichEpisodeSeriesImages(session, rawResume)
                if (enriched != rawResume) {
                    emitPartial { parts = parts.copy(resume = enriched) }
                }
            }
        }

        val fillJobs = mutableListOf<kotlinx.coroutines.Deferred<Unit>>()
        if (needGenreAuto) {
            val genreAutoCount = browseSlots.countKind(AppBrowseRowKind.GenreAuto)
            val excludedGenreKeys = browseSlots.explicitGenreCanonicalKeys()
            fillJobs += async {
                val rows = buildGenreRowsIncremental(
                    session = session,
                    includeItemTypes = apiType,
                    seedItems = latest,
                    maxRows = genreAutoCount,
                    excludedGenreKeys = excludedGenreKeys,
                ) { row ->
                    emitPartial { parts = parts.copy(genreRows = parts.genreRows + row) }
                }
                emitPartial { parts = parts.copy(genreRows = rows) }
                Unit
            }
        }
        if (resolvedGenreRowsDeferred != null) {
            fillJobs += async {
                val resolved = resolvedGenreRowsDeferred.await()
                emitPartial { resolvedGenreRows = resolved }
            }
        }
        if (resolvedCountryRowsDeferred != null) {
            fillJobs += async {
                val resolved = resolvedCountryRowsDeferred.await()
                emitPartial { resolvedCountryRows = resolved }
            }
        }
        if (resolvedCollectionRowsDeferred != null) {
            fillJobs += async {
                val resolved = resolvedCollectionRowsDeferred.await()
                emitPartial { resolvedCollectionRows = resolved }
            }
        }
        if (top10Deferred != null) {
            fillJobs += async {
                val row = top10Deferred.await()
                emitPartial { parts = parts.copy(top10Row = row) }
            }
        }
        if (documentaryDeferred != null) {
            fillJobs += async {
                val row = documentaryDeferred.await()
                emitPartial { parts = parts.copy(documentaryRow = row) }
            }
        }
        if (needCatalog) {
            fillJobs += async {
                val row = buildAllCatalogEntryRow(
                    apiType,
                    itemType,
                    catalogRowId(apiType),
                    catalogTitleKey(apiType),
                )
                emitPartial { parts = parts.copy(catalogRow = row) }
            }
        }

        fillJobs.awaitAll()
        val fullData = typeBrowseDataFromParts(
            section = section,
            parts = parts,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            slots = browseSlots,
            resolvedGenreRows = resolvedGenreRows,
            resolvedCountryRows = resolvedCountryRows,
            resolvedCollectionRows = resolvedCollectionRows,
        )
        onPartial(fullData)
        fullData
    }

    private suspend fun buildGenreRowsIncremental(
        session: ServerSession,
        includeItemTypes: String,
        seedItems: List<MediaItem>,
        maxRows: Int,
        excludedGenreKeys: Set<String> = emptySet(),
        onRow: suspend (ContentRow) -> Unit = {},
    ): List<ContentRow> = coroutineScope {
        val genres = seedItems.flatMap { it.genres }
            .distinct()
            .filterNot { isDocumentaryGenre(it) }
            .filterNot { GenreAliases.canonicalKey(it) in excludedGenreKeys }
            .distinctBy { GenreAliases.canonicalKey(it) }
            .take(maxRows)
        genres
            .map { genre ->
                async {
                    val items = fetchItemsByGenreAliases(session, genre, limit = 30, includeItemTypes = includeItemTypes)
                    val row = if (items.isEmpty()) null else ContentRow("genre_$genre", genre, items)
                    row?.also { onRow(it) }
                }
            }
            .awaitAll()
            .filterNotNull()
    }

    suspend fun getItem(itemId: String): MediaItem {
        val session = requireSession()
        return apiClient.getItem(session, itemId).toMediaItem()
    }

    /**
     * Resolves a browse/detail item id to something PlaybackInfo can play.
     * Series/Season folders are mapped to an episode (partial → unwatched → first).
     *
     * @param startTicks `null` = auto resume on the playable item; non-null (including 0) = absolute.
     */
    suspend fun resolvePlayablePlayback(
        itemId: String,
        startTicks: Long? = null,
    ): PlayablePlayback {
        val item = getItem(itemId)
        return when (item.type) {
            JellyfinItemType.Movie, JellyfinItemType.Episode -> PlayablePlayback(
                itemId = item.id,
                startTicks = startTicks ?: item.resumePlaybackTicks(),
                item = item,
            )
            JellyfinItemType.Series -> {
                val episodes = getEpisodes(item.id, seasonId = null)
                val target = resolveSeriesPlayTarget(episodes)
                val episode = target.episode
                    ?: error("No episodes available to play")
                PlayablePlayback(
                    itemId = episode.id,
                    startTicks = startTicks ?: target.startTicks,
                    item = episode,
                )
            }
            JellyfinItemType.Season -> {
                val seriesId = item.seriesId?.takeIf { it.isNotBlank() }
                    ?: error("Season is missing series id")
                val episodes = getEpisodes(seriesId, seasonId = item.id)
                val target = resolveSeriesPlayTarget(episodes)
                val episode = target.episode
                    ?: error("No episodes available to play")
                PlayablePlayback(
                    itemId = episode.id,
                    startTicks = startTicks ?: target.startTicks,
                    item = episode,
                )
            }
            else -> error("Cannot play item type ${item.type.apiValue}")
        }
    }

    suspend fun getLocalTrailers(itemId: String): List<LocalTrailer> {
        val session = requireSession()
        return apiClient.getLocalTrailers(session, itemId).map { dto ->
            LocalTrailer(
                itemId = dto.id,
                title = dto.name,
            )
        }
    }

    suspend fun getSeasons(seriesId: String): List<MediaItem> {
        val session = requireSession()
        return apiClient.getSeasons(session, seriesId).items.map { it.toMediaItem() }
    }

    suspend fun getEpisodes(seriesId: String, seasonId: String?): List<MediaItem> {
        val session = requireSession()
        return apiClient.getEpisodes(session, seriesId, seasonId).items.map { it.toMediaItem() }
    }

    suspend fun getSimilar(itemId: String): List<MediaItem> {
        val session = requireSession()
        return apiClient.getSimilar(session, itemId).items.map { it.toMediaItem() }
    }

    suspend fun getDetailSimilar(item: MediaItem, collectionItems: List<MediaItem> = emptyList()): List<MediaItem> {
        val session = requireSession()
        val similarItemId = when (item.type) {
            JellyfinItemType.Episode -> item.seriesId?.takeIf { it.isNotBlank() } ?: item.id
            else -> item.id
        }
        val jellyfinSimilar = runCatching {
            apiClient.getSimilar(session, similarItemId, limit = 30).items.map { it.toMediaItem() }
        }.getOrElse { emptyList() }
        return movieDetailExtrasResolver.resolveSimilar(
            session = session,
            item = item,
            jellyfinSimilar = jellyfinSimilar,
            collectionItems = collectionItems,
        )
    }

    suspend fun getMovieCollectionRow(item: MediaItem): MovieCollectionRow? {
        val session = requireSession()
        return loadMovieCollection(session, item)
    }

    suspend fun getSeriesCollectionRow(item: MediaItem): MovieCollectionRow? {
        val session = requireSession()
        return loadSeriesCollection(session, item)
    }

    suspend fun loadMovieDetailExtras(
        item: MediaItem,
        onCollectionLoaded: suspend (MovieCollectionRow?) -> Unit = {},
    ): MovieDetailExtrasResult {
        val session = requireSession()
        return movieDetailExtrasLoader.load(
            session = session,
            item = item,
            loadCollection = { movie -> loadMovieCollection(session, movie) },
            onCollectionLoaded = onCollectionLoaded,
        )
    }

    private suspend fun loadMovieCollection(
        session: ServerSession,
        item: MediaItem,
    ): MovieCollectionRow? {
        loadMovieCollectionsFromEndpoint(session, item.id)?.let { return it }
        loadPluginMovieCollection(session, item)?.let { return it }
        return loadMovieCollectionsFromBoxSetScan(session, item.id)
    }

    private suspend fun loadSeriesCollection(
        session: ServerSession,
        item: MediaItem,
    ): MovieCollectionRow? {
        loadMovieCollectionsFromEndpoint(session, item.id)?.let { return it }
        loadPluginSeriesCollection(session, item)?.let { return it }
        return loadMovieCollectionsFromBoxSetScan(session, item.id)
    }

    private suspend fun loadPluginMovieCollection(
        session: ServerSession,
        item: MediaItem,
    ): MovieCollectionRow? {
        val response = runCatching {
            apiClient.getFinStreamMovieCollection(session, item.id)
        }.getOrNull() ?: return null
        return collectionRowFromPluginResponse(session, item, response)
    }

    private suspend fun loadPluginSeriesCollection(
        session: ServerSession,
        item: MediaItem,
    ): MovieCollectionRow? {
        val response = runCatching {
            apiClient.getFinStreamSeriesCollection(session, item.id)
        }.getOrNull() ?: return null
        return collectionRowFromPluginResponse(session, item, response)
    }

    private suspend fun collectionRowFromPluginResponse(
        session: ServerSession,
        item: MediaItem,
        response: FinStreamMovieCollectionResponse,
    ): MovieCollectionRow? {
        if (response.itemIds.size < 2) return null
        val items = runCatching {
            apiClient.getItemsByIds(session, response.itemIds).map { it.toMediaItem() }
        }.getOrElse { emptyList() }
        return buildTmdbMovieCollectionRow(
            title = response.title,
            currentMovie = item,
            matchedParts = items,
        )
    }

    private suspend fun loadMovieCollectionsFromEndpoint(
        session: ServerSession,
        itemId: String,
    ): MovieCollectionRow? {
        val collections = runCatching {
            apiClient.getItemCollections(session, itemId).items
        }.getOrElse { emptyList() }
        if (collections.isEmpty()) return null
        return collectionsToRow(session, collections.map { it.id to it.name })
    }

    private suspend fun loadMovieCollectionsFromBoxSetScan(
        session: ServerSession,
        itemId: String,
    ): MovieCollectionRow? {
        return runCatching {
            boxSetIndex.findCollectionForMovie(session, itemId)
        }.getOrNull()
    }

    private suspend fun collectionsToRow(
        session: ServerSession,
        collections: List<Pair<String, String>>,
    ): MovieCollectionRow? = coroutineScope {
        val candidates = collections.map { (collectionId, collectionName) ->
            async {
                val items = runCatching {
                    apiClient.getCollectionItems(session, collectionId).items.map { it.toMediaItem() }
                }.getOrElse { emptyList() }
                if (items.isEmpty()) return@async null
                CollectionCandidate(
                    id = collectionId,
                    title = collectionName,
                    items = items,
                )
            }
        }.awaitAll().filterNotNull()
        pickBestMovieCollection(candidates)
    }

    suspend fun searchHints(query: String, limit: Int = 12): List<SearchHint> {
        if (query.isBlank()) return emptyList()
        val session = requireSession()
        val primary = apiClient.searchHints(session, query, limit).searchHints
        if (primary.isNotEmpty()) return primary

        val variants = SearchQueryExpander.variants(query).filter { it != query.trim() }
        if (variants.isEmpty()) return emptyList()

        return coroutineScope {
            variants.map { term ->
                async {
                    runCatching { apiClient.searchHints(session, term, limit).searchHints }
                        .getOrDefault(emptyList())
                }
            }
                .awaitAll()
                .flatten()
                .distinctBy { it.itemId }
                .take(limit)
        }
    }

    suspend fun search(query: String): List<MediaItem> {
        return searchPaged(query, startIndex = 0).items
    }

    suspend fun loadCatalogPage(
        includeItemTypes: String,
        startIndex: Int = 0,
        limit: Int = 60,
        sortBy: String = "SortName",
        sortOrder: String = "Ascending",
    ): PagedMediaItems {
        val session = requireSession()
        val page = apiClient.getItemsPage(
            session = session,
            includeItemTypes = includeItemTypes,
            startIndex = startIndex,
            limit = limit,
            sortBy = sortBy,
            sortOrder = sortOrder,
        )
        val itemType = when (includeItemTypes) {
            "Movie" -> JellyfinItemType.Movie
            "Series" -> JellyfinItemType.Series
            else -> null
        }
        val items = page.items
            .map { it.toMediaItem() }
            .let { mapped ->
                if (itemType != null) mapped.filter { it.type == itemType } else mapped
            }
        val totalCount = page.totalRecordCount
        return PagedMediaItems(
            items = items,
            totalCount = totalCount,
            startIndex = startIndex,
            hasMore = startIndex + items.size < totalCount,
        )
    }

    suspend fun searchPaged(
        query: String,
        startIndex: Int = 0,
        limit: Int = 40,
    ): PagedMediaItems {
        if (query.isBlank()) {
            return PagedMediaItems(emptyList(), 0, 0, false)
        }
        val session = requireSession()
        val primaryHints = apiClient.search(session, query, limit, startIndex).searchHints
        val hints = if (primaryHints.isNotEmpty() || startIndex > 0) {
            primaryHints
        } else {
            val variants = SearchQueryExpander.variants(query).filter { it != query.trim() }
            if (variants.isEmpty()) {
                primaryHints
            } else {
                coroutineScope {
                    variants.map { term ->
                        async {
                            runCatching {
                                apiClient.search(session, term, limit, startIndex = 0).searchHints
                            }.getOrDefault(emptyList())
                        }
                    }
                        .awaitAll()
                        .flatten()
                        .distinctBy { it.itemId }
                        .take(limit)
                }
            }
        }
        val items = hints.mapNotNull { hint ->
            val type = JellyfinItemType.fromApi(hint.type) ?: return@mapNotNull null
            if (type != JellyfinItemType.Movie && type != JellyfinItemType.Series) return@mapNotNull null
            try {
                apiClient.getItem(session, hint.itemId).toMediaItem()
            } catch (_: Exception) {
                null
            }
        }
        val totalCount = items.size
        return PagedMediaItems(
            items = items,
            totalCount = totalCount,
            startIndex = startIndex,
            hasMore = false,
        )
    }

    private suspend fun buildAllCatalogEntryRow(
        includeItemTypes: String,
        itemType: JellyfinItemType,
        rowId: String,
        titleKey: String,
    ): ContentRow? {
        val page = loadCatalogPage(includeItemTypes, startIndex = 0, limit = 12)
        val items = page.items.filter { it.type == itemType }.take(12)
        if (items.isEmpty()) return null
        return ContentRow(rowId, titleKey, items)
    }

    private fun catalogRowId(apiType: String): String = when (apiType) {
        "Movie" -> ALL_MOVIES_ROW_ID
        "Series" -> ALL_SERIES_ROW_ID
        else -> "all_$apiType"
    }

    private fun catalogTitleKey(apiType: String): String = when (apiType) {
        "Movie" -> "row_all_movies"
        "Series" -> "row_all_series"
        else -> "row_all_$apiType"
    }

    suspend fun getMyList(): List<MediaItem> {
        val session = requireSession()
        return apiClient.getFavorites(session).items.map { it.toMediaItem() }
    }

    suspend fun toggleFavorite(itemId: String, isFavorite: Boolean, item: MediaItem? = null) {
        val session = requireSession()
        if (isFavorite) {
            apiClient.removeFavorite(session, itemId)
            _favoriteChanges.emit(FavoriteChange.Removed(itemId))
        } else {
            apiClient.addFavorite(session, itemId)
            val addedItem = (item ?: getItem(itemId)).copy(isFavorite = true)
            _favoriteChanges.emit(FavoriteChange.Added(addedItem))
        }
    }

    suspend fun setUserRating(itemId: String, state: UserRatingState) {
        val session = requireSession()
        when (state) {
            UserRatingState.None -> apiClient.clearUserItemRating(session, itemId)
            UserRatingState.Dislike -> apiClient.setUserItemRatingLikes(session, itemId, likes = false)
            UserRatingState.Like -> apiClient.setUserItemRatingLikes(session, itemId, likes = true)
            UserRatingState.Love -> apiClient.setUserItemRatingValue(session, itemId, USER_RATING_LOVE_VALUE)
        }
    }

    suspend fun markPlayed(itemId: String) {
        val session = requireSession()
        apiClient.markPlayed(session, itemId)
    }

    suspend fun markUnplayed(itemId: String) {
        val session = requireSession()
        apiClient.markUnplayed(session, itemId)
    }

    /** When [isPlayed] is true, marks unplayed; otherwise marks played. */
    suspend fun togglePlayed(itemId: String, isPlayed: Boolean) {
        if (isPlayed) {
            markUnplayed(itemId)
        } else {
            markPlayed(itemId)
        }
    }

    /**
     * Snapshot for Android TV / Google TV home-screen publishing (Watch Next + Preview Channel).
     * Returns null when there is no active session.
     */
    suspend fun loadTvHomePublishData(): TvHomePublishData? {
        val session = sessionManager.currentSession() ?: return null
        val shared = fetchHomeSharedSnapshot(session)
        val continueWatching = enrichEpisodeSeriesImages(
            session,
            mergeContinueWatching(
                filterResume(shared.resume, ResumeFilter.All),
                shared.nextUp,
            ),
        )
        val recentlyAdded = shared.latestItems
            .filter { it.type == JellyfinItemType.Movie || it.type == JellyfinItemType.Series }
            .distinctBy { it.id }
            .take(TV_HOME_RECENTLY_ADDED_LIMIT)
        return TvHomePublishData(
            continueWatching = continueWatching.take(TV_HOME_CONTINUE_LIMIT),
            recentlyAdded = recentlyAdded,
            accessToken = session.accessToken,
        )
    }

    fun posterUrl(item: MediaItem, width: Int = 300, quality: Int = 80): String? {
        val session = sessionManager.currentSession() ?: return null
        val tag = item.imageTags["Primary"] ?: return null
        return apiClient.imageUrl(
            session,
            item.id,
            "Primary",
            maxWidth = width,
            tag = tag,
            quality = quality,
        )
    }

    fun thumbUrl(item: MediaItem, width: Int = 480, quality: Int = 80): String? {
        val session = sessionManager.currentSession() ?: return null
        val tag = item.imageTags["Thumb"] ?: return null
        return apiClient.imageUrl(
            session,
            item.id,
            "Thumb",
            maxWidth = width,
            tag = tag,
            quality = quality,
        )
    }

    fun backdropUrl(item: MediaItem, height: Int = 720, quality: Int = 85): String? {
        val session = sessionManager.currentSession() ?: return null
        val backdropItemId = item.parentBackdropItemId ?: item.id
        val tag = item.parentBackdropImageTags.firstOrNull()
            ?: item.backdropImageTags.firstOrNull()
            ?: item.imageTags["Primary"]
            ?: return null
        return apiClient.imageUrl(
            session,
            backdropItemId,
            "Backdrop",
            maxHeight = height,
            tag = tag,
            quality = quality,
        )
    }

    fun logoUrl(item: MediaItem): String? {
        val session = sessionManager.currentSession() ?: return null
        item.imageTags["Logo"]?.let { tag ->
            return apiClient.imageUrl(session, item.id, "Logo", maxWidth = 400, tag = tag)
        }
        val logoItemId = item.parentLogoItemId ?: return null
        val logoTag = item.parentLogoImageTag ?: return null
        return apiClient.imageUrl(session, logoItemId, "Logo", maxWidth = 400, tag = logoTag)
    }

    fun continueWatchingImageUrl(item: MediaItem): String? {
        if (item.type == JellyfinItemType.Episode) {
            seriesBackdropUrl(item)?.let { return it }
            seriesPrimaryUrl(item)?.let { return it }
            return seriesImageUrlFallback(item)
        }
        return backdropUrl(item) ?: posterUrl(item)
    }

    private fun seriesBackdropUrl(item: MediaItem, height: Int = 720): String? {
        val session = sessionManager.currentSession() ?: return null
        val seriesId = item.parentBackdropItemId ?: item.seriesId ?: return null
        val tag = item.parentBackdropImageTags.firstOrNull() ?: return null
        return apiClient.imageUrl(session, seriesId, "Backdrop", maxHeight = height, tag = tag)
    }

    private fun seriesPrimaryUrl(item: MediaItem, width: Int = 300): String? {
        val session = sessionManager.currentSession() ?: return null
        val primaryId = item.parentPrimaryImageItemId ?: item.seriesId ?: return null
        val tag = item.parentPrimaryImageTag ?: item.seriesPrimaryImageTag ?: return null
        return apiClient.imageUrl(session, primaryId, "Primary", maxWidth = width, tag = tag)
    }

    private fun seriesImageUrlFallback(item: MediaItem): String? {
        val session = sessionManager.currentSession() ?: return null
        val seriesId = item.seriesId ?: return null
        return apiClient.imageUrl(session, seriesId, "Backdrop", maxHeight = 720)
    }
}

class PlaybackRepository(
    private val apiClient: JellyfinApiClient,
    private val sessionManager: SessionManager,
    private val appSettingsStorage: AppSettingsStorage,
) {
    private fun requireSession(): ServerSession =
        sessionManager.currentSession() ?: error("Not authenticated")

    suspend fun getStream(
        itemId: String,
        startPositionTicks: Long = 0,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
    ): PlaybackStream {
        return getPlaybackSession(
            itemId = itemId,
            startPositionTicks = startPositionTicks,
            audioStreamIndex = audioStreamIndex,
            subtitleStreamIndex = subtitleStreamIndex,
        ).stream
    }

    suspend fun getTrailerPlaybackSession(
        itemId: String,
        startPositionTicks: Long = 0L,
        forceMkvTranscode: Boolean = false,
    ): PlaybackSession {
        // DirectPlay-first (muted tiles). Prefer an existing stereo track when present — never force
        // surround→stereo transcode (that path broke most 5.1 remux previews).
        val initial = getPlaybackSession(
            itemId = itemId,
            startPositionTicks = startPositionTicks,
            subtitlesDisabled = true,
            forceMkvTranscode = forceMkvTranscode,
            preferStereoAudioTrack = true,
        )
        if (forceMkvTranscode || !shouldForceTrailerTranscode(initial)) {
            return initial
        }
        return getPlaybackSession(
            itemId = itemId,
            startPositionTicks = startPositionTicks,
            subtitlesDisabled = true,
            forceMkvTranscode = true,
            preferStereoAudioTrack = true,
            audioStreamIndex = initial.selectedAudioIndex,
        )
    }

    suspend fun getPlaybackSession(
        itemId: String,
        startPositionTicks: Long = 0,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        subtitlesDisabled: Boolean = false,
        preferTrailerTranscode: Boolean = false,
        trailerStrategy: TrailerPlaybackStrategy = TrailerPlaybackStrategy.HlsTranscode,
        forceMkvTranscode: Boolean = false,
        preferStereoAudioTrack: Boolean = false,
        forceVideoTranscode: Boolean = false,
        decoderBlocklist: Set<String> = emptySet(),
    ): PlaybackSession {
        val session = requireSession()
        val playbackSettings = appSettingsStorage.getPlaybackSettings()
        val maxResolution = playbackSettings.maxResolution
        val maxBitrate = maxResolution.maxBitrateBps
        val playbackMode = playbackSettings.playbackMode
        val enableDirectPlay = playbackMode != PlaybackMode.FORCE_TRANSCODE && !forceVideoTranscode
        val enableDirectStream = playbackMode != PlaybackMode.FORCE_TRANSCODE && !forceVideoTranscode
        val enableTranscoding = playbackMode != PlaybackMode.DIRECT_ONLY || forceVideoTranscode
        val deviceProfile = createPlatformDeviceProfile(maxBitrate)

        val playbackInfoAudioIndex = audioStreamIndex
        val playbackInfoSubtitleIndex = when {
            subtitlesDisabled -> null
            subtitleStreamIndex != null -> subtitleStreamIndex
            else -> null
        }

        var playbackInfo = apiClient.getPlaybackInfo(
            session = session,
            itemId = itemId,
            startPositionTicks = startPositionTicks,
            maxStreamingBitrate = maxBitrate,
            deviceProfile = deviceProfile,
            enableDirectPlay = enableDirectPlay,
            enableDirectStream = enableDirectStream,
            enableTranscoding = enableTranscoding,
            audioStreamIndex = playbackInfoAudioIndex,
            subtitleStreamIndex = playbackInfoSubtitleIndex,
        )
        var mediaSource = playbackInfo.mediaSources.firstOrNull()
            ?: error(
                playbackInfo.errorCode?.let { code ->
                    "No media source available ($code)"
                } ?: "No media source available",
            )

        val needsTrailerTranscode = preferTrailerTranscode && trailerNeedsHlsTranscode(mediaSource)
        var playbackInfoRetried = false
        if (needsTrailerTranscode &&
            trailerStrategy != TrailerPlaybackStrategy.Direct &&
            trailerStrategy != TrailerPlaybackStrategy.StandardMoviePath
        ) {
            playbackInfo = apiClient.getPlaybackInfo(
                session = session,
                itemId = itemId,
                startPositionTicks = startPositionTicks,
                maxStreamingBitrate = maxBitrate,
                deviceProfile = deviceProfile,
                enableDirectPlay = false,
                enableDirectStream = false,
                enableTranscoding = true,
                audioStreamIndex = playbackInfoAudioIndex,
                subtitleStreamIndex = playbackInfoSubtitleIndex,
            )
            mediaSource = playbackInfo.mediaSources.firstOrNull()
                ?: error(
                    playbackInfo.errorCode?.let { code ->
                        "No media source available ($code)"
                    } ?: "No media source available",
                )
            playbackInfoRetried = true
        }

        val videoStream = mediaSource.mediaStreams
            .firstOrNull { it.type.equals("Video", ignoreCase = true) }
        val videoSignature = videoStream?.decoderSignature()
        // A codec this device already failed to decode once goes straight to the server, instead
        // of walking the whole fallback ladder again on every single play.
        val forceTranscodeForDecoder = forceVideoTranscode ||
            (videoSignature != null && videoSignature in decoderBlocklist)
        // User-picked resolution ceiling (not Auto): source above the limit must be re-encoded.
        val forceResolutionLimit = exceedsResolutionLimit(videoStream, maxResolution)
        val mustReencodeVideo = forceMkvTranscode || forceTranscodeForDecoder || forceResolutionLimit
        val transcodeTarget = resolveTranscodeTarget(
            videoStream = videoStream,
            maxBitrate = maxBitrate,
            maxWidth = maxResolution.maxWidth,
            maxHeight = maxResolution.maxHeight,
        )

        val audioTracks = mediaSource.mediaStreams
            .filter { it.type.equals("Audio", ignoreCase = true) }
            .map { stream ->
                PlayerAudioTrack(
                    index = stream.index,
                    label = stream.displayTitle ?: stream.language ?: "Audio ${stream.index}",
                    language = stream.language,
                    isDefault = stream.isDefault,
                    channels = stream.channels,
                )
            }
        val subtitleTracks = mediaSource.mediaStreams
            .filter { it.type.equals("Subtitle", ignoreCase = true) }
            .map { stream ->
                PlayerSubtitleTrack(
                    index = stream.index,
                    label = stream.displayTitle ?: stream.language ?: "Subtitle ${stream.index}",
                    language = stream.language,
                    isDefault = stream.isDefault,
                    isExternal = stream.isExternal,
                )
            }

        val selectedAudio = audioStreamIndex
            ?: if (preferStereoAudioTrack) {
                TrackLanguageMatcher.selectAudioTrackIndexPreferStereo(
                    tracks = audioTracks,
                    preferred = playbackSettings.defaultAudioLanguage,
                )
            } else {
                TrackLanguageMatcher.selectAudioTrackIndex(
                    tracks = audioTracks,
                    preferred = playbackSettings.defaultAudioLanguage,
                )
            }
            ?: audioTracks.firstOrNull()?.index
        val selectedSubtitle = when {
            subtitlesDisabled -> null
            subtitleStreamIndex != null -> subtitleStreamIndex
            else -> TrackLanguageMatcher.selectSubtitleTrackIndex(
                tracks = subtitleTracks,
                preferred = playbackSettings.defaultSubtitlePreference,
            )
        }

        val forceTranscode = playbackMode == PlaybackMode.FORCE_TRANSCODE ||
            forceTranscodeForDecoder ||
            forceResolutionLimit
        // Static=true raw file URLs are only safe for true DirectPlay. DirectStream needs remux/HLS.
        val canDirectPlay = !forceTranscode && mediaSource.supportsDirectPlay
        if (playbackMode == PlaybackMode.DIRECT_ONLY &&
            !forceVideoTranscode &&
            !mediaSource.supportsDirectPlay
        ) {
            error("Direct play is not available for this title on this device")
        }
        val trailerUseTranscode = needsTrailerTranscode &&
            trailerStrategy != TrailerPlaybackStrategy.Direct &&
            trailerStrategy != TrailerPlaybackStrategy.StandardMoviePath
        // forceMkvTranscode: AV1/VP9/HEVC+MKV path or player error retry — skip DirectPlay URL.
        val skipDirectForForcedTranscode = forceMkvTranscode
        val useDirectUrl = canDirectPlay && !trailerUseTranscode && !skipDirectForForcedTranscode
        val playMethod = resolvePlayMethod(
            forceTranscode = forceTranscode,
            mediaSource = mediaSource,
            usesTranscodedStream = forceTranscode || !useDirectUrl,
        )
        val activeTrailerStrategy = when (trailerStrategy) {
            TrailerPlaybackStrategy.StandardMoviePath -> TrailerPlaybackStrategy.StandardMoviePath
            TrailerPlaybackStrategy.Direct -> if (needsTrailerTranscode) trailerStrategy else null
            else -> if (needsTrailerTranscode) trailerStrategy else null
        }
        val url = when {
            needsTrailerTranscode && trailerStrategy == TrailerPlaybackStrategy.ProgressiveTranscode -> {
                apiClient.buildTranscodedStreamUrl(
                    session = session,
                    itemId = itemId,
                    mediaSourceId = mediaSource.id,
                    playSessionId = playbackInfo.playSessionId,
                    maxStreamingBitrate = maxBitrate,
                    startPositionTicks = startPositionTicks,
                    audioStreamIndex = selectedAudio,
                    subtitleStreamIndex = selectedSubtitle,
                    allowAudioStreamCopy = false,
                    breakOnNonKeyFrames = true,
                )
            }
            needsTrailerTranscode && trailerStrategy == TrailerPlaybackStrategy.HlsTranscode -> {
                apiClient.buildHlsUrl(
                    session = session,
                    itemId = itemId,
                    mediaSourceId = mediaSource.id,
                    playSessionId = playbackInfo.playSessionId,
                    maxStreamingBitrate = maxBitrate,
                    audioStreamIndex = selectedAudio,
                    subtitleStreamIndex = selectedSubtitle,
                    enableAdaptiveBitrateStreaming = false,
                    allowAudioStreamCopy = false,
                    allowVideoStreamCopy = false,
                    breakOnNonKeyFrames = true,
                    maxWidth = transcodeTarget?.width,
                    maxHeight = transcodeTarget?.height,
                    videoBitrate = transcodeTarget?.bitrate,
                )
            }
            useDirectUrl -> {
                apiClient.buildStreamUrl(
                    session = session,
                    itemId = itemId,
                    mediaSourceId = mediaSource.id,
                    container = mediaSource.container,
                    playSessionId = playbackInfo.playSessionId,
                    startPositionTicks = startPositionTicks,
                    audioStreamIndex = selectedAudio,
                    subtitleStreamIndex = selectedSubtitle,
                )
            }
            else -> {
                apiClient.buildHlsUrl(
                    session = session,
                    itemId = itemId,
                    mediaSourceId = mediaSource.id,
                    playSessionId = playbackInfo.playSessionId,
                    maxStreamingBitrate = maxBitrate,
                    audioStreamIndex = selectedAudio,
                    subtitleStreamIndex = selectedSubtitle,
                    enableAdaptiveBitrateStreaming = !mustReencodeVideo,
                    allowAudioStreamCopy = !mustReencodeVideo,
                    // The decoder-error / resolution-limit fallback must actually re-encode; letting
                    // the server copy the original video stream would hand the TV the same
                    // undecodable (or oversized) bitstream.
                    allowVideoStreamCopy = !mustReencodeVideo,
                    breakOnNonKeyFrames = mustReencodeVideo,
                    maxWidth = transcodeTarget?.width,
                    maxHeight = transcodeTarget?.height,
                    videoBitrate = transcodeTarget?.bitrate,
                )
            }
        }

        return PlaybackSession(
            stream = PlaybackStream(
                itemId = itemId,
                mediaSourceId = mediaSource.id,
                url = url,
                isTranscoded = playMethod == PlayMethod.Transcode,
                playMethod = playMethod,
                playSessionId = playbackInfo.playSessionId,
                trailerStrategy = activeTrailerStrategy,
                playbackInfoRetried = playbackInfoRetried,
                videoSignature = videoSignature,
                authorizationHeader = apiClient.buildAuthorizationHeader(session),
            ),
            mediaSource = mediaSource,
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            segments = emptyList(),
            selectedAudioIndex = selectedAudio,
            selectedSubtitleIndex = selectedSubtitle,
        )
    }

    /**
     * Spells out what the re-encode should produce. Left unsaid, the server has no output bitrate
     * to reason about and its resolution normalizer drops to the bottom tier of its table, which
     * is how a 1080p source ended up being delivered 416 pixels wide.
     *
     * [maxWidth]/[maxHeight] come from the user resolution preset. Auto passes null so a forced
     * re-encode keeps source resolution (no silent 1080p cut for a capable NAS).
     */
    private fun resolveTranscodeTarget(
        videoStream: MediaStream?,
        maxBitrate: Long,
        maxWidth: Int?,
        maxHeight: Int?,
    ): TranscodeTarget? {
        if (videoStream == null) return null
        val sourceWidth = videoStream.width?.takeIf { it > 0 }
        val sourceHeight = videoStream.height?.takeIf { it > 0 }
        if (sourceWidth == null || sourceHeight == null) return null
        val sourceBitrate = videoStream.bitRate?.takeIf { it > 0 } ?: DEFAULT_TRANSCODE_BITRATE
        return TranscodeTarget(
            width = maxWidth?.let { sourceWidth.coerceAtMost(it) } ?: sourceWidth,
            height = maxHeight?.let { sourceHeight.coerceAtMost(it) } ?: sourceHeight,
            bitrate = sourceBitrate.coerceAtMost(maxBitrate),
        )
    }

    private fun exceedsResolutionLimit(
        videoStream: MediaStream?,
        limit: MaxPlaybackResolution,
    ): Boolean {
        val maxWidth = limit.maxWidth ?: return false
        val maxHeight = limit.maxHeight ?: return false
        val width = videoStream?.width?.takeIf { it > 0 } ?: return false
        val height = videoStream?.height?.takeIf { it > 0 } ?: return false
        return width > maxWidth || height > maxHeight
    }

    private data class TranscodeTarget(
        val width: Int,
        val height: Int,
        val bitrate: Long,
    )

    private fun trailerNeedsHlsTranscode(mediaSource: MediaSourceInfo): Boolean {
        return mediaSource.container?.lowercase()?.contains("mkv") == true
    }

    private fun requiresSoftwareTranscodeCodec(mediaSource: MediaSourceInfo): Boolean {
        val codec = mediaSource.mediaStreams
            .firstOrNull { it.type.equals("Video", ignoreCase = true) }
            ?.codec
            ?.lowercase() ?: return false
        return codec in TRAILER_FORCE_TRANSCODE_CODECS
    }

    private fun shouldForceTrailerTranscode(session: PlaybackSession): Boolean {
        if (session.stream.isTranscoded) return false
        return requiresSoftwareTranscodeCodec(session.mediaSource) ||
            (
                trailerNeedsHlsTranscode(session.mediaSource) &&
                    session.mediaSource.mediaStreams
                        .firstOrNull { it.type.equals("Video", ignoreCase = true) }
                        ?.codec
                        ?.lowercase() == "hevc"
                )
    }

    companion object {
        private val TRAILER_FORCE_TRANSCODE_CODECS = setOf("av1", "vp9")

        /** Used when the source hides its bitrate; comfortable for 1080p without overshooting. */
        private const val DEFAULT_TRANSCODE_BITRATE = 8_000_000L
    }

    private fun resolvePlayMethod(
        forceTranscode: Boolean,
        mediaSource: MediaSourceInfo,
        usesTranscodedStream: Boolean,
    ): PlayMethod {
        if (forceTranscode || usesTranscodedStream) {
            return PlayMethod.Transcode
        }
        if (mediaSource.supportsDirectPlay) {
            return PlayMethod.DirectPlay
        }
        if (mediaSource.supportsDirectStream) {
            return PlayMethod.DirectStream
        }
        return PlayMethod.Transcode
    }

    fun subtitleUrl(itemId: String, mediaSourceId: String, streamIndex: Int): String {
        val session = requireSession()
        return apiClient.buildSubtitleUrl(session, itemId, mediaSourceId, streamIndex)
    }

    fun trickplayTileUrl(
        itemId: String,
        mediaSourceId: String,
        width: Int,
        tileIndex: Int,
    ): String {
        val session = requireSession()
        return apiClient.buildTrickplayTileUrl(
            session = session,
            itemId = itemId,
            width = width,
            tileIndex = tileIndex,
            mediaSourceId = mediaSourceId,
        )
    }

    suspend fun getMediaSegments(itemId: String): List<MediaSegment> {
        val session = requireSession()
        return try {
            apiClient.getMediaSegments(session, itemId).items.map {
                MediaSegment(type = it.type, startTicks = it.startTicks, endTicks = it.endTicks)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun reportStart(
        itemId: String,
        mediaSourceId: String,
        playSessionId: String?,
        positionTicks: Long,
        playMethod: PlayMethod,
    ) {
        val session = requireSession()
        apiClient.reportPlaybackStart(
            session,
            com.finstream.shared.model.PlaybackStartReport(
                itemId = itemId,
                positionTicks = positionTicks,
                playMethod = playMethod.apiValue,
                playSessionId = playSessionId,
                mediaSourceId = mediaSourceId,
            ),
        )
    }

    suspend fun reportProgress(
        itemId: String,
        mediaSourceId: String,
        playSessionId: String?,
        positionTicks: Long,
        isPaused: Boolean,
        playMethod: PlayMethod,
    ) {
        val session = requireSession()
        apiClient.reportPlaybackProgress(
            session,
            com.finstream.shared.model.PlaybackProgressReport(
                itemId = itemId,
                positionTicks = positionTicks,
                isPaused = isPaused,
                playMethod = playMethod.apiValue,
                playSessionId = playSessionId,
                mediaSourceId = mediaSourceId,
            ),
        )
    }

    suspend fun reportStopped(
        itemId: String,
        mediaSourceId: String,
        playSessionId: String?,
        positionTicks: Long,
    ) {
        val session = requireSession()
        apiClient.reportPlaybackStopped(session, itemId, positionTicks, playSessionId, mediaSourceId)
    }

    suspend fun getNextEpisode(seriesId: String, currentEpisodeId: String): MediaItem? {
        val session = requireSession()
        val episodes = apiClient.getAdjacentEpisodes(session, seriesId, currentEpisodeId)
            .items
            .map { it.toMediaItem() }
        val currentIndex = episodes.indexOfFirst { it.id == currentEpisodeId }
        if (currentIndex >= 0) {
            return episodes.getOrNull(currentIndex + 1)
        }
        return episodes.firstOrNull { it.id != currentEpisodeId }
    }
}
