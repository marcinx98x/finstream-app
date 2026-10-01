package com.finstream.android.core.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.PlaybackRepository
import com.finstream.shared.session.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class DownloadRepository(
    private val context: Context,
    private val store: DownloadStore,
    private val pendingProgressStore: PendingPlaybackProgressStore,
    private val libraryRepository: LibraryRepository,
    private val playbackRepository: PlaybackRepository,
    private val apiClient: JellyfinApiClient,
    private val sessionManager: SessionManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** All on-disk entries (unfiltered). Prefer [entries] for UI. */
    val allEntries: StateFlow<List<DownloadEntry>> = store.entries

    /** Downloads owned by the active session only. */
    val entries: StateFlow<List<DownloadEntry>> = combine(
        store.entries,
        sessionManager.session,
    ) { list, session ->
        val userId = session?.user?.id ?: return@combine emptyList()
        val serverUrl = session.serverUrl
        list.filter { it.matchesOwner(userId, serverUrl) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val canDownload: StateFlow<Boolean> = sessionManager.session
        .map { session ->
            session != null && session.user.policy?.enableContentDownloading != false
        }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Show Downloads affordances when policy allows or user already has own files. */
    val showDownloadsEntry: StateFlow<Boolean> = combine(canDownload, entries) { allowed, owned ->
        allowed || owned.isNotEmpty()
    }.stateIn(scope, SharingStarted.Eagerly, false)

    fun canDownloadNow(): Boolean {
        val session = sessionManager.currentSession() ?: return false
        return session.user.policy?.enableContentDownloading != false
    }

    fun assertWorkerMayRun(entry: DownloadEntry): Boolean {
        val session = sessionManager.currentSession() ?: return false
        if (!entry.matchesOwner(session.user.id, session.serverUrl)) return false
        return canDownloadNow()
    }

    fun get(itemId: String): DownloadEntry? {
        val session = sessionManager.currentSession() ?: return null
        return store.get(itemId, session.user.id, session.serverUrl)
    }

    fun isDownloaded(itemId: String): Boolean {
        val session = sessionManager.currentSession() ?: return false
        return store.isDownloaded(itemId, session.user.id, session.serverUrl)
    }

    fun localPlaybackUri(itemId: String): String? {
        val entry = get(itemId) ?: return null
        if (entry.status != DownloadStatus.Done) return null
        return store.mediaUri(entry)
    }

    fun posterUri(entry: DownloadEntry): String? = store.posterUri(entry)

    suspend fun enqueueItem(itemId: String) {
        if (!canDownloadNow()) return
        val session = sessionManager.currentSession() ?: return
        val userId = session.user.id
        val serverUrl = normalizeDownloadServerUrl(session.serverUrl)
        val existing = store.get(itemId, userId, serverUrl)
        if (existing?.status == DownloadStatus.Done && store.mediaFile(existing) != null) return
        if (existing?.status == DownloadStatus.Queued || existing?.status == DownloadStatus.Downloading) return

        val item = libraryRepository.getItem(itemId)
        val now = System.currentTimeMillis()
        val entry = DownloadEntry(
            itemId = item.id,
            title = displayTitle(item),
            type = item.type.apiValue,
            userId = userId,
            serverUrl = serverUrl,
            seriesId = item.seriesId,
            seriesName = item.seriesName,
            seasonId = null,
            seasonName = item.seasonName,
            episodeIndex = item.indexNumber,
            status = DownloadStatus.Queued,
            updatedAtMillis = now,
        )
        store.upsert(entry)
        scheduleWorker(entry)
    }

    suspend fun enqueueSeason(seriesId: String, seasonId: String) {
        if (!canDownloadNow()) return
        val episodes = libraryRepository.getEpisodes(seriesId, seasonId)
        episodes.forEach { episode ->
            enqueueItem(episode.id)
        }
    }

    suspend fun remove(itemId: String) {
        val session = sessionManager.currentSession() ?: return
        val userId = session.user.id
        val serverUrl = session.serverUrl
        WorkManager.getInstance(context).cancelUniqueWork(workName(userId, serverUrl, itemId))
        store.remove(itemId, userId, serverUrl)
    }

    /** Wipe offline downloads + pending progress for a removed profile. */
    suspend fun removeAllForUser(serverUrl: String, userId: String) {
        if (userId.isBlank() || serverUrl.isBlank()) return
        val removed = store.removeAllForUser(serverUrl, userId)
        val wm = WorkManager.getInstance(context)
        removed.forEach { entry ->
            wm.cancelUniqueWork(workName(entry.userId, entry.serverUrl, entry.itemId))
        }
        pendingProgressStore.removeAllForUser(serverUrl, userId)
    }

    suspend fun removeIfDownloaded(itemId: String) {
        if (isDownloaded(itemId)) remove(itemId)
    }

    suspend fun toggleDownload(itemId: String) {
        if (isDownloaded(itemId)) {
            remove(itemId)
        } else {
            enqueueItem(itemId)
        }
    }

    suspend fun resolveDownloadUrl(itemId: String): ResolvedDownload {
        val session = playbackRepository.getPlaybackSession(
            itemId = itemId,
            startPositionTicks = 0,
            subtitlesDisabled = true,
        )
        val stream = session.stream
        if (stream.isTranscoded || !stream.url.contains("Static=true", ignoreCase = true)) {
            val serverSession = sessionManager.currentSession()
                ?: error("Not authenticated")
            val mediaSource = session.mediaSource
            val staticUrl = apiClient.buildStreamUrl(
                session = serverSession,
                itemId = itemId,
                mediaSourceId = mediaSource.id,
                container = mediaSource.container,
                playSessionId = stream.playSessionId,
                startPositionTicks = 0,
            )
            val ext = extensionFor(mediaSource.container)
            return ResolvedDownload(url = staticUrl, fileExtension = ext)
        }
        val ext = extensionFor(session.mediaSource.container)
        return ResolvedDownload(url = stream.url, fileExtension = ext)
    }

    suspend fun downloadPosterIfPossible(entry: DownloadEntry) = withContext(Dispatchers.IO) {
        val session = sessionManager.currentSession() ?: return@withContext
        if (!entry.matchesOwner(session.user.id, session.serverUrl)) return@withContext
        runCatching { libraryRepository.getItem(entry.itemId) }.getOrNull() ?: return@withContext
        val url = apiClient.imageUrl(session, entry.itemId, "Primary", maxWidth = 400)
        val dest = File(store.itemDirectory(entry), POSTER_FILE_NAME)
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            connection.inputStream.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            store.update(entry.itemId, entry.userId, entry.serverUrl) {
                it.copy(posterFileName = POSTER_FILE_NAME, title = entry.title)
            }
        }
    }

    private fun scheduleWorker(entry: DownloadEntry) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(
                workDataOf(
                    DownloadWorker.KEY_ITEM_ID to entry.itemId,
                    DownloadWorker.KEY_USER_ID to entry.userId,
                    DownloadWorker.KEY_SERVER_URL to entry.serverUrl,
                ),
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .addTag(DownloadWorker.TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(entry.userId, entry.serverUrl, entry.itemId),
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    private fun displayTitle(item: MediaItem): String = when (item.type) {
        JellyfinItemType.Episode -> {
            val ep = item.indexNumber?.let { "E$it" }.orEmpty()
            val series = item.seriesName.orEmpty()
            listOf(series, ep, item.name).filter { it.isNotBlank() }.joinToString(" · ")
        }
        else -> item.name
    }

    private fun extensionFor(container: String?): String {
        val fromContainer = container?.substringBefore(',')?.trim()?.lowercase()
        if (!fromContainer.isNullOrBlank() && fromContainer.length <= 5) {
            return fromContainer
        }
        return "mkv"
    }

    private fun workName(userId: String, serverUrl: String, itemId: String): String {
        val serverKey = downloadServerDirName(serverUrl)
        return "finstream_download_${serverKey}_${userId}_$itemId"
    }

    data class ResolvedDownload(
        val url: String,
        val fileExtension: String,
    )

    companion object {
        const val POSTER_FILE_NAME = "poster.jpg"
    }
}
