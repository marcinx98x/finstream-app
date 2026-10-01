package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.EditProfileViewModel
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.ParentalRatingSettings
import com.finstream.ui.components.RemoveProfileConfirmDialog
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun EditProfileScreen(
    userId: String,
    onBack: () -> Unit,
    onSaved: (affectsActiveProfile: Boolean) -> Unit,
    onDeleted: (wasActiveProfile: Boolean) -> Unit,
    useTvLayout: Boolean = false,
) {
    val viewModel: EditProfileViewModel = koinViewModel(key = "edit_profile_$userId") {
        parametersOf(userId)
    }
    val state by viewModel.uiState.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val backFocusRequester = remember { FocusRequester() }
    val saveFocusRequester = remember { FocusRequester() }
    val childProfileFocusRequester = remember { FocusRequester() }
    val blockUnratedFocusRequester = remember { FocusRequester() }
    val deleteFocusRequester = remember { FocusRequester() }
    val ageOptions = remember { ParentalRatingSettings.ageOptions.filterNotNull() }
    val ageFocusRequesters = remember { List(ageOptions.size) { FocusRequester() } }
    val firstAgeFocusRequester = ageFocusRequesters.firstOrNull() ?: blockUnratedFocusRequester
    val lastAgeFocusRequester = ageFocusRequesters.lastOrNull() ?: blockUnratedFocusRequester

    LaunchedEffect(state.isLoading, state.canEdit, useTvLayout) {
        if (useTvLayout && !state.isLoading) {
            delay(1)
            runCatching {
                if (state.canEdit) {
                    backFocusRequester.requestFocus()
                } else {
                    deleteFocusRequester.requestFocus()
                }
            }
        }
    }

    LaunchedEffect(state.isChildProfile, useTvLayout, state.canEdit) {
        if (useTvLayout && state.canEdit && !state.isChildProfile) {
            delay(1)
            runCatching { childProfileFocusRequester.requestFocus() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!useTvLayout) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                .background(FinStreamColors.Background)
                .padding(FinStreamDimens.ScreenPadding),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (useTvLayout) {
                    HeroPillButton(
                        text = S(Strings.StringKey.BACK),
                        onClick = onBack,
                        focusRequester = backFocusRequester,
                        focusPropertiesBlock = {
                            down = if (state.canEdit) childProfileFocusRequester else deleteFocusRequester
                        },
                        onNavigateNext = {
                            if (state.canEdit && !state.isLoading) {
                                runCatching { saveFocusRequester.requestFocus() }
                            }
                            true
                        },
                    )
                } else {
                    TextButton(onClick = onBack, enabled = !state.isDeleting) {
                        Text(S(Strings.StringKey.BACK))
                    }
                }

                if (state.canEdit && !state.isLoading) {
                    if (useTvLayout) {
                        HeroPillButton(
                            text = S(Strings.StringKey.SAVE),
                            onClick = {
                                if (!state.isSaving && !state.isDeleting) {
                                    viewModel.save(onSaved)
                                }
                            },
                            focusRequester = saveFocusRequester,
                            focusPropertiesBlock = {
                                down = childProfileFocusRequester
                            },
                            onNavigatePrevious = {
                                runCatching { backFocusRequester.requestFocus() }
                                true
                            },
                        )
                    } else {
                        Button(
                            onClick = { viewModel.save(onSaved) },
                            enabled = !state.isSaving && !state.isDeleting,
                        ) {
                            Text(S(Strings.StringKey.SAVE))
                        }
                    }
                }
            }

            if (state.isLoading) {
                BoxLoading()
                return@Column
            }

            Text(
                text = S(Strings.StringKey.EDIT_PROFILE),
                style = MaterialTheme.typography.headlineMedium,
                color = FinStreamColors.TextPrimary,
            )
            Text(
                text = state.profileName,
                style = MaterialTheme.typography.titleLarge,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
            )

            if (!state.canEdit) {
                Text(
                    text = S(Strings.StringKey.PARENTAL_ADMIN_REQUIRED),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FinStreamColors.TextSecondary,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            } else if (useTvLayout) {
                EditProfileCheckboxRow(
                    checked = state.isChildProfile,
                    label = S(Strings.StringKey.CHILD_PROFILE),
                    enabled = !state.isSaving && !state.isDeleting,
                    focusRequester = childProfileFocusRequester,
                    upFocusRequester = saveFocusRequester,
                    downFocusRequester = if (state.isChildProfile) {
                        firstAgeFocusRequester
                    } else {
                        deleteFocusRequester
                    },
                    onClick = {
                        if (state.isChildProfile) {
                            runCatching { childProfileFocusRequester.requestFocus() }
                        }
                        viewModel.setChildProfile(!state.isChildProfile)
                    },
                )

                Column(
                    modifier = Modifier.alpha(if (state.isChildProfile) 1f else 0f),
                ) {
                    Text(
                        text = S(Strings.StringKey.AGE_RATING),
                        style = MaterialTheme.typography.titleMedium,
                        color = FinStreamColors.TextPrimary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                    TvAgeRatingPicker(
                        selectedAge = state.selectedMaxAge,
                        enabled = state.isChildProfile && !state.isSaving && !state.isDeleting,
                        focusEnabled = state.isChildProfile,
                        onAgeSelected = viewModel::setMaxAge,
                        ageOptions = ageOptions,
                        focusRequesters = ageFocusRequesters,
                        upFocusRequester = childProfileFocusRequester,
                        downFocusRequester = blockUnratedFocusRequester,
                    )

                    EditProfileCheckboxRow(
                        checked = state.blockUnrated,
                        label = S(Strings.StringKey.BLOCK_UNRATED),
                        enabled = state.isChildProfile && !state.isSaving && !state.isDeleting,
                        focusEnabled = state.isChildProfile,
                        focusRequester = blockUnratedFocusRequester,
                        upFocusRequester = lastAgeFocusRequester,
                        downFocusRequester = deleteFocusRequester,
                        onClick = { viewModel.setBlockUnrated(!state.blockUnrated) },
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = S(Strings.StringKey.CHILD_PROFILE),
                        style = MaterialTheme.typography.bodyLarge,
                        color = FinStreamColors.TextPrimary,
                    )
                    Switch(
                        checked = state.isChildProfile,
                        onCheckedChange = viewModel::setChildProfile,
                        enabled = !state.isSaving && !state.isDeleting,
                    )
                }

                if (state.isChildProfile) {
                    Text(
                        text = S(Strings.StringKey.AGE_RATING),
                        style = MaterialTheme.typography.titleMedium,
                        color = FinStreamColors.TextPrimary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                    MobileAgeRatingPicker(
                        selectedAge = state.selectedMaxAge,
                        enabled = !state.isSaving && !state.isDeleting,
                        onAgeSelected = viewModel::setMaxAge,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = S(Strings.StringKey.BLOCK_UNRATED),
                            style = MaterialTheme.typography.bodyLarge,
                            color = FinStreamColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = state.blockUnrated,
                            onCheckedChange = viewModel::setBlockUnrated,
                            enabled = !state.isSaving && !state.isDeleting,
                        )
                    }
                }
            }

            if (state.isSaving) {
                CircularProgressIndicator(
                    color = FinStreamColors.Accent,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 24.dp),
                )
            }

            state.error?.let { error ->
                Text(
                    text = error,
                    color = FinStreamColors.Accent,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (useTvLayout) {
                HeroPillButton(
                    text = S(Strings.StringKey.REMOVE_PROFILE),
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    focusRequester = deleteFocusRequester,
                    focusPropertiesBlock = {
                        up = when {
                            state.canEdit && state.isChildProfile -> blockUnratedFocusRequester
                            state.canEdit -> childProfileFocusRequester
                            else -> backFocusRequester
                        }
                    },
                )
            } else {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !state.isDeleting,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = S(Strings.StringKey.REMOVE_PROFILE),
                        color = FinStreamColors.Accent,
                    )
                }
            }
        }

        RemoveProfileConfirmDialog(
            visible = showDeleteConfirm,
            profileName = state.profileName,
            onConfirm = {
                viewModel.deleteProfile(onDeleted)
            },
            onDismiss = { showDeleteConfirm = false },
            useTvLayout = useTvLayout,
            isLoading = state.isDeleting,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun EditProfileCheckboxRow(
    checked: Boolean,
    label: String,
    enabled: Boolean,
    focusEnabled: Boolean = true,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .focusRequester(focusRequester)
            .focusProperties {
                up = upFocusRequester
                down = downFocusRequester
                canFocus = focusEnabled
            }
            .focusableClickable(
                onClick = {
                    if (enabled) onClick()
                },
                interactionSource = interactionSource,
            ),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = false,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
        )
    }
}

@Composable
private fun TvAgeRatingPicker(
    selectedAge: Int?,
    enabled: Boolean,
    focusEnabled: Boolean,
    onAgeSelected: (Int?) -> Unit,
    ageOptions: List<Int>,
    focusRequesters: List<FocusRequester>,
    upFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        itemsIndexed(ageOptions, key = { _, age -> age }) { index, age ->
            val selected = selectedAge == age
            val interactionSource = remember { MutableInteractionSource() }
            val isFocused by interactionSource.collectIsFocusedAsState()
            val focusRequester = focusRequesters.getOrElse(index) { FocusRequester() }

            Text(
                text = ParentalRatingSettings.ageLabel(age),
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) FinStreamColors.ButtonPrimaryText else FinStreamColors.TextPrimary,
                modifier = Modifier
                    .focusRequester(focusRequester)
                    .focusProperties {
                        up = upFocusRequester
                        down = downFocusRequester
                        canFocus = focusEnabled
                        focusRequesters.getOrNull(index - 1)?.let { left = it }
                        focusRequesters.getOrNull(index + 1)?.let { right = it }
                    }
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (selected) FinStreamColors.Accent else FinStreamColors.SurfaceElevated,
                    )
                    .then(
                        if (selected) {
                            Modifier.border(2.dp, FinStreamColors.TextPrimary, MaterialTheme.shapes.small)
                        } else {
                            Modifier
                        },
                    )
                    .focusableClickable(
                        onClick = {
                            if (enabled) onAgeSelected(age)
                        },
                        interactionSource = interactionSource,
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobileAgeRatingPicker(
    selectedAge: Int?,
    enabled: Boolean,
    onAgeSelected: (Int?) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ParentalRatingSettings.ageOptions.filterNotNull().forEach { age ->
            val selected = selectedAge == age
            Text(
                text = ParentalRatingSettings.ageLabel(age),
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) FinStreamColors.ButtonPrimaryText else FinStreamColors.TextPrimary,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (selected) FinStreamColors.Accent else FinStreamColors.SurfaceElevated,
                    )
                    .then(
                        if (selected) {
                            Modifier.border(2.dp, FinStreamColors.TextPrimary, MaterialTheme.shapes.small)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(enabled = enabled) { onAgeSelected(age) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun BoxLoading() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = FinStreamColors.Accent)
    }
}
