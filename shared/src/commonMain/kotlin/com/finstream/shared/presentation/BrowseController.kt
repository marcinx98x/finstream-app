package com.finstream.shared.presentation

import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.cache.BrowseSnapshotPersistence
import com.finstream.shared.cache.CachedBrowseSnapshot
import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.presentation.FavoriteChange
import com.finstream.shared.presentation.patchHomeScreenDataForFavoriteChange
import com.finstream.shared.presentation.patchHomeScreenDataForPlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal fun browseUiStateAfterPartial(partial: HomeScreenData): HomeUiState =
    HomeUiState(
        isLoading = false,
        data = partial,
        isRefreshing = true,
    )

private fun HomeScreenData.isShellOnlyPartial(): Boolean =
    heroCarouselItems.isEmpty() && rows.all { it.items.isEmpty() }

private fun HomeScreenData.hasBrowsableContent(): Boolean =
    heroCarouselItems.isNotEmpty() || rows.any { it.items.isNotEmpty() }

private data class CachedSection(
    val data: HomeScreenData,
    val loadedAtMillis: Long,
    val fetchedFromNetwork: Boolean = false,
)

class BrowseController(
    private val libraryRepository: LibraryRepository,
    private val scope: CoroutineScope,
    private val snapshotCache: BrowseSnapshotCache? = null,
    private val currentUserId: () -> String? = { null },
    private val currentTimeMillis: () -> Long = { currentTimeMillisDefault() },
    internal val sectionDataLoader: BrowseSectionDataLoader? = null,
) {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val sectionCache = mutableMapOf<BrowseSection, CachedSection>()
    private val refreshingSections = mutableSetOf<BrowseSection>()
    private var activeSection: BrowseSection? = null
    private var lastReloadKey = 0
    private var networkPrefetchStarted = false
    private val networkPrefetchSemaphore = Semaphore(permits = 2)

    // Licznik generacji: kazde czyszczenie cache go inkrementuje, dzieki czemu wyniki
    // pobran rozpoczetych PRZED zmiana konfiguracji sa porzucane i nie nadpisuja
    // cache, UI ani snapshotu na dysku (stara kategoria nie wraca po zapisie "brak").
    private var generation = 0

    init {
        scope.launch {
            libraryRepository.favoriteChanges.collect { change ->
                applyFavoriteChange(change)
            }
        }
        scope.launch {
            libraryRepository.playbackProgressRefresh.collect { playedItemId ->
                val snapshot = runCatching {
                    libraryRepository.loadPlaybackProgressSnapshot(playedItemId)
                }.getOrNull() ?: return@collect
                applyPlaybackProgress(snapshot)
            }
        }
    }

    fun onReloadKey(reloadKey: Int) {
        if (reloadKey != lastReloadKey) {
            lastReloadKey = reloadKey
            // Memory only — keep disk snapshots so cold start can paint instantly after profile pick.
            generation++
            sectionCache.clear()
            refreshingSections.clear()
            networkPrefetchStarted = false
        }
    }

    fun clearBrowseCache() {
        generation++
        sectionCache.clear()
        refreshingSections.clear()
        networkPrefetchStarted = false
        scope.launch {
            runCatching { snapshotCache?.clear(currentUserId()) }
        }
    }

    fun load(section: BrowseSection) {
        activeSection = section

        // Disk-hydrate sibling tabs immediately; network prefetch waits for full Home load.
        if (section == BrowseSection.Home) {
            hydrateSiblingSnapshotsFromDisk()
        }

        val cached = sectionCache[section]
        if (cached != null) {
            _uiState.value = HomeUiState(isLoading = false, data = cached.data)
            if (!cached.fetchedFromNetwork) {
                refreshOnce(section)
            }
            if (section == BrowseSection.Home) {
                // Warm Home already painted — safe to prefetch siblings.
                startNetworkPrefetchAfterHomeTier1()
            }
            return
        }

        scope.launch {
            val gen = generation
            try {
                val diskSnapshot = if (section == BrowseSection.Home) {
                    // One DataStore read for Home + siblings; siblings filled in hydrate too.
                    val batch = loadDiskSnapshots(listOf(BrowseSection.Home) + PREFETCH_SECTIONS)
                    if (gen != generation) return@launch
                    for ((sec, snap) in batch) {
                        if (!sectionCache.containsKey(sec)) {
                            sectionCache[sec] = CachedSection(snap.data, snap.savedAtMillis)
                        }
                    }
                    batch[BrowseSection.Home]
                } else {
                    loadDiskSnapshot(section)
                }
                if (gen != generation) return@launch
                if (diskSnapshot != null) {
                    sectionCache[section] = CachedSection(diskSnapshot.data, diskSnapshot.savedAtMillis)
                    _uiState.value = HomeUiState(
                        isLoading = false,
                        data = diskSnapshot.data,
                    )
                } else {
                    _uiState.value = HomeUiState(isLoading = true)
                }
                fetchSection(section)
            } catch (error: Exception) {
                applyFetchFailure(section, updateUi = true, error)
            }
        }
    }

    private fun hydrateSiblingSnapshotsFromDisk() {
        scope.launch {
            val gen = generation
            val missing = PREFETCH_SECTIONS.filter { !sectionCache.containsKey(it) }
            if (missing.isEmpty()) return@launch
            val batch = loadDiskSnapshots(missing)
            if (gen != generation) return@launch
            for ((sec, snap) in batch) {
                if (!sectionCache.containsKey(sec)) {
                    sectionCache[sec] = CachedSection(snap.data, snap.savedAtMillis)
                }
            }
        }
    }

    private fun startNetworkPrefetchAfterHomeTier1() {
        if (networkPrefetchStarted) return
        networkPrefetchStarted = true
        for (section in PREFETCH_SECTIONS) {
            if (sectionCache[section]?.fetchedFromNetwork == true) continue
            if (section in refreshingSections) continue
            refreshingSections.add(section)
            scope.launch {
                networkPrefetchSemaphore.withPermit {
                    try {
                        fetchSection(section)
                    } catch (_: Exception) {
                    } finally {
                        refreshingSections.remove(section)
                    }
                }
            }
        }
    }

    private suspend fun loadDiskSnapshot(section: BrowseSection): CachedBrowseSnapshot? =
        loadDiskSnapshots(listOf(section))[section]

    private suspend fun loadDiskSnapshots(
        sections: Collection<BrowseSection>,
    ): Map<BrowseSection, CachedBrowseSnapshot> {
        val cache = snapshotCache ?: return emptyMap()
        val userId = currentUserId() ?: return emptyMap()
        if (sections.isEmpty()) return emptyMap()
        return cache.getMany(userId, sections).filterValues { !isDiskStale(it) }
    }

    private fun isDiskStale(snapshot: CachedBrowseSnapshot): Boolean =
        currentTimeMillis() - snapshot.savedAtMillis > DISK_CACHE_TTL_MS

    private fun refreshOnce(section: BrowseSection) {
        if (sectionCache[section]?.fetchedFromNetwork == true) return
        if (section in refreshingSections) return
        refreshingSections.add(section)
        scope.launch {
            try {
                fetchSection(section)
            } catch (error: Exception) {
                applyFetchFailure(section, activeSection == section, error)
            } finally {
                refreshingSections.remove(section)
            }
        }
    }

    private suspend fun fetchSection(section: BrowseSection) {
        val gen = generation
        val loadedAt = currentTimeMillis()
        runCatching {
            loadSectionData(section) { partial ->
                if (gen != generation) return@loadSectionData
                val existingUi = _uiState.value.data
                val skipShellOverWarm =
                    partial.isShellOnlyPartial() &&
                        existingUi != null &&
                        existingUi.hasBrowsableContent()
                if (!skipShellOverWarm) {
                    sectionCache[section] = CachedSection(partial, loadedAt, fetchedFromNetwork = true)
                }
                // Prefetch siblings only after Home finishes (see onSuccess) — avoids tripling Polish/Genre load.
                if (activeSection == section && !skipShellOverWarm) {
                    // Shells + per-row fills paint immediately (stable LazyColumn keys by row.id).
                    _uiState.value = browseUiStateAfterPartial(partial)
                }
            }
        }.onSuccess { data ->
            if (gen != generation) return@onSuccess
            sectionCache[section] = CachedSection(data, loadedAt, fetchedFromNetwork = true)
            persistDiskSnapshot(section, data, loadedAt)
            if (activeSection == section) {
                _uiState.value = HomeUiState(isLoading = false, data = data, isRefreshing = false)
            }
            if (section == BrowseSection.Home) {
                startNetworkPrefetchAfterHomeTier1()
            }
        }.onFailure { error ->
            if (gen != generation) return@onFailure
            applyFetchFailure(section, activeSection == section, error)
            if (section == BrowseSection.Home) {
                // Still warm siblings even if Home fails after disk hydrate.
                startNetworkPrefetchAfterHomeTier1()
            }
        }
    }

    private suspend fun persistDiskSnapshot(
        section: BrowseSection,
        data: HomeScreenData,
        savedAtMillis: Long,
    ) {
        val cache = snapshotCache ?: return
        val userId = currentUserId() ?: return
        BrowseSnapshotPersistence.persistSafely(cache, userId, section, data, savedAtMillis)
    }

    private fun applyFetchFailure(section: BrowseSection, updateUi: Boolean, error: Throwable) {
        if (!updateUi || activeSection != section) return
        val cached = sectionCache[section]
        _uiState.value = if (cached != null) {
            HomeUiState(
                isLoading = false,
                data = cached.data,
                error = error.message,
                isRefreshing = false,
            )
        } else {
            HomeUiState(
                isLoading = false,
                error = error.message,
                isRefreshing = false,
            )
        }
    }

    private suspend fun loadSectionData(
        section: BrowseSection,
        onPartial: suspend (HomeScreenData) -> Unit,
    ): HomeScreenData {
        sectionDataLoader?.let { loader -> return loader(section, onPartial) }
        return when (section) {
            BrowseSection.Home -> libraryRepository.loadHomeScreen(onPartial)
            BrowseSection.Movies -> libraryRepository.loadMoviesBrowse(onPartial)
            BrowseSection.Series -> libraryRepository.loadSeriesBrowse(onPartial)
            BrowseSection.MyList -> libraryRepository.loadMyListScreen(onPartial)
            BrowseSection.NewAndHot -> libraryRepository.loadNewAndHotScreen(onPartial)
        }
    }

    private fun applyPlaybackProgress(snapshot: PlaybackProgressSnapshot) {
        for (section in sectionCache.keys.toList()) {
            val cached = sectionCache[section] ?: continue
            val continueWatching = when (section) {
                BrowseSection.Home -> snapshot.homeContinueWatching
                BrowseSection.Movies -> snapshot.moviesContinueWatching
                BrowseSection.Series -> snapshot.seriesContinueWatching
                else -> null
            }
            val patched = patchHomeScreenDataForPlayback(
                cached.data,
                continueWatching,
                snapshot.progressById,
            )
            if (patched == cached.data) continue
            sectionCache[section] = cached.copy(data = patched)
            if (activeSection == section) {
                _uiState.value = _uiState.value.copy(data = patched, isLoading = false, isRefreshing = false)
            }
        }
    }

    private fun applyFavoriteChange(change: FavoriteChange) {
        listOf(BrowseSection.Home, BrowseSection.MyList).forEach { section ->
            val cached = sectionCache[section] ?: return@forEach
            val patched = patchHomeScreenDataForFavoriteChange(cached.data, change)
            if (patched == cached.data) return@forEach
            sectionCache[section] = cached.copy(data = patched)
            if (activeSection == section) {
                _uiState.value = _uiState.value.copy(data = patched)
            }
        }
    }

    private companion object {
        const val DISK_CACHE_TTL_MS = 24 * 60 * 60 * 1000L

        val PREFETCH_SECTIONS = listOf(
            BrowseSection.Movies,
            BrowseSection.Series,
            BrowseSection.MyList,
            BrowseSection.NewAndHot,
        )

        fun currentTimeMillisDefault(): Long {
            return kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        }
    }
}
