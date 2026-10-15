package com.finstream.tv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import android.os.SystemClock
import com.finstream.shared.presentation.BrowseSection
import com.finstream.android.core.viewmodel.BrowseViewModel
import com.finstream.android.core.viewmodel.CatalogType
import com.finstream.designsystem.components.BrowseCategoryShellRow
import com.finstream.designsystem.components.BrowseLoadErrorPanel
import com.finstream.designsystem.components.HomeSkeleton
import com.finstream.designsystem.components.PrefetchPosterImages
import com.finstream.designsystem.components.animateScrollToTopAlignedRow
import com.finstream.designsystem.components.scrollToTopAlignedRow
import com.finstream.designsystem.components.settleScrollToTopAlignedRow
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.displayTitleForLogo
import com.finstream.shared.model.isTop10Row
import com.finstream.shared.model.resolveDetailNavigationTarget
import com.finstream.shared.model.resumePlaybackTicks
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.androidx.compose.koinViewModel

private const val HOME_HERO_FOCUS_WAIT_MS = 2_000L
private const val BROWSE_HERO_ROW_KEY = "browse_hero"
/** Min gap between discrete vertical D-pad moves (rapid taps, not hold-repeats). */
private const val BROWSE_VERTICAL_NAV_THROTTLE_MS = 120L
private const val BROWSE_FOCUS_RETRY_FRAMES = 3

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvBrowseScreen(
    section: BrowseSection,
    onItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onViewAllCatalog: (CatalogType) -> Unit,
    focusTargets: TvFocusTargets,
    reloadKey: Int = 0,
    homeScrollResetKey: Int = 0,
    suppressInitialContentFocus: Boolean = false,
    restoreFocusItemId: String? = null,
    restoreFocusRowKey: String? = null,
    onRestoreFocusConsumed: () -> Unit = {},
    onRememberBrowseOrigin: (rowKey: String, tileId: String) -> Unit = { _, _ -> },
    onContentFocused: () -> Unit = {},
    onBrowseFocusReleasedToNav: () -> Unit = {},
    viewModel: BrowseViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val appLanguage by Strings.languageFlow.collectAsState()
    val previewController = LocalTrailerPreviewController.current
    val heroPlayFocusRequester = remember { FocusRequester() }
    val heroInfoFocusRequester = remember { FocusRequester() }
    val listState = remember(section, reloadKey, homeScrollResetKey) { LazyListState() }
    val density = LocalDensity.current
    val browseScrollScope = rememberCoroutineScope()
    var focusedBrowseLazyIndex by remember(section, reloadKey, homeScrollResetKey) { mutableIntStateOf(0) }
    var focusedRowKey by remember(section, reloadKey, homeScrollResetKey) { mutableStateOf<String?>(null) }
    var focusedBrowseItemId by remember(section, reloadKey, homeScrollResetKey) { mutableStateOf<String?>(null) }
    var previousBrowseLazyIndex by remember(section, reloadKey, homeScrollResetKey) { mutableIntStateOf(0) }
    var rowVerticalEntryKeys by remember(section, reloadKey, homeScrollResetKey) { mutableStateOf(emptyMap<String, Int>()) }
    var initialBrowseFocusApplied by remember(reloadKey) { mutableStateOf(false) }
    var userHasNavigatedBrowse by remember(section, reloadKey, homeScrollResetKey) { mutableStateOf(false) }
    var isProgrammaticBrowseScroll by remember(section, reloadKey, homeScrollResetKey) { mutableStateOf(false) }
    val isProgrammaticBrowseScrollLatest by rememberUpdatedState(isProgrammaticBrowseScroll)
    var lastBrowseVerticalNavAtMs by remember(section, reloadKey, homeScrollResetKey) {
        mutableLongStateOf(0L)
    }
    fun tryBrowseVerticalNav(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - lastBrowseVerticalNavAtMs < BROWSE_VERTICAL_NAV_THROTTLE_MS) return false
        lastBrowseVerticalNavAtMs = now
        return true
    }
    // Panel / Odtwórz / Info w banerze — settle nie może kraść fokusu z powrotem na panel.
    var heroInternalFocused by remember(section, reloadKey, homeScrollResetKey) { mutableStateOf(false) }
    // After Up to top nav / while nav owns focus — keep first row compact (#5/#13).
    var browseFocusReleasedToNav by remember(section, reloadKey, homeScrollResetKey) {
        mutableStateOf(suppressInitialContentFocus)
    }
    var pendingRestoreItemId by remember(section, reloadKey, homeScrollResetKey) { mutableStateOf<String?>(null) }
    var pendingRestoreRowKey by remember(section, reloadKey, homeScrollResetKey) { mutableStateOf<String?>(null) }
    val isHome = section == BrowseSection.Home
    val browseData = state.data
    val showHomeHero = isHome && !browseData?.heroCarouselItems.isNullOrEmpty()
    // All category rows (Home + other tabs) stop under the nav at the same height as the
    // first row's natural rest (contentPadding = NavTopBarHeight on non-Home tabs).
    val browseTopOffsetPx = with(density) {
        FinStreamDimens.NavTopBarHeight.roundToPx()
    }
    // Id z momentu wejścia na listę. Skasowanie po udanym powrocie nie może
    // znowu przewinąć na górę (to nie jest klucz efektów poniżej).
    val restoreFocusItemIdOnEnter = remember(section, reloadKey, homeScrollResetKey) {
        restoreFocusItemId
    }
    val restoreFocusRowKeyOnEnter = remember(section, reloadKey, homeScrollResetKey) {
        restoreFocusRowKey
    }
    // Domyślny fokus TV ląduje na ostatnim widocznym wierszu. Dopóki nie wrócimy
    // na zapamiętany rząd, ten wiersz nie może stać się aktywnym.
    var blockStrayBrowseRowFocus by remember(section, reloadKey, homeScrollResetKey) {
        mutableStateOf(restoreFocusItemId != null || restoreFocusRowKey != null)
    }

    LaunchedEffect(section, reloadKey) {
        viewModel.onReloadKey(reloadKey)
        viewModel.load(section)
        // Powrót z filmu/serialu/odcinka: grupy są już w pamięci, więc reset po
        // scrollToItem zdążyłby skasować wiersz ustawiony przez restore.
        if (restoreFocusItemIdOnEnter != null) return@LaunchedEffect
        listState.scrollToItem(0, scrollOffset = 0)
        focusedRowKey = null
        focusedBrowseItemId = null
        // Top nav owns focus after tab switch — keep first row compact until Down.
        browseFocusReleasedToNav = true
    }

    // After Home hero is inserted (or Home reset), pin list to banner — do not steal focus.
    // Przy powrocie na kafelek ten efekt wstaje ponownie, gdy baner dojdzie; id z wejścia
    // zostaje, więc nie zrzuca listy na górę po skasowaniu restoreFocusItemId.
    LaunchedEffect(section, reloadKey, homeScrollResetKey, showHomeHero) {
        if (section != BrowseSection.Home) return@LaunchedEffect
        if (restoreFocusItemIdOnEnter != null) return@LaunchedEffect
        listState.scrollToItem(0, scrollOffset = 0)
    }

    LaunchedEffect(section, reloadKey) {
        val data = when (section) {
            BrowseSection.Home -> {
                withTimeoutOrNull(HOME_HERO_FOCUS_WAIT_MS) {
                    snapshotFlow { state.data }
                        .filterNotNull()
                        .first { it.heroCarouselItems.isNotEmpty() }
                } ?: snapshotFlow { state.data }
                    .filterNotNull()
                    .first { it.rows.any { row -> row.items.isNotEmpty() } }
            }
            else -> snapshotFlow { state.data }
                .filterNotNull()
                .first { it.rows.any { row -> row.items.isNotEmpty() } }
        }
        // Later tab switches: warm backdrop only — keep focus in top nav until Down.
        if (initialBrowseFocusApplied) {
            val previewItem = when {
                section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty() ->
                    data.heroCarouselItems.first()
                else -> data.rows.firstOrNull { it.items.isNotEmpty() }?.items?.firstOrNull()
            }
            if (previewItem != null) {
                previewController?.setFocusedBrowseItem(viewModel.toFocusedBrowseHero(previewItem))
                focusedBrowseItemId = previewItem.id
            }
            browseFocusReleasedToNav = true
            listState.scrollToItem(0, scrollOffset = 0)
            // Pin categories under nav without stealing focus (raw scrollToItem alone misaligns).
            val hasHero = section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty()
            if (!hasHero) {
                listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
                listState.settleScrollToTopAlignedRow(0, browseTopOffsetPx, maxAttempts = 2)
            }
            return@LaunchedEffect
        }
        initialBrowseFocusApplied = true
        // Restore before the "already navigated" bail-out. A stray focus on the
        // bottom visible row used to set the index and skip this entirely.
        val restoreId = restoreFocusItemIdOnEnter
        val restoreRowKey = restoreFocusRowKeyOnEnter
        if (restoreId != null || restoreRowKey != null) {
            val restoringHero = restoreRowKey == BROWSE_HERO_ROW_KEY ||
                (restoreRowKey == null &&
                    section == BrowseSection.Home &&
                    restoreId != null &&
                    data.heroCarouselItems.any { it.id == restoreId })
            if (restoringHero) {
                val heroItem = data.heroCarouselItems.firstOrNull { it.id == restoreId }
                    ?: data.heroCarouselItems.firstOrNull()
                if (heroItem != null) {
                    focusedRowKey = BROWSE_HERO_ROW_KEY
                    focusedBrowseLazyIndex = 0
                    focusedBrowseItemId = heroItem.id
                    browseFocusReleasedToNav = false
                    previewController?.setFocusedBrowseItem(viewModel.toFocusedBrowseHero(heroItem))
                    listState.scrollToItem(0, scrollOffset = 0)
                    pendingRestoreRowKey = BROWSE_HERO_ROW_KEY
                    pendingRestoreItemId = heroItem.id
                    onRestoreFocusConsumed()
                    return@LaunchedEffect
                }
            }
            val restoreRow = data.rows.firstOrNull { row ->
                row.items.isNotEmpty() && row.id == restoreRowKey
            } ?: data.rows.firstOrNull { row ->
                restoreId != null && row.items.any { it.id == restoreId }
            }
            if (restoreRow != null) {
                val restoreItem = restoreRow.items.firstOrNull { it.id == restoreId }
                    ?: restoreRow.items.first()
                focusedRowKey = restoreRow.id
                focusedBrowseItemId = restoreItem.id
                userHasNavigatedBrowse = true
                browseFocusReleasedToNav = false
                previewController?.setFocusedBrowseItem(viewModel.toFocusedBrowseHero(restoreItem))
                pendingRestoreRowKey = restoreRow.id
                pendingRestoreItemId = restoreItem.id
                onRestoreFocusConsumed()
                return@LaunchedEffect
            }
            blockStrayBrowseRowFocus = false
            onRestoreFocusConsumed()
        }
        if (userHasNavigatedBrowse || focusedBrowseLazyIndex > 0) {
            blockStrayBrowseRowFocus = false
            return@LaunchedEffect
        }
        listState.scrollToItem(0, scrollOffset = 0)
        // Top nav owns focus (e.g. Search → Home / L/R tab switch): warm preview only.
        // Do NOT set focusedRowKey — that arms restore/settle requestFocus and steals the bar.
        if (suppressInitialContentFocus) {
            focusedRowKey = null
            browseFocusReleasedToNav = true
            val previewItem = when {
                section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty() ->
                    data.heroCarouselItems.first()
                else -> data.rows.firstOrNull { it.items.isNotEmpty() }?.items?.firstOrNull()
            }
            if (previewItem != null) {
                previewController?.setFocusedBrowseItem(viewModel.toFocusedBrowseHero(previewItem))
                focusedBrowseItemId = previewItem.id
            }
            val hasHero = section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty()
            if (!hasHero) {
                listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
                listState.settleScrollToTopAlignedRow(0, browseTopOffsetPx, maxAttempts = 2)
            }
            return@LaunchedEffect
        }
        focusedRowKey = when {
            section == BrowseSection.Home && data.heroCarouselItems.isNotEmpty() -> BROWSE_HERO_ROW_KEY
            else -> data.rows.firstOrNull { it.items.isNotEmpty() }?.id
        }
        when (section) {
            BrowseSection.Home -> {
                val firstCarouselItem = data.heroCarouselItems.firstOrNull()
                if (firstCarouselItem != null) {
                    previewController?.setFocusedBrowseItem(viewModel.toFocusedBrowseHero(firstCarouselItem))
                    delay(100)
                    runCatching { focusTargets.contentEntry.requestFocus() }
                } else {
                    val firstItem = data.rows.firstOrNull { it.items.isNotEmpty() }?.items?.firstOrNull()
                        ?: return@LaunchedEffect
                    previewController?.setFocusedBrowseItem(viewModel.toFocusedBrowseHero(firstItem))
                    delay(50)
                    runCatching { focusTargets.contentEntry.requestFocus() }
                    listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
                    delay(300L)
                    listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
                }
            }
            else -> {
                val firstItem = data.rows.firstOrNull { it.items.isNotEmpty() }?.items?.firstOrNull()
                    ?: return@LaunchedEffect
                previewController?.setFocusedBrowseItem(viewModel.toFocusedBrowseHero(firstItem))
                delay(50)
                runCatching { focusTargets.contentEntry.requestFocus() }
                listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
                delay(300L)
                listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
            }
        }
    }

    // Overridden by the data branch below once rows exist (SideEffects apply in composition order).
    SideEffect {
        focusTargets.restoreBrowseFocus = restore@{
            if (focusedRowKey == null && browseFocusReleasedToNav) return@restore false
            runCatching { focusTargets.contentEntry.requestFocus() }
            true
        }
        focusTargets.browseBack = null
    }
    DisposableEffect(focusTargets) {
        onDispose {
            focusTargets.restoreBrowseFocus = null
            focusTargets.browseBack = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoading && state.data == null -> {
                    // Attach contentEntry while skeleton shows so Down from top nav is not a no-op (#21).
                    // Gate canFocus while top nav owns the bar so L/R cannot land here mid-tab-switch.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(focusTargets.contentEntry)
                            .focusProperties {
                                canFocus = !suppressInitialContentFocus
                                // Exit to nav only via controlled release — not spatial focus search.
                                up = FocusRequester.Cancel
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                            .onFocusChanged { state ->
                                if (state.isFocused) onContentFocused()
                            }
                            .focusable(),
                    ) {
                        HomeSkeleton()
                    }
                }
                state.error != null && state.data == null -> BrowseLoadErrorPanel(
                    message = state.error ?: S(Strings.StringKey.ERROR_GENERIC),
                    retryLabel = S(Strings.StringKey.RETRY),
                    onRetry = { viewModel.load(section) },
                    retryFocusRequester = focusTargets.contentEntry,
                    requestInitialFocus = !suppressInitialContentFocus,
                    onFocused = onContentFocused,
                )
                state.data != null -> {
                    val data = state.data!!
                    // Jak mobile: nie renderuj pustych slotów w LazyColumn — inaczej settle
                    // używa ściśniętych indeksów i przewija do złego itemu (typowe na nie-admin).
                    val showEmptyShells = state.isRefreshing || state.isLoading
                    val displayRows = remember(data.rows, showEmptyShells) {
                        data.rows.filter { it.items.isNotEmpty() || showEmptyShells }
                    }
                    PrefetchTvBrowseViewportImages(
                        heroItems = if (showHomeHero) data.heroCarouselItems else emptyList(),
                        rows = displayRows,
                        viewModel = viewModel,
                    )
                    val newEpisodeSeriesIds = data.newEpisodeSeriesIds
                    val firstContentRowIndex = displayRows.indexOfFirst { it.items.isNotEmpty() }
                    // Indeks LazyColumn = offset hero + pozycja w displayRows (1:1 ze slotami).
                    // Puste shell-e podczas refreshu mają slot, ale null w mapie (bez fokusu).
                    val rowLazyIndices = remember(displayRows, showHomeHero) {
                        val offset = if (showHomeHero) 1 else 0
                        displayRows.mapIndexed { i, row ->
                            if (row.items.isEmpty()) null else offset + i
                        }
                    }
                    // Requestery pierwszego/aktywnego kafelka po row.id - odporne na insert
                    // wiersza powyzej (lazy index sie przesuwa, id zostaje).
                    val rowFirstTileFocusRequesters = remember(section, reloadKey, homeScrollResetKey) {
                        mutableMapOf<String, FocusRequester>()
                    }
                    val rowLeadBringIntoViewRequesters = remember(section, reloadKey, homeScrollResetKey) {
                        mutableMapOf<String, BringIntoViewRequester>()
                    }
                    val firstContentLazyIndex = rowLazyIndices.getOrNull(firstContentRowIndex)
                    val suppressBrowseSnap = state.isRefreshing

                    fun lazyIndexForRowKey(key: String?): Int? {
                        if (key == null) return null
                        if (key == BROWSE_HERO_ROW_KEY) return if (showHomeHero) 0 else null
                        val rowIndex = displayRows.indexOfFirst { it.id == key && it.items.isNotEmpty() }
                        if (rowIndex < 0) return null
                        return rowLazyIndices.getOrNull(rowIndex)
                    }

                    fun rowIdForLazyIndex(lazyRowIndex: Int): String? {
                        if (showHomeHero && lazyRowIndex == 0) return BROWSE_HERO_ROW_KEY
                        val rowIndex = rowLazyIndices.indexOfFirst { it == lazyRowIndex }
                        if (rowIndex < 0) return null
                        return displayRows.getOrNull(rowIndex)?.id
                    }

                    fun nextFilledLazyIndex(fromLazyRowIndex: Int): Int? {
                        val fromDisplay = rowLazyIndices.indexOfFirst { it == fromLazyRowIndex }
                        if (fromDisplay < 0) return null
                        return rowLazyIndices.drop(fromDisplay + 1).firstOrNull { it != null }
                    }

                    fun prevFilledLazyIndex(fromLazyRowIndex: Int): Int? {
                        val fromDisplay = rowLazyIndices.indexOfFirst { it == fromLazyRowIndex }
                        if (fromDisplay < 0) return null
                        return rowLazyIndices.take(fromDisplay).lastOrNull { it != null }
                    }

                    fun leadBringIntoViewRequesterFor(rowId: String): BringIntoViewRequester =
                        rowLeadBringIntoViewRequesters.getOrPut(rowId) { BringIntoViewRequester() }

                    // Indeks aktywnego wiersza z klucza - synchronicznie w kompozycji, zeby
                    // isActiveRow / split layout nie migaly przez 1 klatke przy wstawieniu wiersza.
                    // null focusedRowKey = fokus w nav — bez fallbacku na 0 (inaczej split kradnie fokus).
                    val activeLazyIndex = lazyIndexForRowKey(focusedRowKey) ?: -1

                    LaunchedEffect(displayRows, rowLazyIndices, showHomeHero, focusedRowKey) {
                        val key = focusedRowKey ?: return@LaunchedEffect
                        val remapped = lazyIndexForRowKey(key) ?: return@LaunchedEffect
                        if (remapped == focusedBrowseLazyIndex) return@LaunchedEffect
                        focusedBrowseLazyIndex = remapped
                        // Ten sam logiczny wiersz po przesunieciu indeksu - nie resetuj zwiastuna.
                        previousBrowseLazyIndex = remapped
                        // Remap tylko indeks — bez scrolla (partiale nie skacza lista).
                        // Snap pod pasek robi LaunchedEffect(focusedBrowseLazyIndex) / settle.
                    }

                    fun firstTileRequesterFor(rowId: String, isFirstContentRow: Boolean): FocusRequester? =
                        if (isFirstContentRow && !showHomeHero) {
                            focusTargets.contentEntry
                        } else {
                            rowFirstTileFocusRequesters.getOrPut(rowId) { FocusRequester() }
                        }
                    fun belowRowFirstTileRequester(currentLazyRowIndex: Int): FocusRequester? {
                        val belowLazyIndex = nextFilledLazyIndex(currentLazyRowIndex) ?: return null
                        val belowRowIndex = rowLazyIndices.indexOfFirst { it == belowLazyIndex }
                        if (belowRowIndex < 0) return null
                        val belowRowId = displayRows.getOrNull(belowRowIndex)?.id ?: return null
                        return firstTileRequesterFor(
                            rowId = belowRowId,
                            isFirstContentRow = belowRowIndex == firstContentRowIndex,
                        )
                    }
                    fun aboveRowFirstTileRequester(currentLazyRowIndex: Int): FocusRequester? {
                        val aboveLazyIndex = prevFilledLazyIndex(currentLazyRowIndex) ?: return null
                        val aboveRowIndex = rowLazyIndices.indexOfFirst { it == aboveLazyIndex }
                        if (aboveRowIndex < 0) return null
                        val aboveRowId = displayRows.getOrNull(aboveRowIndex)?.id ?: return null
                        return firstTileRequesterFor(
                            rowId = aboveRowId,
                            isFirstContentRow = aboveRowIndex == firstContentRowIndex,
                        )
                    }

                    fun releaseBrowseRowFocusToNav() {
                        // Don't open the nav reclaim window while LazyColumn settle owns focus.
                        if (isProgrammaticBrowseScrollLatest) return
                        focusedRowKey = null
                        focusedBrowseLazyIndex = 0
                        browseFocusReleasedToNav = true
                        onBrowseFocusReleasedToNav()
                    }

                    fun activateBrowseRow(lazyRowIndex: Int) {
                        browseFocusReleasedToNav = false
                        userHasNavigatedBrowse = true
                        val rowId = rowIdForLazyIndex(lazyRowIndex)
                        if (lazyRowIndex != previousBrowseLazyIndex) {
                            val controller = previewController
                            if (controller != null &&
                                (
                                    controller.tileTrailerIsPlaying.value ||
                                        controller.tileTrailerOverlay.value != null
                                    )
                            ) {
                                controller.resetTileTrailerPlayback()
                            }
                            // Entry key po row.id - po partialu z insertem powyzej counter
                            // nie spada przez odczyt pod nowym lazy indexem.
                            if (rowId != null && rowId != BROWSE_HERO_ROW_KEY) {
                                rowVerticalEntryKeys = rowVerticalEntryKeys + (
                                    rowId to (rowVerticalEntryKeys[rowId] ?: 0) + 1
                                    )
                            }
                            focusedBrowseItemId = null
                        }
                        previousBrowseLazyIndex = lazyRowIndex
                        focusedRowKey = rowId
                        focusedBrowseLazyIndex = lazyRowIndex
                    }

                    fun requestFocusOnBrowseRow(lazyRowIndex: Int, withRetry: Boolean = false): Boolean {
                        // Nav owns the bar until Down/OK — never steal focus back to browse.
                        if (browseFocusReleasedToNav) return false
                        if (showHomeHero && lazyRowIndex == 0) {
                            val ok = runCatching { focusTargets.contentEntry.requestFocus() }.getOrDefault(false)
                            if (!ok && withRetry) {
                                browseScrollScope.launch {
                                    repeat(BROWSE_FOCUS_RETRY_FRAMES) {
                                        withFrameNanos { }
                                        if (browseFocusReleasedToNav) return@launch
                                        if (runCatching { focusTargets.contentEntry.requestFocus() }
                                                .getOrDefault(false)
                                        ) {
                                            return@launch
                                        }
                                    }
                                }
                            }
                            return ok
                        }
                        val rowIndex = rowLazyIndices.indexOfFirst { it == lazyRowIndex }
                        if (rowIndex < 0) return false
                        val row = displayRows.getOrNull(rowIndex) ?: return false
                        // Requester wiersza jest podpiety pod aktualny lead (nie zawsze tile 0),
                        // wiec restore po partialu wraca na grajacy kafelek.
                        val requester = firstTileRequesterFor(
                            rowId = row.id,
                            isFirstContentRow = rowIndex == firstContentRowIndex,
                        ) ?: return false
                        val ok = runCatching { requester.requestFocus() }.getOrDefault(false)
                        if (!ok && withRetry) {
                            browseScrollScope.launch {
                                repeat(BROWSE_FOCUS_RETRY_FRAMES) {
                                    withFrameNanos { }
                                    if (browseFocusReleasedToNav) return@launch
                                    if (runCatching { requester.requestFocus() }.getOrDefault(false)) {
                                        return@launch
                                    }
                                }
                            }
                        }
                        return ok
                    }

                    SideEffect {
                        focusTargets.restoreBrowseFocus = restore@{
                            if (focusedRowKey == null && browseFocusReleasedToNav) return@restore false
                            val lazyIndex = lazyIndexForRowKey(focusedRowKey)
                            val requester = when {
                                lazyIndex == null -> focusTargets.contentEntry
                                showHomeHero && lazyIndex == 0 -> focusTargets.contentEntry
                                else -> {
                                    val rowIndex = rowLazyIndices.indexOfFirst { it == lazyIndex }
                                    displayRows.getOrNull(rowIndex)?.let { row ->
                                        firstTileRequesterFor(
                                            rowId = row.id,
                                            isFirstContentRow = rowIndex == firstContentRowIndex,
                                        )
                                    }
                                }
                            }
                            requester?.let { runCatching { it.requestFocus() } }
                            true
                        }
                        // Host calls this only while browse holds focus — the released flag can
                        // still be set when the hero got initial focus without a row activation.
                        focusTargets.browseBack = back@{
                            val topLazyIndex = if (showHomeHero) 0 else firstContentLazyIndex
                            val currentLazyIndex = lazyIndexForRowKey(focusedRowKey)
                            if (topLazyIndex == null || currentLazyIndex == null ||
                                currentLazyIndex == topLazyIndex
                            ) {
                                releaseBrowseRowFocusToNav()
                                return@back true
                            }
                            activateBrowseRow(topLazyIndex)
                            requestFocusOnBrowseRow(topLazyIndex, withRetry = true)
                            true
                        }
                    }

                    LaunchedEffect(pendingRestoreItemId, pendingRestoreRowKey, displayRows, showHomeHero) {
                        val restoreId = pendingRestoreItemId ?: return@LaunchedEffect
                        val rowKey = pendingRestoreRowKey
                        suspend fun finishRestore() {
                            pendingRestoreItemId = null
                            pendingRestoreRowKey = null
                            blockStrayBrowseRowFocus = false
                        }
                        if (rowKey == BROWSE_HERO_ROW_KEY ||
                            (rowKey == null &&
                                showHomeHero &&
                                data.heroCarouselItems.any { it.id == restoreId })
                        ) {
                            focusedBrowseLazyIndex = 0
                            listState.scrollToItem(0, scrollOffset = 0)
                            for (attempt in 0 until 12) {
                                if (requestFocusOnBrowseRow(0)) break
                                withFrameNanos { }
                            }
                            finishRestore()
                            return@LaunchedEffect
                        }
                        val keyedRowIndex = if (rowKey != null) {
                            displayRows.indexOfFirst { it.id == rowKey && it.items.isNotEmpty() }
                        } else {
                            -1
                        }
                        val rowIndex = if (keyedRowIndex >= 0) {
                            keyedRowIndex
                        } else {
                            displayRows.indexOfFirst { row ->
                                row.items.any { it.id == restoreId }
                            }
                        }
                        if (rowIndex < 0) {
                            finishRestore()
                            return@LaunchedEffect
                        }
                        val lazyIndex = rowLazyIndices.getOrNull(rowIndex) ?: run {
                            finishRestore()
                            return@LaunchedEffect
                        }
                        focusedBrowseLazyIndex = lazyIndex
                        listState.scrollToItem(lazyIndex.coerceAtLeast(0), scrollOffset = 0)
                        for (attempt in 0 until 12) {
                            if (requestFocusOnBrowseRow(lazyIndex)) break
                            withFrameNanos { }
                        }
                        finishRestore()
                    }

                    // Podpis tylko aktywnego rzędu — dopisanie gatunków poniżej NIE odpala restore.
                    // (Stary LaunchedEffect(data) przy każdym partialu 3× requestFocus = wrażenie reloadu.)
                    val activeRowItemsSignature = remember(focusedRowKey, displayRows) {
                        when (val key = focusedRowKey) {
                            null, BROWSE_HERO_ROW_KEY -> emptyList()
                            else -> displayRows
                                .firstOrNull { it.id == key && it.items.isNotEmpty() }
                                ?.items
                                ?.map { it.id }
                                .orEmpty()
                        }
                    }

                    // Przywróć fokus tylko gdy zmienił się aktywny rząd albo jego lista itemów
                    // (remount lead / zniknięcie kafelka). Nie walcz z settle/BIV.
                    LaunchedEffect(focusedRowKey, activeRowItemsSignature) {
                        if (!initialBrowseFocusApplied) return@LaunchedEffect
                        if (browseFocusReleasedToNav) return@LaunchedEffect
                        val rowKey = focusedRowKey ?: return@LaunchedEffect
                        if (rowKey == BROWSE_HERO_ROW_KEY) return@LaunchedEffect
                        if (activeRowItemsSignature.isEmpty()) return@LaunchedEffect
                        if (isProgrammaticBrowseScroll) return@LaunchedEffect
                        val focusedStillInRow = focusedBrowseItemId == null ||
                            activeRowItemsSignature.contains(focusedBrowseItemId)
                        if (!focusedStillInRow) {
                            focusedBrowseItemId = null
                        }
                        val target = lazyIndexForRowKey(rowKey) ?: return@LaunchedEffect
                        requestFocusOnBrowseRow(target)
                        delay(50L)
                        if (isProgrammaticBrowseScroll) return@LaunchedEffect
                        requestFocusOnBrowseRow(target)
                    }

                    // Dopisanie gatunków poniżej nie zmienia activeRowItemsSignature, ale LazyColumn
                    // często gubi fokus kafelka — przywróć bez settle/scroll (bez wrażenia reloadu).
                    val rowsStructureSignature = remember(displayRows) { displayRows.map { it.id } }
                    LaunchedEffect(focusedRowKey, rowsStructureSignature) {
                        if (!initialBrowseFocusApplied) return@LaunchedEffect
                        if (browseFocusReleasedToNav) return@LaunchedEffect
                        val rowKey = focusedRowKey ?: return@LaunchedEffect
                        if (rowKey == BROWSE_HERO_ROW_KEY) return@LaunchedEffect
                        delay(120L)
                        if (focusedRowKey != rowKey) return@LaunchedEffect
                        if (isProgrammaticBrowseScroll) {
                            snapshotFlow { isProgrammaticBrowseScroll }
                                .first { !it }
                        }
                        if (focusedRowKey != rowKey) return@LaunchedEffect
                        if (browseFocusReleasedToNav) return@LaunchedEffect
                        val target = lazyIndexForRowKey(rowKey) ?: return@LaunchedEffect
                        requestFocusOnBrowseRow(target)
                        delay(50L)
                        if (isProgrammaticBrowseScroll) return@LaunchedEffect
                        requestFocusOnBrowseRow(target)
                    }

                    // Uwaga: state.isRefreshing celowo NIE jest kluczem tego efektu. Zakończenie
                    // ładowania/odświeżania danych (true -> false) nie może samo wywoływać przewinięcia -
                    // to powodowało jednorazowe "drgnięcie" listy na TV po ~10-20s.
                    // suppressBrowseSnap blokuje tylko auto przy hero/top (index 0); kategorie zawsze
                    // settle-ują pod pasek (jak BringIntoView przy Right).
                    LaunchedEffect(focusedBrowseLazyIndex, showHomeHero) {
                        // Nav owns focus until Down (activateBrowseRow sets focusedRowKey).
                        // Without this, section change resets index to 0 and settle steals focus.
                        if (focusedRowKey == null) return@LaunchedEffect
                        if (browseFocusReleasedToNav) return@LaunchedEffect
                        val focusingCategory = focusedBrowseLazyIndex > 0 ||
                            (focusedRowKey != null && focusedRowKey != BROWSE_HERO_ROW_KEY)
                        // Podczas refreshu Home (isRefreshing) settle do hero był blokowany —
                        // a BIV jest tłumiony przy index 0, więc powrót Up zostawiał baner ucięty.
                        // Przepuszczamy tylko realny powrót użytkownika (lista nie jest na górze).
                        val returningToHero = showHomeHero && focusedBrowseLazyIndex == 0 &&
                            !(listState.firstVisibleItemIndex == 0 &&
                                listState.firstVisibleItemScrollOffset == 0)
                        if (suppressBrowseSnap && !focusingCategory && !returningToHero) {
                            return@LaunchedEffect
                        }
                        val settleTargetIndex = focusedBrowseLazyIndex
                        val settleTargetRowId = rowIdForLazyIndex(settleTargetIndex)
                        isProgrammaticBrowseScroll = true
                        try {
                            when {
                                showHomeHero && settleTargetIndex == 0 -> {
                                    val alreadyAtHero = listState.firstVisibleItemIndex == 0 &&
                                        listState.firstVisibleItemScrollOffset == 0
                                    if (!alreadyAtHero) {
                                        listState.animateScrollToItem(0, scrollOffset = 0)
                                        delay(300L)
                                        listState.animateScrollToItem(0, scrollOffset = 0)
                                    }
                                    if (!heroInternalFocused && !browseFocusReleasedToNav) {
                                        runCatching { focusTargets.contentEntry.requestFocus() }
                                    }
                                }
                                !showHomeHero && settleTargetIndex == 0 -> {
                                    listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
                                    listState.settleScrollToTopAlignedRow(
                                        0,
                                        browseTopOffsetPx,
                                        maxAttempts = 2,
                                    )
                                    // Back-to-top from deep rows: first row was not composed yet.
                                    requestFocusOnBrowseRow(0)
                                }
                                else -> {
                                    // Smooth streaming-style slide; soft settle only if still misaligned.
                                    listState.animateScrollToTopAlignedRow(
                                        settleTargetIndex,
                                        browseTopOffsetPx,
                                    )
                                    listState.settleScrollToTopAlignedRow(
                                        settleTargetIndex,
                                        browseTopOffsetPx,
                                        maxAttempts = 2,
                                    )
                                }
                            }
                        } finally {
                            isProgrammaticBrowseScroll = false
                        }
                        // Settle wyrównuje cały wiersz (tytuł); Right dociąga kafelek przez BIV.
                        // Po settle: fokus → BIV → fokus (scroll/split potrafi zrzucić fokus na profil w nav).
                        if (
                            settleTargetRowId != null &&
                            settleTargetRowId != BROWSE_HERO_ROW_KEY &&
                            !(showHomeHero && settleTargetIndex == 0)
                        ) {
                            delay(32L)
                            requestFocusOnBrowseRow(settleTargetIndex)
                            runCatching {
                                leadBringIntoViewRequesterFor(settleTargetRowId).bringIntoView()
                            }
                            requestFocusOnBrowseRow(settleTargetIndex)
                        }
                    }

                    val browseTopInsetPx = browseTopOffsetPx.toFloat()
                    val browseTileMetrics = rememberTvBrowseTileMetrics()
                    val posterMaxWidthPx = remember(browseTileMetrics, density) {
                        with(density) {
                            browseTileMetrics.focusedWidth.roundToPx().coerceIn(180, 640)
                        }
                    }
                    key(section, reloadKey, homeScrollResetKey) {
                    val top10RankLookup = remember(data.rows) {
                        com.finstream.shared.model.buildTop10RankLookup(data.rows)
                    }
                    CompositionLocalProvider(
                        LocalBringIntoViewSpec provides TvBrowseConditionalBringIntoViewSpec(
                            topInsetPx = browseTopInsetPx,
                            // Index 0 = hero (Home) albo pierwszy rząd (Filmy/Seriale).
                            // Bez tego fokus na Odtwórz/Info w banerze dosuwał przycisk pod nav
                            // i chował górę banera.
                            suppressVerticalScroll = {
                                // Settle owns vertical position for every category row (and hero).
                                // BIV on the lead tile would pull later rows off the shared anchor.
                                isProgrammaticBrowseScroll || activeLazyIndex >= 0
                            },
                        ),
                        LocalTvBrowseTileMetrics provides browseTileMetrics,
                        // Home: no tile Top 10 ribbons/badges (mixed list); keep big ranks via top10RowTitleKey.
                        LocalTop10RankLookup provides top10RankLookup.takeIf { !isHome },
                    ) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            top = if (showHomeHero) {
                                0.dp
                            } else {
                                // Minimal first-frame inset under overlay nav; final position from animateScrollToTopAlignedRow.
                                FinStreamDimens.NavTopBarHeight
                            },
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { clip = false },
                    ) {
                        if (showHomeHero) {
                            item(key = "browse_hero") {
                                FinStreamTvBrowseHeroRow(
                                    carouselItems = data.heroCarouselItems,
                                    viewModel = viewModel,
                                    newEpisodeSeriesIds = newEpisodeSeriesIds,
                                    onPlay = { item ->
                                        onRememberBrowseOrigin(BROWSE_HERO_ROW_KEY, item.id)
                                        onPlayClick(item.id, item.resumePlaybackTicks())
                                    },
                                    onInfo = { item ->
                                        onRememberBrowseOrigin(BROWSE_HERO_ROW_KEY, item.id)
                                        onItemClick(item.resolveDetailNavigationTarget())
                                    },
                                    onTileClick = { item ->
                                        onRememberBrowseOrigin(BROWSE_HERO_ROW_KEY, item.id)
                                        onItemClick(item.resolveDetailNavigationTarget())
                                    },
                                    panelFocusRequester = focusTargets.contentEntry,
                                    heroPlayFocusRequester = heroPlayFocusRequester,
                                    heroInfoFocusRequester = heroInfoFocusRequester,
                                    firstRowFocusRequester = firstContentRowIndex.takeIf { it >= 0 }
                                        ?.let { displayRows.getOrNull(it)?.id }
                                        ?.let { rowId ->
                                            firstTileRequesterFor(
                                                rowId = rowId,
                                                isFirstContentRow = true,
                                            )
                                        }
                                        ?: focusTargets.contentEntry,
                                    onContentFocused = onContentFocused,
                                    onHeroZoneFocused = { focused ->
                                        if (!blockStrayBrowseRowFocus && focused && showHomeHero) {
                                            activateBrowseRow(0)
                                        }
                                    },
                                    onHeroNavigateDown = {
                                        if (!tryBrowseVerticalNav()) {
                                            false
                                        } else {
                                            firstContentLazyIndex?.let { activateBrowseRow(it) }
                                            true
                                        }
                                    },
                                    onHeroNavigateUpToNav = {
                                        if (!tryBrowseVerticalNav()) {
                                            false
                                        } else {
                                            releaseBrowseRowFocusToNav()
                                            true
                                        }
                                    },
                                    initialSelectedItemId = focusedBrowseItemId,
                                    onHeroInternalFocusChanged = { internal ->
                                        heroInternalFocused = internal
                                    },
                                )
                            }
                        }

                        itemsIndexed(displayRows, key = { _, row -> row.id }) { rowIndex, row ->
                            if (row.items.isEmpty()) {
                                BrowseCategoryShellRow(
                                    title = remember(appLanguage, row.id, row.titleKey, row.displayTitle) {
                                        viewModel.rowTitle(row)
                                    },
                                    posterWidth = FinStreamDimens.TvBrowsePosterWidth,
                                    posterHeight = FinStreamDimens.TvBrowsePosterHeight,
                                    placeholderCount = 5,
                                )
                                return@itemsIndexed
                            }
                            val lazyRowIndex = rowLazyIndices[rowIndex] ?: return@itemsIndexed
                            val onRowFocused = {
                                if (!blockStrayBrowseRowFocus) {
                                    activateBrowseRow(lazyRowIndex)
                                    if (lazyRowIndex == 0 && !showHomeHero) {
                                        browseScrollScope.launch {
                                            listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
                                            delay(300L)
                                            listState.animateScrollToTopAlignedRow(0, browseTopOffsetPx)
                                        }
                                    }
                                }
                            }

                            val isContinueWatching = row.titleKey == "continue_watching"
                            val showNewEpisodeBadge = row.titleKey != "row_my_list" && row.titleKey != "row_recently_watched"
                            val isFirstContentRow = rowIndex == firstContentRowIndex
                            val rowTopPadding = FinStreamDimens.RowSpacing
                            val rowModifier = Modifier.padding(top = rowTopPadding)

                            val firstItemFocusRequester = if (isFirstContentRow) {
                                firstTileRequesterFor(row.id, isFirstContentRow = true)
                            } else {
                                null
                            }
                            val upFocusRequester = when {
                                isFirstContentRow && showHomeHero -> focusTargets.contentEntry
                                // First row without hero: Cancel — Up→nav only via onNavigateUpToNav.
                                isFirstContentRow -> FocusRequester.Cancel
                                // Never fall back to nav for mid-list Up — only first row / hero release.
                                else -> aboveRowFirstTileRequester(lazyRowIndex) ?: FocusRequester.Cancel
                            }
                            val rowFirstTileFocusRequester = if (isFirstContentRow) {
                                null
                            } else {
                                firstTileRequesterFor(row.id, isFirstContentRow = false)
                            }
                            val belowRowFirstTileRequester = belowRowFirstTileRequester(lazyRowIndex)
                            val nextLazy = nextFilledLazyIndex(lazyRowIndex)
                            val prevLazy = prevFilledLazyIndex(lazyRowIndex)
                            val onNavigateDown: (() -> Unit)? =
                                nextLazy?.let { target ->
                                    { activateBrowseRow(target) }
                                }
                            val onNavigateUpToRow: (() -> Unit)? = when {
                                isFirstContentRow && showHomeHero -> {
                                    {
                                        activateBrowseRow(0)
                                        requestFocusOnBrowseRow(0, withRetry = true)
                                    }
                                }
                                isFirstContentRow -> null
                                else -> prevLazy?.let { target ->
                                    {
                                        activateBrowseRow(target)
                                        requestFocusOnBrowseRow(target, withRetry = true)
                                    }
                                }
                            }
                            val rowVerticalEntryKey = rowVerticalEntryKeys[row.id] ?: 0
                            val leadBringIntoViewRequester = leadBringIntoViewRequesterFor(row.id)
                            val onFocusedItemChanged: (String) -> Unit = { itemId ->
                                if (!blockStrayBrowseRowFocus) {
                                    focusedBrowseItemId = itemId
                                }
                            }
                            val isActiveRow = lazyRowIndex == activeLazyIndex
                            val showExpandedLead =
                                isFirstContentRow && focusedRowKey == null && !browseFocusReleasedToNav
                            val isBrowseTargetRow = isActiveRow || showExpandedLead
                            val browseTargetItemId = when {
                                showExpandedLead && !isActiveRow -> row.items.firstOrNull()?.id
                                isActiveRow -> focusedBrowseItemId
                                else -> null
                            }
                            val onNavigateUpToNav: (() -> Unit)? = if (isFirstContentRow && !showHomeHero) {
                                {
                                    releaseBrowseRowFocusToNav()
                                    row.items.firstOrNull()?.id?.let { itemId ->
                                        focusedBrowseItemId = itemId
                                    }
                                }
                            } else {
                                null
                            }

                            if (isContinueWatching) {
                                FinStreamContinueWatchingRow(
                                    title = remember(appLanguage, row.id, row.titleKey, row.displayTitle) {
                                        viewModel.rowTitle(row)
                                    },
                                    items = row.items,
                                    upFocusRequester = upFocusRequester,
                                    imageUrl = viewModel::continueWatchingImageUrl,
                                    logoUrl = viewModel::logoUrl,
                                    metadataParts = viewModel::browseTileMetadataParts,
                                    heroTitle = { item -> item.displayTitleForLogo() },
                                    primaryLine = viewModel::continueWatchingPrimaryLine,
                                    timeLeftLine = viewModel::continueWatchingTimeLeft,
                                    progressFor = viewModel::progressFor,
                                    onItemClick = { item ->
                                        onRememberBrowseOrigin(row.id, item.id)
                                        onPlayClick(item.id, item.resumePlaybackTicks())
                                    },
                                    resolveTrailer = viewModel::resolveTrailer,
                                    firstItemFocusRequester = firstItemFocusRequester,
                                    onRowFocused = onRowFocused,
                                    onContentFocused = onContentFocused,
                                    onFocusedItemChanged = onFocusedItemChanged,
                                    rowVerticalEntryKey = rowVerticalEntryKey,
                                    belowRowFirstTileRequester = belowRowFirstTileRequester,
                                    rowFirstTileFocusRequester = rowFirstTileFocusRequester,
                                    leadBringIntoViewRequester = leadBringIntoViewRequester,
                                    isActiveRow = isActiveRow,
                                    showExpandedLead = showExpandedLead,
                                    isBrowseTargetRow = isBrowseTargetRow,
                                    browseTargetItemId = browseTargetItemId,
                                    onNavigateDown = onNavigateDown,
                                    onNavigateUpToRow = onNavigateUpToRow,
                                    onNavigateUpToNav = onNavigateUpToNav,
                                    consumeVerticalNavSlot = ::tryBrowseVerticalNav,
                                    newEpisodeSeriesIds = newEpisodeSeriesIds,
                                    modifier = rowModifier,
                                )
                            } else {
                                val catalogType = CatalogType.fromRowId(row.id)
                                TvContentRow(
                                    title = remember(appLanguage, row.id, row.titleKey, row.displayTitle) {
                                        viewModel.rowTitle(row)
                                    },
                                    items = row.items,
                                    upFocusRequester = upFocusRequester,
                                    backdropUrl = viewModel::backdropUrl,
                                    posterUrl = { item ->
                                        viewModel.posterUrl(item, posterMaxWidthPx)
                                    },
                                    logoUrl = viewModel::logoUrl,
                                    metadataParts = viewModel::browseTileMetadataParts,
                                    progressFor = viewModel::progressFor,
                                    resolveTrailer = viewModel::resolveTrailer,
                                    onItemClick = { item ->
                                        onRememberBrowseOrigin(row.id, item.id)
                                        onItemClick(item.resolveDetailNavigationTarget())
                                    },
                                    onViewAllClick = catalogType?.let { type -> { onViewAllCatalog(type) } },
                                    firstItemFocusRequester = firstItemFocusRequester,
                                    onRowFocused = onRowFocused,
                                    onContentFocused = onContentFocused,
                                    onFocusedItemChanged = onFocusedItemChanged,
                                    rowVerticalEntryKey = rowVerticalEntryKey,
                                    belowRowFirstTileRequester = belowRowFirstTileRequester,
                                    rowFirstTileFocusRequester = rowFirstTileFocusRequester,
                                    leadBringIntoViewRequester = leadBringIntoViewRequester,
                                    isActiveRow = isActiveRow,
                                    showExpandedLead = showExpandedLead,
                                    isBrowseTargetRow = isBrowseTargetRow,
                                    browseTargetItemId = browseTargetItemId,
                                    onNavigateDown = onNavigateDown,
                                    onNavigateUpToRow = onNavigateUpToRow,
                                    onNavigateUpToNav = onNavigateUpToNav,
                                    consumeVerticalNavSlot = ::tryBrowseVerticalNav,
                                    newEpisodeSeriesIds = newEpisodeSeriesIds,
                                    showNewEpisodeBadge = showNewEpisodeBadge,
                                    top10RowTitleKey = row.titleKey.takeIf { row.isTop10Row() },
                                    showTop10TileBadges = false,
                                    modifier = rowModifier,
                                )
                            }
                        }

                        item(key = "browse_bottom_scroll_room") {
                            Spacer(Modifier.fillParentMaxSize())
                        }
                    }
                    }
                    }
                }
            }
        }
}

@Composable
private fun PrefetchTvBrowseViewportImages(
    heroItems: List<MediaItem>,
    rows: List<ContentRow>,
    viewModel: BrowseViewModel,
) {
    val urls = remember(heroItems, rows) {
        buildList {
            heroItems.take(3).forEach { item ->
                viewModel.backdropUrl(item)?.let(::add)
            }
            rows.filter { it.items.isNotEmpty() }.take(2).forEach { row ->
                row.items.take(6).forEach { item ->
                    viewModel.posterUrl(item)?.let(::add)
                }
            }
        }.distinct().take(18)
    }
    PrefetchPosterImages(urls)
}
