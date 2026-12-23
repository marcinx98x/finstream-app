package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

@Composable
fun HeroPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: FinStreamButtonIcon? = null,
    showIcon: Boolean = true,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onNavigatePrevious: (() -> Boolean)? = null,
    onNavigateNext: (() -> Boolean)? = null,
    onNavigateUp: (() -> Boolean)? = null,
    onNavigateDown: (() -> Boolean)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    ghostUnfocused: Boolean = false,
    compact: Boolean = false,
    fullWidth: Boolean = false,
    tightVerticalStack: Boolean = false,
    emphasized: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(FinStreamDimens.NavPillCorner)
    val filled = emphasized || isFocused
    val backgroundColor = when {
        filled -> FinStreamColors.TextPrimary
        ghostUnfocused -> Color.Transparent
        else -> FinStreamColors.ButtonSecondary
    }
    val contentColor = when {
        filled -> FinStreamColors.ButtonPrimaryText
        else -> FinStreamColors.TextPrimary
    }
    val pillHeight = if (compact) FinStreamDimens.DetailHeroPillHeight else FinStreamDimens.HeroPillHeight
    val pillPaddingH = if (compact) FinStreamDimens.DetailHeroPillPaddingH else 20.dp
    val pillPaddingV = if (compact) FinStreamDimens.DetailHeroPillPaddingV else 10.dp
    val pillFontSize = if (compact) 13.sp else 15.sp
    val pillIconSize = if (compact) 16.dp else 18.dp
    val outerPadding = if (compact) 2.dp else 4.dp

    Box(
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .then(
                if (tightVerticalStack) {
                    Modifier.padding(horizontal = outerPadding, vertical = 0.dp)
                } else {
                    Modifier.padding(outerPadding)
                },
            )
            .then(
                if (isFocused) {
                    Modifier.border(2.dp, FinStreamColors.TextPrimary, shape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = if (fullWidth) Alignment.CenterStart else Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(shape)
                .background(backgroundColor)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .then(
                    if (focusPropertiesBlock != null) {
                        Modifier.focusProperties(focusPropertiesBlock)
                    } else {
                        Modifier
                    },
                )
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionRight -> onNavigateNext?.invoke() ?: false
                        Key.DirectionLeft -> onNavigatePrevious?.invoke() ?: false
                        Key.DirectionUp -> onNavigateUp?.invoke() ?: false
                        Key.DirectionDown -> onNavigateDown?.invoke() ?: false
                        else -> false
                    }
                }
                .focusableClickable(
                    onClick = onClick,
                    interactionSource = interactionSource,
                    onFocusChanged = onFocusChanged,
                )
                .defaultMinSize(minHeight = pillHeight)
                .padding(horizontal = pillPaddingH, vertical = pillPaddingV),
            contentAlignment = if (fullWidth) Alignment.CenterStart else Alignment.Center,
        ) {
            Row(
                modifier = if (fullWidth) Modifier.fillMaxWidth() else Modifier,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showIcon && icon != null) {
                    HeroPillIcon(icon = icon, tint = contentColor, iconSize = pillIconSize, compact = compact)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    color = contentColor,
                    style = TextStyle(
                        fontSize = pillFontSize,
                        fontWeight = FontWeight.Bold,
                        lineHeight = pillFontSize,
                    ),
                )
            }
        }
    }
}

@Composable
private fun HeroPillIcon(
    icon: FinStreamButtonIcon,
    tint: Color,
    iconSize: Dp = 18.dp,
    compact: Boolean = false,
) {
    Box(
        modifier = Modifier.size(iconSize),
        contentAlignment = Alignment.Center,
    ) {
        FinStreamButtonIconContent(
            icon = icon,
            tint = tint,
            size = iconSize,
            fontSize = when (icon) {
                FinStreamButtonIcon.Play -> if (compact) 14.sp else 16.sp
                FinStreamButtonIcon.Back, FinStreamButtonIcon.Restart, FinStreamButtonIcon.NextEpisode -> if (compact) 18.sp else 20.sp
                else -> if (compact) 16.sp else 18.sp
            },
        )
    }
}
