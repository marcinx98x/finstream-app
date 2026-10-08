package com.finstream.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.BrowseViewModel
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.designsystem.components.BrowseCategoryShellRow
import com.finstream.designsystem.components.BrowseLoadErrorPanel
import com.finstream.designsystem.components.ContentRow
import com.finstream.designsystem.components.PrefetchPosterImages
import com.finstream.designsystem.components.TileBadgeScale
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.BrowseTileSynopsis
import com.finstream.designsystem.components.animateScrollToTopAlignedRow
import com.finstream.designsystem.components.HeroBanner
import com.finstream.designsystem.components.HeroBannerContent
import com.finstream.designsystem.components.HeroBannerLayout
import com.finstream.designsystem.components.HeroVariant
import com.finstream.designsystem.components.HomeSkeleton
import com.finstream.designsystem.components.FinStreamMetadataLine
import com.finstream.designsystem.components.PosterCard
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.designsystem.components.TilePosterLogoOverlay
import com.finstream.designsystem.components.TileTitleLogoSize
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.RowTitleStyle
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.designsystem.components.BrowseTileBadgeLayer
import com.finstream.designsystem.components.CompactTileRibbonOverlay
import com.finstream.ui.components.lazyBottomContentPadding
import com.finstream.shared.model.CompactTileRibbon
import com.finstream.shared.model.ContentRow as BrowseContentRow
import com.finstream.shared.model.isTop10Row
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.model.Top10RankLookup
import com.finstream.shared.model.buildTop10RankLookup
import com.finstream.shared.model.isFullyWatched
import com.finstream.shared.model.resolveDetailNavigationTarget
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.model.shouldShowResume
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resolveTileFocusBadges
import com.finstream.shared.presentation.BrowseSection
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun MobileBrowseScreen(
    section: BrowseSection,
    onItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit,
    modifier: Modifier = Modifier,
    contentReloadKey: Int = 0,
    showTileMetadata: Boolean = false,
    useLargeTiles: Boolean = false,
    browseScrollTopInset: Dp? = null,
    useBrowseBackdrop: Boolean = false,
    onBrowseBackdropItem: (MediaItem) -> Unit = {},
    scrollResetKey: Int = 0,
    viewModel: BrowseViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val appLanguage by Strings.languageFlow.collectAsState()
    val posterWidth = browsePosterWidth(useLargeTiles)
    val posterHeight = browsePosterHeight(useLargeTiles)
    val posterRowSpacing = browsePosterRowSpacing(useLargeTiles)
    LaunchedEffect(section, contentReloadKey) {
        viewModel.onReloadKey(contentReloadKey)
        viewModel.load(section)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (!useBrowseBackdrop) {
                    Modifier.background(FinStreamColors.Background)
                } else {
                    Modifier
                },
            ),
    ) {
        when {
            state.isLoading && state.data == null -> HomeSkeleton()
            state.error != null && state.data == null -> BrowseLoadErrorPanel(
                message = state.error ?: S(Strings.StringKey.ERROR_GENERIC),
                retryLabel = S(Strings.StringKey.RETRY),
                onRetry = { viewModel.load(section) },
            )
            state.data != null -> {
                val data = state.data!!
                val newEpisodeSeriesIds = data.newEpisodeSeriesIds
                val newEpisodeLabel = S(Strings.StringKey.NEW_EPISODE)
                val useTabletRowFocus = useLargeTiles && showTileMetadata
                val top10Lookup = remember(section, data.rows) {
                    if (section == BrowseSection.Home) {
                        null
                    } else {
                        buildTop10RankLookup(data.rows)
                    }
                }

                if (useTabletRowFocus) {
                    TabletMetadataBrowseContent(
                        section = section,
                        data = data,
                        viewModel = viewModel,
                        onItemClick = onItemClick,
                        onPlayClick = onPlayClick,
                        onViewAllCatalog = onViewAllCatalog,
                        posterWidth = posterWidth,
                        posterHeight = posterHeight,
                        posterRowSpacing = posterRowSpacing,
                        newEpisodeSeriesIds = newEpisodeSeriesIds,
                        top10Lookup = top10Lookup,
                        useLargeTiles = useLargeTiles,
                        browseScrollTopInset = browseScrollTopInset
                            ?: (FinStreamDimens.TabletNavTopBarHeight + FinStreamDimens.RowSpacing),
                        onBrowseBackdropItem = onBrowseBackdropItem,
                        scrollResetKey = if (section == BrowseSection.Home) scrollResetKey else 0,
                        showEmptyShells = state.isRefreshing || state.isLoading,
                    )
                } else {
                    PhoneBrowseContent(
                        section = section,
                        data = data,
                        viewModel = viewModel,
                        onItemClick = onItemClick,
                        onPlayClick = onPlayClick,
                        onViewAllCatalog = onViewAllCatalog,
                        posterWidth = posterWidth,
                        posterHeight = posterHeight,
                        posterRowSpacing = posterRowSpacing,
                        newEpisodeSeriesIds = newEpisodeSeriesIds,
                        newEpisodeLabel = newEpisodeLabel,
                        top10Lookup = top10Lookup,
                        showTileMetadata = showTileMetadata,
                        useLargeTiles = useLargeTiles,
                        showEmptyShells = state.isRefreshing || state.isLoading,
                    )
                }
            }
        }
    }
}

