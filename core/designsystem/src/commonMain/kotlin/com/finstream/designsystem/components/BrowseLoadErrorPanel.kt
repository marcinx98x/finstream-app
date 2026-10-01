package com.finstream.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.theme.FinStreamColors

@Composable
fun BrowseLoadErrorPanel(
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryFocusRequester: FocusRequester? = null,
    requestInitialFocus: Boolean = true,
    onFocused: () -> Unit = {},
) {
    val focusRequester = retryFocusRequester ?: remember { FocusRequester() }

    LaunchedEffect(message, retryFocusRequester, requestInitialFocus) {
        if (requestInitialFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            color = FinStreamColors.Accent,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        FinStreamAccentButton(
            text = retryLabel,
            onClick = onRetry,
            modifier = Modifier
                .padding(top = 24.dp)
                .focusProperties {
                    canFocus = requestInitialFocus
                }
                .onFocusChanged { state ->
                    if (state.isFocused) onFocused()
                },
            focusRequester = focusRequester,
        )
    }
}
