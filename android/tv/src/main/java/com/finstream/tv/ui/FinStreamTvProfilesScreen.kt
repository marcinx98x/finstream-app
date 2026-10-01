package com.finstream.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.finstream.android.core.viewmodel.ProfilesViewModel
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.repository.AuthRepository
import com.finstream.tv.BuildConfig
import com.finstream.tv.R
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private val ProfileAvatarSmall = 40.dp
private val ProfileAvatarFocused = 56.dp
private val ProfileRowMinHeight = 64.dp
private val ProfileEditIconSize = 24.dp
private val ProfileFocusRingExtra = 4.dp
private val ProfileSideGap = 12.dp
private val ProfileListGap = 8.dp
private val PromoLogoMaxHeight = 72.dp
private val PromoLogoMaxWidth = 320.dp
private const val ProfileVisibleSlotCount = 5
// Stala wysokosc na 5 slotow: przy mniejszej liczbie profili zostaje puste miejsce;
// wiersz "+" moze wymagac przewiniecia w dol.
private val ProfileListViewportHeight =
    ProfileRowMinHeight * ProfileVisibleSlotCount + ProfileListGap * (ProfileVisibleSlotCount - 1)
// Room for edit icon + gap left of the focused avatar.
private val ProfileEditSlotWidth = ProfileSideGap + ProfileEditIconSize
private val ProfileAvatarCenterX = ProfileEditSlotWidth + ProfileAvatarFocused / 2
private val ProfileAvatarCornerRadius = 5.dp
private val ProfileFocusedLabelSize = 18.sp
private val ProfileAddLabelSize = 28.sp
private val ProfileInitialFocusedSize = 26.sp
private val ProfileInitialUnfocusedSize = 16.sp