private data class BrowseRowEntry(
    val rowIndex: Int,
    val row: BrowseContentRow,
)

@Composable
private fun PhoneBrowseContent(
    section: BrowseSection,
    data: HomeScreenData,
    viewModel: BrowseViewModel,
    onItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit,
    posterWidth: Dp,
    posterHeight: Dp,
    posterRowSpacing: Dp,
    newEpisodeSeriesIds: Set<String>,
    newEpisodeLabel: String,
    top10Lookup: Top10RankLookup?,
    showTileMetadata: Boolean,
    useLargeTiles: Boolean,
    showEmptyShells: Boolean,
) {
    val appLanguage by Strings.languageFlow.collectAsState()
    val showHero = section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty()
    val displayRows = remember(data.rows, showEmptyShells) {
        data.rows.mapIndexed { index, row -> BrowseRowEntry(index, row) }
            .filter { (_, row) -> row.items.isNotEmpty() || showEmptyShells }
    }
    PrefetchBrowseViewportImages(
        heroItems = if (showHero) data.heroCarouselItems else emptyList(),
        rows = displayRows.map { it.row },
        viewModel = viewModel,
    )
    // Kazda zakladka trzyma wlasna pozycje listy - wspolny LazyListState przenosil
    // przewiniecie miedzy Home / Seriale / Filmy.
    val homeColumnState = rememberLazyListState()
    val seriesColumnState = rememberLazyListState()
    val moviesColumnState = rememberLazyListState()
    val columnState = when (section) {
        BrowseSection.Series -> seriesColumnState
        BrowseSection.Movies -> moviesColumnState
        else -> homeColumnState
    }
    RevealLateHero(columnState, showHero)

    LazyColumn(
        state = columnState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = lazyBottomContentPadding(extra = 0.dp),
    ) {
        if (showHero) {
            item(key = BrowseHeroKey) {
                MobileHeroCarousel(
                    items = data.heroCarouselItems,
                    viewModel = viewModel,
                    onPlayClick = onPlayClick,
                    onInfoClick = onItemClick,
                    useLargeTiles = useLargeTiles,
                )
            }
        }
        itemsIndexed(
            items = displayRows,
            key = { _, entry -> entry.row.id },
        ) { _, entry ->
            val row = entry.row
            if (row.items.isEmpty()) {
                BrowseCategoryShellRow(
                    title = remember(appLanguage, row.id, row.titleKey, row.displayTitle) {
                        viewModel.rowTitle(row)
                    },
                    posterWidth = posterWidth,
                    posterHeight = posterHeight,
                )
                return@itemsIndexed
            }
            val showNewEpisodeBadge = row.allowsNewEpisodeBadge()
            val inTop10Row = row.isTop10Row()
            val rowTop10Lookup = top10Lookup.takeIf { !inTop10Row }
            if (showTileMetadata) {
                MobileMetadataBrowseRow(
                    row = row,
                    viewModel = viewModel,
                    onItemClick = onItemClick,
                    onViewAllCatalog = onViewAllCatalog,
                    posterWidth = posterWidth,
                    posterHeight = posterHeight,
                    posterRowSpacing = posterRowSpacing,
                    newEpisodeSeriesIds = newEpisodeSeriesIds,
                    showNewEpisodeBadge = showNewEpisodeBadge,
                    top10Lookup = rowTop10Lookup,
                    useLargeTiles = useLargeTiles,
                    modifier = Modifier.padding(top = FinStreamDimens.RowSpacing),
                )
            } else {
                val catalogType = CatalogType.fromRowId(row.id)
                val posterItems = remember(
                    row.items,
                    newEpisodeSeriesIds,
                    showNewEpisodeBadge,
                    rowTop10Lookup,
                ) {
                    row.items.map { item ->
                        viewModel.toPosterItem(
                            item = item,
                            newEpisodeSeriesIds = newEpisodeSeriesIds,
                            enableNewEpisodeBadge = showNewEpisodeBadge,
                            top10Lookup = rowTop10Lookup,
                        )
                    }
                }
                ContentRow(
                    title = remember(appLanguage, row.id, row.titleKey, row.displayTitle) {
                        viewModel.rowTitle(row)
                    },
                    items = posterItems,
                    wideAspect = false,
                    contentPaddingStart = FinStreamDimens.ScreenPadding,
                    posterRowSpacing = posterRowSpacing,
                    onViewAllClick = catalogType?.let { type -> { onViewAllCatalog(type) } },
                    viewAllLabel = if (catalogType != null) S(Strings.StringKey.VIEW_ALL) else null,
                    onItemClick = { item ->
                        val media = row.items.firstOrNull { it.id == item.id }
                        onItemClick(
                            media?.resolveDetailNavigationTarget()
                                ?: DetailNavigationTarget(item.id),
                        )
                    },
                    recentlyAddedLabel = S(Strings.StringKey.RECENTLY_ADDED),
                    newEpisodeLabel = newEpisodeLabel,
                    posterWidthOverride = posterWidth,
                    posterHeightOverride = posterHeight,
                    badgeScale = if (useLargeTiles) TileBadgeScale.Tablet else TileBadgeScale.Default,
                    modifier = Modifier.padding(top = FinStreamDimens.RowSpacing),
                )
            }
        }
    }
}

