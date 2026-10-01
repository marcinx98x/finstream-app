package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import com.finstream.ui.components.lazyBottomContentPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.android.core.viewmodel.SearchViewModel
import com.finstream.designsystem.components.FinStreamPlayIcon
import com.finstream.designsystem.components.PosterCard
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resolveDetailNavigationTarget
import org.koin.androidx.compose.koinViewModel

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onItemClick: (DetailNavigationTarget) -> Unit,
    showBackButton: Boolean = true,
    useTvLayout: Boolean = false,
    useLargeTiles: Boolean = false,
    contentEntryFocusRequester: FocusRequester? = null,
    navFocusRequester: FocusRequester? = null,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val horizontalPadding = FinStreamDimens.ScreenPadding
    val results = viewModel.displayedResultsForMobile()

    if (useTvLayout) {
        val topContentPadding = FinStreamDimens.NavTopBarHeight + FinStreamDimens.ScreenPadding
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(FinStreamColors.Background),
        ) {
            LazyColumn(
                modifier = Modifier
                    .width(240.dp)
                    .fillMaxHeight()
                    .padding(
                        top = topContentPadding,
                        bottom = FinStreamDimens.ScreenPadding,
                    ),
            ) {
                items(state.genres) { genre ->
                    Text(
                        text = genre,
                        color = if (state.selectedGenre == genre) {
                            FinStreamColors.TextPrimary
                        } else {
                            FinStreamColors.TextSecondary
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectGenre(genre) }
                            .padding(horizontal = horizontalPadding, vertical = 12.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = topContentPadding,
                        bottom = FinStreamDimens.ScreenPadding,
                    ),
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::updateQuery,
                    placeholder = { Text(S(Strings.StringKey.SEARCH_HINT)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (contentEntryFocusRequester != null) {
                                Modifier
                                    .focusRequester(contentEntryFocusRequester)
                                    .focusProperties {
                                        if (navFocusRequester != null) {
                                            up = navFocusRequester
                                        }
                                    }
                            } else {
                                Modifier
                            },
                        ),
                    singleLine = true,
                )
                SearchResultsBody(
                    isSearching = state.isSearching,
                    isLoadingMore = state.isLoadingMoreResults,
                    hasMoreResults = state.hasMoreResults,
                    results = results,
                    query = state.query,
                    onItemClick = onItemClick,
                    onLoadMore = viewModel::loadMoreSearchResults,
                    navFocusRequester = navFocusRequester,
                    posterUrl = viewModel::posterUrl,
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .then(if (showBackButton) Modifier.navigationBarsPadding() else Modifier)
            .background(FinStreamColors.Background)
            .padding(horizontal = horizontalPadding, vertical = FinStreamDimens.ScreenPadding),
    ) {
        if (showBackButton) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = S(Strings.StringKey.BACK),
                    tint = FinStreamColors.TextPrimary,
                )
            }
        }
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::updateQuery,
            placeholder = { Text(S(Strings.StringKey.SEARCH_HINT)) },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (contentEntryFocusRequester != null) {
                        Modifier
                            .focusRequester(contentEntryFocusRequester)
                            .focusProperties {
                                if (navFocusRequester != null) {
                                    left = navFocusRequester
                                }
                            }
                    } else {
                        Modifier
                    },
                ),
            singleLine = true,
        )
        MobileSearchResultsBody(
            isSearching = state.isSearching,
            isLoadingMore = state.isLoadingMoreResults,
            hasMoreResults = state.hasMoreResults,
            results = results,
            query = state.query,
            onItemClick = onItemClick,
            onLoadMore = viewModel::loadMoreSearchResults,
            backdropUrl = viewModel::backdropUrl,
            useLargeTiles = useLargeTiles,
        )
    }
}

