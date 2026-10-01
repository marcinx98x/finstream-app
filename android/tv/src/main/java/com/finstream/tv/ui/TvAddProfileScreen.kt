package com.finstream.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.finstream.android.core.viewmodel.AddProfileViewModel
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.UserDto
import com.finstream.ui.screens.AddProfileManualLoginSection
import org.koin.androidx.compose.koinViewModel

@Composable
fun TvAddProfileScreen(
    onBack: () -> Unit,
    onProfileAdded: () -> Unit,
    preselectedUserId: String? = null,
    firstFocusRequester: FocusRequester? = null,
    viewModel: AddProfileViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(preselectedUserId) {
        viewModel.refresh(preselectUserId = preselectedUserId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(3f)
            .background(FinStreamColors.Background),
    ) {
        when (val selected = state.selectedUser) {
            null -> TvAddProfilePicker(
                state = state,
                firstFocusRequester = firstFocusRequester,
                onSelectUser = viewModel::selectUser,
                onUsernameChange = viewModel::updateManualUsername,
                onPasswordChange = viewModel::updatePassword,
                onManualLogin = {
                    if (!state.isSubmitting) {
                        viewModel.loginManualUser(onProfileAdded)
                    }
                },
            )
            else -> TvAddProfileLogin(
                selected = selected,
                state = state,
                firstFocusRequester = firstFocusRequester,
                onPasswordChange = viewModel::updatePassword,
                onBack = viewModel::clearSelectedUser,
                onLogin = {
                    if (!state.isSubmitting) {
                        viewModel.loginSelectedUser(onProfileAdded)
                    }
                },
            )
        }
        if (state.isSubmitting) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = FinStreamColors.Accent)
            }
        }
    }
}

@Composable
private fun TvAddProfilePicker(
    state: com.finstream.android.core.viewmodel.AddProfileUiState,
    firstFocusRequester: FocusRequester?,
    onSelectUser: (UserDto) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onManualLogin: () -> Unit,
) {
    val selectableUsers = state.selectableUsers
    val tileFocusRequesters = remember(selectableUsers.map { it.id }) {
        List(selectableUsers.size) { FocusRequester() }
    }
    val resolvedFirstFocus = when {
        firstFocusRequester != null && selectableUsers.isNotEmpty() -> firstFocusRequester
        tileFocusRequesters.isNotEmpty() -> tileFocusRequesters.first()
        else -> remember { FocusRequester() }
    }

    LaunchedEffect(state.isLoading, selectableUsers.size) {
        if (!state.isLoading && selectableUsers.isNotEmpty()) {
            runCatching { resolvedFirstFocus.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FinStreamDimens.ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                selectableUsers.isNotEmpty() -> {
                    LazyVerticalGrid(
                        modifier = Modifier.fillMaxSize(),
                        columns = GridCells.Adaptive(120.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        itemsIndexed(selectableUsers, key = { _, user -> user.id }) { selectableIndex, user ->
                            val tileFocus = if (selectableIndex == 0 && firstFocusRequester != null) {
                                firstFocusRequester
                            } else {
                                tileFocusRequesters[selectableIndex]
                            }
                            val previousSelectable = selectableUsers.getOrNull(selectableIndex - 1)
                            val nextSelectable = selectableUsers.getOrNull(selectableIndex + 1)
                            val previousFocus = when {
                                selectableIndex <= 0 -> null
                                selectableIndex == 1 && firstFocusRequester != null -> firstFocusRequester
                                previousSelectable != null -> {
                                    val prevIndex = selectableUsers.indexOfFirst { it.id == previousSelectable.id }
                                    if (prevIndex == 0 && firstFocusRequester != null) {
                                        firstFocusRequester
                                    } else {
                                        tileFocusRequesters[prevIndex]
                                    }
                                }
                                else -> null
                            }
                            val nextFocus = nextSelectable?.let { next ->
                                val nextIndex = selectableUsers.indexOfFirst { it.id == next.id }
                                tileFocusRequesters[nextIndex]
                            }
                            TvPublicUserTile(
                                user = user,
                                onClick = { onSelectUser(user) },
                                focusRequester = tileFocus,
                                leftFocusRequester = previousFocus,
                                rightFocusRequester = nextFocus,
                                focusable = true,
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
                            textAlign = TextAlign.Center,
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
                useTvLayout = true,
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
private fun TvAddProfileLogin(
    selected: UserDto,
    state: com.finstream.android.core.viewmodel.AddProfileUiState,
    firstFocusRequester: FocusRequester?,
    onPasswordChange: (String) -> Unit,
    onBack: () -> Unit,
    onLogin: () -> Unit,
) {
    val passwordFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    val loginFocus = remember { FocusRequester() }
    val entryFocus = firstFocusRequester ?: if (selected.hasPassword) passwordFocus else backFocus

    LaunchedEffect(selected.id) {
        runCatching { entryFocus.requestFocus() }
    }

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
                    .fillMaxWidth(0.5f)
                    .padding(top = 24.dp)
                    .focusRequester(passwordFocus)
                    .focusProperties {
                        down = backFocus
                    },
                singleLine = true,
            )
        }
        Row(
            modifier = Modifier.padding(top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HeroPillButton(
                text = S(Strings.StringKey.BACK),
                onClick = onBack,
                focusRequester = backFocus,
                focusPropertiesBlock = {
                    if (selected.hasPassword) {
                        up = passwordFocus
                    }
                    right = loginFocus
                },
                onNavigateNext = {
                    runCatching { loginFocus.requestFocus() }
                    true
                },
            )
            HeroPillButton(
                text = S(Strings.StringKey.LOGIN),
                onClick = onLogin,
                focusRequester = loginFocus,
                focusPropertiesBlock = {
                    up = backFocus
                    left = backFocus
                },
                onNavigatePrevious = {
                    runCatching { backFocus.requestFocus() }
                    true
                },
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

@Composable
private fun TvPublicUserTile(
    user: UserDto,
    onClick: () -> Unit,
    focusable: Boolean,
    focusRequester: FocusRequester? = null,
    leftFocusRequester: FocusRequester? = null,
    rightFocusRequester: FocusRequester? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused && focusable) 1.08f else 1f,
        label = "addProfileTileScale",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .scale(scale)
            .then(
                if (focusable && focusRequester != null) {
                    Modifier
                        .focusRequester(focusRequester)
                        .focusProperties {
                            leftFocusRequester?.let { left = it }
                            rightFocusRequester?.let { right = it }
                        }
                        .focusableClickable(
                            onClick = onClick,
                            interactionSource = interactionSource,
                        )
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(
                    if (isFocused && focusable) {
                        FinStreamColors.TextPrimary
                    } else {
                        FinStreamColors.Accent
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = user.name.take(1).uppercase(),
                style = MaterialTheme.typography.headlineLarge,
                color = if (isFocused && focusable) {
                    FinStreamColors.ButtonPrimaryText
                } else {
                    FinStreamColors.TextPrimary
                },
            )
        }
        Text(
            text = user.name,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isFocused && focusable) {
                FinStreamColors.TextPrimary
            } else {
                FinStreamColors.TextSecondary
            },
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