@Composable
fun FinStreamTvProfilesScreen(
    allowBack: Boolean,
    onBack: () -> Unit,
    onProfileSelected: () -> Unit,
    onAddProfile: (userId: String?) -> Unit,
    onEditProfile: (String) -> Unit,
    onProfileRemoved: (wasActiveProfile: Boolean) -> Unit = {},
    profileReloadKey: Int = 0,
    viewModel: ProfilesViewModel = koinViewModel(),
    authRepository: AuthRepository = koinInject(),
) {
    val state by viewModel.uiState.collectAsState()
    val activeSession by authRepository.session.collectAsState()
    var pendingEditUserId by remember { mutableStateOf<String?>(null) }

    val savedCount = state.profiles.size
    val showAddRow = state.canAddProfile
    val addRowIndex = savedCount
    val listRowCount = savedCount + if (showAddRow) 1 else 0
    val rowIdentity = buildList {
        state.profiles.forEach { add("saved_${it.userId}_${it.serverUrl}") }
        if (showAddRow) add("add_profile")
    }

    val rowAvatarFocusRequesters = remember(rowIdentity) {
        List(listRowCount) { FocusRequester() }
    }
    val profileEditFocusRequesters = remember(state.profiles.map { "${it.userId}_${it.serverUrl}" }) {
        List(savedCount) { FocusRequester() }
    }
    val listState = rememberLazyListState()
    var focusedRowIndex by remember { mutableIntStateOf(0) }
    var showExitConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(profileReloadKey) {
        if (profileReloadKey > 0) {
            viewModel.refresh()
        }
    }

    LaunchedTvColumnFocusScrollEffect(
        listState = listState,
        focusedIndex = focusedRowIndex,
    )

    BackHandler(enabled = allowBack) {
        onBack()
    }

    // Cold start: Back should confirm exit instead of finishing the Activity (#23).
    BackHandler(enabled = !allowBack && !showExitConfirm) {
        showExitConfirm = true
    }

    BackHandler(enabled = showExitConfirm) {
        showExitConfirm = false
    }

    LaunchedEffect(state.isLoading, rowIdentity, allowBack, activeSession?.user?.id) {
        if (!state.isLoading && listRowCount > 0) {
            kotlinx.coroutines.delay(1)
            val initialIndex = if (allowBack) {
                state.profiles.indexOfFirst { it.userId == activeSession?.user?.id }
                    .takeIf { it >= 0 }
                    ?: 0
            } else {
                0
            }
            focusedRowIndex = initialIndex
            runCatching { rowAvatarFocusRequesters[initialIndex].requestFocus() }
        }
    }

    LaunchedEffect(pendingEditUserId) {
        val userId = pendingEditUserId ?: return@LaunchedEffect
        pendingEditUserId = null
        kotlinx.coroutines.delay(1)
        onEditProfile(userId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        if (state.promoBackdropUrl != null) {
            AsyncImage(
                model = state.promoBackdropUrl,
                contentDescription = state.promoTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                FinStreamColors.Background.copy(alpha = 0.92f),
                                FinStreamColors.Background.copy(alpha = 0.55f),
                                FinStreamColors.Background.copy(alpha = 0.35f),
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.45f),
                                0.35f to Color.Transparent,
                                0.75f to Color.Black.copy(alpha = 0.35f),
                                1.0f to FinStreamColors.Background.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(FinStreamDimens.ScreenPadding),
            horizontalAlignment = Alignment.Start,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_finstream_logo),
                contentDescription = S(Strings.StringKey.APP_NAME),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(20.dp)
                    .padding(top = 24.dp),
            )
            Text(
                text = S(Strings.StringKey.WHO_IS_WATCHING),
                style = MaterialTheme.typography.titleMedium,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
            )

            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinStreamColors.Accent,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }

            if (state.isLoading && state.profiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = FinStreamColors.Accent)
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(ProfileListGap),
                    modifier = Modifier
                        .height(ProfileListViewportHeight)
                        .fillMaxWidth(),
                ) {
                    itemsIndexed(
                        items = state.profiles,
                        key = { _, profile -> "${profile.userId}_${profile.serverUrl}" },
                    ) { index, profile ->
                        FinStreamTvProfileListRow(
                            name = profile.userName,
                            imageUrl = authRepository.profileImageUrl(profile),
                            isRowFocused = focusedRowIndex == index,
                            avatarFocusRequester = rowAvatarFocusRequesters[index],
                            editFocusRequester = profileEditFocusRequesters[index],
                            upFocusRequester = rowAvatarFocusRequesters.getOrNull(index - 1),
                            downFocusRequester = rowAvatarFocusRequesters.getOrNull(index + 1),
                            onAvatarFocusChanged = { focused ->
                                if (focused) focusedRowIndex = index
                            },
                            onEditFocusChanged = { focused ->
                                if (focused) focusedRowIndex = index
                            },
                            onSelectProfile = {
                                if (state.isLoading || state.isRemoving || state.isSwitching) return@FinStreamTvProfileListRow
                                viewModel.selectProfile(
                                    profile = profile,
                                    onSuccess = onProfileSelected,
                                )
                            },
                            onEditProfile = { pendingEditUserId = profile.userId },
                        )
                    }
                    if (showAddRow) {
                        item(key = "add_profile") {
                            FinStreamTvAddProfileListRow(
                                isRowFocused = focusedRowIndex == addRowIndex,
                                focusRequester = rowAvatarFocusRequesters[addRowIndex],
                                upFocusRequester = rowAvatarFocusRequesters.getOrNull(addRowIndex - 1),
                                onFocusChanged = { focused ->
                                    if (focused) focusedRowIndex = addRowIndex
                                },
                                onClick = { onAddProfile(null) },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
            }

            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
            )
        }

        state.promoLogoUrl?.let { logoUrl ->
            AsyncImage(
                model = logoUrl,
                contentDescription = state.promoTitle,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomEnd,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(FinStreamDimens.ScreenPadding)
                    .padding(bottom = 16.dp)
                    .heightIn(max = PromoLogoMaxHeight)
                    .widthIn(max = PromoLogoMaxWidth),
            )
        }

        TvExitConfirmDialog(
            visible = showExitConfirm,
            onDismiss = { showExitConfirm = false },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun FinStreamTvProfileListRow(
    name: String,
    imageUrl: String?,
    isRowFocused: Boolean,
    avatarFocusRequester: FocusRequester,
    editFocusRequester: FocusRequester,
    upFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    onAvatarFocusChanged: (Boolean) -> Unit,
    onEditFocusChanged: (Boolean) -> Unit,
    onSelectProfile: () -> Unit,
    onEditProfile: () -> Unit,
) {
    val avatarInteractionSource = remember { MutableInteractionSource() }
    val editInteractionSource = remember { MutableInteractionSource() }
    val isEditFocused by editInteractionSource.collectIsFocusedAsState()
    val avatarSize by animateDpAsState(
        targetValue = if (isRowFocused) ProfileAvatarFocused else ProfileAvatarSmall,
        label = "profileAvatarSize",
    )
    val focusFrameSize = avatarSize + if (isRowFocused) ProfileFocusRingExtra else 0.dp
    val avatarFrameStart = ProfileAvatarCenterX - focusFrameSize / 2

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ProfileRowMinHeight),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = avatarFrameStart)
                .focusRequester(avatarFocusRequester)
                .focusProperties {
                    if (isRowFocused) {
                        left = editFocusRequester
                    }
                    upFocusRequester?.let { up = it }
                    downFocusRequester?.let { down = it }
                }
                .focusableClickable(
                    onClick = onSelectProfile,
                    interactionSource = avatarInteractionSource,
                    onFocusChanged = onAvatarFocusChanged,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(focusFrameSize)
                    .then(
                        if (isRowFocused) {
                            Modifier
                                .border(
                                    2.dp,
                                    FinStreamColors.TextPrimary,
                                    RoundedCornerShape(ProfileAvatarCornerRadius),
                                )
                                .padding(3.dp)
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                FinStreamProfileAvatar(
                    size = avatarSize,
                    imageUrl = imageUrl,
                    name = name,
                    cornerRadius = ProfileAvatarCornerRadius,
                    initialFontSize = if (isRowFocused) ProfileInitialFocusedSize else ProfileInitialUnfocusedSize,
                )
            }
        }

        if (isRowFocused) {
            val editStart = (
                ProfileAvatarCenterX - avatarSize / 2 - ProfileSideGap - ProfileEditIconSize
                ).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = editStart)
                    .size(ProfileEditIconSize)
                    .clip(RoundedCornerShape(ProfileAvatarCornerRadius))
                    .then(
                        if (isEditFocused) {
                            Modifier.border(
                                2.dp,
                                FinStreamColors.TextPrimary,
                                RoundedCornerShape(ProfileAvatarCornerRadius),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .focusRequester(editFocusRequester)
                    .focusProperties {
                        right = avatarFocusRequester
                        upFocusRequester?.let { up = it }
                        downFocusRequester?.let { down = it }
                    }
                    .focusableClickable(
                        onClick = onEditProfile,
                        interactionSource = editInteractionSource,
                        onFocusChanged = onEditFocusChanged,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = S(Strings.StringKey.EDIT_PROFILE),
                    tint = if (isEditFocused) {
                        FinStreamColors.TextPrimary
                    } else {
                        FinStreamColors.TextSecondary
                    },
                    modifier = Modifier.size(18.dp),
                )
            }

            Text(
                text = name,
                fontSize = ProfileFocusedLabelSize,
                fontWeight = FontWeight.Bold,
                color = FinStreamColors.TextPrimary,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = ProfileAvatarCenterX + avatarSize / 2 + ProfileSideGap),
            )
        }
    }
}

