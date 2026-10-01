package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

data class SeasonSelectorItem(
    val id: String,
    val label: String,
    val completed: Boolean = false,
)

@Composable
fun FinStreamSeasonSelectorRow(
    seasons: List<SeasonSelectorItem>,
    selectedSeasonId: String?,
    onSeasonSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPaddingStart: androidx.compose.ui.unit.Dp = 0.dp,
    seasonFocusRequesters: List<FocusRequester>? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onSeasonFocused: (() -> Unit)? = null,
    onFirstSeasonMoveUp: (() -> Boolean)? = null,
) {
    if (seasons.isEmpty()) return

    val requesters = seasonFocusRequesters
        ?: remember(seasons.map { it.id }) { List(seasons.size) { FocusRequester() } }

    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(start = contentPaddingStart, end = contentPaddingStart),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        seasons.forEachIndexed { index, season ->
            val isSelected = season.id == selectedSeasonId
            val focusRequester = requesters.getOrElse(index) { FocusRequester() }
            val leftRequester = requesters.getOrNull(index - 1)
            val rightRequester = requesters.getOrNull(index + 1)

            FinStreamSeasonPill(
                text = season.label,
                selected = isSelected,
                completed = season.completed,
                onClick = { onSeasonSelected(season.id) },
                focusRequester = focusRequester,
                focusPropertiesBlock = {
                    upFocusRequester?.let { up = it }
                    downFocusRequester?.let { down = it }
                    leftRequester?.let { left = it }
                    rightRequester?.let { right = it }
                },
                onFocused = if (onSeasonFocused != null) onSeasonFocused else null,
                onMoveUp = if (index == 0) onFirstSeasonMoveUp else null,
            )
        }
    }
}

@Composable
private fun FinStreamSeasonPill(
    text: String,
    selected: Boolean,
    completed: Boolean = false,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    focusPropertiesBlock: androidx.compose.ui.focus.FocusProperties.() -> Unit,
    onFocused: (() -> Unit)? = null,
    onMoveUp: (() -> Boolean)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(FinStreamDimens.NavPillCorner)

    val backgroundColor = when {
        isFocused -> FinStreamColors.TextPrimary
        completed && !isFocused -> FinStreamColors.ButtonSecondary.copy(alpha = 0.55f)
        selected -> FinStreamColors.SurfaceChip
        else -> FinStreamColors.ButtonSecondary
    }
    val contentColor = when {
        isFocused -> FinStreamColors.ButtonPrimaryText
        completed -> FinStreamColors.TextMuted
        selected -> FinStreamColors.TextPrimary
        else -> FinStreamColors.TextPrimary
    }

    Box(
        modifier = Modifier
            .padding(vertical = 4.dp)
            .then(
                if (isFocused) {
                    Modifier.border(2.dp, FinStreamColors.TextPrimary, shape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(backgroundColor)
                .focusRequester(focusRequester)
                .focusProperties(focusPropertiesBlock)
                .onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        event.key == Key.DirectionUp &&
                        onMoveUp != null
                    ) {
                        onMoveUp()
                    } else {
                        false
                    }
                }
                .focusableClickable(
                    onClick = onClick,
                    interactionSource = interactionSource,
                    onFocusChanged = { focused -> if (focused) onFocused?.invoke() },
                )
                .defaultMinSize(minHeight = FinStreamDimens.HeroPillHeight)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }
    }
}
