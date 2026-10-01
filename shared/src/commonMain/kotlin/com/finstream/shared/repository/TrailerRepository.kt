package com.finstream.shared.repository

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.LocalTrailer
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.PreviewClipSource
import com.finstream.shared.model.TrailerSource

class TrailerRepository(
    private val libraryRepository: LibraryRepository,
) {
    private val trailerCache = mutableMapOf<String, TrailerSource?>()
    private val previewClipCache = mutableMapOf<String, PreviewClipSource?>()

    suspend fun resolveTrailer(item: MediaItem): TrailerSource? {
        val cacheKey = cacheKeyFor(item)
        if (trailerCache.containsKey(cacheKey)) {
            return trailerCache[cacheKey]
        }

        val localTrailer = resolveLocalTrailer(item)
        val source = localTrailer?.let { trailer ->
            TrailerSource(
                itemId = item.id,
                trailerItemId = trailer.itemId,
                title = trailer.title,
            )
        }
        trailerCache[cacheKey] = source
        return source
    }

    suspend fun resolveTrailerByItemId(itemId: String): TrailerSource? {
        val item = runCatching { libraryRepository.getItem(itemId) }.getOrNull() ?: return null
        return resolveTrailer(item)
    }

    suspend fun resolvePreviewClip(item: MediaItem): PreviewClipSource? {
        val cacheKey = cacheKeyFor(item)
        if (previewClipCache.containsKey(cacheKey)) {
            return previewClipCache[cacheKey]
        }
        val source = resolveLocalTrailerAsPreview(item)
        previewClipCache[cacheKey] = source
        return source
    }

    suspend fun resolvePreviewClipByItemId(itemId: String): PreviewClipSource? {
        val item = runCatching { libraryRepository.getItem(itemId) }.getOrNull() ?: return null
        return resolvePreviewClip(item)
    }

    private suspend fun resolveLocalTrailerAsPreview(item: MediaItem): PreviewClipSource? {
        val trailer = resolveLocalTrailer(item) ?: return null
        return PreviewClipSource(
            browseItemId = item.id,
            playbackItemId = trailer.itemId,
            startPositionTicks = 0L,
            maxDurationMs = null,
            title = trailer.title,
            reportPlayback = true,
        )
    }

    private suspend fun resolveLocalTrailer(item: MediaItem): LocalTrailer? {
        for (searchItemId in localTrailerSearchItemIds(item)) {
            val trailers = runCatching {
                libraryRepository.getLocalTrailers(searchItemId)
            }.getOrElse { emptyList() }
            trailers.firstOrNull()?.let { return it }
        }
        return null
    }

    fun clearCache() {
        trailerCache.clear()
        previewClipCache.clear()
    }
}

internal fun cacheKeyFor(item: MediaItem): String = item.id

internal fun localTrailerSearchItemIds(item: MediaItem): List<String> = when (item.type) {
    JellyfinItemType.Episode -> buildList {
        add(item.id)
        item.seriesId?.takeIf { it.isNotBlank() }?.let { add(it) }
    }
    else -> listOf(item.id)
}

internal fun firstLocalTrailer(vararg trailerLists: List<LocalTrailer>): LocalTrailer? =
    trailerLists.firstNotNullOfOrNull { list -> list.firstOrNull() }
