package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.components.PosterCard
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.presentation.SearchController
import com.finstream.shared.repository.LibraryRepository
import org.koin.java.KoinJavaComponent.getKoin

@Composable
fun DesktopSearchScreen(
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val libraryRepository = remember { getKoin().get<LibraryRepository>() }
    val scope = rememberCoroutineScope()
    val controller = remember { SearchController(libraryRepository, scope) }
    val state by controller.uiState.collectAsState()
    val results = controller.displayedResults()

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        LazyColumn(
            modifier = Modifier
                .width(220.dp)
                .fillMaxSize()
                .padding(FinStreamDimens.ScreenPadding),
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
                        .clickable { controller.selectGenre(genre) }
                        .padding(vertical = 8.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .padding(
                    top = FinStreamDimens.ScreenPadding,
                    end = FinStreamDimens.ScreenPadding,
                    bottom = FinStreamDimens.ScreenPadding,
                ),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = controller::updateQuery,
                placeholder = { Text(S(Strings.StringKey.SEARCH_HINT)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            when {
                state.isSearching -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = FinStreamColors.Accent)
                    }
                }
                results.isEmpty() && state.query.length >= 2 -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(S(Strings.StringKey.NO_RESULTS), color = FinStreamColors.TextSecondary)
                    }
                }
                results.isNotEmpty() -> {
                    val gridState = rememberLazyGridState()

                    LaunchedEffect(gridState, state.hasMoreResults, state.isSearching, state.isLoadingMoreResults) {
                        snapshotFlow {
                            val layoutInfo = gridState.layoutInfo
                            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                            val totalItems = layoutInfo.totalItemsCount
                            lastVisible >= totalItems - 4 && totalItems > 0
                        }.collect { nearEnd ->
                            if (nearEnd && state.hasMoreResults) {
                                controller.loadMoreSearchResults()
                            }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(120.dp),
                        state = gridState,
                        modifier = Modifier.padding(top = 16.dp),
                    ) {
                        itemsIndexed(results, key = { _, item -> item.id }) { _, item ->
                            PosterCard(
                                title = item.name,
                                imageUrl = controller.posterUrl(item),
                                progress = item.partialPlaybackProgress(),
                                onClick = { onItemClick(item.id) },
                            )
                        }
                        if (state.isLoadingMoreResults) {
                            item(key = "search_loading_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        S(Strings.StringKey.LOADING_MORE),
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
}
