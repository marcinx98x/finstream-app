package com.finstream.designsystem.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.abs
import kotlinx.coroutines.delay

private const val LEAD_TILE_ANIM_MS = 300L
private const val TOP_ALIGNED_ROW_ANIM_MS = 320

/**
 * Scrolls a horizontal browse row so the lead tile at [focusedIndex] aligns with the left edge.
 */
suspend fun LazyListState.animateScrollToBrowseLeadFocus(focusedIndex: Int) {
    animateScrollToItem(focusedIndex.coerceAtLeast(0), scrollOffset = 0)
}

@Composable
fun LaunchedBrowseLeadFocusScrollEffect(
    listState: LazyListState,
    focusedIndex: Int,
    enabled: Boolean = true,
) {
    if (!enabled) return

    LaunchedEffect(listState, focusedIndex) {
        listState.animateScrollToBrowseLeadFocus(focusedIndex)
        delay(LEAD_TILE_ANIM_MS)
        listState.animateScrollToBrowseLeadFocus(focusedIndex)
    }
}

private suspend fun LazyListState.scrollToTopAlignedRowInternal(
    rowIndex: Int,
    topOffsetPx: Int,
    animate: Boolean,
    animationSpec: AnimationSpec<Float> = tween(TOP_ALIGNED_ROW_ANIM_MS),
) {
    val targetIndex = rowIndex.coerceAtLeast(0)
    if (animate) {
        animateScrollToItem(targetIndex, scrollOffset = 0)
    } else {
        scrollToItem(targetIndex, scrollOffset = 0)
    }
    repeat(3) {
        val itemInfo = layoutInfo.visibleItemsInfo.find { it.index == targetIndex } ?: return
        val topAnchor = layoutInfo.viewportStartOffset + topOffsetPx
        val delta = itemInfo.offset - topAnchor
        if (abs(delta) <= 1) return
        if (animate) {
            animateScrollBy(delta.toFloat(), animationSpec)
        } else {
            scrollBy(delta.toFloat())
        }
    }
}

/**
 * Vertically scrolls a [LazyListState] so the item at [rowIndex] aligns just below the top inset.
 * When the row is already visible (typical adjacent D-pad step), uses a single [animateScrollBy]
 * for a continuous streaming-style slide instead of jumping via [animateScrollToItem].
 */
suspend fun LazyListState.animateScrollToTopAlignedRow(
    rowIndex: Int,
    topOffsetPx: Int,
) {
    val targetIndex = rowIndex.coerceAtLeast(0)
    val animationSpec = tween<Float>(durationMillis = TOP_ALIGNED_ROW_ANIM_MS)
    val visible = layoutInfo.visibleItemsInfo.find { it.index == targetIndex }
    if (visible != null) {
        val topAnchor = layoutInfo.viewportStartOffset + topOffsetPx
        val delta = visible.offset - topAnchor
        if (abs(delta) > 1) {
            animateScrollBy(delta.toFloat(), animationSpec)
        }
        repeat(2) {
            val itemInfo = layoutInfo.visibleItemsInfo.find { it.index == targetIndex } ?: return
            val fineDelta = itemInfo.offset - (layoutInfo.viewportStartOffset + topOffsetPx)
            if (abs(fineDelta) <= 1) return
            animateScrollBy(fineDelta.toFloat(), tween(120))
        }
    } else {
        scrollToTopAlignedRowInternal(
            rowIndex = targetIndex,
            topOffsetPx = topOffsetPx,
            animate = true,
            animationSpec = animationSpec,
        )
    }
}

suspend fun LazyListState.scrollToTopAlignedRow(
    rowIndex: Int,
    topOffsetPx: Int,
) {
    scrollToTopAlignedRowInternal(rowIndex, topOffsetPx, animate = false)
}

/**
 * Hard snap under [topOffsetPx], retrying until the row is laid out and aligned.
 * Fixes intermittent Home misalignment after tab return (Right BringIntoView would otherwise correct it).
 */
suspend fun LazyListState.settleScrollToTopAlignedRow(
    rowIndex: Int,
    topOffsetPx: Int,
    maxAttempts: Int = 4,
    alignmentThresholdPx: Int = 4,
) {
    val targetIndex = rowIndex.coerceAtLeast(0)
    val initialInfo = layoutInfo.visibleItemsInfo.find { it.index == targetIndex }
    if (initialInfo != null) {
        val topAnchor = layoutInfo.viewportStartOffset + topOffsetPx
        if (abs(initialInfo.offset - topAnchor) <= alignmentThresholdPx) return
    }
    for (attempt in 0 until maxAttempts) {
        scrollToItem(targetIndex, scrollOffset = 0)
        var waits = 0
        while (waits < 12 && layoutInfo.visibleItemsInfo.none { it.index == targetIndex }) {
            delay(16L)
            waits++
        }
        scrollToTopAlignedRow(targetIndex, topOffsetPx)
        delay(32L)
        val itemInfo = layoutInfo.visibleItemsInfo.find { it.index == targetIndex } ?: continue
        val topAnchor = layoutInfo.viewportStartOffset + topOffsetPx
        if (abs(itemInfo.offset - topAnchor) <= alignmentThresholdPx) return
    }
    scrollToTopAlignedRow(targetIndex, topOffsetPx)
}

