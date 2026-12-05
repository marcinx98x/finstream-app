package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.android.core.network.AndroidConnectivityMonitor
import com.finstream.designsystem.components.PosterItem
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.PreviewClipSource
import com.finstream.shared.model.Top10RankLookup
import com.finstream.shared.model.buildContentMetadataParts
import com.finstream.shared.model.resolveCompactTileRibbon
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.presentation.BrowseController
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.TrailerRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

class BrowseViewModel(
    libraryRepository: LibraryRepository,
    private val trailerRepository: TrailerRepository,
    authRepository: AuthRepository,
    snapshotCache: BrowseSnapshotCache,
    connectivityMonitor: AndroidConnectivityMonitor,
) : ViewModel() {
    private val browseExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val controller = BrowseController(
        libraryRepository = libraryRepository,
        scope = viewModelScope + browseExceptionHandler,
        snapshotCache = snapshotCache,
        currentUserId = { authRepository.session.value?.user?.id },
    )

    val uiState = controller.uiState

    private val libraryRepository = libraryRepository
    private val previewClipCache =
        object : LinkedHashMap<String, PreviewClipSource?>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PreviewClipSource?>?): Boolean =
                size > PREVIEW_CLIP_CACHE_MAX
        }

    private var lastKnownSection: BrowseSection = BrowseSection.Home

    init {
        viewModelScope.launch {
            // Skip the initial emission; only react when connectivity flips back online.
            connectivityMonitor.onlineUpdates().drop(1).collect { online ->
                if (online) {
                    controller.clearBrowseCache()
                    controller.load(lastKnownSection)
                }
            }
        }
    }

    fun onReloadKey(reloadKey: Int) = controller.onReloadKey(reloadKey)

    fun clearBrowseCache() = controller.clearBrowseCache()

    fun load(section: BrowseSection) {
        lastKnownSection = section
        controller.load(section)
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            runCatching {
                libraryRepository.toggleFavorite(item.id, item.isFavorite, item)
            }
        }
    }

    fun posterUrl(item: MediaItem, width: Int = 300): String? =
        libraryRepository.posterUrl(item, width = width)

    fun backdropUrl(item: MediaItem, height: Int = 720): String? =
        libraryRepository.backdropUrl(item, height = height)

    fun logoUrl(item: MediaItem): String? = libraryRepository.logoUrl(item)

    fun continueWatchingImageUrl(item: MediaItem): String? =
        libraryRepository.continueWatchingImageUrl(item)

    fun progressFor(item: MediaItem): Float? = item.partialPlaybackProgress()

    fun toPosterItem(
        item: MediaItem,
        newEpisodeSeriesIds: Set<String> = emptySet(),
        enableNewEpisodeBadge: Boolean = true,
        top10Lookup: Top10RankLookup? = null,
    ): PosterItem = PosterItem(
        id = item.id,
        title = item.name,
        imageUrl = posterUrl(item),
        progress = progressFor(item),
        recentlyAdded = false,
        newEpisode = false,
        compactRibbon = resolveCompactTileRibbon(
            item = item,
            top10 = top10Lookup,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            labels = Strings.compactTileRibbonLabels(),
            showNewContentBadges = enableNewEpisodeBadge,
        ),
    )

    fun toContinueWatchingPosterItem(
        item: MediaItem,
        newEpisodeSeriesIds: Set<String> = emptySet(),
        enableNewEpisodeBadge: Boolean = true,
        top10Lookup: Top10RankLookup? = null,
    ): PosterItem = PosterItem(
        id = item.id,
        title = item.name,
        imageUrl = continueWatchingImageUrl(item),
        progress = progressFor(item),
        recentlyAdded = false,
        newEpisode = false,
        compactRibbon = resolveCompactTileRibbon(
            item = item,
            top10 = top10Lookup,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            labels = Strings.compactTileRibbonLabels(),
            showNewContentBadges = enableNewEpisodeBadge,
        ),
    )

    suspend fun resolveTrailer(itemId: String): PreviewClipSource? {
        previewClipCache[itemId]?.let { return it }
        val resolved = runCatching { trailerRepository.resolvePreviewClipByItemId(itemId) }.getOrNull()
        if (resolved != null) {
            previewClipCache[itemId] = resolved
        }
        // Do not cache null forever — transient failures should retry later.
        return resolved
    }

    private companion object {
        const val PREVIEW_CLIP_CACHE_MAX = 48
    }

    fun rowTitle(row: ContentRow): String = Strings.rowDisplayTitle(row)

    fun rowTitle(titleKey: String): String = Strings.rowTitle(titleKey)

    fun continueWatchingPrimaryLine(item: MediaItem): String {
        if (item.type == JellyfinItemType.Episode) {
            val season = item.parentIndexNumber
            val episode = item.indexNumber
            val episodeCode = buildString {
                if (season != null) append("S$season")
                if (episode != null) {
                    if (isNotEmpty()) append(' ')
                    append("E$episode")
                }
            }.trim()
            val seriesName = item.seriesName?.takeIf { it.isNotBlank() }
            return when {
                seriesName != null && episodeCode.isNotEmpty() -> "$seriesName • $episodeCode"
                seriesName != null -> seriesName
                episodeCode.isNotEmpty() -> "$episodeCode • ${item.name}"
                else -> item.name
            }
        }
        return item.name
    }

    fun continueWatchingTimeLeft(item: MediaItem): String? {
        val runtime = item.runTimeTicks ?: return null
        val remaining = runtime - item.resumePlaybackTicks()
        if (remaining <= 0) return null
        val minutes = (remaining / 600_000_000L).toInt().coerceAtLeast(1)
        return S(Strings.StringKey.TIME_LEFT).format(minutes)
    }

    fun browseTileMetadataParts(item: MediaItem): List<String> {
        val seriesGenres = when (item.type) {
            JellyfinItemType.Episode -> resolveSeriesGenres(item.seriesId)
            else -> null
        }
        return buildContentMetadataParts(
            item = item,
            seriesGenres = seriesGenres,
        )
    }

    private fun resolveSeriesGenres(seriesId: String?): List<String>? {
        if (seriesId.isNullOrBlank()) return null
        val series = uiState.value.data?.rows
            ?.asSequence()
            ?.flatMap { it.items }
            ?.firstOrNull { it.id == seriesId && it.type == JellyfinItemType.Series }
        return series?.genres?.takeIf { it.isNotEmpty() }
    }

    fun metadataParts(item: MediaItem): List<String> = browseTileMetadataParts(item)
}
