package com.finstream.android.core.download

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

class PendingPlaybackProgressStore(
    context: Context,
) {
    private val rootDir: File = File(context.filesDir, ROOT_DIR_NAME).also { it.mkdirs() }
    private val indexFile: File = File(rootDir, INDEX_FILE_NAME)
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Volatile
    private var cached: List<PendingPlaybackProgress> = loadAndMigrateUnlocked()

    fun get(itemId: String, userId: String, serverUrl: String): PendingPlaybackProgress? =
        cached.firstOrNull { it.itemId == itemId && it.matchesOwner(userId, serverUrl) }

    fun allForOwner(userId: String, serverUrl: String): List<PendingPlaybackProgress> =
        cached.filter { it.matchesOwner(userId, serverUrl) }

    fun all(): List<PendingPlaybackProgress> = cached

    suspend fun upsert(itemId: String, userId: String, serverUrl: String, positionTicks: Long) =
        mutex.withLock {
            val normalizedServer = normalizeDownloadServerUrl(serverUrl)
            val entry = PendingPlaybackProgress(
                itemId = itemId,
                positionTicks = positionTicks.coerceAtLeast(0L),
                userId = userId,
                serverUrl = normalizedServer,
                updatedAtMillis = System.currentTimeMillis(),
            )
            val next = cached.filterNot {
                it.itemId == itemId && it.matchesOwner(userId, normalizedServer)
            } + entry
            persist(next)
        }

    suspend fun remove(itemId: String, userId: String, serverUrl: String) = mutex.withLock {
        val next = cached.filterNot {
            it.itemId == itemId && it.matchesOwner(userId, serverUrl)
        }
        if (next.size == cached.size) return@withLock
        persist(next)
    }

    suspend fun removeAllForUser(serverUrl: String, userId: String) = mutex.withLock {
        val next = cached.filterNot { it.matchesOwner(userId, serverUrl) }
        if (next.size == cached.size) return@withLock
        persist(next)
    }

    private fun persist(entries: List<PendingPlaybackProgress>) {
        val sorted = entries.sortedByDescending { it.updatedAtMillis }
        writeIndex(sorted)
        cached = sorted
    }

    private fun writeIndex(entries: List<PendingPlaybackProgress>) {
        indexFile.writeText(
            json.encodeToString(
                PendingPlaybackProgressIndex.serializer(),
                PendingPlaybackProgressIndex(
                    schemaVersion = PendingPlaybackProgressIndex.SCHEMA_VERSION,
                    entries = entries,
                ),
            ),
        )
    }

    private fun loadAndMigrateUnlocked(): List<PendingPlaybackProgress> {
        if (!indexFile.exists()) return emptyList()
        val decoded = runCatching {
            json.decodeFromString(PendingPlaybackProgressIndex.serializer(), indexFile.readText())
        }.getOrNull() ?: return emptyList()
        val owned = decoded.entries
            .filter { it.hasOwner() }
            .map { it.copy(serverUrl = normalizeDownloadServerUrl(it.serverUrl)) }
        val sorted = owned.sortedByDescending { it.updatedAtMillis }
        if (owned.size != decoded.entries.size ||
            decoded.schemaVersion < PendingPlaybackProgressIndex.SCHEMA_VERSION
        ) {
            writeIndex(sorted)
        }
        return sorted
    }

    companion object {
        private const val ROOT_DIR_NAME = "FinStreamPlaybackProgress"
        private const val INDEX_FILE_NAME = "pending.json"
    }
}
