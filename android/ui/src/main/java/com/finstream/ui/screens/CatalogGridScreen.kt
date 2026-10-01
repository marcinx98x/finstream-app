package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import com.finstream.ui.components.navigationBarBottomPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.android.core.viewmodel.CatalogViewModel
import com.finstream.designsystem.components.BrowseTileBadgeLayer
import com.finstream.designsystem.components.CompactTileRibbonOverlay
import com.finstream.designsystem.components.PosterCard
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.designsystem.components.TileBadgeScale
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.RowTitleStyle
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.isFullyWatched
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resolveCompactTileRibbon
import com.finstream.shared.model.resolveDetailNavigationTarget
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun CatalogGridScreen(
    catalogType: CatalogType,
    onBack: () -> Unit,
    onItemClick: (DetailNavigationTarget) -> Unit,
    useLargeTiles: Boolean = false,
    viewModel: CatalogViewModel = koinViewModel { parametersOf(catalogType) },
) {
    val state by viewModel.uiState.collectAsState()
    val gridState = rememberLazyGridState()
    val horizontalPadding = FinStreamDimens.ScreenPadding
    val gridBottomPadding = navigationBarBottomPadding() + FinStreamDimens.ScreenPadding
    val posterWidth = if (useLargeTiles) FinStreamDimens.TabletPosterWidth else FinStreamDimens.PosterWidth
    val posterHeight = if (useLargeTiles) FinStreamDimens.TabletPosterHeight else FinStreamDimens.PosterHeight
    val gridMinCell = if (useLargeTiles) FinStreamDimens.TabletCatalogGridMinCell else FinStreamDimens.PosterWidth
    val ribbonLabels = remember { Strings.compactTileRibbonLabels() }
    val badgeScale = if (useLargeTiles) TileBadgeScale.Tablet else TileBadgeScale.Default

    LaunchedEffect(gridState, state.hasMore, state.isLoading, state.isLoadingMore) {
        snapshotFlow {
            val layoutInfo = gridState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val totalItems = layoutInfo.totalItemsCount
            lastVisible >= totalItems - 4 && totalItems > 0
        }.collect { nearEnd ->
            if (nearEnd) {
                viewModel.loadNextPage()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(FinStreamColors.Background),
    ) {
        when {
            state.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = FinStreamColors.Accent)
                }
            }
            state.error != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = state.error ?: S(Strings.StringKey.ERROR_GENERIC), color = FinStreamColors.Accent)
                }
            }
            state.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = S(Strings.StringKey.NO_RESULTS), color = FinStreamColors.TextSecondary)
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(gridMinCell),
                    state = gridState,
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = FinStreamDimens.ScreenPadding,
                        bottom = gridBottomPadding,
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "catalog_header") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = S(Strings.StringKey.BACK),
                                    tint = FinStreamColors.TextPrimary,
                                )
                            }
                            Text(
                                text = catalogHeaderTitle(catalogType, state.totalCount),
                                style = RowTitleStyle(),
                                color = FinStreamColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 48.dp),
                            )
                        }
                    }

                    itemsIndexed(state.items, key = { _, item -> item.id }) { _, item ->
                        val ribbon = resolveCompactTileRibbon(
                            item = item,
                            top10 = null,
                            newEpisodeSeriesIds = state.newEpisodeSeriesIds,
                            labels = ribbonLabels,
                            showNewContentBadges = true,
                        )
                        if (useLargeTiles) {
                            Box(
                                modifier = Modifier
                                    .width(posterWidth)
                                    .height(posterHeight)
                                    .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
                                    .clickable { onItemClick(item.resolveDetailNavigationTarget()) },
                            ) {
                                val imageUrl = viewModel.posterUrl(item)
                                if (imageUrl != null) {
                                    AsyncImage(
                                        model = imageUrl,
                                        contentDescription = item.name,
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
                                    ribbon = ribbon,
                                    scale = badgeScale,
                                )
                                BrowseTileBadgeLayer(
                                    badges = emptyList(),
                                    badgeScale = TileBadgeScale.Tablet,
                                    showWatchAgainOnly = item.isFullyWatched(),
                                    watchAgainLabel = S(Strings.StringKey.WATCH_AGAIN),
                                )
                                PosterPlaybackIndicator(progress = item.partialPlaybackProgress())
                            }
                        } else {
                            PosterCard(
                                title = item.name,
                                imageUrl = viewModel.posterUrl(item),
                                progress = item.partialPlaybackProgress(),
                                showRecentlyAddedBadge = false,
                                recentlyAddedLabel = S(Strings.StringKey.RECENTLY_ADDED),
                                showNewEpisodeBadge = false,
                                newEpisodeLabel = S(Strings.StringKey.NEW_EPISODE),
                                compactRibbon = ribbon,
                                posterWidthOverride = posterWidth,
                                posterHeightOverride = posterHeight,
                                badgeScale = TileBadgeScale.Default,
                                onClick = { onItemClick(item.resolveDetailNavigationTarget()) },
                            )
                        }
                    }

                    if (state.isLoadingMore) {
                        item(key = "loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = S(Strings.StringKey.LOADING_MORE),
                                    color = FinStreamColors.TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun catalogHeaderTitle(catalogType: CatalogType, totalCount: Int): String {
    val title = when (catalogType) {
        CatalogType.Movies -> S(Strings.StringKey.ROW_ALL_MOVIES)
        CatalogType.Series -> S(Strings.StringKey.ROW_ALL_SERIES)
    }
    return if (totalCount > 0) "$title ($totalCount)" else title
}
