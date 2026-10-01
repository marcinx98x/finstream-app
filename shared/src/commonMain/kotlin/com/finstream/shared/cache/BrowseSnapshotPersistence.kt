package com.finstream.shared.cache

import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.presentation.BrowseSection
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object BrowseSnapshotPersistence {
    const val MAX_JSON_CHARS = 512_000

    fun encodeForDisk(
        json: Json,
        data: HomeScreenData,
        savedAtMillis: Long,
    ): String? {
        val snapshot = CachedBrowseSnapshot(
            data = data.toDiskSnapshot(),
            savedAtMillis = savedAtMillis,
        )
        return runCatching { json.encodeToString(snapshot) }
            .getOrNull()
            ?.takeIf { it.length <= MAX_JSON_CHARS }
    }

    suspend fun persistSafely(
        cache: BrowseSnapshotCache,
        userId: String,
        section: BrowseSection,
        data: HomeScreenData,
        savedAtMillis: Long,
    ) {
        runCatching {
            cache.put(userId, section, data, savedAtMillis)
        }.onFailure {
            runCatching { cache.clear(userId) }
        }
    }
}
