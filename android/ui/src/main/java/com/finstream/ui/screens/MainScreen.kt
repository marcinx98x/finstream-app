package com.finstream.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.finstream.android.core.download.DownloadRepository
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.designsystem.components.PosterCard
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.RowTitleStyle
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resolveDetailNavigationTarget
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.ui.components.HomeShortcut
import com.finstream.ui.components.MobileHomeShortcutChips
import com.finstream.ui.components.MobileProfileTopBar
import com.finstream.ui.components.toBrowseSection
import org.koin.compose.koinInject

private enum class MobileBottomTab {
    Home,
    Search,
    MyList,
}

@Composable
fun MainScreen(
    onItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit = {},
    onSwitchProfile: () -> Unit = {},
    onAddProfile: (userId: String?) -> Unit = {},
    onProfileSwitched: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onExitAppRequest: () -> Unit = {},
    contentReloadKey: Int = 0,
    showProfileTopBar: Boolean = true,
    showTileMetadata: Boolean = true,
    useLargeTiles: Boolean = false,
    authRepository: AuthRepository = koinInject(),
    libraryRepository: LibraryRepository = koinInject(),
    downloadRepository: DownloadRepository = koinInject(),
) {
    var bottomTab by rememberSaveable { mutableStateOf(MobileBottomTab.Home) }
    var homeShortcut by rememberSaveable { mutableStateOf(HomeShortcut.Home) }
    var showCategories by rememberSaveable { mutableStateOf(false) }
    var selectedCategoryGenre by rememberSaveable { mutableStateOf<String?>(null) }
    val profileImageUrl = authRepository.currentProfileImageUrl()
    val showDownloadsEntry by downloadRepository.showDownloadsEntry.collectAsState()

    BackHandler {
        when {
            showCategories -> showCategories = false
            selectedCategoryGenre != null -> selectedCategoryGenre = null
            bottomTab != MobileBottomTab.Home -> bottomTab = MobileBottomTab.Home
            homeShortcut != HomeShortcut.Home -> {
                homeShortcut = HomeShortcut.Home
                showCategories = false
            }
            else -> onExitAppRequest()
        }
    }

    val pillHeight = if (useLargeTiles) {
        FinStreamDimens.TabletPillNavHeight
    } else {
        FinStreamDimens.MobilePillNavHeight
    }
    val pillInset = if (useLargeTiles) {
        FinStreamDimens.TabletPillNavHorizontalInset
    } else {
        FinStreamDimens.MobilePillNavHorizontalInset
    }
    val contentBottomPad = pillHeight + FinStreamDimens.MobilePillNavBottomGap + 16.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (bottomTab != MobileBottomTab.Search && selectedCategoryGenre == null) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    if (showProfileTopBar && bottomTab != MobileBottomTab.MyList) {
                        MobileProfileTopBar(
                            sectionTitle = when (homeShortcut) {
                                HomeShortcut.Series -> S(Strings.StringKey.SERIES)
                                HomeShortcut.Movies -> S(Strings.StringKey.MOVIES)
                                HomeShortcut.NewAndHot -> S(Strings.StringKey.NEW_AND_HOT)
                                else -> S(Strings.StringKey.HOME)
                            },
                            useLargeTiles = useLargeTiles,
                            showDownloads = showDownloadsEntry,
                            onDownloadsClick = onOpenDownloads,
                        )
                    }
                    if (bottomTab == MobileBottomTab.Home) {
                        MobileHomeShortcutChips(
                            selected = homeShortcut,
                            onSelected = { shortcut ->
                                if (shortcut == HomeShortcut.Categories) {
                                    showCategories = true
                                } else {
                                    homeShortcut = shortcut
                                    showCategories = false
                                    selectedCategoryGenre = null
                                }
                            },
                            useLargeTiles = useLargeTiles,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = contentBottomPad),
            ) {
                val categoryGenre = selectedCategoryGenre
                when {
                    categoryGenre != null && bottomTab == MobileBottomTab.Home -> {
                        CategoryGenreScreen(
                            genre = categoryGenre,
                            libraryRepository = libraryRepository,
                            useLargeTiles = useLargeTiles,
                            onBack = { selectedCategoryGenre = null },
                            onItemClick = onItemClick,
                        )
                    }
                    else -> when (bottomTab) {
                        MobileBottomTab.Home -> when (homeShortcut) {
                            HomeShortcut.NewAndHot -> NewAndHotScreen(
                                onItemClick = onItemClick,
                                onPlayClick = onPlayClick,
                                contentReloadKey = contentReloadKey,
                            )
                            else -> MobileBrowseScreen(
                                section = homeShortcut.toBrowseSection(),
                                onItemClick = onItemClick,
                                onPlayClick = onPlayClick,
                                onViewAllCatalog = onViewAllCatalog,
                                contentReloadKey = contentReloadKey,
                                showTileMetadata = showTileMetadata,
                                useLargeTiles = useLargeTiles,
                            )
                        }
                        MobileBottomTab.Search -> SearchScreen(
                            onBack = { bottomTab = MobileBottomTab.Home },
                            onItemClick = onItemClick,
                            showBackButton = false,
                            useLargeTiles = useLargeTiles,
                        )
                        MobileBottomTab.MyList -> MyListScreen(
                            onItemClick = onItemClick,
                            onPlayClick = onPlayClick,
                            onSearchClick = { bottomTab = MobileBottomTab.Search },
                            onOpenSettings = onOpenSettings,
                            onOpenDownloads = onOpenDownloads,
                            onSwitchProfile = onSwitchProfile,
                            onAddProfile = onAddProfile,
                            onProfileSwitched = onProfileSwitched,
                            contentReloadKey = contentReloadKey,
                            useLargeTiles = useLargeTiles,
                        )
                    }
                }

                if (showCategories && bottomTab == MobileBottomTab.Home && selectedCategoryGenre == null) {
                    CategoriesOverlay(
                        libraryRepository = libraryRepository,
                        onDismiss = { showCategories = false },
                        onGenreSelected = { genre ->
                            showCategories = false
                            selectedCategoryGenre = genre
                        },
                        useLargeTiles = useLargeTiles,
                    )
                }
            }
        }

        FloatingPillBottomNav(
            bottomTab = bottomTab,
            profileImageUrl = profileImageUrl,
            useLargeTiles = useLargeTiles,
            onSelect = { tab ->
                bottomTab = tab
                if (tab == MobileBottomTab.Home) {
                    homeShortcut = HomeShortcut.Home
                    showCategories = false
                    selectedCategoryGenre = null
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = pillInset,
                    end = pillInset,
                    bottom = FinStreamDimens.MobilePillNavBottomGap,
                ),
        )
    }
}

