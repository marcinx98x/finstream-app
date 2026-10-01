package com.finstream.shared.repository

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.toMediaItem
import com.finstream.shared.session.ServerSession
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class MovieDetailExtrasResult(
    val collectionTitle: String?,
    val collectionItems: List<MediaItem>,
    val similar: List<MediaItem>,
)

class MovieDetailExtrasLoader(
    private val apiClient: JellyfinApiClient,
    private val movieDetailExtrasResolver: MovieDetailExtrasResolver,
) {
    suspend fun load(
        session: ServerSession,
        item: MediaItem,
        loadCollection: suspend (MediaItem) -> MovieCollectionRow?,
        onCollectionLoaded: suspend (MovieCollectionRow?) -> Unit = {},
    ): MovieDetailExtrasResult = coroutineScope {
        val collectionDeferred = async {
            runCatching { loadCollection(item) }.getOrNull()
        }
        val jellyfinSimilarDeferred = async {
            fetchJellyfinSimilar(session, item)
        }
        val collectionRow = collectionDeferred.await()
        onCollectionLoaded(collectionRow)
        val similar = movieDetailExtrasResolver.resolveSimilar(
            session = session,
            item = item,
            jellyfinSimilar = jellyfinSimilarDeferred.await(),
            collectionItems = collectionRow?.items.orEmpty(),
        )
        MovieDetailExtrasResult(
            collectionTitle = collectionRow?.title,
            collectionItems = collectionRow?.items.orEmpty(),
            similar = similar,
        )
    }

    private suspend fun fetchJellyfinSimilar(session: ServerSession, item: MediaItem): List<MediaItem> {
        val similarItemId = when (item.type) {
            JellyfinItemType.Episode -> item.seriesId?.takeIf { it.isNotBlank() } ?: item.id
            else -> item.id
        }
        return runCatching {
            apiClient.getSimilar(session, similarItemId, limit = 30).items.map { it.toMediaItem() }
        }.getOrElse { emptyList() }
    }
}
