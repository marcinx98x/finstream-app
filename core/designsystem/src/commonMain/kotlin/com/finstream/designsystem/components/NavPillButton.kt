package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

@Composable
fun NavPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: FinStreamButtonIcon? = null,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val textColor = if (isFocused) {
        FinStreamColors.TextPrimary
    } else {
        FinStreamColors.NavIconInactive
    }

    Box(
        modifier = modifier
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(FinStreamDimens.NavPillCorner))
            .background(
                if (isFocused) FinStreamColors.NavTabSelectedBackground else Color.Transparent,
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .focusableClickable(onClick = onClick, interactionSource = interactionSource)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon?.let {
                FinStreamNavPillIcon(it, tint = textColor)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = textColor,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Normal,
                fontSize = 15.sp,
            )
        }
    }
}

@Composable
private fun FinStreamNavPillIcon(icon: FinStreamButtonIcon, tint: Color) {
    FinStreamButtonIconContent(
        icon = icon,
        tint = tint,
        size = 18.dp,
        fontSize = if (icon == FinStreamButtonIcon.Play) 16.sp else 18.sp,
    )
}
