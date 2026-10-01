package com.finstream.shared.cache

import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.presentation.BrowseSection
import kotlinx.serialization.Serializable

@Serializable
data class CachedBrowseSnapshot(
    val data: HomeScreenData,
    val savedAtMillis: Long,
)

interface BrowseSnapshotCache {
    suspend fun get(userId: String, section: BrowseSection): CachedBrowseSnapshot?

    /**
     * Batch-read snapshots for [sections] in one storage round-trip when possible.
     * Default falls back to per-section [get].
     */
    suspend fun getMany(
        userId: String,
        sections: Collection<BrowseSection>,
    ): Map<BrowseSection, CachedBrowseSnapshot> =
        sections.mapNotNull { section ->
            get(userId, section)?.let { section to it }
        }.toMap()

    suspend fun put(userId: String, section: BrowseSection, data: HomeScreenData, savedAtMillis: Long)
    suspend fun clear(userId: String? = null)
}

class NoOpBrowseSnapshotCache : BrowseSnapshotCache {
    override suspend fun get(userId: String, section: BrowseSection): CachedBrowseSnapshot? = null

    override suspend fun put(
        userId: String,
        section: BrowseSection,
        data: HomeScreenData,
        savedAtMillis: Long,
    ) = Unit

    override suspend fun clear(userId: String?) = Unit
}
