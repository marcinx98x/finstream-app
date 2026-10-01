package com.finstream.tv.ui

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlinx.coroutines.delay

private const val TILE_WIDTH_ANIM_MS = 300L

suspend fun LazyListState.animateScrollToTvRowFocus(focusedIndex: Int) {
    val targetIndex = focusedIndex.coerceAtLeast(0)
    animateScrollToItem(targetIndex, scrollOffset = 0)
    val itemInfo = layoutInfo.visibleItemsInfo.find { it.index == targetIndex } ?: return
    val delta = itemInfo.offset - layoutInfo.viewportStartOffset
    if (abs(delta) > 1) {
        animateScrollBy(delta.toFloat())
    }
}

suspend fun LazyListState.scrollToTvRowFocus(focusedIndex: Int) {
    scrollToItem(focusedIndex.coerceAtLeast(0), scrollOffset = 0)
}

private suspend fun LazyListState.scrollColumnFocusToTop(focusedIndex: Int, animate: Boolean) {
    val targetIndex = focusedIndex.coerceAtLeast(0)
    if (animate) {
        animateScrollToItem(targetIndex, scrollOffset = 0)
    } else {
        scrollToItem(targetIndex, scrollOffset = 0)
    }
    val itemInfo = layoutInfo.visibleItemsInfo.find { it.index == targetIndex } ?: return
    val delta = itemInfo.offset - layoutInfo.viewportStartOffset
    if (abs(delta) > 1) {
        if (animate) {
            animateScrollBy(delta.toFloat())
        } else {
            scrollBy(delta.toFloat())
        }
    }
}

suspend fun LazyListState.animateScrollToTvColumnFocus(focusedIndex: Int) {
    scrollColumnFocusToTop(focusedIndex, animate = true)
}

suspend fun LazyListState.scrollToTvColumnFocus(focusedIndex: Int) {
    scrollColumnFocusToTop(focusedIndex, animate = false)
}

suspend fun LazyListState.animateScrollToTvSearchSidebarFocus(focusedIndex: Int) {
    animateScrollToTvColumnFocus(focusedIndex)
}

suspend fun LazyListState.scrollToTvSearchSidebarFocus(focusedIndex: Int) {
    scrollToTvColumnFocus(focusedIndex)
}

suspend fun LazyListState.animateScrollToTvBrowseRow(
    lazyColumnIndex: Int,
    topOffsetPx: Int = 0,
) {
    animateScrollToItem(lazyColumnIndex.coerceAtLeast(0), scrollOffset = -topOffsetPx)
}

@Composable
fun LaunchedTvRowFocusScrollEffect(
    listState: LazyListState,
    focusedIndex: Int,
) {
    var previousFocusedIndex by remember { mutableIntStateOf(focusedIndex) }
    LaunchedEffect(listState, focusedIndex) {
        if (focusedIndex < previousFocusedIndex) {
            listState.scrollToTvRowFocus(focusedIndex)
        } else {
            listState.animateScrollToTvRowFocus(focusedIndex)
        }
        delay(TILE_WIDTH_ANIM_MS)
        listState.animateScrollToTvRowFocus(focusedIndex)
        previousFocusedIndex = focusedIndex
    }
}

@Composable
fun LaunchedTvColumnFocusScrollEffect(
    listState: LazyListState,
    focusedIndex: Int,
) {
    LaunchedEffect(listState, focusedIndex) {
        listState.animateScrollToTvColumnFocus(focusedIndex)
        delay(TILE_WIDTH_ANIM_MS)
        listState.animateScrollToTvColumnFocus(focusedIndex)
    }
}

suspend fun LazyGridState.animateScrollToTvGridFocus(itemIndex: Int) {
    animateScrollToItem(itemIndex.coerceAtLeast(0))
}

@Composable
fun LaunchedTvGridFocusScrollEffect(
    gridState: LazyGridState,
    focusedItemIndex: Int,
    enabled: Boolean = true,
) {
    LaunchedEffect(gridState, focusedItemIndex, enabled) {
        if (!enabled) return@LaunchedEffect
        gridState.animateScrollToTvGridFocus(focusedItemIndex)
        delay(TILE_WIDTH_ANIM_MS)
        gridState.animateScrollToTvGridFocus(focusedItemIndex)
    }
}
