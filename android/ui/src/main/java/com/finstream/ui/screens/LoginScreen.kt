package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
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
import com.finstream.android.core.viewmodel.LoginViewModel
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import org.koin.androidx.compose.koinViewModel

@Composable
fun LoginScreen(
    serverUrl: String,
    allowInsecure: Boolean,
    onLoggedIn: () -> Unit,
    useTvLayout: Boolean = false,
    viewModel: LoginViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val loginFocus = remember { FocusRequester() }

    LaunchedEffect(useTvLayout) {
        if (useTvLayout) {
            runCatching { usernameFocus.requestFocus() }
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
            text = S(Strings.StringKey.LOGIN),
            style = MaterialTheme.typography.headlineLarge,
            color = FinStreamColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(if (useTvLayout) 24.dp else 32.dp))
        OutlinedTextField(
            value = state.username,
            onValueChange = viewModel::updateUsername,
            label = { Text(S(Strings.StringKey.USERNAME)) },
            modifier = Modifier
                .fillMaxWidth(if (useTvLayout) 0.7f else 1f)
                .then(
                    if (useTvLayout) {
                        Modifier
                            .focusRequester(usernameFocus)
                            .focusProperties { down = passwordFocus }
                    } else {
                        Modifier
                    },
                ),
            singleLine = true,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = state.password,
            onValueChange = viewModel::updatePassword,
            label = { Text(S(Strings.StringKey.PASSWORD)) },
            modifier = Modifier
                .fillMaxWidth(if (useTvLayout) 0.7f else 1f)
                .then(
                    if (useTvLayout) {
                        Modifier
                            .focusRequester(passwordFocus)
                            .focusProperties {
                                up = usernameFocus
                                down = loginFocus
                            }
                    } else {
                        Modifier
                    },
                ),
            singleLine = true,
        )
        Text(
            text = S(Strings.StringKey.PASSWORD_OPTIONAL),
            style = MaterialTheme.typography.bodySmall,
            color = FinStreamColors.TextSecondary,
            modifier = Modifier
                .fillMaxWidth(if (useTvLayout) 0.7f else 1f)
                .padding(top = 4.dp),
        )
        state.error?.let { error ->
            Text(
                text = error,
                color = FinStreamColors.Accent,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        if (state.isLoading) {
            CircularProgressIndicator(color = FinStreamColors.Accent)
        } else if (useTvLayout) {
            HeroPillButton(
                text = S(Strings.StringKey.LOGIN),
                onClick = { viewModel.login(serverUrl, allowInsecure, onLoggedIn) },
                modifier = Modifier
                    .focusRequester(loginFocus)
                    .focusProperties { up = passwordFocus },
            )
        } else {
            FinStreamAccentButton(
                text = S(Strings.StringKey.LOGIN),
                onClick = { viewModel.login(serverUrl, allowInsecure, onLoggedIn) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
