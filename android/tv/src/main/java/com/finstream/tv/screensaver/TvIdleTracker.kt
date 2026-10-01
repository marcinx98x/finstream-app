package com.finstream.tv.screensaver

import android.os.SystemClock
import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.ScreensaverSlide
import com.finstream.shared.session.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Tracks remote input for the in-app screensaver. Keys are reported from the Activity so dialogs
 * and every screen count, not only whatever Compose node currently holds focus.
 */
class TvIdleTracker(
    private val libraryRepository: LibraryRepository,
    private val browseSnapshotCache: BrowseSnapshotCache,
    private val sessionManager: SessionManager,
) {
    private val _lastInputAt = MutableStateFlow(SystemClock.elapsedRealtime())
    val lastInputAt: StateFlow<Long> = _lastInputAt.asStateFlow()

    private val _screensaverVisible = MutableStateFlow(false)
    val screensaverVisible: StateFlow<Boolean> = _screensaverVisible.asStateFlow()

    private val slidesMutex = Mutex()
    private var cachedSlides: List<ScreensaverSlide> = emptyList()
    private var cachedForUserId: String? = null
    private var cachedAt: Long = 0L

    fun onUserInput() {
        _lastInputAt.value = SystemClock.elapsedRealtime()
    }

    fun show() {
        _screensaverVisible.value = true
    }

    fun hide() {
        if (_screensaverVisible.value) {
            _screensaverVisible.value = false
            onUserInput()
        }
    }

    suspend fun slides(): List<ScreensaverSlide> = slidesMutex.withLock {
        val userId = sessionManager.currentSession()?.user?.id ?: return@withLock emptyList()
        val now = SystemClock.elapsedRealtime()
        if (cachedSlides.isNotEmpty() && cachedForUserId == userId && now - cachedAt < SLIDES_TTL_MS) {
            return@withLock cachedSlides.shuffled()
        }
        val fallback = runCatching {
            browseSnapshotCache.getMany(userId, BrowseSection.entries).values.flatMap { snapshot ->
                snapshot.data.heroCarouselItems + snapshot.data.rows.flatMap { it.items }
            }
        }.getOrDefault(emptyList())
        val loaded = libraryRepository.loadScreensaverSlides(fallbackItems = fallback)
        if (loaded.isNotEmpty()) {
            cachedSlides = loaded
            cachedForUserId = userId
            cachedAt = now
        }
        loaded
    }

    private companion object {
        const val SLIDES_TTL_MS = 30 * 60 * 1000L
    }
}
