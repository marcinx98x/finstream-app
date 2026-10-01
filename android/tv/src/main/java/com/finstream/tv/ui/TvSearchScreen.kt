package com.finstream.tv.ui



import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.PaddingValues

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.layout.fillMaxHeight

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.lazy.LazyColumn

import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.foundation.lazy.rememberLazyListState

import androidx.compose.foundation.lazy.grid.GridCells

import androidx.compose.foundation.lazy.grid.LazyGridState

import androidx.compose.foundation.lazy.grid.LazyVerticalGrid

import androidx.compose.foundation.lazy.grid.itemsIndexed

import androidx.compose.foundation.lazy.grid.rememberLazyGridState

import androidx.compose.material3.CircularProgressIndicator

import androidx.compose.material3.Text

import androidx.compose.runtime.Composable

import androidx.compose.runtime.CompositionLocalProvider

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.runtime.collectAsState

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableIntStateOf

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.remember

import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.runtime.setValue

import androidx.compose.runtime.snapshotFlow

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.focus.FocusRequester

import androidx.compose.ui.focus.focusProperties

import androidx.compose.ui.focus.focusRequester

import androidx.compose.ui.input.key.Key

import androidx.compose.ui.input.key.KeyEventType

import androidx.compose.ui.input.key.key

import androidx.compose.ui.input.key.onPreviewKeyEvent

import androidx.compose.ui.input.key.type

import androidx.compose.ui.unit.dp

import com.finstream.android.core.viewmodel.SearchViewModel

import com.finstream.designsystem.theme.FinStreamColors

import com.finstream.designsystem.theme.FinStreamDimens

import com.finstream.designsystem.theme.searchGridVisibleHeight

import com.finstream.shared.i18n.S

import com.finstream.shared.i18n.Strings

import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.MediaItem

import com.finstream.shared.model.SearchHint
import com.finstream.shared.model.resolveDetailNavigationTarget

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

import org.koin.androidx.compose.koinViewModel



private val SearchSidebarWidth = 220.dp

private val SearchResultsTopInset = 12.dp



private fun gridColumnCount(gridState: LazyGridState): Int {

    val layoutInfo = gridState.layoutInfo

    val topRowY = layoutInfo.visibleItemsInfo.minOfOrNull { it.offset.y } ?: return 1

    return layoutInfo.visibleItemsInfo

        .count { it.offset.y == topRowY }

        .coerceAtLeast(1)

}



private fun isLeftmostGridTile(gridState: LazyGridState, index: Int): Boolean {

    val layoutInfo = gridState.layoutInfo

    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }

    if (itemInfo != null) {

        val rowTop = itemInfo.offset.y

        val leftmostX = layoutInfo.visibleItemsInfo

            .filter { it.offset.y == rowTop }

            .minOfOrNull { it.offset.x }

        return itemInfo.offset.x == leftmostX

    }

    val cols = gridColumnCount(gridState)

    return index % cols == 0

}



private fun isTopRowGridTile(gridState: LazyGridState, index: Int): Boolean {

    val layoutInfo = gridState.layoutInfo

    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }

    if (itemInfo != null) {

        val topRowY = layoutInfo.visibleItemsInfo.minOfOrNull { it.offset.y }

        return itemInfo.offset.y == topRowY

    }

    val cols = gridColumnCount(gridState)

    return index < cols

}



@OptIn(ExperimentalFoundationApi::class)
@Composable

