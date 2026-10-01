package com.finstream.shared.repository

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.TmdbMediaKind
import com.finstream.shared.model.TmdbRankedEntry
import com.finstream.shared.model.toMediaItem
import com.finstream.shared.model.tmdbIdFromProviderIds
import com.finstream.shared.session.ServerSession
import com.finstream.shared.settings.FinStreamTop10Fetch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock

class Top10Resolver(
    private val jellyfinApiClient: JellyfinApiClient,
    private val currentTimeMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private data class CacheEntry<T>(val value: T, val expiresAtMillis: Long)

    /** Keyed by "userId|includeItemTypes". */
    private var libraryIndexCache: CacheEntry<Pair<String, Map<String, MediaItem>>>? = null
    private val libraryIndexMutex = Mutex()

    suspend fun buildLibraryIndex(
        session: ServerSession,
        includeItemTypes: String,
    ): Map<String, MediaItem> {
        val cacheKey = libraryIndexCacheKey(session.user.id, includeItemTypes)
        val now = currentTimeMillis()
        libraryIndexCache?.let { cached ->
            if (cached.value.first == cacheKey && now < cached.expiresAtMillis) {
                return cached.value.second
            }
        }
        return libraryIndexMutex.withLock {
            val lockedNow = currentTimeMillis()
            libraryIndexCache?.let { cached ->
                if (cached.value.first == cacheKey && lockedNow < cached.expiresAtMillis) {
                    return@withLock cached.value.second
                }
            }
            if (includeItemTypes == "Movie" || includeItemTypes == "Series") {
                val combinedKey = libraryIndexCacheKey(session.user.id, "Movie,Series")
                libraryIndexCache?.let { cached ->
                    if (cached.value.first == combinedKey && lockedNow < cached.expiresAtMillis) {
                        val filtered = cached.value.second.filterValues { item ->
                            when (includeItemTypes) {
                                "Movie" -> item.type == JellyfinItemType.Movie
                                "Series" -> item.type == JellyfinItemType.Series
                                else -> true
                            }
                        }
                        if (filtered.isNotEmpty()) {
                            libraryIndexCache = CacheEntry(
                                cacheKey to filtered,
                                lockedNow + LIBRARY_INDEX_CACHE_MS,
                            )
                            return@withLock filtered
                        }
                    }
                }
            }
            val items = jellyfinApiClient.getItemsWithTmdbIds(session, includeItemTypes)
                .map { it.toMediaItem() }
            val index = buildTmdbIdIndex(items)
            libraryIndexCache = CacheEntry(cacheKey to index, lockedNow + LIBRARY_INDEX_CACHE_MS)
            index
        }
    }

    suspend fun buildMovieTmdbIndex(session: ServerSession): Map<String, MediaItem> =
        buildLibraryIndex(session, "Movie")

    suspend fun resolve(
        session: ServerSession,
        includeItemTypes: String,
        itemType: JellyfinItemType?,
        libraryIndex: Map<String, MediaItem>? = null,
    ): List<MediaItem> {
        @Suppress("UNUSED_PARAMETER")
        val unusedIndex = libraryIndex
        @Suppress("UNUSED_PARAMETER")
        val unusedIncludeItemTypes = includeItemTypes

        val scope = scopeFor(itemType)
        return when (val fetch = jellyfinApiClient.getFinStreamTop10(session, scope)) {
            is FinStreamTop10Fetch.Available -> {
                // Plugin answered — only TMDB-matched ids (never CommunityRating).
                hydratePluginIds(session, fetch.response.itemIds, itemType, scope)
            }
            FinStreamTop10Fetch.Unavailable -> {
                // Plugin missing / network / parse error — hide Top 10 row, never fake it with TopRated.
                emptyList()
            }
        }
    }

    private fun scopeFor(itemType: JellyfinItemType?): String =
        when (itemType) {
            JellyfinItemType.Movie -> "movies"
            JellyfinItemType.Series -> "series"
            else -> "home"
        }

    private suspend fun hydratePluginIds(
        session: ServerSession,
        itemIds: List<String>,
        itemType: JellyfinItemType?,
        scope: String,
    ): List<MediaItem> {
        if (itemIds.isEmpty()) return emptyList()
        val hydrated = jellyfinApiClient.getItemsByIds(session, itemIds)
            .map { it.toMediaItem() }
            .filter { matchesItemType(it, itemType) }
            .take(TOP10_LIMIT)
        if (itemIds.size >= MIN_TOP10_ITEMS && hydrated.size < MIN_TOP10_ITEMS) {
            println(
                "[FinStream] Top10 hydrate weak scope=$scope " +
                    "pluginIds=${itemIds.size} hydrated=${hydrated.size}",
            )
        }
        return hydrated
    }

    companion object {
        const val MIN_TOP10_ITEMS = 3
        const val TOP10_LIMIT = 10
        private const val LIBRARY_INDEX_CACHE_MS = 6 * 60 * 60 * 1000L

        fun libraryIndexCacheKey(userId: String, includeItemTypes: String): String =
            "$userId|$includeItemTypes"

        fun tmdbIndexKey(itemType: JellyfinItemType, tmdbId: String): String? =
            when (itemType) {
                JellyfinItemType.Movie -> "movie:$tmdbId"
                JellyfinItemType.Series -> "tv:$tmdbId"
                else -> null
            }

        fun tmdbIndexKey(mediaKind: TmdbMediaKind, tmdbId: Int): String =
            when (mediaKind) {
                TmdbMediaKind.Movie -> "movie:$tmdbId"
                TmdbMediaKind.Tv -> "tv:$tmdbId"
            }

        fun buildTmdbIdIndex(items: List<MediaItem>): Map<String, MediaItem> {
            val index = linkedMapOf<String, MediaItem>()
            for (item in items) {
                val tmdbId = tmdbIdFromProviderIds(item.providerIds) ?: continue
                val key = tmdbIndexKey(item.type, tmdbId) ?: continue
                index.putIfAbsent(key, item)
            }
            return index
        }

        fun matchRankedEntries(
            ranked: List<TmdbRankedEntry>,
            index: Map<String, MediaItem>,
            itemType: JellyfinItemType?,
            limit: Int = TOP10_LIMIT,
        ): List<MediaItem> {
            val matched = mutableListOf<MediaItem>()
            for (entry in ranked) {
                if (!matchesTmdbKind(entry.mediaKind, itemType)) continue
                val item = index[tmdbIndexKey(entry.mediaKind, entry.id)] ?: continue
                if (!itemMatchesMediaKind(item, entry.mediaKind)) continue
                if (!matchesItemType(item, itemType)) continue
                matched += item
                if (matched.size >= limit) break
            }
            return matched
        }

        private fun matchesTmdbKind(kind: TmdbMediaKind, itemType: JellyfinItemType?): Boolean =
            when (itemType) {
                JellyfinItemType.Movie -> kind == TmdbMediaKind.Movie
                JellyfinItemType.Series -> kind == TmdbMediaKind.Tv
                else -> true
            }

        private fun itemMatchesMediaKind(item: MediaItem, kind: TmdbMediaKind): Boolean =
            when (kind) {
                TmdbMediaKind.Movie -> item.type == JellyfinItemType.Movie
                TmdbMediaKind.Tv -> item.type == JellyfinItemType.Series
            }

        fun matchesItemType(item: MediaItem, itemType: JellyfinItemType?): Boolean =
            when (itemType) {
                null -> item.type == JellyfinItemType.Movie || item.type == JellyfinItemType.Series
                else -> item.type == itemType
            }
    }
}
