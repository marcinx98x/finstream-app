package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.ServerViewModel
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import org.koin.androidx.compose.koinViewModel

@Composable
fun ServerScreen(
    onConnected: (serverUrl: String, allowInsecure: Boolean) -> Unit,
    useTvLayout: Boolean = false,
    viewModel: ServerViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val serverUrlFocus = remember { FocusRequester() }
    val allowInsecureFocus = remember { FocusRequester() }
    val connectFocus = remember { FocusRequester() }

    LaunchedEffect(useTvLayout) {
        if (useTvLayout) {
            runCatching { serverUrlFocus.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!useTvLayout) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
            .background(FinStreamColors.Background)
            .padding(FinStreamDimens.ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(if (useTvLayout) 48.dp else 80.dp))
        Text(
            text = S(Strings.StringKey.APP_NAME),
            style = MaterialTheme.typography.displayLarge,
            color = FinStreamColors.Accent,
        )
        Spacer(modifier = Modifier.height(if (useTvLayout) 32.dp else 48.dp))
        OutlinedTextField(
            value = state.serverUrl,
            onValueChange = viewModel::updateServerUrl,
            label = { Text(S(Strings.StringKey.SERVER_URL)) },
            modifier = Modifier
                .fillMaxWidth(if (useTvLayout) 0.7f else 1f)
                .then(
                    if (useTvLayout) {
                        Modifier
                            .focusRequester(serverUrlFocus)
                            .focusProperties { down = allowInsecureFocus }
                    } else {
                        Modifier
                    },
                ),
            singleLine = true,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (useTvLayout) {
            ServerCheckboxRow(
                checked = state.allowInsecure,
                label = S(Strings.StringKey.ALLOW_INSECURE),
                focusRequester = allowInsecureFocus,
                upFocusRequester = serverUrlFocus,
                downFocusRequester = connectFocus,
                onClick = { viewModel.updateAllowInsecure(!state.allowInsecure) },
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = state.allowInsecure,
                    onCheckedChange = viewModel::updateAllowInsecure,
                )
                Text(
                    text = S(Strings.StringKey.ALLOW_INSECURE),
                    color = FinStreamColors.TextSecondary,
                )
            }
        }
        state.error?.let { error ->
            Text(
                text = error,
                color = FinStreamColors.Accent,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        state.serverName?.let { name ->
            Text(
                text = name,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        if (state.isLoading) {
            CircularProgressIndicator(color = FinStreamColors.Accent)
        } else if (useTvLayout) {
            HeroPillButton(
                text = S(Strings.StringKey.CONNECT),
                onClick = {
                    viewModel.testConnection { resolvedUrl ->
                        onConnected(resolvedUrl, state.allowInsecure)
                    }
                },
                modifier = Modifier
                    .focusRequester(connectFocus)
                    .focusProperties { up = allowInsecureFocus },
            )
        } else {
            FinStreamAccentButton(
                text = S(Strings.StringKey.CONNECT),
                onClick = {
                    viewModel.testConnection { resolvedUrl ->
                        onConnected(resolvedUrl, state.allowInsecure)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ServerCheckboxRow(
    checked: Boolean,
    label: String,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth(0.7f)
            .focusRequester(focusRequester)
            .focusProperties {
                up = upFocusRequester
                down = downFocusRequester
            }
            .focusableClickable(onClick = onClick, interactionSource = interactionSource)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = false,
        )
        Text(
            text = label,
            color = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
        )
    }
}
