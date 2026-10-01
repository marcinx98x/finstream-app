package com.finstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.finstream.shared.model.TileFocusBadge
import com.finstream.shared.model.Top10RankLookup

val LocalTop10RankLookup = staticCompositionLocalOf<Top10RankLookup?> { null }

data class FocusedBrowseHero(
    val itemId: String,
    val title: String,
    val overview: String?,
    val backdropUrl: String?,
    val logoUrl: String?,
    val metadataParts: List<String>,
    val playbackPositionTicks: Long,
)

data class BrowseTileTrailerOverlay(
    val ownerId: String,
    val trailerItemId: String,
    val title: String,
    val logoUrl: String?,
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val focusBadges: List<TileFocusBadge> = emptyList(),
    val progress: Float? = null,
    val compactRibbon: com.finstream.shared.model.CompactTileRibbon? = null,
    val continueWatchingStyle: Boolean = false,
    val startPositionTicks: Long = 0L,
    val maxDurationMs: Long? = null,
    val reportPlayback: Boolean = true,
)

class TrailerPreviewController {
    private val _focusedHero = mutableStateOf<FocusedBrowseHero?>(null)
    val focusedHero: State<FocusedBrowseHero?> = _focusedHero

    private val _backdropUrl = mutableStateOf<String?>(null)
    val backdropUrl: State<String?> = _backdropUrl

    private val _tileTrailerOverlay = mutableStateOf<BrowseTileTrailerOverlay?>(null)
    val tileTrailerOverlay: State<BrowseTileTrailerOverlay?> = _tileTrailerOverlay

    private val _tileTrailerIsPlaying = mutableStateOf(false)
    val tileTrailerIsPlaying: State<Boolean> = _tileTrailerIsPlaying

    private val _heroTrailerIsPlaying = mutableStateOf(false)
    val heroTrailerIsPlaying: State<Boolean> = _heroTrailerIsPlaying

    private var tileTrailerOwnerId: String? = null
    private var tileTrailerPlayingCallback: ((Boolean) -> Unit)? = null
    private var tileTrailerEndedCallback: (() -> Unit)? = null

    fun setFocusedBrowseItem(hero: FocusedBrowseHero) {
        _focusedHero.value = hero
        // Skip identical backdrop — avoids full-screen blur/Crossfade on every focus hop.
        if (_backdropUrl.value == hero.backdropUrl) return
        _backdropUrl.value = hero.backdropUrl
    }

    fun clearBrowseBackground() {
        _focusedHero.value = null
        _backdropUrl.value = null
        clearTileTrailerOverlay()
    }

    fun setTileTrailerOverlay(ownerId: String, overlay: BrowseTileTrailerOverlay) {
        tileTrailerOwnerId = ownerId
        _tileTrailerOverlay.value = overlay
    }

    /**
     * Clears the tile trailer overlay.
     * When [ownerId] is set, only clears if this owner still holds callbacks **or**
     * the visible overlay still belongs to that owner (covers lead-slot item swap race
     * where SideEffect steals [tileTrailerOwnerId] before DisposableEffect dispose).
     */
    fun clearTileTrailerOverlay(ownerId: String? = null) {
        if (ownerId != null) {
            val callbackOwner = tileTrailerOwnerId
            val overlayOwner = _tileTrailerOverlay.value?.ownerId
            if (callbackOwner != null && callbackOwner != ownerId && overlayOwner != ownerId) {
                return
            }
        }
        val playingCb = tileTrailerPlayingCallback
        tileTrailerPlayingCallback = null
        tileTrailerEndedCallback = null
        tileTrailerOwnerId = null
        _tileTrailerOverlay.value = null
        _tileTrailerIsPlaying.value = false
        playingCb?.invoke(false)
    }

    fun resetTileTrailerPlayback() {
        clearTileTrailerOverlay()
    }

    fun setTileTrailerPlayingCallback(ownerId: String, callback: ((Boolean) -> Unit)?) {
        if (callback == null) {
            if (tileTrailerOwnerId == ownerId) {
                tileTrailerPlayingCallback = null
            }
            return
        }
        tileTrailerOwnerId = ownerId
        tileTrailerPlayingCallback = callback
    }

    fun setTileTrailerEndedCallback(ownerId: String, callback: (() -> Unit)?) {
        if (callback == null) {
            if (tileTrailerOwnerId == ownerId) {
                tileTrailerEndedCallback = null
            }
            return
        }
        tileTrailerOwnerId = ownerId
        tileTrailerEndedCallback = callback
    }

    fun notifyTileTrailerPlayingChanged(playing: Boolean) {
        _tileTrailerIsPlaying.value = playing
        tileTrailerPlayingCallback?.invoke(playing)
    }

    fun setHeroTrailerPlaying(playing: Boolean) {
        _heroTrailerIsPlaying.value = playing
    }

    fun notifyTileTrailerEnded(forOwnerId: String? = null) {
        if (forOwnerId != null && tileTrailerOwnerId != null && tileTrailerOwnerId != forOwnerId) {
            return
        }
        val endedCb = tileTrailerEndedCallback
        endedCb?.invoke()
        clearTileTrailerOverlay(forOwnerId)
    }

    fun release() {
        clearBrowseBackground()
        _heroTrailerIsPlaying.value = false
        tileTrailerPlayingCallback = null
        tileTrailerEndedCallback = null
        tileTrailerOwnerId = null
    }
}

val LocalTrailerPreviewController = staticCompositionLocalOf<TrailerPreviewController?> { null }

@Composable
fun TrailerPreviewProvider(
    content: @Composable () -> Unit,
) {
    val controller = remember { TrailerPreviewController() }
    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalTrailerPreviewController provides controller,
    ) {
        content()
    }
}