@Composable
private fun SearchResultsBody(
    isSearching: Boolean,
    isLoadingMore: Boolean,
    hasMoreResults: Boolean,
    results: List<com.finstream.shared.model.MediaItem>,
    query: String,
    onItemClick: (DetailNavigationTarget) -> Unit,
    onLoadMore: () -> Unit,
    navFocusRequester: FocusRequester?,
    posterUrl: (com.finstream.shared.model.MediaItem) -> String?,
) {
    when {
        isSearching -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FinStreamColors.Accent)
            }
        }
        results.isEmpty() && query.length >= 2 -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = S(Strings.StringKey.NO_RESULTS), color = FinStreamColors.TextSecondary)
            }
        }
        results.isNotEmpty() -> {
            val gridState = rememberLazyGridState()

            LaunchedEffect(gridState, hasMoreResults, isSearching, isLoadingMore) {
                snapshotFlow {
                    val layoutInfo = gridState.layoutInfo
                    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                    val totalItems = layoutInfo.totalItemsCount
                    lastVisible >= totalItems - 4 && totalItems > 0
                }.collect { nearEnd ->
                    if (nearEnd && hasMoreResults) {
                        onLoadMore()
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(120.dp),
                state = gridState,
                modifier = Modifier.padding(top = 16.dp),
            ) {
                itemsIndexed(results, key = { _, item -> item.id }) { index, item ->
                    PosterCard(
                        title = item.name,
                        imageUrl = posterUrl(item),
                        progress = item.partialPlaybackProgress(),
                        onClick = { onItemClick(item.resolveDetailNavigationTarget()) },
                        focusPropertiesBlock = if (index == 0 && navFocusRequester != null) {
                            { up = navFocusRequester }
                        } else {
                            null
                        },
                    )
                }
                if (isLoadingMore) {
                    item(key = "search_loading_more") {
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

@Composable
private fun MobileSearchResultsBody(
    isSearching: Boolean,
    isLoadingMore: Boolean,
    hasMoreResults: Boolean,
    results: List<com.finstream.shared.model.MediaItem>,
    query: String,
    onItemClick: (DetailNavigationTarget) -> Unit,
    onLoadMore: () -> Unit,
    backdropUrl: (com.finstream.shared.model.MediaItem) -> String?,
    useLargeTiles: Boolean = false,
) {
    when {
        isSearching -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FinStreamColors.Accent)
            }
        }
        results.isEmpty() && query.length >= 2 -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = S(Strings.StringKey.NO_RESULTS), color = FinStreamColors.TextSecondary)
            }
        }
        results.isNotEmpty() -> {
            val listState = rememberLazyListState()

            LaunchedEffect(listState, hasMoreResults, isSearching, isLoadingMore) {
                snapshotFlow {
                    val layoutInfo = listState.layoutInfo
                    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                    val totalItems = layoutInfo.totalItemsCount
                    lastVisible >= totalItems - 4 && totalItems > 0
                }.collect { nearEnd ->
                    if (nearEnd && hasMoreResults) {
                        onLoadMore()
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (useLargeTiles) 8.dp else 4.dp),
                contentPadding = lazyBottomContentPadding(extra = 0.dp),
            ) {
                items(results, key = { it.id }) { item ->
                    SearchResultHorizontalCard(
                        item = item,
                        backdropUrl = backdropUrl(item),
                        useLargeTiles = useLargeTiles,
                        onClick = { onItemClick(item.resolveDetailNavigationTarget()) },
                    )
                }
                if (isLoadingMore) {
                    item(key = "search_loading_more") {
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

@Composable
private fun SearchResultHorizontalCard(
    item: com.finstream.shared.model.MediaItem,
    backdropUrl: String?,
    onClick: () -> Unit,
    useLargeTiles: Boolean = false,
) {
    val thumbWidth = if (useLargeTiles) 280.dp else 140.dp
    val thumbHeight = if (useLargeTiles) 160.dp else 80.dp
    val playIconSize = if (useLargeTiles) 40.dp else 28.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = if (useLargeTiles) 6.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = backdropUrl,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(thumbWidth)
                .height(thumbHeight)
                .clip(RoundedCornerShape(4.dp)),
        )
        Text(
            text = item.name,
            style = if (useLargeTiles) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = FinStreamColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = if (useLargeTiles) 16.dp else 12.dp),
        )
        FinStreamPlayIcon(
            size = playIconSize,
            tint = FinStreamColors.TextPrimary,
        )
    }
}
