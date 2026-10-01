package com.finstream.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.model.UserRatingState

@Composable
fun FinStreamDetailRatingRow(
    ratingState: UserRatingState,
    onRatingSelected: (UserRatingState) -> Unit,
    isPlayed: Boolean,
    onTogglePlayed: () -> Unit,
    modifier: Modifier = Modifier,
    likeFocusRequester: FocusRequester? = null,
    watchedFocusRequester: FocusRequester? = null,
    playFocusRequester: FocusRequester? = null,
) {
    val likeFocus = likeFocusRequester ?: remember { FocusRequester() }
    val watchedFocus = watchedFocusRequester ?: remember { FocusRequester() }
    val isLiked = ratingState == UserRatingState.Like

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DetailRatingIconButton(
            icon = FinStreamButtonIcon.ThumbUp,
            selected = isLiked,
            onClick = { onRatingSelected(UserRatingState.Like) },
            focusRequester = likeFocus,
            focusPropertiesBlock = {
                right = watchedFocus
                playFocusRequester?.let { down = it }
            },
        )
        DetailRatingIconButton(
            icon = if (isPlayed) FinStreamButtonIcon.EyeOff else FinStreamButtonIcon.Eye,
            selected = isPlayed,
            onClick = onTogglePlayed,
            focusRequester = watchedFocus,
            focusPropertiesBlock = {
                left = likeFocus
                playFocusRequester?.let { down = it }
            },
        )
    }
}

@Composable
private fun DetailRatingIconButton(
    icon: FinStreamButtonIcon,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val emphasize = isFocused || selected
    val iconAlpha = if (emphasize) 1f else 0.55f
    val focusScale by animateFloatAsState(
        targetValue = if (isFocused) FinStreamDimens.ButtonFocusScale else 1f,
        label = "ratingIconFocusScale",
    )
    val iconSize = FinStreamDimens.DetailHeroRatingIconSize

    Box(
        modifier = Modifier
            .scale(focusScale)
            .size(FinStreamDimens.DetailHeroRatingHitTarget)
            .focusRequester(focusRequester)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
            ),
        contentAlignment = Alignment.Center,
    ) {
        FinStreamButtonIconContent(
            icon = icon,
            tint = FinStreamColors.TextPrimary.copy(alpha = iconAlpha),
            size = iconSize,
        )
    }
}
