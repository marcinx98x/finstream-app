package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.AsyncImage
import com.finstream.android.core.viewmodel.ProfilesViewModel
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.session.SavedProfile
import com.finstream.ui.components.ProfileAvatarImage
import com.finstream.ui.components.RemoveProfileConfirmDialog
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private val ProfileAvatarCornerRadius = 8.dp
private val ProfileActionIconSize = 36.dp
private val PanelTopRadius = 52.dp

@Composable
private fun ProfilePickerRow(
    horizontalGap: Dp,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top,
    ) {
        content()
    }
}

@Composable
fun ProfilesScreen(
    onProfileSelected: () -> Unit,
    onAddProfile: (userId: String?) -> Unit,
    onEditProfile: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onProfileRemoved: (wasActiveProfile: Boolean) -> Unit = {},
    onExitAppRequest: () -> Unit = {},
    profileReloadKey: Int = 0,
    useLargeTiles: Boolean = false,
    viewModel: ProfilesViewModel = koinViewModel(),
    authRepository: AuthRepository = koinInject(),
) {
    val state by viewModel.uiState.collectAsState()
    val canAccessSettings = authRepository.canAccessAppSettings()
    var editMode by remember { mutableStateOf(false) }
    var profilePendingDelete by remember { mutableStateOf<SavedProfile?>(null) }
    val avatarSize = if (useLargeTiles) 112.dp else 88.dp
    val actionTileSize = if (useLargeTiles) 72.dp else 56.dp

    BackHandler(onBack = onExitAppRequest)

    LaunchedEffect(profileReloadKey) {
        if (profileReloadKey > 0) {
            viewModel.refresh()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.refresh()
    }

    Box(modifier = Modifier.fillMaxSize().background(FinStreamColors.Background)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val heroFraction = if (useLargeTiles) 0.58f else 0.62f
            val heroHeight = maxHeight * heroFraction

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .align(Alignment.TopCenter),
            ) {
                if (state.promoBackdropUrl != null) {
                    key(state.promoBackdropUrl) {
                        AsyncImage(
                            model = state.promoBackdropUrl,
                            contentDescription = state.promoTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(FinStreamColors.SurfaceElevated),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.12f),
                                    0.40f to Color.Transparent,
                                    0.70f to Color.Black.copy(alpha = 0.45f),
                                    0.88f to Color.Black.copy(alpha = 0.78f),
                                    1.0f to FinStreamColors.Background,
                                ),
                            ),
                        ),
                )
            }

            // The panel overlaps the hero, so the logo must be laid out above it rather than pinned to the hero bottom.
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.weight(1f))
                val logoUrl = state.promoLogoUrl
                if (logoUrl != null) {
                    AsyncImage(
                        model = logoUrl,
                        contentDescription = state.promoTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 16.dp)
                            .heightIn(max = if (useLargeTiles) 80.dp else 64.dp)
                            .widthIn(max = if (useLargeTiles) 320.dp else 240.dp)
                            .fillMaxWidth(),
                    )
                } else {
                    state.promoTitle?.let { title ->
                        Text(
                            text = title,
                            color = FinStreamColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (useLargeTiles) 36.sp else 28.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 16.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .clip(RoundedCornerShape(topStart = PanelTopRadius, topEnd = PanelTopRadius))
                        .background(FinStreamColors.Background.copy(alpha = 0.96f))
                        .navigationBarsPadding()
                        .padding(top = 20.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = S(Strings.StringKey.CHOOSE_YOUR_PROFILE),
                        style = MaterialTheme.typography.titleMedium,
                        color = FinStreamColors.TextPrimary,
                        textAlign = TextAlign.Center,
                    )

                    state.error?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = FinStreamColors.Accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                                .fillMaxWidth(),
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (state.isLoading && state.profiles.isEmpty()) {
                        CircularProgressIndicator(color = FinStreamColors.Accent)
                    } else {
                        val hGap = if (useLargeTiles) 28.dp else 20.dp
                        val vGap = if (useLargeTiles) 28.dp else 20.dp
                        val firstRow = state.profiles.take(3)
                        val secondRowProfiles = state.profiles.drop(3)
                        val showEdit = state.profiles.isNotEmpty() || state.canAddProfile

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(vGap),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (firstRow.isNotEmpty()) {
                                ProfilePickerRow(
                                    horizontalGap = hGap,
                                ) {
                                    firstRow.forEach { profile ->
                                        ProfileAvatar(
                                            profile = profile,
                                            imageUrl = authRepository.profileImageUrl(profile),
                                            avatarSize = avatarSize,
                                            editMode = editMode,
                                            onSelectProfile = {
                                                if (state.isLoading || state.isRemoving || state.isSwitching) {
                                                    return@ProfileAvatar
                                                }
                                                viewModel.selectProfile(profile, onProfileSelected)
                                            },
                                            onEditProfile = { onEditProfile(profile.userId) },
                                            onDeleteProfile = { profilePendingDelete = profile },
                                        )
                                    }
                                }
                            }

                            if (secondRowProfiles.isNotEmpty() || state.canAddProfile || showEdit) {
                                ProfilePickerRow(horizontalGap = hGap) {
                                    secondRowProfiles.forEach { profile ->
                                        ProfileAvatar(
                                            profile = profile,
                                            imageUrl = authRepository.profileImageUrl(profile),
                                            avatarSize = avatarSize,
                                            editMode = editMode,
                                            onSelectProfile = {
                                                if (state.isLoading || state.isRemoving || state.isSwitching) {
                                                    return@ProfileAvatar
                                                }
                                                viewModel.selectProfile(profile, onProfileSelected)
                                            },
                                            onEditProfile = { onEditProfile(profile.userId) },
                                            onDeleteProfile = { profilePendingDelete = profile },
                                        )
                                    }
                                    if (state.canAddProfile) {
                                        ProfileActionTile(
                                            size = actionTileSize,
                                            icon = Icons.Default.Add,
                                            label = S(Strings.StringKey.ADD),
                                            onClick = { onAddProfile(null) },
                                        )
                                    }
                                    if (showEdit) {
                                        ProfileActionTile(
                                            size = actionTileSize,
                                            icon = Icons.Default.Edit,
                                            label = if (editMode) {
                                                S(Strings.StringKey.DONE_EDITING)
                                            } else {
                                                S(Strings.StringKey.EDIT)
                                            },
                                            onClick = { editMode = !editMode },
                                            highlighted = editMode,
                                        )
                                    }
                                }
                            }
                        }

                        if (canAccessSettings) {
                            Text(
                                text = S(Strings.StringKey.SETTINGS),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FinStreamColors.TextSecondary,
                                modifier = Modifier
                                    .padding(top = 16.dp)
                                    .clickable(onClick = onOpenSettings),
                            )
                        }
                    }
                }
            }
        }

        RemoveProfileConfirmDialog(
            visible = profilePendingDelete != null,
            profileName = profilePendingDelete?.userName.orEmpty(),
            onConfirm = {
                val profile = profilePendingDelete ?: return@RemoveProfileConfirmDialog
                viewModel.removeProfile(profile) { wasActive ->
                    profilePendingDelete = null
                    onProfileRemoved(wasActive)
                }
            },
            onDismiss = { profilePendingDelete = null },
            isLoading = state.isRemoving,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ProfileActionTile(
    size: Dp,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(ProfileAvatarCornerRadius))
                .background(
                    if (highlighted) FinStreamColors.SurfaceElevated.copy(alpha = 0.9f)
                    else FinStreamColors.SurfaceElevated.copy(alpha = 0.55f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = FinStreamColors.TextPrimary,
                modifier = Modifier.size(size * 0.45f),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = FinStreamColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun ProfileAvatar(
    profile: SavedProfile,
    imageUrl: String?,
    avatarSize: Dp,
    editMode: Boolean,
    onSelectProfile: () -> Unit,
    onEditProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(avatarSize + 8.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            ProfileAvatarImage(
                size = avatarSize,
                imageUrl = imageUrl,
                name = profile.userName,
                cornerRadius = ProfileAvatarCornerRadius,
                modifier = if (!editMode) {
                    Modifier.clickable(onClick = onSelectProfile)
                } else {
                    Modifier
                },
            )
            if (editMode) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp),
                ) {
                    ProfileActionIcon(
                        icon = Icons.Default.Edit,
                        contentDescription = S(Strings.StringKey.EDIT_PROFILE),
                        onClick = onEditProfile,
                    )
                    ProfileActionIcon(
                        icon = Icons.Default.Delete,
                        contentDescription = S(Strings.StringKey.REMOVE_PROFILE),
                        onClick = onDeleteProfile,
                    )
                }
            }
        }

        Text(
            text = profile.userName,
            style = MaterialTheme.typography.bodyMedium,
            color = FinStreamColors.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun ProfileActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(ProfileActionIconSize)
            .clip(CircleShape)
            .background(FinStreamColors.SurfaceElevated)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = FinStreamColors.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

