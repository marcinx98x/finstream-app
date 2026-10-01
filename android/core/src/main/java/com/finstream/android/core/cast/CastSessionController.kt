package com.finstream.android.core.cast

import android.app.Application
import android.util.Log
import com.finstream.shared.repository.RemotePlaybackRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CastSessionSnapshot(
    val sessionId: String,
    val deviceName: String,
    val itemId: String,
    val title: String = "FinStream",
    val paused: Boolean = false,
)

/**
 * Shared cast session state for in-app controls and the system MediaSession service.
 */
class CastSessionController(
    private val app: Application,
    private val remotePlaybackRepository: RemotePlaybackRepository,
) {
    private val _active = MutableStateFlow<CastSessionSnapshot?>(null)
    val active: StateFlow<CastSessionSnapshot?> = _active.asStateFlow()

    fun onCastStarted(
        sessionId: String,
        deviceName: String,
        itemId: String,
        title: String = "FinStream",
    ) {
        _active.value = CastSessionSnapshot(
            sessionId = sessionId,
            deviceName = deviceName,
            itemId = itemId,
            title = title,
            paused = false,
        )
        CastMediaSessionService.start(app)
    }

    suspend fun togglePause() {
        val snap = _active.value ?: return
        if (snap.paused) {
            unpause()
        } else {
            pause()
        }
    }

    suspend fun pause() {
        val snap = _active.value ?: return
        if (snap.paused) return
        try {
            remotePlaybackRepository.pause(snap.sessionId)
            _active.value = snap.copy(paused = true)
        } catch (e: Exception) {
            Log.e(TAG, "Remote pause failed session=${snap.sessionId}", e)
            throw e
        }
    }

    suspend fun unpause() {
        val snap = _active.value ?: return
        if (!snap.paused) return
        try {
            remotePlaybackRepository.unpause(snap.sessionId)
            _active.value = snap.copy(paused = false)
        } catch (e: Exception) {
            Log.e(TAG, "Remote unpause failed session=${snap.sessionId}", e)
            throw e
        }
    }

    suspend fun stop() {
        val snap = _active.value ?: return
        runCatching { remotePlaybackRepository.stop(snap.sessionId) }
            .onFailure { Log.e(TAG, "Remote stop failed session=${snap.sessionId}", it) }
        clearLocal()
    }

    fun clearLocal() {
        if (_active.value == null) return
        _active.value = null
        CastMediaSessionService.stop(app)
    }

    companion object {
        private const val TAG = "CastSession"
    }
}