private const val BROWSE_BOTTOM_SCROLL_ROOM_KEY = "browse_bottom_scroll_room"

/** Minimal visible-item snapshot for browse snap tests and [resolveBrowseSnapRowIndex]. */
data class BrowseSnapVisibleItem(
    val index: Int,
    val offset: Int,
    val size: Int,
    val key: Any? = null,
)

/**
 * Picks the browse row index to snap under [topOffsetPx] after touch scrolling.
 */
fun resolveBrowseSnapRowIndex(
    visibleItems: List<BrowseSnapVisibleItem>,
    viewportStartOffset: Int,
    topOffsetPx: Int,
    showHomeHero: Boolean,
): Int {
    val topAnchor = viewportStartOffset + topOffsetPx
    val contentItems = visibleItems.filter { item ->
        item.key != BROWSE_BOTTOM_SCROLL_ROOM_KEY
    }
    if (contentItems.isEmpty()) return 0

    if (showHomeHero) {
        val heroItem = contentItems.find { it.index == 0 }
        if (heroItem != null) {
            val heroBottom = heroItem.offset + heroItem.size
            val heroDominatesAnchor = heroItem.offset <= topAnchor && heroBottom > topAnchor + (heroItem.size / 3)
            if (heroDominatesAnchor) return 0
        }
    }

    val rowCandidates = contentItems.filter { item ->
        !showHomeHero || item.index != 0
    }
    if (rowCandidates.isEmpty()) return contentItems.firstOrNull()?.index ?: 0

    return rowCandidates.minByOrNull { item -> abs(item.offset - topAnchor) }!!.index
}

/**
 * Picks the browse [LazyListState] row index to snap under [topOffsetPx] after touch scrolling.
 */
fun LazyListLayoutInfo.resolveBrowseSnapRowIndex(
    topOffsetPx: Int,
    showHomeHero: Boolean,
): Int = resolveBrowseSnapRowIndex(
    visibleItems = visibleItemsInfo.map {
        BrowseSnapVisibleItem(index = it.index, offset = it.offset, size = it.size, key = it.key)
    },
    viewportStartOffset = viewportStartOffset,
    topOffsetPx = topOffsetPx,
    showHomeHero = showHomeHero,
)

/**
 * Like [resolveBrowseSnapRowIndex], but limits the result to at most one step from [currentLazyIndex].
 * [scrollDeltaPx] breaks ties when the nearest row equals the current row (gesture direction).
 */
fun LazyListLayoutInfo.resolveAdjacentBrowseSnapRowIndex(
    currentLazyIndex: Int,
    topOffsetPx: Int,
    showHomeHero: Boolean,
    maxLazyRowIndex: Int,
    scrollDeltaPx: Int = 0,
    minScrollDeltaPx: Int = 0,
): Int {
    val nearest = resolveBrowseSnapRowIndex(topOffsetPx, showHomeHero)
    val direction = when {
        nearest > currentLazyIndex -> 1
        nearest < currentLazyIndex -> -1
        abs(scrollDeltaPx) >= minScrollDeltaPx -> scrollDeltaPx.sign()
        else -> 0
    }
    if (direction == 0) return currentLazyIndex
    return (currentLazyIndex + direction).coerceIn(0, maxLazyRowIndex)
}

private fun Int.sign(): Int = when {
    this > 0 -> 1
    this < 0 -> -1
    else -> 0
}

/**
 * Vertically scrolls a [LazyListState] so the item at [rowIndex] is near the viewport center.
 */
suspend fun LazyListState.animateScrollToCenterRow(
    rowIndex: Int,
    viewportHeightPx: Int,
) {
    val targetIndex = rowIndex.coerceAtLeast(0)
    animateScrollToItem(targetIndex)
    val itemInfo = layoutInfo.visibleItemsInfo.find { it.index == targetIndex } ?: return
    val itemCenter = itemInfo.offset + itemInfo.size / 2
    val viewportCenter = viewportHeightPx / 2
    val delta = itemCenter - viewportCenter
    if (abs(delta) > 1) {
        animateScrollBy(delta.toFloat())
    }
}