fun TvSearchScreen(

    onItemClick: (DetailNavigationTarget) -> Unit,

    keyboardFocusRequester: FocusRequester,

    navFocusRequester: FocusRequester,

    requestInitialFocus: Boolean,

    restoreFocusItemId: String? = null,

    onRestoreFocusConsumed: () -> Unit = {},

    /** Claim top-nav ownership before focusing Search icon (L/R across tabs). */
    onClaimTopNav: () -> Unit = {},

    viewModel: SearchViewModel = koinViewModel(),

) {

    val state by viewModel.uiState.collectAsState()

    val results = viewModel.displayedResults()

    val browseMetrics = rememberTvBrowseTileMetrics()

    val showSuggestions = state.query.isNotEmpty()

    val showResultsPanel = state.query.length >= 2 || state.selectedGenre != null



    val firstSuggestionFocusRequester = remember { FocusRequester() }

    val firstGenreFocusRequester = remember { FocusRequester() }

    val firstResultFocusRequester = remember { FocusRequester() }

    val restoreResultFocusRequester = remember { FocusRequester() }

    val keyboardBottomFocusRequester = remember { FocusRequester() }



    val firstSidebarFocusRequester = if (showSuggestions) {

        firstSuggestionFocusRequester

    } else {

        firstGenreFocusRequester

    }



    val suggestionFocusRequesters = remember(state.suggestions.map { it.itemId }) {

        List(state.suggestions.size) { FocusRequester() }

    }

    val genreFocusRequesters = remember(state.genres) {

        List(state.genres.size) { FocusRequester() }

    }



    val sidebarListState = rememberLazyListState()

    val coroutineScope = rememberCoroutineScope()

    var sidebarUpNavJob by remember { mutableStateOf<Job?>(null) }

    var focusedSuggestionIndex by remember { mutableIntStateOf(0) }

    var focusedGenreIndex by remember {
        mutableIntStateOf(
            state.selectedGenre
                ?.let { genre -> state.genres.indexOf(genre) }
                ?.takeIf { it >= 0 }
                ?: 0,
        )
    }

    var resultsHorizontalEntryKey by remember { mutableIntStateOf(0) }

    var isKeyboardVisible by remember {
        mutableStateOf(restoreFocusItemId == null)
    }

    var restoreKeyboardFocusOnShow by remember { mutableStateOf(false) }



    fun showKeyboardWithFocus() {

        isKeyboardVisible = true

        restoreKeyboardFocusOnShow = true

    }



    fun onSidebarItemFocused(focused: Boolean, index: Int, isSuggestions: Boolean) {

        if (!focused) return

        isKeyboardVisible = false

        if (isSuggestions) {

            focusedSuggestionIndex = index

        } else {

            focusedGenreIndex = index

        }

    }



    fun enterFirstSearchResult() {

        resultsHorizontalEntryKey++

    }



    val resultsRightKeyModifier = Modifier.onPreviewKeyEvent { event ->

        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight && results.isNotEmpty()) {

            enterFirstSearchResult()

            runCatching { firstResultFocusRequester.requestFocus() }

            true

        } else {

            false

        }

    }



    fun sidebarReturnIndex(): Int {
        if (showSuggestions) {
            if (state.suggestions.isEmpty()) return 0
            return focusedSuggestionIndex.coerceIn(0, state.suggestions.lastIndex)
        }
        if (state.genres.isEmpty()) return 0
        val idx = when {
            state.selectedGenre != null -> state.genres.indexOf(state.selectedGenre).takeIf { it >= 0 }
            else -> null
        } ?: focusedGenreIndex
        return idx.coerceIn(0, state.genres.lastIndex)
    }

    fun sidebarFocusRequesterAt(index: Int, isSuggestions: Boolean): FocusRequester {
        return if (isSuggestions) {
            if (index == 0) firstSuggestionFocusRequester else suggestionFocusRequesters[index]
        } else {
            if (index == 0) firstGenreFocusRequester else genreFocusRequesters[index]
        }
    }

    suspend fun scrollAndFocusSidebarIndex(index: Int, isSuggestions: Boolean) {
        sidebarListState.scrollToTvSearchSidebarFocus(index)
        // LazyColumn may need a frame (or two) before the FocusRequester is attached.
        repeat(6) { attempt ->
            delay(16L * (attempt + 1))
            val focused = runCatching {
                sidebarFocusRequesterAt(index, isSuggestions).requestFocus()
            }.getOrDefault(false)
            if (focused) return
        }
    }

    fun returnToSidebarFromResults() {
        coroutineScope.launch {
            scrollAndFocusSidebarIndex(sidebarReturnIndex(), isSuggestions = showSuggestions)
        }
    }



    fun sidebarKeyModifier(index: Int, isSuggestions: Boolean): Modifier = resultsRightKeyModifier.then(

        Modifier.onPreviewKeyEvent { event ->

            if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionUp) return@onPreviewKeyEvent false

            if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true

            if (index == 0) {

                showKeyboardWithFocus()

                true

            } else {

                if (sidebarUpNavJob?.isActive == true) return@onPreviewKeyEvent true

                val prevIndex = index - 1

                sidebarUpNavJob = coroutineScope.launch {

                    try {

                        scrollAndFocusSidebarIndex(prevIndex, isSuggestions)

                    } finally {

                        sidebarUpNavJob = null

                    }

                }

                true

            }

        },

    )

    val topContentPadding = FinStreamDimens.NavTopBarHeight + FinStreamDimens.ScreenPadding

    val sidebarItemCount = if (showSuggestions) state.suggestions.size else state.genres.size
    val focusedSidebarIndex = if (showSuggestions) {
        focusedSuggestionIndex.coerceIn(0, (state.suggestions.size - 1).coerceAtLeast(0))
    } else {
        focusedGenreIndex.coerceIn(0, (state.genres.size - 1).coerceAtLeast(0))
    }

    if (sidebarItemCount > 0) {
        LaunchedEffect(sidebarListState, focusedSidebarIndex, showSuggestions) {
            sidebarListState.animateScrollToTvSearchSidebarFocus(focusedSidebarIndex)
        }
    }

    LaunchedEffect(requestInitialFocus) {

        if (requestInitialFocus) {

            runCatching { keyboardFocusRequester.requestFocus() }

        }

    }



    LaunchedEffect(isKeyboardVisible, restoreKeyboardFocusOnShow) {

        if (isKeyboardVisible && restoreKeyboardFocusOnShow) {

            restoreKeyboardFocusOnShow = false

            runCatching { keyboardBottomFocusRequester.requestFocus() }

        }

    }



    CompositionLocalProvider(LocalTvBrowseTileMetrics provides browseMetrics) {

    Row(modifier = Modifier.fillMaxSize()) {

        Column(

            modifier = Modifier

                .width(SearchSidebarWidth)

                .fillMaxHeight()

                .animateContentSize()

                .padding(

                    start = FinStreamDimens.ScreenPadding,

                    end = 8.dp,

                    top = topContentPadding,

                    bottom = FinStreamDimens.ScreenPadding,

                ),

        ) {

            AnimatedVisibility(

                visible = isKeyboardVisible,

                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),

                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),

            ) {

                FinStreamTvSearchKeyboard(

                    onKeyPress = { key ->

                        when (key) {

                            SearchKeyboardKey.Space -> viewModel.appendToQuery(' ')

                            SearchKeyboardKey.Backspace -> viewModel.deleteLastChar()

                            is SearchKeyboardKey.Character -> viewModel.appendToQuery(key.value)

                        }

                    },

                    firstKeyFocusRequester = keyboardFocusRequester,

                    keyboardBottomFocusRequester = keyboardBottomFocusRequester,

                    navFocusRequester = navFocusRequester,

                    firstSidebarFocusRequester = firstSidebarFocusRequester,

                    firstResultFocusRequester = firstResultFocusRequester,

                    hasResults = results.isNotEmpty(),

                    onEnterResultsFromRight = ::enterFirstSearchResult,

                    onClaimTopNav = onClaimTopNav,

                )

            }



            CompositionLocalProvider(
                LocalBringIntoViewSpec provides TvBrowseTopBringIntoViewSpec(0f),
            ) {
            LazyColumn(

                state = sidebarListState,

                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = if (isKeyboardVisible) 16.dp else 4.dp),

            ) {

                if (showSuggestions) {

                    itemsIndexed(state.suggestions, key = { _, hint -> hint.itemId }) { index, hint ->

                        TvSearchSuggestionItem(

                            hint = hint,

                            keyEventModifier = sidebarKeyModifier(index, isSuggestions = true),

                            focusRequester = when (index) {

                                0 -> firstSuggestionFocusRequester

                                else -> suggestionFocusRequesters[index]

                            },

                            focusPropertiesBlock = {

                                up = when (index) {

                                    0 -> keyboardBottomFocusRequester

                                    else -> suggestionFocusRequesters[index - 1]

                                }

                                suggestionFocusRequesters.getOrNull(index + 1)?.let { down = it }

                                if (results.isNotEmpty()) right = firstResultFocusRequester

                            },

                            onFocusChanged = { focused ->

                                onSidebarItemFocused(focused, index, isSuggestions = true)

                            },

                            onClick = {

                                val itemId = viewModel.selectSuggestion(hint)

                                if (itemId != null) {

                                    onItemClick(DetailNavigationTarget(itemId))

                                }

                            },

                        )

                    }

                } else {

                    itemsIndexed(state.genres, key = { _, genre -> genre }) { index, genre ->

                        TvSearchGenreItem(

                            genre = genre,

                            selected = state.selectedGenre == genre,

                            keyEventModifier = sidebarKeyModifier(index, isSuggestions = false),

                            focusRequester = when (index) {

                                0 -> firstGenreFocusRequester

                                else -> genreFocusRequesters[index]

                            },

                            focusPropertiesBlock = {

                                up = when (index) {

                                    0 -> keyboardBottomFocusRequester

                                    else -> genreFocusRequesters[index - 1]

                                }

                                genreFocusRequesters.getOrNull(index + 1)?.let { down = it }

                                if (results.isNotEmpty()) right = firstResultFocusRequester

                            },

                            onFocusChanged = { focused ->

                                onSidebarItemFocused(focused, index, isSuggestions = false)

                            },

                            onClick = { viewModel.selectGenre(genre) },

                        )

                    }

                }

            }

            }

        }

        Column(

            modifier = Modifier

                .weight(1f)

                .fillMaxHeight()

                .padding(

                    start = 8.dp,

                    end = FinStreamDimens.ScreenPadding,

                    top = topContentPadding - SearchResultsTopInset,

                    bottom = FinStreamDimens.ScreenPadding,

                ),

        ) {

            if (state.query.isNotEmpty()) {
                FinStreamTvSearchQueryDisplay(query = state.query)
            } else {
                FinStreamTvSearchResultsHeader()
            }

            TvSearchResultsBody(

                isSearching = state.isSearching,

                isLoadingMore = state.isLoadingMoreResults,

                hasMoreResults = state.hasMoreResults,

                results = results,

                query = state.query,

                selectedGenre = state.selectedGenre,

                showResultsPanel = showResultsPanel,

                onItemClick = onItemClick,

                onLoadMore = viewModel::loadMoreSearchResults,

                firstResultFocusRequester = firstResultFocusRequester,

                restoreFocusItemId = restoreFocusItemId,

                restoreResultFocusRequester = restoreResultFocusRequester,

                onRestoreFocusConsumed = onRestoreFocusConsumed,

                navFocusRequester = navFocusRequester,

                queryNotEmpty = false,

                posterUrl = viewModel::posterUrl,

                backdropUrl = viewModel::backdropUrl,

                logoUrl = viewModel::logoUrl,

                resultsHorizontalEntryKey = resultsHorizontalEntryKey,

                onNavigateToKeyboard = ::showKeyboardWithFocus,

                onReturnToSidebar = ::returnToSidebarFromResults,

                onClaimTopNav = onClaimTopNav,

            )

        }

    }

    }

}