@Composable
private fun TabletMetadataBrowseContent(
    section: BrowseSection,
    data: HomeScreenData,
    viewModel: BrowseViewModel,
    onItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit,
    posterWidth: Dp,
    posterHeight: Dp,
    posterRowSpacing: Dp,
    newEpisodeSeriesIds: Set<String>,
    top10Lookup: Top10RankLookup?,
    useLargeTiles: Boolean,
    browseScrollTopInset: Dp,
    onBrowseBackdropItem: (MediaItem) -> Unit,
    scrollResetKey: Int = 0,
    showEmptyShells: Boolean = false,
) {
    val appLanguage by Strings.languageFlow.collectAsState()
    val showHero = section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty()
    val displayRows = remember(data.rows, showEmptyShells) {
        data.rows.mapIndexed { index, row -> BrowseRowEntry(index, row) }
            .filter { (_, row) -> row.items.isNotEmpty() || showEmptyShells }
    }
    PrefetchBrowseViewportImages(
        heroItems = if (showHero) data.heroCarouselItems else emptyList(),
        rows = displayRows.map { it.row },
        viewModel = viewModel,
    )
    // Kazda zakladka trzyma wlasna pozycje listy - wspolny LazyListState przenosil
    // przewiniecie miedzy Home / Seriale / Filmy.
    val homeColumnState = rememberLazyListState()
    val seriesColumnState = rememberLazyListState()
    val moviesColumnState = rememberLazyListState()
    val columnState = when (section) {
        BrowseSection.Series -> seriesColumnState
        BrowseSection.Movies -> moviesColumnState
        else -> homeColumnState
    }
    RevealLateHero(columnState, showHero)
    val density = LocalDensity.current
    var activeRowIndex by remember(section) { mutableStateOf<Int?>(null) }
    val firstContentRowIndex = displayRows.firstOrNull()?.rowIndex
    var preferHeroBackdrop by remember(section, showHero) { mutableStateOf(showHero) }

    fun resetToHero() {
        activeRowIndex = null
        preferHeroBackdrop = showHero
    }

    // Nie resetuj scrolla przy swapie sekcji — kazda zakladka trzyma swoja pozycje.
    LaunchedEffect(scrollResetKey) {
        columnState.scrollToItem(0)
        resetToHero()
    }
    LaunchedEffect(section, showHero, data.heroCarouselItems, displayRows) {
        val initialItem = when {
            showHero -> data.heroCarouselItems.firstOrNull()
            else -> displayRows.firstOrNull()?.row?.items?.firstOrNull()
        }
        initialItem?.let(onBrowseBackdropItem)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val topOffsetPx = with(density) { browseScrollTopInset.roundToPx() }

        LaunchedEffect(activeRowIndex, displayRows, topOffsetPx, showHero) {
            val rowIndex = activeRowIndex ?: return@LaunchedEffect
            val displayIndex = displayRows.indexOfFirst { it.rowIndex == rowIndex }
            if (displayIndex < 0) return@LaunchedEffect
            val lazyIndex = displayIndex + if (showHero) 1 else 0
            columnState.animateScrollToTopAlignedRow(lazyIndex, topOffsetPx)
        }

        if (showHero) {
            LaunchedEffect(columnState, topOffsetPx) {
                snapshotFlow { columnState.isScrollInProgress }
                    .collect { scrolling ->
                        if (scrolling) return@collect
                        val layoutInfo = columnState.layoutInfo
                        val topAnchor = layoutInfo.viewportStartOffset + topOffsetPx
                        val heroVisible = layoutInfo.visibleItemsInfo.any { it.index == 0 && it.offset <= topAnchor }
                        preferHeroBackdrop = heroVisible
                    }
            }
        }

        LazyColumn(
            state = columnState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = lazyBottomContentPadding(extra = 0.dp),
        ) {
            if (showHero) {
                item(key = BrowseHeroKey) {
                    MobileHeroCarousel(
                        items = data.heroCarouselItems,
                        viewModel = viewModel,
                        onPlayClick = onPlayClick,
                        onInfoClick = onItemClick,
                        useLargeTiles = useLargeTiles,
                        newEpisodeSeriesIds = newEpisodeSeriesIds,
                        onHeroItemChanged = { hero ->
                            if (preferHeroBackdrop) {
                                onBrowseBackdropItem(hero)
                            }
                        },
                    )
                }
            }
            itemsIndexed(
                items = displayRows,
                key = { _, entry -> entry.row.id },
            ) { _, entry ->
                if (entry.row.items.isEmpty()) {
                    BrowseCategoryShellRow(
                        title = remember(appLanguage, entry.row.id, entry.row.titleKey, entry.row.displayTitle) {
                            viewModel.rowTitle(entry.row)
                        },
                        posterWidth = posterWidth,
                        posterHeight = posterHeight,
                    )
                    return@itemsIndexed
                }
                val showNewEpisodeBadge = entry.row.allowsNewEpisodeBadge()
                MobileMetadataBrowseRow(
                    row = entry.row,
                    viewModel = viewModel,
                    onItemClick = onItemClick,
                    onViewAllCatalog = onViewAllCatalog,
                    posterWidth = posterWidth,
                    posterHeight = posterHeight,
                    posterRowSpacing = posterRowSpacing,
                    newEpisodeSeriesIds = newEpisodeSeriesIds,
                    showNewEpisodeBadge = showNewEpisodeBadge,
                    top10Lookup = top10Lookup.takeIf { !entry.row.isTop10Row() },
                    useLargeTiles = useLargeTiles,
                    isActiveRow = entry.rowIndex == activeRowIndex,
                    onLeadItemChanged = { item ->
                        if (!preferHeroBackdrop || entry.rowIndex != firstContentRowIndex) {
                            onBrowseBackdropItem(item)
                        }
                    },
                    enableLeadTileFocus = true,
                    modifier = Modifier.padding(top = FinStreamDimens.RowSpacing),
                )
            }
        }
    }
}

