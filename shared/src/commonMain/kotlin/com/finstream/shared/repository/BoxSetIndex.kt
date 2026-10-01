package com.finstream.shared.repository

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.toMediaItem
import com.finstream.shared.session.ServerSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock

class BoxSetIndex(
    private val apiClient: JellyfinApiClient,
    private val currentTimeMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private data class CacheEntry(
        val userId: String,
        val movieToCandidates: Map<String, List<CollectionCandidate>>,
        val expiresAtMillis: Long,
    )

    private var cache: CacheEntry? = null
    private val mutex = Mutex()

    suspend fun findCollectionForMovie(session: ServerSession, movieId: String): MovieCollectionRow? {
        val index = ensureIndex(session)
        val candidates = index[movieId].orEmpty()
        return pickBestMovieCollection(filterBoxSetCandidatesContainingMovie(movieId, candidates))
    }

    suspend fun buildIndex(session: ServerSession) {
        mutex.withLock {
            buildIndexLocked(session)
        }
    }

    private suspend fun ensureIndex(session: ServerSession): Map<String, List<CollectionCandidate>> {
        val now = currentTimeMillis()
        cache?.let { entry ->
            if (entry.userId == session.user.id && now < entry.expiresAtMillis) {
                return entry.movieToCandidates
            }
        }
        return mutex.withLock {
            val cached = cache
            if (cached != null && cached.userId == session.user.id && now < cached.expiresAtMillis) {
                return@withLock cached.movieToCandidates
            }
            buildIndexLocked(session)
        }
    }

    private suspend fun buildIndexLocked(session: ServerSession): Map<String, List<CollectionCandidate>> {
        val movieToCandidates = mutableMapOf<String, MutableList<CollectionCandidate>>()
        var startIndex = 0
        val pageSize = 100
        while (true) {
            val page = apiClient.getBoxSets(session, limit = pageSize, startIndex = startIndex)
            for (boxSet in page.items) {
                val items = runCatching {
                    apiClient.getCollectionItems(session, boxSet.id).items.map { it.toMediaItem() }
                }.getOrElse { emptyList() }
                if (items.size < 2) continue
                val candidate = CollectionCandidate(
                    id = boxSet.id,
                    title = boxSet.name,
                    items = items,
                )
                for (movie in items) {
                    movieToCandidates.getOrPut(movie.id) { mutableListOf() }.add(candidate)
                }
            }
            if (page.items.size < pageSize) break
            startIndex += page.items.size
        }
        val index = movieToCandidates.mapValues { it.value.toList() }
        val now = currentTimeMillis()
        cache = CacheEntry(
            userId = session.user.id,
            movieToCandidates = index,
            expiresAtMillis = now + CACHE_TTL_MS,
        )
        return index
    }

    fun primeCache(
        userId: String,
        candidates: List<CollectionCandidate>,
        expiresAtMillis: Long = currentTimeMillis() + CACHE_TTL_MS,
    ) {
        indexFromCandidates(userId, candidates, expiresAtMillis)
    }

    internal fun indexFromCandidates(
        userId: String,
        candidates: List<CollectionCandidate>,
        expiresAtMillis: Long = currentTimeMillis() + CACHE_TTL_MS,
    ): Map<String, List<CollectionCandidate>> {
        val movieToCandidates = mutableMapOf<String, MutableList<CollectionCandidate>>()
        for (candidate in candidates) {
            if (candidate.items.size < 2) continue
            for (movie in candidate.items) {
                movieToCandidates.getOrPut(movie.id) { mutableListOf() }.add(candidate)
            }
        }
        val index = movieToCandidates.mapValues { it.value.toList() }
        cache = CacheEntry(userId, index, expiresAtMillis)
        return index
    }

    companion object {
        private const val CACHE_TTL_MS = 6 * 60 * 60 * 1000L
    }
}
