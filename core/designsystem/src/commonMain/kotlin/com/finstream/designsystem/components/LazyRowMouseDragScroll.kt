package com.finstream.designsystem.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Optional desktop signal that the current row gesture passed the drag threshold.
 * Left unset by callers that should keep the previous click behavior.
 */
class LazyRowMouseDragSession {
    var draggedPastThreshold: Boolean = false
}

/**
 * Horizontal drag-to-scroll for desktop mouse on [LazyRow].
 * Starts scrolling only after [dragThresholdPx] so tile clicks still work.
 */
fun Modifier.lazyRowMouseDragScroll(
    listState: LazyListState,
    dragThresholdPx: Float = 10f,
    dragSession: LazyRowMouseDragSession? = null,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    pointerInput(listState, dragSession) {
        var dragging = false
        var accumulated = Offset.Zero
        detectDragGestures(
            onDragStart = {
                dragging = false
                accumulated = Offset.Zero
            },
            onDragEnd = {
                dragging = false
                accumulated = Offset.Zero
            },
            onDragCancel = {
                dragging = false
                accumulated = Offset.Zero
            },
            onDrag = { change, dragAmount ->
                accumulated += dragAmount
                if (!dragging && abs(accumulated.x) > dragThresholdPx) {
                    dragging = true
                    dragSession?.draggedPastThreshold = true
                }
                if (dragging && abs(dragAmount.x) > 0f) {
                    change.consume()
                    scope.launch {
                        listState.dispatchRawDelta(-dragAmount.x)
                    }
                }
            },
        )
    }
}