private const val BrowseHeroKey = "browse_hero"

/**
 * Hero dociera po wierszach, a LazyColumn trzyma pierwszy widoczny klucz, więc baner
 * ląduje nad ekranem. Zapisana pozycja listy robi to samo przy kolejnym wejściu.
 * Trzymaj Home na banerze po każdym doładowaniu, aż użytkownik sam przewinie.
 */
@Composable
private fun RevealLateHero(columnState: LazyListState, showHero: Boolean) {
    LaunchedEffect(columnState, showHero) {
        if (!showHero) return@LaunchedEffect
        var pinToHero = true
        var ownScroll = false
        snapshotFlow {
            val first = columnState.layoutInfo.visibleItemsInfo.firstOrNull()
            HeroPinAnchor(
                key = first?.key,
                index = columnState.firstVisibleItemIndex,
                offset = columnState.firstVisibleItemScrollOffset,
                scrolling = columnState.isScrollInProgress,
            )
        }.collect { anchor ->
            if (!pinToHero) return@collect
            if (anchor.scrolling) {
                if (!ownScroll) pinToHero = false
                return@collect
            }
            if (ownScroll) ownScroll = false
            val heroAtTop = anchor.key == BrowseHeroKey && anchor.index == 0 && anchor.offset == 0
            if (heroAtTop || anchor.key == null) return@collect
            // Już na zerze, ale baner jeszcze nie wszedł do layoutu — scroll nic nie zmieni.
            if (anchor.index == 0 && anchor.offset == 0) return@collect
            ownScroll = true
            columnState.scrollToItem(0)
        }
    }
}

