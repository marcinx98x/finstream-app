package com.finstream.android.core.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.finstream.shared.repository.PlaybackRepository
import com.finstream.shared.session.SessionManager
import kotlin.math.max

/**
 * streaming-style offline watch progress: persist locally, push to Jellyfin when online.
 */
class PlaybackProgressSync(
    private val context: Context,
    private val store: PendingPlaybackProgressStore,
    private val downloadStore: DownloadStore,
    private val playbackRepository: PlaybackRepository,
    private val sessionManager: SessionManager,
) {
    fun localResumeTicks(itemId: String): Long? {
        val session = sessionManager.currentSession() ?: return null
        val userId = session.user.id
        val serverUrl = session.serverUrl
        val pending = store.get(itemId, userId, serverUrl)?.positionTicks ?: 0L
        val cached = downloadStore.get(itemId, userId, serverUrl)?.lastPlaybackPositionTicks ?: 0L
        return max(pending, cached).takeIf { it > 0L }
    }

    suspend fun rememberProgress(itemId: String, positionTicks: Long) {
        if (itemId.isBlank()) return
        val session = sessionManager.currentSession() ?: return
        val ticks = positionTicks.coerceAtLeast(0L)
        store.upsert(itemId, session.user.id, session.serverUrl, ticks)
        cacheOnDownloadEntry(itemId, session.user.id, session.serverUrl, ticks)
        scheduleSync()
    }

    /** Keep Downloads resume position after a successful Jellyfin report (no sync queue). */
    suspend fun cacheLocalPosition(itemId: String, positionTicks: Long) {
        if (itemId.isBlank()) return
        val session = sessionManager.currentSession() ?: return
        cacheOnDownloadEntry(
            itemId,
            session.user.id,
            session.serverUrl,
            positionTicks.coerceAtLeast(0L),
        )
    }

    suspend fun clearProgress(itemId: String) {
        if (itemId.isBlank()) return
        val session = sessionManager.currentSession() ?: return
        store.remove(itemId, session.user.id, session.serverUrl)
    }

    fun scheduleSync() {
        val session = sessionManager.currentSession() ?: return
        if (store.allForOwner(session.user.id, session.serverUrl).isEmpty()) return
        val request = OneTimeWorkRequestBuilder<PlaybackProgressSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .addTag(PlaybackProgressSyncWorker.TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    suspend fun flushPendingToServer(): Boolean {
        val session = sessionManager.currentSession() ?: return true
        val pending = store.allForOwner(session.user.id, session.serverUrl)
        if (pending.isEmpty()) return true
        var allOk = true
        for (entry in pending) {
            val ok = runCatching {
                playbackRepository.reportStopped(
                    itemId = entry.itemId,
                    mediaSourceId = LOCAL_MEDIA_SOURCE_ID,
                    playSessionId = null,
                    positionTicks = entry.positionTicks,
                )
            }.isSuccess
            if (ok) {
                cacheOnDownloadEntry(
                    entry.itemId,
                    entry.userId,
                    entry.serverUrl,
                    entry.positionTicks,
                )
                store.remove(entry.itemId, entry.userId, entry.serverUrl)
            } else {
                allOk = false
            }
        }
        return allOk
    }

    private suspend fun cacheOnDownloadEntry(
        itemId: String,
        userId: String,
        serverUrl: String,
        positionTicks: Long,
    ) {
        if (downloadStore.get(itemId, userId, serverUrl) == null) return
        downloadStore.update(itemId, userId, serverUrl) {
            it.copy(
                lastPlaybackPositionTicks = positionTicks,
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    companion object {
        const val LOCAL_MEDIA_SOURCE_ID = "local"
        private const val UNIQUE_WORK_NAME = "finstream_playback_progress_sync"
    }
}
