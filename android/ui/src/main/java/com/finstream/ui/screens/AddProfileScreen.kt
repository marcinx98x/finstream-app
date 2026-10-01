package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.AddProfileViewModel
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.UserDto
import org.koin.androidx.compose.koinViewModel

@Composable
fun AddProfileScreen(
    onBack: () -> Unit,
    onProfileAdded: () -> Unit,
    preselectedUserId: String? = null,
    viewModel: AddProfileViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(preselectedUserId) {
        viewModel.refresh(preselectUserId = preselectedUserId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .background(FinStreamColors.Background),
    ) {
        when (val selected = state.selectedUser) {
            null -> AddProfileUserPicker(
                state = state,
                onSelectUser = viewModel::selectUser,
                onBack = onBack,
                onUsernameChange = viewModel::updateManualUsername,
                onPasswordChange = viewModel::updatePassword,
                onManualLogin = {
                    if (!state.isSubmitting) {
                        viewModel.loginManualUser(onProfileAdded)
                    }
                },
            )
            else -> AddProfileLoginForm(
                selected = selected,
                state = state,
                onPasswordChange = viewModel::updatePassword,
                onBack = viewModel::clearSelectedUser,
                onLogin = {
                    if (!state.isSubmitting) {
                        viewModel.loginSelectedUser(onProfileAdded)
                    }
                },
            )
        }
    }
}

@Composable
private fun AddProfileUserPicker(
    state: com.finstream.android.core.viewmodel.AddProfileUiState,
    onSelectUser: (UserDto) -> Unit,
    onBack: () -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onManualLogin: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FinStreamDimens.ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
        ) {
            TextButton(onClick = onBack) {
                Text(S(Strings.StringKey.BACK))
            }
        }
        Text(
            text = S(Strings.StringKey.ADD_PROFILE),
            style = MaterialTheme.typography.headlineMedium,
            color = FinStreamColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = FinStreamColors.Accent)
                    }
                }
                state.atProfileLimit -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = S(Strings.StringKey.PROFILE_LIMIT_REACHED),
                            style = MaterialTheme.typography.bodyLarge,
                            color = FinStreamColors.TextSecondary,
                        )
                    }
                }
                state.selectableUsers.isNotEmpty() -> {
                    LazyVerticalGrid(
                        modifier = Modifier.fillMaxSize(),
                        columns = GridCells.Adaptive(120.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        items(state.selectableUsers, key = { it.id }) { user ->
                            AddProfilePublicUserTile(
                                user = user,
                                onClick = { onSelectUser(user) },
                            )
                        }
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = S(Strings.StringKey.NO_PUBLIC_ACCOUNTS),
                            style = MaterialTheme.typography.bodyLarge,
                            color = FinStreamColors.TextSecondary,
                        )
                    }
                }
            }
        }
        if (state.showManualLoginSection) {
            AddProfileManualLoginSection(
                state = state,
                onUsernameChange = onUsernameChange,
                onPasswordChange = onPasswordChange,
                onLogin = onManualLogin,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
        }
        state.error?.let { error ->
            Text(
                text = error,
                color = FinStreamColors.Accent,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun AddProfileLoginForm(
    selected: UserDto,
    state: com.finstream.android.core.viewmodel.AddProfileUiState,
    onPasswordChange: (String) -> Unit,
    onBack: () -> Unit,
    onLogin: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FinStreamDimens.ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = selected.name,
            style = MaterialTheme.typography.headlineMedium,
            color = FinStreamColors.TextPrimary,
        )
        if (selected.hasPassword) {
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = { Text(S(Strings.StringKey.PASSWORD)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                singleLine = true,
            )
        }
        Row(
            modifier = Modifier.padding(top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextButton(onClick = onBack) {
                Text(S(Strings.StringKey.BACK))
            }
            androidx.compose.material3.Button(
                onClick = onLogin,
                enabled = !state.isSubmitting,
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
        state.error?.let { error ->
            Text(
                text = error,
                color = FinStreamColors.Accent,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
