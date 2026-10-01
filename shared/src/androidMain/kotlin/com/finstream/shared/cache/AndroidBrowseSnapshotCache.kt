package com.finstream.shared.cache

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.presentation.BrowseSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private val Context.browseSnapshotDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "finstream_browse_snapshots",
)

class AndroidBrowseSnapshotCache(
    private val context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : BrowseSnapshotCache {
    override suspend fun get(userId: String, section: BrowseSection): CachedBrowseSnapshot? =
        getMany(userId, listOf(section))[section]

    override suspend fun getMany(
        userId: String,
        sections: Collection<BrowseSection>,
    ): Map<BrowseSection, CachedBrowseSnapshot> {
        if (sections.isEmpty()) return emptyMap()
        return withContext(Dispatchers.IO) {
            val prefs = context.browseSnapshotDataStore.data.first()
            sections.mapNotNull { section ->
                val raw = prefs[snapshotKey(userId, section)] ?: return@mapNotNull null
                val snapshot = runCatching {
                    json.decodeFromString<CachedBrowseSnapshot>(raw)
                }.getOrNull() ?: return@mapNotNull null
                section to snapshot
            }.toMap()
        }
    }

    override suspend fun put(
        userId: String,
        section: BrowseSection,
        data: HomeScreenData,
        savedAtMillis: Long,
    ) {
        val encoded = withContext(Dispatchers.Default) {
            BrowseSnapshotPersistence.encodeForDisk(json, data, savedAtMillis)
        } ?: return
        withContext(Dispatchers.IO) {
            runCatching {
                context.browseSnapshotDataStore.edit { prefs ->
                    prefs[snapshotKey(userId, section)] = encoded
                }
            }.getOrElse { throw it }
        }
    }

    override suspend fun clear(userId: String?) {
        withContext(Dispatchers.IO) {
            context.browseSnapshotDataStore.edit { prefs ->
                if (userId == null) {
                    prefs.clear()
                    return@edit
                }
                val keys = prefs.asMap().keys.filter { it.name.startsWith("$userId:") }
                keys.forEach { prefs.remove(it) }
            }
        }
    }

    private fun snapshotKey(userId: String, section: BrowseSection): Preferences.Key<String> =
        stringPreferencesKey("$userId:${section.name}")
}