@Composable

private fun TvSearchGenreItem(

    genre: String,

    selected: Boolean,

    onClick: () -> Unit,

    modifier: Modifier = Modifier,

    keyEventModifier: Modifier = Modifier,

    focusRequester: FocusRequester? = null,

    focusPropertiesBlock: (androidx.compose.ui.focus.FocusProperties.() -> Unit)? = null,

    onFocusChanged: ((Boolean) -> Unit)? = null,

) {

    ProfileMenuTextRow(

        text = genre,

        onClick = onClick,

        modifier = modifier,

        focusRequester = focusRequester,

        focusPropertiesBlock = focusPropertiesBlock,

        onFocusChanged = onFocusChanged,

        keyEventModifier = keyEventModifier,

        selected = selected,

    )

}



@Composable

private fun TvSearchSuggestionItem(

    hint: SearchHint,

    onClick: () -> Unit,

    modifier: Modifier = Modifier,

    keyEventModifier: Modifier = Modifier,

    focusRequester: FocusRequester? = null,

    focusPropertiesBlock: (androidx.compose.ui.focus.FocusProperties.() -> Unit)? = null,

    onFocusChanged: ((Boolean) -> Unit)? = null,

) {

    ProfileMenuTextRow(

        text = hint.name,

        onClick = onClick,

        modifier = modifier,

        focusRequester = focusRequester,

        focusPropertiesBlock = focusPropertiesBlock,

        onFocusChanged = onFocusChanged,

        keyEventModifier = keyEventModifier,

    )

}



