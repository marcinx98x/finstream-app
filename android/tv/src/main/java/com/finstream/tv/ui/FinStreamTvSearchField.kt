package com.finstream.tv.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

@Composable
fun FinStreamTvSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester,
    navFocusRequester: FocusRequester? = null,
    firstGenreFocusRequester: FocusRequester? = null,
    firstResultFocusRequester: FocusRequester? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val textColor = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary
    val lineColor = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary.copy(alpha = 0.5f)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (value.isEmpty()) {
                Text(
                    text = S(Strings.StringKey.SEARCH_HINT),
                    color = FinStreamColors.TextSecondary,
                    fontSize = 28.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(
                    color = textColor,
                    fontSize = 28.sp,
                ),
                cursorBrush = SolidColor(FinStreamColors.TextPrimary),
                singleLine = true,
                interactionSource = interactionSource,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .focusRequester(focusRequester)
                    .focusProperties {
                        if (navFocusRequester != null) up = navFocusRequester
                        if (firstGenreFocusRequester != null) left = firstGenreFocusRequester
                        if (firstResultFocusRequester != null) down = firstResultFocusRequester
                    },
            )
        }
        HorizontalDivider(color = lineColor, thickness = 2.dp)
    }
}
