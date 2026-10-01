package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

@Composable
fun FinStreamProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    FinStreamLayeredProgressBar(
        progress = progress,
        bufferedProgress = progress,
        modifier = modifier,
    )
}

@Composable
fun FinStreamLayeredProgressBar(
    progress: Float,
    bufferedProgress: Float,
    modifier: Modifier = Modifier,
    trackHeight: Dp = FinStreamDimens.ProgressHeight,
    showThumb: Boolean = false,
) {
    val progressClamped = progress.coerceIn(0f, 1f)
    val bufferedClamped = bufferedProgress.coerceIn(progressClamped, 1f)
    val trackShape = RoundedCornerShape(trackHeight / 2)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(trackShape)
                .background(FinStreamColors.ProgressBackground),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(bufferedClamped)
                    .height(trackHeight)
                    .background(FinStreamColors.TextMuted.copy(alpha = 0.55f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressClamped)
                    .height(trackHeight)
                    .background(FinStreamColors.Accent),
            )
        }
        if (showThumb && progressClamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressClamped)
                    .height(trackHeight),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(trackHeight + 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(FinStreamColors.Accent),
                )
            }
        }
    }
}

@Composable
fun FinStreamTouchProgressBar(
    progress: Float,
    bufferedProgress: Float,
    onScrubStart: () -> Unit = {},
    onScrubPreview: (Float) -> Unit = {},
    onScrubCommit: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    fun fractionAt(x: Float): Float = (x / width).coerceIn(0f, 1f)
                    onScrubStart()
                    val startFraction = fractionAt(down.position.x)
                    onScrubPreview(startFraction)
                    down.consume()
                    var lastFraction = startFraction
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (change.positionChange() != Offset.Zero) {
                            lastFraction = fractionAt(change.position.x)
                            onScrubPreview(lastFraction)
                            change.consume()
                        }
                    }
                    onScrubCommit(lastFraction)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        FinStreamLayeredProgressBar(
            progress = progress,
            bufferedProgress = bufferedProgress,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun FinStreamTvProgressBar(
    progress: Float,
    bufferedProgress: Float,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    isScrubbing: Boolean = false,
    onSeekBackward: () -> Unit = {},
    onSeekForward: () -> Unit = {},
    onScrubStep: ((Int) -> Unit)? = null,
    onScrubCommit: (() -> Unit)? = null,
    onNavigateDown: (() -> Boolean)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val trackHeight = if (isFocused) {
        FinStreamDimens.TvPlayerProgressHeightFocused
    } else {
        FinStreamDimens.TvPlayerProgressHeight
    }

    Box(
        modifier = modifier
            .padding(vertical = 2.dp)
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .onPreviewKeyEvent { event ->
                if (!isFocused) return@onPreviewKeyEvent false
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        if (onScrubStep != null) {
                            onScrubStep(-1)
                        } else {
                            onSeekBackward()
                        }
                        true
                    }
                    Key.DirectionRight -> {
                        if (onScrubStep != null) {
                            onScrubStep(1)
                        } else {
                            onSeekForward()
                        }
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (isScrubbing && onScrubCommit != null) {
                            onScrubCommit()
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionDown -> onNavigateDown?.invoke() ?: false
                    else -> false
                }
            }
            .focusableClickable(
                onClick = {},
                interactionSource = interactionSource,
            ),
    ) {
        FinStreamLayeredProgressBar(
            progress = progress,
            bufferedProgress = bufferedProgress,
            modifier = Modifier.fillMaxWidth(),
            trackHeight = trackHeight,
            showThumb = isFocused,
        )
    }
}
