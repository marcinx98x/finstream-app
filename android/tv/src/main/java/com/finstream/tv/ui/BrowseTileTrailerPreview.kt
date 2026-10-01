package com.finstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.model.PreviewClipSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val TILE_TRAILER_PLAYBACK_START_TIMEOUT_MS = 8_000L
private const val TILE_TRAILER_SOFT_FAIL_RETRIES = 0

@Stable
class TileTrailerPreviewState internal constructor() {
    var previewClip by mutableStateOf<PreviewClipSource?>(null)
        internal set

    val trailerItemId: String?
        get() = previewClip?.playbackItemId

    // itemId, dla którego rozwiązano bieżący previewClip.
    internal var trailerItemIdForItemId: String? = null

    var isPlaying by mutableStateOf(false)
        internal set

    internal var hasStartedPlayback by mutableStateOf(false)

    var hasCompletedTrailer by mutableStateOf(false)
        internal set

    var trailerResolveFinished by mutableStateOf(false)
        internal set

    /** Bumps resolve LaunchedEffect after a false end (cancel/error before play). */
    internal var retryNonce by mutableIntStateOf(0)

    internal var softFailCount = 0

    /** Last itemId this state was prepared for (survives resetPlayback). */
    internal var boundItemId: String? = null

    val showPlayer: Boolean
        get() = previewClip != null

    internal fun onPlayingChanged(playing: Boolean) {
        isPlaying = playing
        if (playing) {
            hasStartedPlayback = true
        }
    }

    internal fun onTrailerEnded(
        completedItemIds: MutableSet<String>? = null,
        itemId: String? = null,
    ) {
        val played = hasStartedPlayback
        val browseItemId = itemId ?: trailerItemIdForItemId
        resetPlayback()
        if (played) {
            softFailCount = 0
            markCompleted(completedItemIds, browseItemId)
            return
        }
        if (softFailCount < TILE_TRAILER_SOFT_FAIL_RETRIES) {
            softFailCount++
            retryNonce++
            return
        }
        softFailCount = 0
        markCompleted(completedItemIds, browseItemId)
    }

    internal fun markCompleted(
        completedItemIds: MutableSet<String>?,
        itemId: String?,
    ) {
        hasCompletedTrailer = true
        if (itemId != null && completedItemIds != null) {
            completedItemIds.add(itemId)
        }
    }

    internal fun resetPlayback() {
        previewClip = null
        trailerItemIdForItemId = null
        isPlaying = false
        hasStartedPlayback = false
        trailerResolveFinished = false
    }

    fun reset() {
        resetPlayback()
        hasCompletedTrailer = false
        softFailCount = 0
        boundItemId = null
    }
}

@Composable
fun rememberTileTrailerPreviewState(
    active: Boolean,
    itemId: String,
    resolveTrailer: (suspend (String) -> PreviewClipSource?)?,
    completedItemIds: MutableSet<String>? = null,
    previewDelayMs: Long = FinStreamDimens.TvTrailerPreviewDelayMs,
): TileTrailerPreviewState {
    val state = remember { TileTrailerPreviewState() }
    val persistCompletion = completedItemIds != null

    LaunchedEffect(active, itemId, previewDelayMs, state.retryNonce) {
        if (!active) {
            if (persistCompletion) {
                state.resetPlayback()
            } else {
                state.reset()
            }
            state.trailerResolveFinished = true
            return@LaunchedEffect
        }

        if (state.boundItemId != itemId) {
            state.boundItemId = itemId
            state.hasCompletedTrailer = false
            state.softFailCount = 0
        }

        if (state.hasCompletedTrailer || completedItemIds?.contains(itemId) == true) {
            state.trailerResolveFinished = true
            return@LaunchedEffect
        }

        if (state.previewClip != null && state.trailerItemIdForItemId == itemId) {
            state.trailerResolveFinished = true
            return@LaunchedEffect
        }

        state.resetPlayback()

        if (resolveTrailer == null) {
            state.trailerResolveFinished = true
            return@LaunchedEffect
        }

        delay(previewDelayMs)

        if (!active || state.hasCompletedTrailer || completedItemIds?.contains(itemId) == true) {
            state.trailerResolveFinished = true
            return@LaunchedEffect
        }

        val clip = try {
            resolveTrailer(itemId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (clip != null) {
            state.previewClip = clip
            state.trailerItemIdForItemId = itemId
        }
        state.trailerResolveFinished = true
    }

    LaunchedEffect(
        active,
        itemId,
        state.previewClip?.playbackItemId,
        state.retryNonce,
    ) {
        val clip = state.previewClip ?: return@LaunchedEffect
        val watchedPlaybackId = clip.playbackItemId
        if (!active || state.trailerItemIdForItemId != itemId || state.hasStartedPlayback) {
            return@LaunchedEffect
        }

        delay(TILE_TRAILER_PLAYBACK_START_TIMEOUT_MS)
        if (
            active &&
            state.previewClip?.playbackItemId == watchedPlaybackId &&
            state.trailerItemIdForItemId == itemId &&
            !state.hasStartedPlayback
        ) {
            state.onTrailerEnded(completedItemIds, itemId)
        }
    }

    return state
}
