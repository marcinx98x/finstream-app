package com.finstream.desktop

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.components.ContentRow
import com.finstream.designsystem.components.HeroBanner
import com.finstream.designsystem.components.HeroVariant
import com.finstream.designsystem.components.HomeSkeleton
import com.finstream.designsystem.components.PosterItem
import com.finstream.designsystem.components.buildMetadataParts
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.isContinueWatchingRow
import com.finstream.shared.model.isRecentlyAddedToLibrary
import com.finstream.shared.model.isTop10Row
import com.finstream.shared.model.partialPlaybackProgress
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

    LaunchedEffect(section) {
        controller.load(section)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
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

                if (myListGrid) {
                    val listItems = data.rows
                        .firstOrNull { it.titleKey == "row_my_list" }
                        ?.items
                        .orEmpty()
                        .ifEmpty { data.rows.flatMap { it.items }.distinctBy { it.id } }
                    DesktopMyListGrid(
                        items = listItems.map { item ->
                            PosterItem(
                                id = item.id,
                                title = item.name,
                                imageUrl = libraryRepository.thumbUrl(item)
                                    ?: libraryRepository.backdropUrl(item)
                                    ?: libraryRepository.posterUrl(item),
                            )
                        },
                        onItemClick = onItemClick,
                        onPlayClick = { id ->
                            val media = listItems.firstOrNull { it.id == id }
                            onPlayClick(id, media?.resumePlaybackTicks() ?: 0L)
                        },
                    )
                    return@Box
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty()) {
                        DesktopHeroCarousel(
                            items = data.heroCarouselItems,
                            libraryRepository = libraryRepository,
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
                                onItemClick = { onItemClick(it.id) },
                                modifier = Modifier.padding(top = FinStreamDimens.RowSpacing),
                            )
                        } else {
                            ContentRow(
                                title = Strings.rowDisplayTitle(row),
                                items = posterItems,
                                wideAspect = true,
                                contentPaddingStart = FinStreamDimens.ScreenPadding,
                                onViewAllClick = catalogType?.let { type ->
                                    { onViewAllCatalog(type) }
                                },
                                viewAllLabel = if (catalogType != null) {
                                    S(Strings.StringKey.VIEW_ALL)
                                } else {
                                    null
                                },
                                recentlyAddedLabel = S(Strings.StringKey.RECENTLY_ADDED),
                                newEpisodeLabel = newEpisodeLabel,
                                showExpandedActions = false,
                                onItemClick = { item ->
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
                                modifier = Modifier.padding(top = FinStreamDimens.RowSpacing),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopMyListGrid(
    items: List<PosterItem>,
    onItemClick: (String) -> Unit,
    onPlayClick: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Text(
            text = S(Strings.StringKey.MY_LIST),
            color = FinStreamColors.TextPrimary,
            style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(
                start = FinStreamDimens.ScreenPadding,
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
                columns = GridCells.Adaptive(minSize = 220.dp),
                contentPadding = PaddingValues(
                    horizontal = FinStreamDimens.ScreenPadding,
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
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopHeroCarousel(
    items: List<MediaItem>,
    libraryRepository: LibraryRepository,
    onPlayClick: (String, Long) -> Unit,
    onInfoClick: (String) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxWidth(),
    ) { page ->
        val hero = items[page]
        HeroBanner(
            title = hero.name,
            overview = hero.overview,
            backdropUrl = libraryRepository.backdropUrl(hero),
            logoUrl = libraryRepository.logoUrl(hero),
            variant = HeroVariant.Tv,
            heroHeightOverride = 560.dp,
            contentPaddingStartOverride = FinStreamDimens.ScreenPadding,
            metadataParts = buildMetadataParts(
                year = hero.productionYear,
                genres = hero.genres,
                runTimeTicks = hero.runTimeTicks,
                hdLabel = if (hero.mediaSources.any { s ->
                    s.mediaStreams.any { it.type.equals("Video", true) }
                }) {
                    S(Strings.StringKey.HD)
                } else {
                    null
                },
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
