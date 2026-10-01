package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.AddProfileUiState
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.UserDto

@Composable
fun AddProfilePublicUserTile(
    user: UserDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(FinStreamColors.Accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = user.name.take(1).uppercase(),
                style = MaterialTheme.typography.headlineLarge,
                color = FinStreamColors.TextPrimary,
            )
        }
        Text(
            text = user.name,
            style = MaterialTheme.typography.bodyLarge,
            color = FinStreamColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
fun AddProfileManualLoginSection(
    state: AddProfileUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    useTvLayout: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (state.publicUsers.isEmpty()) {
                S(Strings.StringKey.NO_PUBLIC_ACCOUNTS)
            } else {
                S(Strings.StringKey.ADD_ACCOUNT_MANUAL_HINT)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = FinStreamColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        OutlinedTextField(
            value = state.manualUsername,
            onValueChange = onUsernameChange,
            label = { Text(S(Strings.StringKey.USERNAME)) },
            modifier = Modifier.fillMaxWidth(if (useTvLayout) 0.5f else 1f),
            singleLine = true,
            enabled = !state.isSubmitting,
        )
        OutlinedTextField(
            value = state.password,
            onValueChange = onPasswordChange,
            label = { Text(S(Strings.StringKey.PASSWORD)) },
            modifier = Modifier
                .fillMaxWidth(if (useTvLayout) 0.5f else 1f)
                .padding(top = 12.dp),
            singleLine = true,
            enabled = !state.isSubmitting,
        )
        Text(
            text = S(Strings.StringKey.PASSWORD_OPTIONAL),
            style = MaterialTheme.typography.bodySmall,
            color = FinStreamColors.TextSecondary,
            modifier = Modifier
                .fillMaxWidth(if (useTvLayout) 0.5f else 1f)
                .padding(top = 4.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (useTvLayout) {
            HeroPillButton(
                text = S(Strings.StringKey.LOGIN),
                onClick = {
                    if (!state.isSubmitting && state.manualUsername.isNotBlank()) {
                        onLogin()
                    }
                },
            )
        } else {
            Button(
                onClick = onLogin,
                enabled = !state.isSubmitting && state.manualUsername.isNotBlank(),
            ) {
                Text(S(Strings.StringKey.LOGIN))
            }
        }
        if (state.isSubmitting) {
            CircularProgressIndicator(
                color = FinStreamColors.Accent,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
