package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.components.PosterCard
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.RowTitleStyle
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.isRecentlyAddedToLibrary
import com.finstream.shared.model.showsNewEpisodeBadge
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.presentation.CatalogController
import com.finstream.shared.presentation.CatalogType
import com.finstream.shared.repository.LibraryRepository
import org.koin.java.KoinJavaComponent.getKoin

@Composable
fun DesktopCatalogScreen(
    catalogType: CatalogType,
    onBack: () -> Unit,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val libraryRepository = remember { getKoin().get<LibraryRepository>() }
    val scope = rememberCoroutineScope()
    val controller = remember(catalogType) {
        CatalogController(libraryRepository, catalogType, scope)
    }
    val state by controller.uiState.collectAsState()
    val gridState = rememberLazyGridState()

    LaunchedEffect(gridState, state.hasMore, state.isLoading, state.isLoadingMore) {
        snapshotFlow {
            val layoutInfo = gridState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val totalItems = layoutInfo.totalItemsCount
            lastVisible >= totalItems - 4 && totalItems > 0
        }.collect { nearEnd ->
            if (nearEnd) {
                controller.loadNextPage()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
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
                    Text(state.error ?: S(Strings.StringKey.ERROR_GENERIC), color = FinStreamColors.Accent)
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(FinStreamDimens.PosterWidth + FinStreamDimens.PosterRowSpacing),
                    state = gridState,
                    contentPadding = PaddingValues(FinStreamDimens.ScreenPadding),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "catalog_header") {
                        Text(
                            text = S(Strings.StringKey.BACK),
                            color = FinStreamColors.TextSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onBack)
                                .padding(bottom = 8.dp),
                        )
                        Text(
                            text = Strings.rowTitle(catalogType.titleKey),
                            style = RowTitleStyle(),
                            fontWeight = FontWeight.Bold,
                            color = FinStreamColors.TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = FinStreamDimens.RowSpacing),
                        )
                    }
                    itemsIndexed(state.items, key = { _, item -> item.id }) { _, item ->
                        val showNewEpisode = catalogType == CatalogType.Series &&
                            item.showsNewEpisodeBadge(state.newEpisodeSeriesIds)
                        PosterCard(
                            title = item.name,
                            imageUrl = controller.posterUrl(item),
                            progress = item.partialPlaybackProgress(),
                            showRecentlyAddedBadge = item.isRecentlyAddedToLibrary() && !showNewEpisode,
                            recentlyAddedLabel = S(Strings.StringKey.RECENTLY_ADDED),
                            showNewEpisodeBadge = showNewEpisode,
                            newEpisodeLabel = S(Strings.StringKey.NEW_EPISODE),
                            onClick = { onItemClick(item.id) },
                        )
                    }
                    if (state.isLoadingMore) {
                        item(key = "catalog_loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = FinStreamColors.Accent)
                            }
                        }
                    }
                }
            }
        }
    }
}