@Composable

private fun TvSearchResultsBody(

    isSearching: Boolean,

    isLoadingMore: Boolean,

    hasMoreResults: Boolean,

    results: List<MediaItem>,

    query: String,

    selectedGenre: String?,

    showResultsPanel: Boolean,

    onItemClick: (DetailNavigationTarget) -> Unit,

    onLoadMore: () -> Unit,

    firstResultFocusRequester: FocusRequester,

    restoreFocusItemId: String?,

    restoreResultFocusRequester: FocusRequester,

    onRestoreFocusConsumed: () -> Unit,

    navFocusRequester: FocusRequester,

    queryNotEmpty: Boolean,

    posterUrl: (MediaItem) -> String?,

    backdropUrl: (MediaItem) -> String?,

    logoUrl: (MediaItem) -> String?,

    resultsHorizontalEntryKey: Int,

    onNavigateToKeyboard: () -> Unit,

    onReturnToSidebar: () -> Unit,

    onClaimTopNav: () -> Unit = {},

) {

    when {

        !showResultsPanel -> Unit



        isSearching -> {

            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {

                CircularProgressIndicator(color = FinStreamColors.Accent)

            }

        }



        results.isEmpty() && (query.length >= 2 || selectedGenre != null) -> {

            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {

                Text(text = S(Strings.StringKey.NO_RESULTS), color = FinStreamColors.TextSecondary)

            }

        }



        results.isNotEmpty() -> {

            val browseMetrics = LocalTvBrowseTileMetrics.current

            val gridState = rememberLazyGridState()

            val restoreIndex = restoreFocusItemId?.let { id ->
                results.indexOfFirst { it.id == id }.takeIf { it >= 0 }
            }
            var pinnedRestoreItemId by remember { mutableStateOf(restoreFocusItemId) }
            LaunchedEffect(restoreFocusItemId) {
                if (restoreFocusItemId != null) {
                    pinnedRestoreItemId = restoreFocusItemId
                }
            }

            var focusedResultIndex by remember {
                mutableIntStateOf(restoreIndex ?: 0)
            }
            // Keep index across pagination appends (#7); only reset when the result set identity changes.
            var resultsIdentity by remember { mutableStateOf(results.map { it.id }) }
            LaunchedEffect(results.map { it.id }) {
                val newIds = results.map { it.id }
                val isAppend = resultsIdentity.isNotEmpty() &&
                    newIds.size >= resultsIdentity.size &&
                    newIds.take(resultsIdentity.size) == resultsIdentity
                if (!isAppend) {
                    focusedResultIndex = restoreIndex ?: 0
                }
                resultsIdentity = newIds
            }

            // Avoid racing restore scrollToItem with animateScrollToItem.
            LaunchedTvGridFocusScrollEffect(
                gridState = gridState,
                focusedItemIndex = focusedResultIndex,
                enabled = restoreFocusItemId == null,
            )

            LaunchedEffect(restoreFocusItemId, results.map { it.id }) {
                val id = restoreFocusItemId ?: return@LaunchedEffect
                var index = results.indexOfFirst { it.id == id }
                if (index < 0) {
                    delay(48)
                    index = results.indexOfFirst { it.id == id }
                }
                if (index < 0) {
                    onRestoreFocusConsumed()
                    return@LaunchedEffect
                }
                focusedResultIndex = index
                val requester = if (index == 0) {
                    firstResultFocusRequester
                } else {
                    restoreResultFocusRequester
                }
                repeat(6) { attempt ->
                    gridState.scrollToItem(index)
                    delay(16L * (attempt + 1))
                    val focused = runCatching { requester.requestFocus() }.getOrDefault(false)
                    if (focused) {
                        onRestoreFocusConsumed()
                        return@LaunchedEffect
                    }
                }
                onRestoreFocusConsumed()
            }

            LaunchedEffect(resultsHorizontalEntryKey, restoreFocusItemId) {
                if (restoreFocusItemId != null) return@LaunchedEffect
                if (resultsHorizontalEntryKey <= 0) return@LaunchedEffect
                focusedResultIndex = 0
                gridState.scrollToItem(0)
                runCatching { firstResultFocusRequester.requestFocus() }
            }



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



            fun tileUpKeyModifier(index: Int) = Modifier.onPreviewKeyEvent { event ->

                if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionUp) return@onPreviewKeyEvent false

                if (!isTopRowGridTile(gridState, index)) return@onPreviewKeyEvent false

                onClaimTopNav()
                runCatching { navFocusRequester.requestFocus() }

                true

            }



            fun tileLeftKeyModifier(index: Int) = Modifier.onPreviewKeyEvent { event ->

                if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionLeft) return@onPreviewKeyEvent false

                if (!isLeftmostGridTile(gridState, index)) return@onPreviewKeyEvent false

                if (queryNotEmpty) {

                    onNavigateToKeyboard()

                } else {

                    onReturnToSidebar()

                }

                true

            }



            LazyVerticalGrid(

                columns = GridCells.Fixed(FinStreamDimens.TvSearchResultsColumns),

                state = gridState,

                contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),

                horizontalArrangement = Arrangement.spacedBy(browseMetrics.rowSpacing),

                verticalArrangement = Arrangement.spacedBy(browseMetrics.rowSpacing),

                modifier = Modifier
                    .fillMaxWidth()
                    .height(browseMetrics.searchGridVisibleHeight()),

            ) {

                itemsIndexed(results, key = { _, item -> item.id }) { index, item ->

                    val tileFocusRequester = when {
                        index == 0 -> firstResultFocusRequester
                        pinnedRestoreItemId != null && item.id == pinnedRestoreItemId ->
                            restoreResultFocusRequester
                        else -> null
                    }

                    FinStreamTvCompactTile(

                        item = item,

                        posterUrl = posterUrl(item),

                        backdropUrl = backdropUrl(item),

                        logoUrl = logoUrl(item),

                        onClick = { onItemClick(item.resolveDetailNavigationTarget()) },

                        scaleOnFocus = false,

                        showBadges = false,

                        posterWidth = browseMetrics.compactWidth,

                        posterHeight = browseMetrics.compactHeight,

                        modifier = tileUpKeyModifier(index).then(tileLeftKeyModifier(index)),

                        focusRequester = tileFocusRequester,

                        focusPropertiesBlock = {

                            if (isTopRowGridTile(gridState, index)) {

                                up = navFocusRequester

                            }

                            if (isLeftmostGridTile(gridState, index)) {

                                // Key handler scrolls sidebar into composition, then focuses.
                                left = FocusRequester.Cancel

                            }

                        },

                        onFocusChanged = { focused ->

                            if (focused) focusedResultIndex = index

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