@Composable
private fun FinStreamTvAddProfileListRow(
    isRowFocused: Boolean,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester?,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val avatarSize by animateDpAsState(
        targetValue = if (isRowFocused) ProfileAvatarFocused else ProfileAvatarSmall,
        label = "addProfileAvatarSize",
    )
    val focusFrameSize = avatarSize + if (isRowFocused) ProfileFocusRingExtra else 0.dp
    val avatarFrameStart = ProfileAvatarCenterX - focusFrameSize / 2

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ProfileRowMinHeight),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = avatarFrameStart)
                .focusRequester(focusRequester)
                .focusProperties {
                    upFocusRequester?.let { up = it }
                }
                .focusableClickable(
                    onClick = onClick,
                    interactionSource = interactionSource,
                    onFocusChanged = onFocusChanged,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(focusFrameSize)
                    .then(
                        if (isRowFocused) {
                            Modifier
                                .border(
                                    2.dp,
                                    FinStreamColors.TextPrimary,
                                    RoundedCornerShape(ProfileAvatarCornerRadius),
                                )
                                .padding(3.dp)
                        } else {
                            Modifier
                        },
                    )
                    .clip(RoundedCornerShape(ProfileAvatarCornerRadius))
                    .background(FinStreamColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    fontSize = ProfileAddLabelSize,
                    color = FinStreamColors.TextSecondary,
                )
            }
        }

        if (isRowFocused) {
            Text(
                text = S(Strings.StringKey.ADD_PROFILE),
                fontSize = ProfileFocusedLabelSize,
                fontWeight = FontWeight.Bold,
                color = FinStreamColors.TextPrimary,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = ProfileAvatarCenterX + avatarSize / 2 + ProfileSideGap),
            )
        }
    }
}
