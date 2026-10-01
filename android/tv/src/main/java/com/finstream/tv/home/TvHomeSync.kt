package com.finstream.tv.home

import android.util.Log
import com.finstream.android.core.homescreen.TvHomeScreenBridge
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TvHomeSync(
    private val authRepository: AuthRepository,
    private val libraryRepository: LibraryRepository,
    private val publisher: TvHomePublisher,
) : TvHomeScreenBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var debounceJob: Job? = null

    private val _browsableApprovalRequests = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val browsableApprovalRequests: SharedFlow<Long> = _browsableApprovalRequests.asSharedFlow()

    fun start() {
        scope.launch {
            authRepository.session
                .map { it?.user?.id to it?.serverUrl }
                .distinctUntilChanged()
                .collect { (userId, _) ->
                    // Soft logout (Splash profile picker) clears in-memory session but must NOT
                    // wipe system Watch Next / Preview Channel. Only republish when signed in.
                    if (userId != null) {
                        syncNow()
                    }
                }
        }
    }

    /** Creates empty default Preview Channel after install (INITIALIZE_PROGRAMS). */
    fun ensureDefaultChannel() {
        scope.launch {
            val channelId = publisher.ensureDefaultChannelExists() ?: return@launch
            if (!publisher.isChannelBrowsable(channelId)) {
                _browsableApprovalRequests.tryEmit(channelId)
            }
        }
    }

    override fun requestSync() {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(SYNC_DEBOUNCE_MS)
            syncNow()
        }
    }

    override fun requestClear() {
        debounceJob?.cancel()
        scope.launch {
            publisher.clearAll()
        }
    }

    private suspend fun syncNow() {
        mutex.withLock {
            // Always refresh Resume/NextUp — Watch Next must not republish a 60s-stale snapshot
            // after the player stops.
            libraryRepository.invalidateHomeSharedSnapshot()
            val data = runCatching { libraryRepository.loadTvHomePublishData() }.getOrNull()
            // No session / transient null: leave existing home rows intact.
            if (data == null) return@withLock
            val result = publisher.publish(data) ?: return@withLock
            if (!result.isBrowsable) {
                Log.i(TAG, "Preview Channel ${result.channelId} not browsable — requesting approval")
                _browsableApprovalRequests.tryEmit(result.channelId)
            }
        }
    }

    companion object {
        private const val TAG = "TvHomeSync"
        private const val SYNC_DEBOUNCE_MS = 1_500L
    }
}