@Composable
private fun FloatingPillBottomNav(
    bottomTab: MobileBottomTab,
    profileImageUrl: String?,
    useLargeTiles: Boolean,
    onSelect: (MobileBottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconCircle = if (useLargeTiles) {
        FinStreamDimens.TabletPillNavIconCircle
    } else {
        FinStreamDimens.PillNavIconCircle
    }
    val tabs = listOf(
        MobileBottomTab.Home,
        MobileBottomTab.Search,
        MobileBottomTab.MyList,
    )

    Row(
        modifier = modifier
            .widthIn(max = if (useLargeTiles) 520.dp else 420.dp)
            .fillMaxWidth()
            .height(
                if (useLargeTiles) FinStreamDimens.TabletPillNavHeight
                else FinStreamDimens.MobilePillNavHeight,
            )
            .clip(RoundedCornerShape(FinStreamDimens.PillNavCorner))
            .background(Color(0xE6222222))
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val selected = bottomTab == tab
            val label = when (tab) {
                MobileBottomTab.Home -> S(Strings.StringKey.HOME)
                MobileBottomTab.Search -> S(Strings.StringKey.SEARCH)
                MobileBottomTab.MyList -> S(Strings.StringKey.MY_LIST)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(iconCircle)
                        .clip(CircleShape)
                        .background(
                            if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    when (tab) {
                        MobileBottomTab.MyList -> {
                            if (profileImageUrl != null) {
                                AsyncImage(
                                    model = profileImageUrl,
                                    contentDescription = label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(iconCircle * 0.62f)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                            } else {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = label,
                                    tint = FinStreamColors.TextPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        else -> {
                            val icon: ImageVector = when (tab) {
                                MobileBottomTab.Home -> Icons.Default.Home
                                MobileBottomTab.Search -> Icons.Default.Search
                                else -> Icons.Default.Home
                            }
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = FinStreamColors.TextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                Text(
                    text = label,
                    color = FinStreamColors.TextPrimary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CategoriesOverlay(
    libraryRepository: LibraryRepository,
    onDismiss: () -> Unit,
    onGenreSelected: (String) -> Unit,
    useLargeTiles: Boolean,
) {
    var genres by remember { mutableStateOf<List<String>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        isLoading = true
        genres = runCatching {
            libraryRepository.getBrowseGenreNames(BrowseSection.Home)
        }.getOrDefault(emptyList())
        isLoading = false
    }

    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(if (useLargeTiles) 0.45f else 0.78f)
                .fillMaxSize(0.72f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xEE2A2A2A))
                .clickable(enabled = false) {}
                .padding(vertical = 12.dp, horizontal = 8.dp),
        ) {
            Text(
                text = S(Strings.StringKey.CATEGORIES),
                style = MaterialTheme.typography.titleMedium,
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = FinStreamColors.Accent)
                    }
                }
                genres.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = S(Strings.StringKey.NO_RESULTS),
                            color = FinStreamColors.TextSecondary,
                        )
                    }
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(genres, key = { it }) { genre ->
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.bodyLarge,
                                color = FinStreamColors.TextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onGenreSelected(genre) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryGenreScreen(
    genre: String,
    libraryRepository: LibraryRepository,
    useLargeTiles: Boolean,
    onBack: () -> Unit,
    onItemClick: (DetailNavigationTarget) -> Unit,
) {
    var rows by remember(genre) { mutableStateOf<List<ContentRow>>(emptyList()) }
    var isLoading by remember(genre) { mutableStateOf(true) }
    val sidePad = if (useLargeTiles) {
        FinStreamDimens.TabletSidePadding
    } else {
        FinStreamDimens.ScreenPadding
    }
    val posterWidth = if (useLargeTiles) FinStreamDimens.TabletPosterWidth else FinStreamDimens.PosterWidth

    LaunchedEffect(genre) {
        isLoading = true
        rows = runCatching { libraryRepository.loadGenreBrowseRows(genre) }.getOrDefault(emptyList())
        isLoading = false
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(FinStreamColors.Background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sidePad, vertical = 4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = S(Strings.StringKey.BACK),
                    tint = FinStreamColors.TextPrimary,
                )
            }
            Text(
                text = genre,
                style = RowTitleStyle(),
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 48.dp),
            )
        }

        when {
            isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = FinStreamColors.Accent)
                }
            }
            rows.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = S(Strings.StringKey.NO_RESULTS),
                        color = FinStreamColors.TextSecondary,
                    )
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = FinStreamDimens.ScreenPadding),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    rows.forEach { row ->
                        item(key = "row_header_${row.id}") {
                            Text(
                                text = Strings.rowTitle(row.titleKey),
                                style = MaterialTheme.typography.titleMedium,
                                color = FinStreamColors.TextPrimary,
                                modifier = Modifier.padding(
                                    start = sidePad,
                                    end = sidePad,
                                    top = 16.dp,
                                    bottom = 8.dp,
                                ),
                            )
                        }
                        item(key = "row_content_${row.id}") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(
                                    if (useLargeTiles) FinStreamDimens.TabletPosterRowSpacing
                                    else 8.dp,
                                ),
                                contentPadding = PaddingValues(horizontal = sidePad),
                            ) {
                                items(row.items, key = { it.id }) { media ->
                                    PosterCard(
                                        title = media.name,
                                        imageUrl = libraryRepository.posterUrl(media),
                                        progress = media.partialPlaybackProgress(),
                                        onClick = {
                                            onItemClick(media.resolveDetailNavigationTarget())
                                        },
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
            }
        }
    }
}
