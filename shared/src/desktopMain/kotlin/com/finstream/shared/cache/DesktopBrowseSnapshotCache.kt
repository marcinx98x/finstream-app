package com.finstream.shared.cache

import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.presentation.BrowseSection
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

class DesktopBrowseSnapshotCache(
    private val json: Json = Json { ignoreUnknownKeys = true },
) : BrowseSnapshotCache {
    private val mutex = Mutex()
    private val storageDir = File(System.getProperty("user.home"), ".finstream/browse_snapshots")

    init {
        storageDir.mkdirs()
    }

    override suspend fun get(userId: String, section: BrowseSection): CachedBrowseSnapshot? = mutex.withLock {
        val file = snapshotFile(userId, section)
        if (!file.exists()) return@withLock null
        runCatching { json.decodeFromString<CachedBrowseSnapshot>(file.readText()) }.getOrNull()
    }

    override suspend fun put(
        userId: String,
        section: BrowseSection,
        data: HomeScreenData,
        savedAtMillis: Long,
    ) = mutex.withLock {
        val encoded = BrowseSnapshotPersistence.encodeForDisk(json, data, savedAtMillis)
            ?: return@withLock
        runCatching {
            snapshotFile(userId, section).writeText(encoded)
        }.getOrElse { throw it }
    }

    override suspend fun clear(userId: String?) = mutex.withLock {
        if (userId == null) {
            storageDir.listFiles()?.forEach { it.delete() }
            return@withLock
        }
        storageDir.listFiles { file -> file.name.startsWith("$userId-") }?.forEach { it.delete() }
    }

    private fun snapshotFile(userId: String, section: BrowseSection): File =
        File(storageDir, "$userId-${section.name}.json")
}
