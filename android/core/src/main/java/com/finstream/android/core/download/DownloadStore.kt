package com.finstream.android.core.download

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

class DownloadStore(
    context: Context,
) {
    private val rootDir: File = File(context.filesDir, ROOT_DIR_NAME).also { it.mkdirs() }
    private val indexFile: File = File(rootDir, INDEX_FILE_NAME)
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val _entries = MutableStateFlow(loadAndMigrateUnlocked())
    val entries: StateFlow<List<DownloadEntry>> = _entries.asStateFlow()

    fun rootDirectory(): File = rootDir

    fun itemDirectory(entry: DownloadEntry): File =
        itemDirectory(entry.serverUrl, entry.userId, entry.itemId)

    fun itemDirectory(serverUrl: String, userId: String, itemId: String): File {
        val serverDir = downloadServerDirName(serverUrl)
        return File(rootDir, "$serverDir/$userId/$itemId").also { it.mkdirs() }
    }

    /** User-owned download tree (no mkdirs — for delete). */
    fun userDirectory(serverUrl: String, userId: String): File {
        val serverDir = downloadServerDirName(serverUrl)
        return File(rootDir, "$serverDir/$userId")
    }

    fun mediaFile(entry: DownloadEntry): File? {
        val name = entry.mediaFileName ?: return null
        val file = File(itemDirectory(entry), name)
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    fun mediaUri(entry: DownloadEntry): String? =
        mediaFile(entry)?.let { "file://${it.absolutePath}" }

    fun posterFile(entry: DownloadEntry): File? {
        val name = entry.posterFileName ?: return null
        val file = File(itemDirectory(entry), name)
        return file.takeIf { it.exists() }
    }

    fun posterUri(entry: DownloadEntry): String? =
        posterFile(entry)?.let { "file://${it.absolutePath}" }

    fun get(itemId: String, userId: String, serverUrl: String): DownloadEntry? =
        _entries.value.firstOrNull { it.itemId == itemId && it.matchesOwner(userId, serverUrl) }

    fun isDownloaded(itemId: String, userId: String, serverUrl: String): Boolean {
        val entry = get(itemId, userId, serverUrl) ?: return false
        return entry.status == DownloadStatus.Done && mediaFile(entry) != null
    }

    suspend fun upsert(entry: DownloadEntry) = mutex.withLock {
        require(entry.hasOwner()) { "DownloadEntry must have userId and serverUrl" }
        val next = _entries.value.filterNot {
            it.itemId == entry.itemId && it.matchesOwner(entry.userId, entry.serverUrl)
        } + entry.copy(serverUrl = normalizeDownloadServerUrl(entry.serverUrl))
        persist(next)
    }

    suspend fun update(
        itemId: String,
        userId: String,
        serverUrl: String,
        transform: (DownloadEntry) -> DownloadEntry,
    ) = mutex.withLock {
        val current = _entries.value
        val index = current.indexOfFirst {
            it.itemId == itemId && it.matchesOwner(userId, serverUrl)
        }
        if (index < 0) return@withLock
        val next = current.toMutableList()
        val updated = transform(next[index])
        next[index] = updated.copy(
            serverUrl = normalizeDownloadServerUrl(updated.serverUrl.ifBlank { serverUrl }),
            userId = updated.userId.ifBlank { userId },
        )
        persist(next)
    }

    suspend fun remove(itemId: String, userId: String, serverUrl: String) = mutex.withLock {
        val existing = _entries.value.firstOrNull {
            it.itemId == itemId && it.matchesOwner(userId, serverUrl)
        }
        val next = _entries.value.filterNot {
            it.itemId == itemId && it.matchesOwner(userId, serverUrl)
        }
        persist(next)
        if (existing != null) {
            itemDirectory(existing).deleteRecursively()
        } else {
            itemDirectory(serverUrl, userId, itemId).deleteRecursively()
        }
    }

    /**
     * Drop all downloads for a profile (index + on-disk tree).
     * Returns removed entries so callers can cancel WorkManager jobs.
     */
    suspend fun removeAllForUser(serverUrl: String, userId: String): List<DownloadEntry> =
        mutex.withLock {
            val removed = _entries.value.filter { it.matchesOwner(userId, serverUrl) }
            if (removed.isEmpty()) {
                userDirectory(serverUrl, userId).deleteRecursively()
                return@withLock emptyList()
            }
            val next = _entries.value.filterNot { it.matchesOwner(userId, serverUrl) }
            persist(next)
            userDirectory(serverUrl, userId).deleteRecursively()
            removed
        }

    private fun persist(entries: List<DownloadEntry>) {
        val sorted = entries.sortedByDescending { it.updatedAtMillis }
        writeIndex(sorted)
        _entries.value = sorted
    }

    private fun writeIndex(entries: List<DownloadEntry>) {
        indexFile.writeText(
            json.encodeToString(
                DownloadIndex.serializer(),
                DownloadIndex(schemaVersion = DownloadIndex.SCHEMA_VERSION, entries = entries),
            ),
        )
    }

    private fun loadAndMigrateUnlocked(): List<DownloadEntry> {
        if (!indexFile.exists()) return emptyList()
        val decoded = runCatching {
            json.decodeFromString(DownloadIndex.serializer(), indexFile.readText())
        }.getOrNull() ?: return emptyList()

        val owned = mutableListOf<DownloadEntry>()
        for (entry in decoded.entries) {
            if (!entry.hasOwner()) {
                // Privacy-first: drop legacy unscoped downloads and their flat dirs.
                File(rootDir, entry.itemId).deleteRecursively()
                continue
            }
            owned += entry.copy(serverUrl = normalizeDownloadServerUrl(entry.serverUrl))
        }

        val sorted = owned.sortedByDescending { it.updatedAtMillis }
        if (owned.size != decoded.entries.size || decoded.schemaVersion < DownloadIndex.SCHEMA_VERSION) {
            writeIndex(sorted)
        }
        return sorted
    }

    companion object {
        const val ROOT_DIR_NAME = "FinStreamDownloads"
        private const val INDEX_FILE_NAME = "index.json"
    }
}
