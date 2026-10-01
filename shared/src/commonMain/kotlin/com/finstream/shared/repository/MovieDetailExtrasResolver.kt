package com.finstream.shared.repository

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.toMediaItem
import com.finstream.shared.session.ServerSession

class MovieDetailExtrasResolver(
    private val jellyfinApiClient: JellyfinApiClient,
) {
    suspend fun resolveSimilar(
        session: ServerSession,
        item: MediaItem,
        jellyfinSimilar: List<MediaItem>,
        collectionItems: List<MediaItem>,
    ): List<MediaItem> {
        val filteredJellyfin = filterSimilarExcludingCollection(jellyfinSimilar, collectionItems)
        if (filteredJellyfin.size >= MIN_SIMILAR_ITEMS) {
            return filteredJellyfin.take(SIMILAR_LIMIT)
        }
        val fromPlugin = resolveSimilarFromPlugin(session, item, collectionItems)
        return (filteredJellyfin + fromPlugin)
            .distinctBy { it.id }
            .filter { it.id != item.id }
            .let { filterSimilarExcludingCollection(it, collectionItems) }
            .take(SIMILAR_LIMIT)
    }

    private suspend fun resolveSimilarFromPlugin(
        session: ServerSession,
        item: MediaItem,
        collectionItems: List<MediaItem>,
    ): List<MediaItem> {
        val response = runCatching {
            jellyfinApiClient.getFinStreamMovieSimilar(session, item.id)
        }.getOrElse { return emptyList() }
        if (response.itemIds.isEmpty()) return emptyList()
        val collectionIds = collectionItems.map { it.id }.toSet()
        return jellyfinApiClient.getItemsByIds(session, response.itemIds)
            .map { it.toMediaItem() }
            .filter { mediaItem ->
                mediaItem.id != item.id && mediaItem.id !in collectionIds
            }
            .take(SIMILAR_LIMIT)
    }

    companion object {
        const val MIN_SIMILAR_ITEMS = 3
        const val SIMILAR_LIMIT = 20
    }
}
