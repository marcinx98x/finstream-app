package com.finstream.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.theme.FinStreamColors

@Composable
internal fun DesktopPlayerVolumeControl(
    volumePercent: Int,
    muted: Boolean,
    onToggleMute: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val expanded = hovered || dragging
    val shownPercent = if (muted) 0 else volumePercent.coerceIn(0, 100)

    Row(
        modifier = modifier
            .hoverable(hoverSource)
            .padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onToggleMute,
                ),
            contentAlignment = Alignment.Center,
        ) {
            DesktopVolumeIcon(
                muted = muted || shownPercent == 0,
                modifier = Modifier.size(26.dp),
            )
        }
        if (expanded) {
            DesktopVolumeSlider(
                fraction = shownPercent / 100f,
                onFractionChange = { fraction ->
                    dragging = true
                    onVolumeChange((fraction * 100f).toInt())
                },
                onDragEnd = { dragging = false },
                modifier = Modifier
                    .padding(start = 4.dp, end = 4.dp)
                    .width(112.dp)
                    .height(28.dp),
            )
        }
    }
}

@Composable
private fun DesktopVolumeSlider(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val width = size.width.toFloat().coerceAtLeast(1f)
                fun fractionAt(x: Float): Float = (x / width).coerceIn(0f, 1f)
                onFractionChange(fractionAt(down.position.x))
                down.consume()
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (change.positionChange() != Offset.Zero) {
                        onFractionChange(fractionAt(change.position.x))
                        change.consume()
                    }
                }
                onDragEnd()
            }
        },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .width(112.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(FinStreamColors.TextPrimary.copy(alpha = 0.28f)),
        ) {
            Box(
                modifier = Modifier
                    .width(112.dp * clamped)
                    .height(4.dp)
                    .background(FinStreamColors.TextPrimary),
            )
        }
    }
}

@Composable
internal fun DesktopVolumeIcon(
    muted: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val speaker = Path().apply {
            moveTo(w * 0.12f, h * 0.38f)
            lineTo(w * 0.32f, h * 0.38f)
            lineTo(w * 0.52f, h * 0.20f)
            lineTo(w * 0.52f, h * 0.80f)
            lineTo(w * 0.32f, h * 0.62f)
            lineTo(w * 0.12f, h * 0.62f)
            close()
        }
        drawPath(speaker, color = FinStreamColors.TextPrimary)
        if (muted) {
            drawLine(
                color = FinStreamColors.TextPrimary,
                start = Offset(w * 0.64f, h * 0.34f),
                end = Offset(w * 0.88f, h * 0.66f),
                strokeWidth = w * 0.08f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = FinStreamColors.TextPrimary,
                start = Offset(w * 0.88f, h * 0.34f),
                end = Offset(w * 0.64f, h * 0.66f),
                strokeWidth = w * 0.08f,
                cap = StrokeCap.Round,
            )
        } else {
            drawArc(
                color = FinStreamColors.TextPrimary,
                startAngle = -40f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(w * 0.50f, h * 0.30f),
                size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.40f),
                style = Stroke(width = w * 0.07f, cap = StrokeCap.Round),
            )
            drawArc(
                color = FinStreamColors.TextPrimary,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w * 0.58f, h * 0.20f),
                size = androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.60f),
                style = Stroke(width = w * 0.07f, cap = StrokeCap.Round),
            )
        }
    }
}
