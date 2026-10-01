package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.finstream.android.core.download.DownloadRepository
import com.finstream.android.core.viewmodel.BrowseViewModel
import com.finstream.android.core.viewmodel.ProfilesViewModel
import com.finstream.designsystem.components.FinStreamDownloadIcon
import com.finstream.designsystem.components.PosterCard
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.resolveDetailNavigationTarget
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.session.SavedProfile
import com.finstream.ui.components.lazyBottomContentPadding
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyListScreen(
    onItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onSearchClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onSwitchProfile: () -> Unit,
    onAddProfile: (userId: String?) -> Unit = {},
    onProfileSwitched: () -> Unit = {},
    contentReloadKey: Int = 0,
    useLargeTiles: Boolean = false,
    viewModel: BrowseViewModel = koinViewModel(),
    profilesViewModel: ProfilesViewModel = koinViewModel(),
    authRepository: AuthRepository = koinInject(),
    downloadRepository: DownloadRepository = koinInject(),
) {
    val state by viewModel.uiState.collectAsState()
    val appLanguage by Strings.languageFlow.collectAsState()
    val profilesState by profilesViewModel.uiState.collectAsState()
    val session by authRepository.session.collectAsState()
    val showDownloadsEntry by downloadRepository.showDownloadsEntry.collectAsState()
    val profileImageUrl = authRepository.currentProfileImageUrl()
    val profileName = session?.user?.name ?: ""
    val currentUserId = session?.user?.id
    val sidePad = if (useLargeTiles) FinStreamDimens.TabletSidePadding else FinStreamDimens.ScreenPadding
    val posterWidth = if (useLargeTiles) FinStreamDimens.TabletPosterWidth else FinStreamDimens.PosterWidth

    LaunchedEffect(Unit) { viewModel.load(BrowseSection.MyList) }
    LaunchedEffect(contentReloadKey) { viewModel.onReloadKey(contentReloadKey) }

    var showProfileSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    LaunchedEffect(showProfileSheet) {
        if (showProfileSheet) {
            profilesViewModel.refresh()
        }
    }

    val otherProfiles = remember(profilesState.profiles, currentUserId) {
        profilesState.profiles.filter { it.userId != currentUserId }
    }

    fun hideSheet(then: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            showProfileSheet = false
            then()
        }
    }

    if (showProfileSheet) {
        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF1A1A1A),
            dragHandle = null,
        ) {
            ProfileBottomSheetContent(
                modifier = Modifier.fillMaxHeight(),
                profileName = profileName,
                profileImageUrl = profileImageUrl,
                otherProfiles = otherProfiles,
                canAddProfile = profilesState.canAddProfile,
                profileImageUrlFor = authRepository::profileImageUrl,
                useLargeTiles = useLargeTiles,
                onClose = { hideSheet() },
                onSelectProfile = { profile ->
                    profilesViewModel.selectProfile(
                        profile = profile,
                        onSuccess = {
                            hideSheet { onProfileSwitched() }
                        },
                    )
                },
                onAddProfile = { userId -> hideSheet { onAddProfile(userId) } },
                onManageProfiles = { hideSheet { onSwitchProfile() } },
                onOpenSettings = { hideSheet { onOpenSettings() } },
                onSignOut = { hideSheet { onSwitchProfile() } },
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = sidePad, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable { showProfileSheet = true },
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(FinStreamColors.SurfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    if (profileImageUrl != null) {
                        AsyncImage(
                            model = profileImageUrl,
                            contentDescription = profileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = FinStreamColors.TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Text(
                    text = profileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = FinStreamColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 10.dp),
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = FinStreamColors.TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (showDownloadsEntry) {
                IconButton(onClick = onOpenDownloads) {
                    FinStreamDownloadIcon(
                        size = 24.dp,
                        tint = FinStreamColors.TextPrimary,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = lazyBottomContentPadding(extra = 0.dp),
        ) {
            if (showDownloadsEntry) {
                item(key = "downloads_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = sidePad, vertical = 8.dp)
                            .clip(RoundedCornerShape(FinStreamDimens.DownloadsBannerCorner))
                            .background(FinStreamColors.SurfaceElevated)
                            .clickable(onClick = onOpenDownloads)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FinStreamDownloadIcon(
                            size = 28.dp,
                            tint = FinStreamColors.TextPrimary,
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = S(Strings.StringKey.DOWNLOADS),
                                style = MaterialTheme.typography.titleSmall,
                                color = FinStreamColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = S(Strings.StringKey.DOWNLOADS_SUBTITLE),
                                style = MaterialTheme.typography.bodySmall,
                                color = FinStreamColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = FinStreamColors.TextSecondary,
                        )
                    }
                }
            }

            val data = state.data
            if (data != null) {
                data.rows.forEach { row ->
                    item(key = "row_header_${row.id}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = sidePad,
                                    end = sidePad,
                                    top = 16.dp,
                                    bottom = 8.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = remember(appLanguage, row.id, row.titleKey, row.displayTitle) {
                                    viewModel.rowTitle(row)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = FinStreamColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = S(Strings.StringKey.VIEW_ALL),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FinStreamColors.TextSecondary,
                            )
                        }
                    }
                    item(key = "row_content_${row.id}") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(
                                if (useLargeTiles) FinStreamDimens.TabletPosterRowSpacing
                                else 8.dp,
                            ),
                            modifier = Modifier.padding(horizontal = sidePad),
                        ) {
                            items(row.items, key = { it.id }) { media ->
                                PosterCard(
                                    title = media.name,
                                    imageUrl = viewModel.posterUrl(media),
                                    progress = viewModel.progressFor(media),
                                    onClick = { onItemClick(media.resolveDetailNavigationTarget()) },
                                    posterWidthOverride = if (useLargeTiles) {
                                        FinStreamDimens.TabletPosterWidth
                                    } else {
                                        null
                                    },
                                    posterHeightOverride = if (useLargeTiles) {
                                        FinStreamDimens.TabletPosterHeight
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.width(posterWidth),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "downloads_for_you") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePad, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = S(Strings.StringKey.DOWNLOADS_FOR_YOU_TITLE),
                        style = MaterialTheme.typography.titleLarge,
                        color = FinStreamColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = S(Strings.StringKey.DOWNLOADS_FOR_YOU_SUBTITLE),
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinStreamColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(FinStreamDimens.DownloadsSetupButtonHeight)
                            .clip(RoundedCornerShape(6.dp))
                            .background(FinStreamDimens.DownloadsSetupBlue)
                            .clickable { },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = S(Strings.StringKey.SET_UP),
                            color = FinStreamColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ProfileBottomSheetContent(
    profileName: String,
    profileImageUrl: String?,
    otherProfiles: List<SavedProfile>,
    canAddProfile: Boolean,
    profileImageUrlFor: (SavedProfile) -> String?,
    useLargeTiles: Boolean,
    onClose: () -> Unit,
    onSelectProfile: (SavedProfile) -> Unit,
    onAddProfile: (userId: String?) -> Unit,
    onManageProfiles: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val avatarSize = if (useLargeTiles) {
        FinStreamDimens.ProfileSheetAvatarSizeTablet
    } else {
        FinStreamDimens.ProfileSheetAvatarSize
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = S(Strings.StringKey.PROFILE),
                style = MaterialTheme.typography.titleMedium,
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center),
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = null,
                    tint = FinStreamColors.TextPrimary,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(FinStreamColors.SurfaceElevated)
                        .padding(6.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(FinStreamColors.SurfaceElevated)
                .padding(vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2E86DE)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (profileImageUrl != null) {
                        AsyncImage(
                            model = profileImageUrl,
                            contentDescription = profileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = FinStreamColors.TextPrimary,
                            modifier = Modifier.size(avatarSize * 0.45f),
                        )
                    }
                }
                Text(
                    text = profileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = FinStreamColors.TextPrimary,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Icon(
                Icons.Default.Edit,
                contentDescription = S(Strings.StringKey.EDIT),
                tint = FinStreamColors.TextPrimary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
                    .size(22.dp),
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(top = 20.dp),
        ) {
            items(otherProfiles, key = { "${it.userId}_${it.serverUrl}" }) { profile ->
                ProfileSheetMiniAvatar(
                    label = profile.userName,
                    imageUrl = profileImageUrlFor(profile),
                    isAdd = false,
                    useLargeTiles = useLargeTiles,
                    onClick = { onSelectProfile(profile) },
                )
            }
            if (canAddProfile) {
                item(key = "add_profile") {
                    ProfileSheetMiniAvatar(
                        label = S(Strings.StringKey.ADD),
                        imageUrl = null,
                        isAdd = true,
                        useLargeTiles = useLargeTiles,
                        onClick = { onAddProfile(null) },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .padding(top = 20.dp)
                .clip(RoundedCornerShape(50))
                .background(FinStreamColors.SurfaceElevated)
                .clickable(onClick = onManageProfiles)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Text(
                text = S(Strings.StringKey.MANAGE_PROFILES),
                color = FinStreamColors.TextPrimary,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        ProfileSheetMenuRow(Icons.Default.Settings, S(Strings.StringKey.APP_SETTINGS), onOpenSettings)
        ProfileSheetMenuRow(Icons.Default.Person, S(Strings.StringKey.ACCOUNT), onClose)
        ProfileSheetMenuRow(Icons.AutoMirrored.Filled.Help, S(Strings.StringKey.GET_HELP), onClose)
        ProfileSheetMenuRow(Icons.AutoMirrored.Filled.ExitToApp, S(Strings.StringKey.SIGN_OUT), onSignOut)
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun ProfileSheetMiniAvatar(
    label: String,
    imageUrl: String?,
    isAdd: Boolean,
    useLargeTiles: Boolean,
    onClick: () -> Unit,
) {
    val size = if (useLargeTiles) {
        FinStreamDimens.ProfileSheetOtherAvatarSizeTablet
    } else {
        FinStreamDimens.ProfileSheetOtherAvatarSize
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(size + 8.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .background(FinStreamColors.SurfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isAdd -> {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = label,
                        tint = FinStreamColors.TextPrimary,
                    )
                }
                imageUrl != null -> {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                }
                else -> {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = label,
                        tint = FinStreamColors.TextPrimary,
                        modifier = Modifier.size(size * 0.45f),
                    )
                }
            }
        }
        Text(
            text = label,
            color = FinStreamColors.TextPrimary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        )
    }
}

@Composable
private fun ProfileSheetMenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(FinStreamColors.SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = FinStreamColors.TextPrimary)
        Text(
            text = label,
            color = FinStreamColors.TextPrimary,
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp),
        )
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = FinStreamColors.TextSecondary,
        )
    }
}