private data class HeroPinAnchor(
    val key: Any?,
    val index: Int,
    val offset: Int,
    val scrolling: Boolean,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MobileMetadataBrowseRow(
    row: BrowseContentRow,
    viewModel: BrowseViewModel,
    onItemClick: (DetailNavigationTarget) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit,
    posterWidth: Dp,
    posterHeight: Dp,
    posterRowSpacing: Dp,
    newEpisodeSeriesIds: Set<String>,
    showNewEpisodeBadge: Boolean,
    top10Lookup: Top10RankLookup?,
    useLargeTiles: Boolean,
    isActiveRow: Boolean = true,
    onLeadItemChanged: (MediaItem) -> Unit = {},
    enableLeadTileFocus: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (row.items.isEmpty()) return

    val appLanguage by Strings.languageFlow.collectAsState()
    val catalogType = CatalogType.fromRowId(row.id)
    val inactiveListState = rememberLazyListState()
    var focusedIndex by remember(row.id) { mutableIntStateOf(0) }
    val lastItemIndex = row.items.lastIndex
    val useSplitLayout = enableLeadTileFocus && isActiveRow

    LaunchedEffect(row.items.size) {
        focusedIndex = focusedIndex.coerceIn(0, lastItemIndex.coerceAtLeast(0))
    }

    val prefetchCenter = if (useSplitLayout) {
        focusedIndex
    } else {
        inactiveListState.firstVisibleItemIndex
    }.coerceIn(0, lastItemIndex.coerceAtLeast(0))
    val prefetchUrls = remember(row.items, prefetchCenter) {
        if (row.items.isEmpty()) return@remember emptyList()
        val start = (prefetchCenter - 1).coerceAtLeast(0)
        val end = (prefetchCenter + 3).coerceAtMost(row.items.lastIndex)
        (start..end).mapNotNull { index ->
            viewModel.posterUrl(row.items[index])
        }
    }
    PrefetchPosterImages(prefetchUrls)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = remember(appLanguage, row.id, row.titleKey, row.displayTitle) {
                viewModel.rowTitle(row)
            },
            style = RowTitleStyle(),
            color = FinStreamColors.TextPrimary,
            modifier = Modifier.padding(
                start = FinStreamDimens.ScreenPadding,
                bottom = 8.dp,
            ),
        )
        if (useSplitLayout) {
            val pagerState = rememberPagerState(
                initialPage = focusedIndex.coerceIn(0, lastItemIndex.coerceAtLeast(0)),
                pageCount = { row.items.size },
            )

            LaunchedEffect(pagerState.currentPage) {
                if (pagerState.currentPage != focusedIndex) {
                    focusedIndex = pagerState.currentPage
                }
            }

            LaunchedEffect(isActiveRow, pagerState.currentPage, row.items) {
                if (!isActiveRow || row.items.isEmpty()) return@LaunchedEffect
                val page = pagerState.currentPage.coerceIn(0, row.items.lastIndex)
                onLeadItemChanged(row.items[page])
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                beyondViewportPageCount = 1,
                contentPadding = PaddingValues(start = FinStreamDimens.ScreenPadding),
                pageSpacing = posterRowSpacing,
            ) { page ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(posterRowSpacing),
                ) {
                    MobileMetadataTile(
                        item = row.items[page],
                        isLeadTile = true,
                        useLargeTiles = useLargeTiles,
                        viewModel = viewModel,
                        onItemClick = onItemClick,
                        posterWidth = posterWidth,
                        posterHeight = posterHeight,
                        newEpisodeSeriesIds = newEpisodeSeriesIds,
                        showNewEpisodeBadge = showNewEpisodeBadge,
                        top10Lookup = top10Lookup,
                        itemIndex = page,
                    )
                    LazyRow(
                        userScrollEnabled = false,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(end = FinStreamDimens.ScreenPadding),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(posterRowSpacing),
                    ) {
                        val tailItems = row.items.drop(page + 1)
                        itemsIndexed(tailItems, key = { _, item -> item.id }) { relIndex, item ->
                            val absoluteIndex = page + 1 + relIndex
                            MobileMetadataTile(
                                item = item,
                                isLeadTile = false,
                                useLargeTiles = useLargeTiles,
                                viewModel = viewModel,
                                onItemClick = onItemClick,
                                posterWidth = posterWidth,
                                posterHeight = posterHeight,
                                newEpisodeSeriesIds = newEpisodeSeriesIds,
                                showNewEpisodeBadge = showNewEpisodeBadge,
                                top10Lookup = top10Lookup,
                                itemIndex = absoluteIndex,
                            )
                        }
                        if (catalogType != null) {
                            item(key = "view_all_${row.id}_$page") {
                                BrowseRowViewAllTile(
                                    posterWidth = posterWidth,
                                    posterHeight = posterHeight,
                                    onClick = { onViewAllCatalog(catalogType) },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyRow(
                state = inactiveListState,
                contentPadding = PaddingValues(
                    start = FinStreamDimens.ScreenPadding,
                    end = FinStreamDimens.ScreenPadding,
                ),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(posterRowSpacing),
            ) {
                itemsIndexed(row.items, key = { _, item -> item.id }) { _, item ->
                    MobileMetadataTile(
                        item = item,
                        isLeadTile = false,
                        useLargeTiles = useLargeTiles,
                        viewModel = viewModel,
                        onItemClick = onItemClick,
                        posterWidth = posterWidth,
                        posterHeight = posterHeight,
                        newEpisodeSeriesIds = newEpisodeSeriesIds,
                        showNewEpisodeBadge = showNewEpisodeBadge,
                        top10Lookup = top10Lookup,
                    )
                }
                if (catalogType != null) {
                    item(key = "view_all_${row.id}") {
                        BrowseRowViewAllTile(
                            posterWidth = posterWidth,
                            posterHeight = posterHeight,
                            onClick = { onViewAllCatalog(catalogType) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseRowViewAllTile(
    posterWidth: Dp,
    posterHeight: Dp,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(posterWidth)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(posterWidth)
                .padding(top = posterHeight / 3),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = S(Strings.StringKey.VIEW_ALL),
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MobileMetadataTile(
    item: MediaItem,
    isLeadTile: Boolean,
    useLargeTiles: Boolean,
    viewModel: BrowseViewModel,
    onItemClick: (DetailNavigationTarget) -> Unit,
    posterWidth: Dp,
    posterHeight: Dp,
    newEpisodeSeriesIds: Set<String>,
    showNewEpisodeBadge: Boolean,
    top10Lookup: Top10RankLookup? = null,
    itemIndex: Int = 0,
) {
    val poster = viewModel.toPosterItem(
        item = item,
        newEpisodeSeriesIds = newEpisodeSeriesIds,
        enableNewEpisodeBadge = showNewEpisodeBadge,
        top10Lookup = top10Lookup,
    )
    val metadata = viewModel.browseTileMetadataParts(item)
    val leadTileWidth = browseLeadTileWidth(useLargeTiles)
    val tileWidth = if (isLeadTile) leadTileWidth else posterWidth
    val tileHeight = posterHeight
    val logoUrl = viewModel.logoUrl(item)
    val compactRibbon = poster.compactRibbon
    val badgeScale = if (useLargeTiles) TileBadgeScale.Tablet else TileBadgeScale.Default
    val focusBadges = resolveTileFocusBadges(
        item = item,
        newEpisodeSeriesIds = newEpisodeSeriesIds,
        showNewEpisodeBadge = showNewEpisodeBadge,
        top10RankLabel = (compactRibbon as? CompactTileRibbon.Top10)?.label,
        labelFor = Strings::tileFocusBadgeLabel,
        newContentLabels = Strings.compactTileRibbonLabels(),
    )
    val onTileClick = {
        onItemClick(item.resolveDetailNavigationTarget())
    }

    Column(
        modifier = Modifier
            .then(if (isLeadTile) Modifier.animateContentSize() else Modifier)
            .width(tileWidth + 16.dp),
    ) {
        if (isLeadTile) {
            val imageUrl = viewModel.backdropUrl(item) ?: viewModel.posterUrl(item)
            Box(
                modifier = Modifier
                    .width(tileWidth)
                    .height(tileHeight)
                    .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
                    .clickable(onClick = onTileClick),
            ) {
                if (imageUrl != null) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = poster.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(FinStreamColors.SurfaceElevated),
                    )
                }
                TilePosterLogoOverlay(
                    title = poster.title,
                    logoUrl = logoUrl,
                    size = TileTitleLogoSize.Focused,
                    useLargeText = useLargeTiles,
                )
                BrowseTileBadgeLayer(
                    badges = focusBadges,
                    badgeScale = badgeScale,
                    showFocusBadges = true,
                )
                PosterPlaybackIndicator(progress = poster.progress)
            }
            Column(
                modifier = Modifier
                    .width(tileWidth)
                    .padding(top = 8.dp),
            ) {
                if (metadata.isNotEmpty()) {
                    FinStreamMetadataLine(
                        parts = metadata,
                        useLargeText = useLargeTiles,
                    )
                }
                BrowseTileSynopsis(
                    overview = item.overview,
                    useLargeText = useLargeTiles,
                    modifier = Modifier.padding(top = if (metadata.isNotEmpty()) 4.dp else 0.dp),
                )
            }
        } else if (useLargeTiles) {
            Box(
                modifier = Modifier
                    .width(tileWidth)
                    .height(tileHeight)
                    .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
                    .clickable(onClick = onTileClick),
            ) {
                if (poster.imageUrl != null) {
                    AsyncImage(
                        model = poster.imageUrl,
                        contentDescription = poster.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(FinStreamColors.SurfaceElevated),
                    )
                }
                CompactTileRibbonOverlay(
                    ribbon = compactRibbon,
                    scale = badgeScale,
                )
                BrowseTileBadgeLayer(
                    badges = emptyList(),
                    badgeScale = badgeScale,
                    showWatchAgainOnly = item.isFullyWatched(),
                    watchAgainLabel = S(Strings.StringKey.WATCH_AGAIN),
                )
                PosterPlaybackIndicator(progress = poster.progress)
            }
        } else {
            PosterCard(
                title = poster.title,
                imageUrl = poster.imageUrl,
                progress = poster.progress,
                aspect = com.finstream.designsystem.components.PosterAspect.Standard,
                posterWidthOverride = tileWidth,
                posterHeightOverride = tileHeight,
                onClick = onTileClick,
                showRecentlyAddedBadge = false,
                recentlyAddedLabel = S(Strings.StringKey.RECENTLY_ADDED),
                showNewEpisodeBadge = false,
                newEpisodeLabel = S(Strings.StringKey.NEW_EPISODE),
                compactRibbon = compactRibbon,
                badgeScale = badgeScale,
            )
        }
    }
}

private fun browseLeadTileWidth(useLargeTiles: Boolean) =
    if (useLargeTiles) FinStreamDimens.TabletBrowseFocusedWidth else FinStreamDimens.TvBrowseFocusedWidth

private fun browsePosterWidth(useLargeTiles: Boolean) =
    if (useLargeTiles) FinStreamDimens.TabletPosterWidth else FinStreamDimens.PosterWidth

private fun browsePosterHeight(useLargeTiles: Boolean) =
    if (useLargeTiles) FinStreamDimens.TabletPosterHeight else FinStreamDimens.PosterHeight

private fun browsePosterRowSpacing(useLargeTiles: Boolean) =
    if (useLargeTiles) FinStreamDimens.TabletPosterRowSpacing else FinStreamDimens.PosterRowSpacing

private fun BrowseContentRow.allowsNewEpisodeBadge(): Boolean =
    titleKey != "row_my_list" && titleKey != "row_recently_watched"

@Composable
private fun PrefetchBrowseViewportImages(
    heroItems: List<MediaItem>,
    rows: List<BrowseContentRow>,
    viewModel: BrowseViewModel,
) {
    val urls = remember(heroItems, rows) {
        buildList {
            heroItems.take(3).forEach { item ->
                viewModel.backdropUrl(item)?.let(::add)
            }
            rows.take(2).forEach { row ->
                row.items.take(6).forEach { item ->
                    viewModel.posterUrl(item)?.let(::add)
                }
            }
        }.distinct().take(18)
    }
    PrefetchPosterImages(urls)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MobileHeroCarousel(
    items: List<MediaItem>,
    viewModel: BrowseViewModel,
    onPlayClick: (String, Long) -> Unit,
    onInfoClick: (DetailNavigationTarget) -> Unit,
    useLargeTiles: Boolean = false,
    newEpisodeSeriesIds: Set<String> = emptySet(),
    onHeroItemChanged: (MediaItem) -> Unit = {},
) {
    if (useLargeTiles) {
        TabletBrowseHeroCarousel(
            items = items,
            viewModel = viewModel,
            onPlayClick = onPlayClick,
            onInfoClick = onInfoClick,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            onHeroItemChanged = onHeroItemChanged,
        )
        return
    }

    val pagerState = rememberPagerState(pageCount = { items.size })

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = FinStreamDimens.ScreenPadding,
                vertical = FinStreamDimens.RowSpacing,
            ),
    ) { page ->
        val hero = items[page]
        var isFavorite by remember(hero.id) { mutableStateOf(hero.isFavorite) }
        LaunchedEffect(hero.id, hero.isFavorite) {
            isFavorite = hero.isFavorite
        }
        HeroBanner(
            title = hero.name,
            overview = null,
            backdropUrl = viewModel.backdropUrl(hero),
            logoUrl = viewModel.logoUrl(hero),
            variant = HeroVariant.Mobile,
            metadataParts = emptyList(),
            onPlayClick = { onPlayClick(hero.id, hero.resumePlaybackTicks()) },
            onInfoClick = { onInfoClick(hero.resolveDetailNavigationTarget()) },
            playLabel = if (hero.shouldShowResume()) {
                S(Strings.StringKey.RESUME)
            } else {
                S(Strings.StringKey.PLAY)
            },
            listLabel = S(Strings.StringKey.MY_LIST),
            onListClick = {
                viewModel.toggleFavorite(hero.copy(isFavorite = isFavorite))
                isFavorite = !isFavorite
            },
            isFavorite = isFavorite,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabletBrowseHeroCarousel(
    items: List<MediaItem>,
    viewModel: BrowseViewModel,
    onPlayClick: (String, Long) -> Unit,
    onInfoClick: (DetailNavigationTarget) -> Unit,
    newEpisodeSeriesIds: Set<String> = emptySet(),
    onHeroItemChanged: (MediaItem) -> Unit = {},
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val panelShape = RoundedCornerShape(FinStreamDimens.TvHeroPanelCorner)
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val heroHeight = if (isLandscape) {
        FinStreamDimens.TabletBrowseHeroZoneHeight * 7f / 6f
    } else {
        FinStreamDimens.TabletBrowseHeroZoneHeight
    }

    LaunchedEffect(pagerState.currentPage, items) {
        items.getOrNull(pagerState.currentPage)?.let(onHeroItemChanged)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = FinStreamDimens.ScreenPadding,
                end = FinStreamDimens.ScreenPadding,
                bottom = FinStreamDimens.RowSpacing,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .clip(panelShape)
                .border(
                    width = 1.dp,
                    color = FinStreamColors.TextPrimary.copy(alpha = 0.25f),
                    shape = panelShape,
                ),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val hero = items[page]
                var isFavorite by remember(hero.id) { mutableStateOf(hero.isFavorite) }
                LaunchedEffect(hero.id, hero.isFavorite) {
                    isFavorite = hero.isFavorite
                }
                val imageUrl = viewModel.backdropUrl(hero) ?: viewModel.posterUrl(hero)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onInfoClick(hero.resolveDetailNavigationTarget()) },
                ) {
                    if (imageUrl != null) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = hero.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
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
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0f to FinStreamColors.HeroVignetteStart,
                                        0.55f to Color.Transparent,
                                        1f to Color.Transparent,
                                    ),
                                ),
                            ),
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(),
                    ) {
                        HeroBannerContent(
                            title = hero.name,
                            overview = hero.overview,
                            logoUrl = viewModel.logoUrl(hero),
                            metadataParts = viewModel.metadataParts(hero),
                            onPlayClick = { onPlayClick(hero.id, hero.resumePlaybackTicks()) },
                            onInfoClick = { onInfoClick(hero.resolveDetailNavigationTarget()) },
                            variant = HeroVariant.Tv,
                            layout = HeroBannerLayout.FullBleedOverlay,
                            useHeroPillButtons = true,
                            playLabel = if (hero.shouldShowResume()) {
                                S(Strings.StringKey.RESUME)
                            } else {
                                S(Strings.StringKey.PLAY)
                            },
                            infoLabel = S(Strings.StringKey.MORE_INFO),
                            listLabel = S(Strings.StringKey.MY_LIST),
                            onListClick = {
                                viewModel.toggleFavorite(hero.copy(isFavorite = isFavorite))
                                isFavorite = !isFavorite
                            },
                            isFavorite = isFavorite,
                            focusBadges = resolveTileFocusBadges(
                                item = hero,
                                newEpisodeSeriesIds = newEpisodeSeriesIds,
                                showNewEpisodeBadge = true,
                                top10RankLabel = null,
                                labelFor = Strings::tileFocusBadgeLabel,
                                newContentLabels = Strings.compactTileRibbonLabels(),
                            ),
                            focusBadgeScale = TileBadgeScale.Tablet,
                        )
                    }

                    PosterPlaybackIndicator(progress = hero.partialPlaybackProgress())
                }
            }
        }
    }
}
