package com.finstream.desktop

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.finstream.designsystem.components.HeroBanner
import com.finstream.designsystem.components.HeroBannerLayout
import com.finstream.designsystem.components.HeroVariant
import com.finstream.designsystem.components.HomeSkeleton
import com.finstream.designsystem.components.PosterItem
import com.finstream.designsystem.components.TileBadgeScale
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.buildContentMetadataParts
import com.finstream.shared.model.isContinueWatchingRow
import com.finstream.shared.model.isRecentlyAddedToLibrary
import com.finstream.shared.model.isTop10Row
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resolveTileFocusBadges
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.model.shouldShowResume
import com.finstream.shared.model.showsNewEpisodeBadge
import com.finstream.shared.presentation.BrowseController
import com.finstream.shared.presentation.BrowseSection
import com.finstream.shared.presentation.CatalogType
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import org.koin.java.KoinJavaComponent.getKoin

@Composable
fun DesktopBrowseScreen(
    section: BrowseSection,
    onItemClick: (String) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit,
    myListGrid: Boolean = false,
    hoverEnabled: Boolean = true,
    hostWindow: java.awt.Window,
    modifier: Modifier = Modifier,
) {
    val libraryRepository = remember { getKoin().get<LibraryRepository>() }
    val authRepository = remember { getKoin().get<AuthRepository>() }
    val snapshotCache = remember { getKoin().get<BrowseSnapshotCache>() }
    val scope = rememberCoroutineScope()
    val controller = remember(libraryRepository, authRepository, snapshotCache) {
        BrowseController(
            libraryRepository = libraryRepository,
            scope = scope,
            snapshotCache = snapshotCache,
            currentUserId = { authRepository.session.value?.user?.id },
        )
    }
    val state by controller.uiState.collectAsState()
    val appLanguage by Strings.languageFlow.collectAsState()
    val hoverController = remember(section) { DesktopHoverController() }
    val rowScroll = remember(section) { DesktopRowScrollRegistry() }
    val browseScrollState = rememberScrollState()
    val myListGridState = rememberLazyGridState()
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var overlayWidthPx by remember { mutableStateOf(0f) }
    var overlayHeightPx by remember { mutableStateOf(0f) }

    LaunchedEffect(section, appLanguage) {
        controller.load(section)
    }
    LaunchedEffect(section) {
        hoverController.dismiss()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FinStreamColors.Background)
            .onGloballyPositioned { coordinates ->
                overlayOrigin = coordinates.positionInRoot()
                overlayWidthPx = coordinates.size.width.toFloat()
                overlayHeightPx = coordinates.size.height.toFloat()
            },
    ) {
        when {
            state.isLoading && state.data == null -> HomeSkeleton()
            state.error != null && state.data == null -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = state.error ?: S(Strings.StringKey.ERROR_GENERIC),
                    color = FinStreamColors.Accent,
                )
            }
            state.data != null -> {
                val data = state.data!!
                val newEpisodeSeriesIds = data.newEpisodeSeriesIds
                val newEpisodeLabel = S(Strings.StringKey.NEW_EPISODE)
                val mediaById = remember(data) {
                    buildMap {
                        data.rows.forEach { row ->
                            row.items.forEach { item -> put(item.id, item) }
                        }
                    }
                }

                CompositionLocalProvider(LocalDesktopHover provides hoverController) {
                if (myListGrid) {
                    val listItems = data.rows
                        .firstOrNull { it.titleKey == "row_my_list" }
                        ?.items
                        .orEmpty()
                        .ifEmpty { data.rows.flatMap { it.items }.distinctBy { it.id } }
                    DesktopMyListGrid(
                        gridState = myListGridState,
                        items = listItems.map { item ->
                            PosterItem(
                                id = item.id,
                                title = item.name,
                                imageUrl = libraryRepository.thumbUrl(item)
                                    ?: libraryRepository.backdropUrl(item)
                                    ?: libraryRepository.posterUrl(item),
                            )
                        },
                        mediaById = listItems.associateBy { it.id },
                        onItemClick = onItemClick,
                        onPlayClick = { id ->
                            val media = listItems.firstOrNull { it.id == id }
                            onPlayClick(id, media?.resumePlaybackTicks() ?: 0L)
                        },
                    )
                } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                val heroTopGap = if (section == BrowseSection.Home) 12.dp else 0.dp
                val heroHeight = desktopHeroHeight(maxHeight - heroTopGap)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(browseScrollState),
                ) {
                    if (section == BrowseSection.Home) {
                        Spacer(Modifier.height(12.dp))
                    }
                    if (section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty()) {
                        DesktopHeroCarousel(
                            items = data.heroCarouselItems,
                            newEpisodeSeriesIds = newEpisodeSeriesIds,
                            libraryRepository = libraryRepository,
                            heroHeight = heroHeight,
                            onPlayClick = onPlayClick,
                            onInfoClick = onItemClick,
                        )
                    }
                    data.rows.forEach { row ->
                        val isContinueWatching = row.isContinueWatchingRow()
                        val showNewEpisodeBadge =
                            row.titleKey != "row_my_list" && row.titleKey != "row_recently_watched"
                        val catalogType = CatalogType.fromRowId(row.id)
                        val posterItems = row.items.map { item ->
                            PosterItem(
                                id = item.id,
                                title = item.name,
                                imageUrl = if (isContinueWatching) {
                                    libraryRepository.continueWatchingImageUrl(item)
                                } else if (row.isTop10Row()) {
                                    libraryRepository.posterUrl(item)
                                } else {
                                    libraryRepository.thumbUrl(item)
                                        ?: libraryRepository.backdropUrl(item)
                                        ?: libraryRepository.posterUrl(item)
                                },
                                progress = item.partialPlaybackProgress(),
                                recentlyAdded = item.isRecentlyAddedToLibrary(),
                                newEpisode = showNewEpisodeBadge &&
                                    item.showsNewEpisodeBadge(newEpisodeSeriesIds),
                            )
                        }

                        if (row.isTop10Row()) {
                            DesktopTop10Row(
                                title = Strings.rowDisplayTitle(row),
                                items = posterItems,
                                recentlyAddedLabel = S(Strings.StringKey.RECENTLY_ADDED),
                                onItemClick = {
                                    hoverController.dismiss()
                                    onItemClick(it.id)
                                },
                                hoverKeyPrefix = row.id,
                                hoverItem = { poster -> row.items.firstOrNull { it.id == poster.id } },
                                rowScroll = rowScroll,
                                modifier = Modifier.padding(top = 28.dp),
                            )
                        } else {
                            DesktopBrowseRow(
                                title = Strings.rowDisplayTitle(row),
                                items = posterItems,
                                recentlyAddedLabel = S(Strings.StringKey.RECENTLY_ADDED),
                                newEpisodeLabel = newEpisodeLabel,
                                viewAllLabel = if (catalogType != null) {
                                    S(Strings.StringKey.VIEW_ALL)
                                } else {
                                    null
                                },
                                onViewAllClick = catalogType?.let { type ->
                                    { onViewAllCatalog(type) }
                                },
                                onItemClick = { item ->
                                    hoverController.dismiss()
                                    if (isContinueWatching) {
                                        val media = row.items.firstOrNull { it.id == item.id }
                                        onPlayClick(item.id, media?.resumePlaybackTicks() ?: 0L)
                                    } else {
                                        onItemClick(item.id)
                                    }
                                },
                                onItemPlayClick = { item ->
                                    val media = row.items.firstOrNull { it.id == item.id }
                                    onPlayClick(item.id, media?.resumePlaybackTicks() ?: 0L)
                                },
                                hoverKeyPrefix = row.id,
                                hoverItem = { poster -> row.items.firstOrNull { it.id == poster.id } },
                                continueWatching = isContinueWatching,
                                rowScroll = rowScroll,
                                modifier = Modifier.padding(top = 28.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                }
                }
                }
                }

                DesktopHoverCardLayer(
                    hostWindow = hostWindow,
                    controller = hoverController,
                    overlayOrigin = overlayOrigin,
                    overlayWidthPx = overlayWidthPx,
                    overlayHeightPx = overlayHeightPx,
                    latestItem = { target -> mediaById[target.item.id] ?: target.item },
                    libraryRepository = libraryRepository,
                    hoverEnabled = hoverEnabled,
                    onBrowseWheel = { deltaPx ->
                        if (myListGrid) {
                            myListGridState.dispatchRawDelta(deltaPx)
                        } else {
                            browseScrollState.dispatchRawDelta(deltaPx)
                        }
                    },
                    onRowDrag = { hoverKey, deltaPx ->
                        val rowId = hoverKey.substringBeforeLast(':')
                        rowScroll.dragBy(rowId, deltaPx)
                    },
                    onPlay = { item ->
                        hoverController.dismiss()
                        onPlayClick(item.id, item.resumePlaybackTicks())
                    },
                    onInfo = { item ->
                        hoverController.dismiss()
                        onItemClick(item.id)
                    },
                    onToggleFavorite = { item ->
                        scope.launch {
                            val favoriteId = if (item.type == com.finstream.shared.model.JellyfinItemType.Episode) {
                                item.seriesId ?: item.id
                            } else {
                                item.id
                            }
                            runCatching {
                                libraryRepository.toggleFavorite(favoriteId, item.isFavorite, item)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun DesktopMyListGrid(
    items: List<PosterItem>,
    mediaById: Map<String, MediaItem>,
    onItemClick: (String) -> Unit,
    onPlayClick: (String) -> Unit,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
) {
    Column(Modifier.fillMaxSize()) {
        Text(
            text = S(Strings.StringKey.MY_LIST),
            color = FinStreamColors.TextPrimary,
            style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(
                start = DesktopBrowseInset,
                top = 24.dp,
                bottom = 16.dp,
            ),
        )
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = S(Strings.StringKey.NO_RESULTS),
                    color = FinStreamColors.TextSecondary,
                )
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = DesktopPosterWideWidth),
                contentPadding = PaddingValues(
                    horizontal = DesktopBrowseInset,
                    vertical = 8.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { it.id }) { item ->
                    DesktopHoverPoster(
                        item = item,
                        wideAspect = true,
                        onClick = { onItemClick(item.id) },
                        onPlay = { onPlayClick(item.id) },
                        hoverKey = "mylist:${item.id}",
                        hoverMedia = mediaById[item.id],
                    )
                }
            }
        }
    }
}

private fun desktopHeroHeight(viewportHeight: Dp): Dp {
    val minHeight = 520.dp
    val peek = 112.dp
    val maxHeight = (viewportHeight - peek).coerceAtLeast(minHeight)
    return (viewportHeight * 0.68f).coerceIn(minHeight, maxHeight)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopHeroCarousel(
    items: List<MediaItem>,
    newEpisodeSeriesIds: Set<String>,
    libraryRepository: LibraryRepository,
    heroHeight: Dp,
    onPlayClick: (String, Long) -> Unit,
    onInfoClick: (String) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .padding(horizontal = DesktopBrowseInset),
    ) { page ->
        val hero = items[page]
        val badges = resolveTileFocusBadges(
            item = hero,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            showNewEpisodeBadge = true,
            top10RankLabel = null,
            labelFor = Strings::tileFocusBadgeLabel,
            newContentLabels = Strings.compactTileRibbonLabels(),
        )
        HeroBanner(
            title = hero.name,
            overview = hero.overview,
            backdropUrl = libraryRepository.backdropUrl(hero),
            logoUrl = libraryRepository.logoUrl(hero),
            variant = HeroVariant.Tv,
            layout = HeroBannerLayout.FullBleedOverlay,
            useHeroPillButtons = true,
            emphasizePlayButton = true,
            focusBadges = badges,
            focusBadgeScale = TileBadgeScale.Tv,
            heroHeightOverride = heroHeight,
            cornerRadiusOverride = 12.dp,
            contentPaddingStartOverride = 36.dp,
            synopsisMaxWidthOverride = 520.dp,
            metadataParts = buildContentMetadataParts(
                item = hero,
                seriesSeasonCount = hero.childCount,
            ),
            onPlayClick = { onPlayClick(hero.id, hero.resumePlaybackTicks()) },
            onInfoClick = { onInfoClick(hero.id) },
            playLabel = if (hero.shouldShowResume()) {
                S(Strings.StringKey.RESUME)
            } else {
                S(Strings.StringKey.PLAY)
            },
            infoLabel = S(Strings.StringKey.MORE_INFO),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
