package com.finstream.tv.ui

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.android.core.viewmodel.CatalogViewModel
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.RowTitleStyle
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.resolveDetailNavigationTarget
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun TvCatalogGridScreen(
    catalogType: CatalogType,
    onBack: () -> Unit,
    onItemClick: (DetailNavigationTarget) -> Unit,
    navFocusRequester: FocusRequester? = null,
    restoreFocusItemId: String? = null,
    onRestoreFocusConsumed: () -> Unit = {},
    viewModel: CatalogViewModel = koinViewModel { parametersOf(catalogType) },
) {
    val state by viewModel.uiState.collectAsState()
    val gridState = rememberLazyGridState()
    val backFocusRequester = remember { FocusRequester() }
    val firstItemFocusRequester = remember { FocusRequester() }
    val restoreItemFocusRequester = remember { FocusRequester() }
    var focusedGridIndex by remember { mutableIntStateOf(0) }
    var initialFocusApplied by remember { mutableStateOf(false) }
    val topPadding = FinStreamDimens.NavTopBarHeight + FinStreamDimens.ScreenPadding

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

    LaunchedEffect(state.isLoading, state.items.map { it.id }, restoreFocusItemId) {
        when {
            state.isLoading -> return@LaunchedEffect
            state.error != null || state.items.isEmpty() -> {
                if (!initialFocusApplied) {
                    initialFocusApplied = true
                    runCatching { backFocusRequester.requestFocus() }
                }
            }
            restoreFocusItemId != null -> {
                val id = restoreFocusItemId
                var index = state.items.indexOfFirst { it.id == id }
                if (index < 0) {
                    delay(48)
                    index = state.items.indexOfFirst { it.id == id }
                }
                if (index < 0) {
                    onRestoreFocusConsumed()
                    if (!initialFocusApplied) {
                        initialFocusApplied = true
                        runCatching { firstItemFocusRequester.requestFocus() }
                    }
                    return@LaunchedEffect
                }
                focusedGridIndex = index
                initialFocusApplied = true
                val requester = if (index == 0) firstItemFocusRequester else restoreItemFocusRequester
                repeat(6) { attempt ->
                    // Grid has back + header before items → scroll to item slot index + 2.
                    gridState.scrollToItem(index + 2)
                    delay(16L * (attempt + 1))
                    val focused = runCatching { requester.requestFocus() }.getOrDefault(false)
                    if (focused) {
                        onRestoreFocusConsumed()
                        return@LaunchedEffect
                    }
                }
                onRestoreFocusConsumed()
            }
            !initialFocusApplied -> {
                initialFocusApplied = true
                runCatching { firstItemFocusRequester.requestFocus() }
            }
        }
    }

    LaunchedTvGridFocusScrollEffect(
        gridState = gridState,
        focusedItemIndex = 2 + focusedGridIndex,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = FinStreamColors.Accent)
                }
            }
            state.error != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    HeroPillButton(
                        text = S(Strings.StringKey.BACK),
                        onClick = onBack,
                        modifier = Modifier.focusRequester(backFocusRequester),
                    )
                }
            }
            state.items.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    HeroPillButton(
                        text = S(Strings.StringKey.BACK),
                        onClick = onBack,
                        modifier = Modifier.focusRequester(backFocusRequester),
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(FinStreamDimens.PosterWidth + FinStreamDimens.PosterRowSpacing),
                    state = gridState,
                    contentPadding = PaddingValues(
                        start = FinStreamDimens.ScreenPadding,
                        end = FinStreamDimens.ScreenPadding,
                        top = topPadding,
                        bottom = FinStreamDimens.ScreenPadding,
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "catalog_back") {
                        HeroPillButton(
                            text = S(Strings.StringKey.BACK),
                            onClick = onBack,
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .focusRequester(backFocusRequester)
                                .focusProperties {
                                    down = firstItemFocusRequester
                                    navFocusRequester?.let { up = it }
                                },
                        )
                    }
                    item(key = "catalog_header") {
                        Text(
                            text = catalogHeaderTitle(catalogType, state.totalCount),
                            style = RowTitleStyle(),
                            color = FinStreamColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                        )
                    }

                    itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                        val restoreId = restoreFocusItemId
                        FinStreamTvCompactTile(
                            item = item,
                            backdropUrl = viewModel.backdropUrl(item),
                            posterUrl = viewModel.posterUrl(item),
                            logoUrl = viewModel.logoUrl(item),
                            onClick = { onItemClick(item.resolveDetailNavigationTarget()) },
                            newEpisodeSeriesIds = if (catalogType == CatalogType.Series) {
                                state.newEpisodeSeriesIds
                            } else {
                                emptySet()
                            },
                            modifier = Modifier.padding(end = 8.dp, bottom = 8.dp),
                            focusRequester = when {
                                index == 0 -> firstItemFocusRequester
                                restoreId != null && item.id == restoreId -> restoreItemFocusRequester
                                else -> null
                            },
                            focusPropertiesBlock = {
                                up = navFocusRequester ?: backFocusRequester
                            },
                            onFocusChanged = { focused ->
                                if (focused) focusedGridIndex = index
                            },
                        )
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
    return if (totalCount > 0) {
        "$title ($totalCount)"
    } else {
        title
    }
}
