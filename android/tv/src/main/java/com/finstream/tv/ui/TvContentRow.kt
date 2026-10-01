package com.finstream.tv.ui



import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.PaddingValues

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.ExperimentalFoundationApi

import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableDefaults

import androidx.compose.foundation.lazy.LazyRow

import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.foundation.lazy.rememberLazyListState

import androidx.compose.foundation.relocation.BringIntoViewRequester

import androidx.compose.foundation.relocation.bringIntoViewRequester

import androidx.compose.material3.Text

import androidx.compose.runtime.Composable

import androidx.compose.runtime.CompositionLocalProvider

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableIntStateOf

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.remember

import androidx.compose.runtime.setValue

import androidx.compose.runtime.withFrameNanos

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.focus.FocusProperties

import androidx.compose.ui.focus.FocusRequester

import androidx.compose.ui.focus.focusRestorer

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.input.key.Key

import androidx.compose.ui.input.key.KeyEventType

import androidx.compose.ui.input.key.key

import androidx.compose.ui.input.key.onPreviewKeyEvent

import androidx.compose.ui.input.key.type

import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.unit.dp

import coil3.imageLoader
import coil3.request.ImageRequest

import com.finstream.designsystem.theme.FinStreamColors

import com.finstream.designsystem.theme.FinStreamDimens

import com.finstream.designsystem.theme.RowTitleStyle

import com.finstream.shared.i18n.S

import com.finstream.shared.i18n.Strings

import com.finstream.shared.model.MediaItem

import kotlinx.coroutines.delay



@OptIn(ExperimentalFoundationApi::class)

@Composable

fun TvContentRow(

    title: String,

    items: List<MediaItem>,

    upFocusRequester: FocusRequester,

    modifier: Modifier = Modifier,

    backdropUrl: (MediaItem) -> String?,

    posterUrl: (MediaItem) -> String?,

    logoUrl: (MediaItem) -> String?,

    metadataParts: (MediaItem) -> List<String>,

    progressFor: (MediaItem) -> Float?,

    resolveTrailer: suspend (String) -> com.finstream.shared.model.PreviewClipSource?,

    onItemClick: (MediaItem) -> Unit,

    onViewAllClick: (() -> Unit)? = null,

    viewAllLabel: String? = null,

    firstItemFocusRequester: FocusRequester? = null,

    onRowFocused: (() -> Unit)? = null,

    onContentFocused: (() -> Unit)? = null,

    onFocusedItemChanged: ((String) -> Unit)? = null,

    rowVerticalEntryKey: Int = 0,

    belowRowFirstTileRequester: FocusRequester? = null,

    rowFirstTileFocusRequester: FocusRequester? = null,

    leadBringIntoViewRequester: BringIntoViewRequester? = null,

    isActiveRow: Boolean = false,

    showExpandedLead: Boolean = false,

    isBrowseTargetRow: Boolean = false,

    browseTargetItemId: String? = null,

    /** Activate the category below before moving focus to its lead slot. */
    onNavigateDown: (() -> Unit)? = null,

    /** Activate the category above before moving focus to its lead slot (null = hero/nav). */
    onNavigateUpToRow: (() -> Unit)? = null,

    /** Clear active row when moving focus to top nav from the first content row. */
    onNavigateUpToNav: (() -> Unit)? = null,

    /** Gate rapid discrete Up/Down taps; return false to swallow without moving. */
    consumeVerticalNavSlot: () -> Boolean = { true },

    newEpisodeSeriesIds: Set<String> = emptySet(),

    showNewEpisodeBadge: Boolean = true,

    top10RowTitleKey: String? = null,

    showTop10TileBadges: Boolean = true,

) {

    if (items.isEmpty()) return



    val browseMetrics = LocalTvBrowseTileMetrics.current

    fun top10RankLabelFor(index: Int, item: MediaItem): String? {

        if (!showTop10TileBadges) return null

        val titleKey = top10RowTitleKey ?: return null

        return Strings.top10RankLabelForRow(index + 1, titleKey, item.type)

    }

    fun top10RankFor(index: Int): Int? {
        if (top10RowTitleKey == null) return null
        val rank = index + 1
        return if (rank in 1..10) rank else null
    }

    val effectiveRowSpacing = if (top10RowTitleKey != null) browseMetrics.rowSpacing / 2 else browseMetrics.rowSpacing

    val listState = rememberLazyListState()

    val tailListState = rememberLazyListState()

    val leadFocusRequester = remember { FocusRequester() }

    val viewAllFocusRequester = remember { FocusRequester() }

    var focusedIndex by remember { mutableIntStateOf(0) }

    var previousUseSplitLayout by remember { mutableStateOf(false) }

    val lastItemIndex = items.lastIndex

    val useSplitLayout = isActiveRow || showExpandedLead

    val effectiveBrowseTargetRow = isBrowseTargetRow || showExpandedLead

    val effectiveBrowseTargetItemId = browseTargetItemId

    val context = LocalContext.current
    val imageLoader = context.imageLoader
    LaunchedEffect(isActiveRow, items, focusedIndex) {
        if (!isActiveRow || items.isEmpty()) return@LaunchedEffect
        val center = focusedIndex.coerceIn(0, items.lastIndex)
        val start = (center - 1).coerceAtLeast(0)
        val end = (center + 3).coerceAtMost(items.lastIndex)
        for (index in start..end) {
            val url = posterUrl(items[index]) ?: continue
            imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(url)
                    .build(),
            )
        }
    }

    fun leadFocusRequesterFor(@Suppress("UNUSED_PARAMETER") index: Int): FocusRequester =
        firstItemFocusRequester ?: rowFirstTileFocusRequester ?: leadFocusRequester

    suspend fun reclaimLeadFocus(index: Int = focusedIndex) {
        // Wait for split lead FocusRequester to attach after LazyRow → split remount.
        withFrameNanos { }
        withFrameNanos { }
        repeat(3) {
            val attached = runCatching { leadFocusRequesterFor(index).requestFocus() }.isSuccess
            if (attached) return
            delay(32L)
        }
    }

    fun resetRowHorizontalFocusForVerticalExit() {
        focusedIndex = 0
    }



    fun FocusProperties.applyVerticalRowFocus() {

        up = upFocusRequester

        down = belowRowFirstTileRequester ?: FocusRequester.Cancel

    }



    val tileUpKeyModifier = Modifier.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionUp) return@onPreviewKeyEvent false
        if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true
        if (!consumeVerticalNavSlot()) return@onPreviewKeyEvent true
        resetRowHorizontalFocusForVerticalExit()
        when {
            onNavigateUpToRow != null -> {
                onNavigateUpToRow.invoke()
                runCatching { upFocusRequester.requestFocus() }
            }
            onNavigateUpToNav != null -> {
                // Host enables tab canFocus then focuses after recomposition.
                onNavigateUpToNav.invoke()
            }
            else -> runCatching { upFocusRequester.requestFocus() }
        }
        true
    }



    val tileDownKeyModifier = Modifier.onPreviewKeyEvent { event ->

        if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionDown) return@onPreviewKeyEvent false

        if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true

        if (!consumeVerticalNavSlot()) return@onPreviewKeyEvent true

        val target = belowRowFirstTileRequester ?: return@onPreviewKeyEvent true

        resetRowHorizontalFocusForVerticalExit()

        onNavigateDown?.invoke()

        runCatching { target.requestFocus() }

        true

    }



    val tileVerticalKeyModifier = tileUpKeyModifier.then(tileDownKeyModifier)



    LaunchedEffect(isActiveRow) {
        if (!isActiveRow) {
            if (!showExpandedLead) {
                focusedIndex = 0
                listState.scrollToItem(0)
                tailListState.scrollToItem(0)
                previousUseSplitLayout = false
            }
            return@LaunchedEffect
        }
        reclaimLeadFocus(focusedIndex.coerceIn(0, lastItemIndex))
    }

    LaunchedEffect(browseTargetItemId, isActiveRow, items, useSplitLayout) {
        if (!isActiveRow || useSplitLayout) return@LaunchedEffect
        val itemId = browseTargetItemId ?: return@LaunchedEffect
        val index = items.indexOfFirst { it.id == itemId }
        if (index >= 0 && index != focusedIndex && index <= lastItemIndex) {
            focusedIndex = index
        }
    }

    LaunchedEffect(rowVerticalEntryKey, isActiveRow) {
        if (rowVerticalEntryKey == 0) return@LaunchedEffect
        focusedIndex = 0
        listState.scrollToItem(0)
        if (isActiveRow) {
            reclaimLeadFocus(0)
        }
    }

    LaunchedEffect(focusedIndex, useSplitLayout) {
        if (!useSplitLayout) {
            previousUseSplitLayout = false
            return@LaunchedEffect
        }
        if (focusedIndex > lastItemIndex) return@LaunchedEffect
        // Prepend on Left keeps LazyList anchored on old keys — pin viewport to first tail item.
        tailListState.scrollToItem(0)
        val splitJustEnabled = useSplitLayout && !previousUseSplitLayout
        previousUseSplitLayout = useSplitLayout
        // Only reclaim lead focus when entering split layout — not on every Left/Right index tick.
        if (splitJustEnabled && isActiveRow) {
            reclaimLeadFocus(focusedIndex)
        }
    }

    LaunchedEffect(showExpandedLead, items) {
        if (!showExpandedLead || items.isEmpty()) return@LaunchedEffect
        onFocusedItemChanged?.invoke(items[focusedIndex.coerceIn(0, items.lastIndex)].id)
    }

    // Rotate backdrop/trailer target with lead content without moving platform focus.
    LaunchedEffect(focusedIndex, useSplitLayout, items) {
        if (!useSplitLayout) return@LaunchedEffect
        if (focusedIndex !in items.indices) return@LaunchedEffect
        onFocusedItemChanged?.invoke(items[focusedIndex].id)
    }

    val rowAlpha by animateFloatAsState(
        targetValue = if (isActiveRow || showExpandedLead) 1f else 0.5f,
        animationSpec = tween(durationMillis = 250),
        label = "browseRowAlpha",
    )

    val top10LookupOutsideRow = LocalTop10RankLookup.current.takeIf { top10RowTitleKey == null }
    CompositionLocalProvider(LocalTop10RankLookup provides top10LookupOutsideRow) {
    Column(

        modifier = modifier

            .fillMaxWidth()

            .graphicsLayer {
                alpha = rowAlpha
                clip = false
            },

    ) {

        Text(

            text = title,

            style = RowTitleStyle(),

            color = FinStreamColors.TextPrimary,

            modifier = Modifier.padding(

                start = FinStreamDimens.ScreenPadding,

                bottom = 8.dp,

            ),

        )



        if (useSplitLayout) {

            Row(

                modifier = Modifier

                    .fillMaxWidth()

                    .then(if (isActiveRow) Modifier.focusRestorer() else Modifier)

                    .graphicsLayer { clip = false }

                    .padding(start = FinStreamDimens.ScreenPadding),

                verticalAlignment = Alignment.Top,

                horizontalArrangement = Arrangement.spacedBy(effectiveRowSpacing),

            ) {

                val leadRequester = leadFocusRequesterFor(focusedIndex)

                val leadItem = items[focusedIndex]

                FinStreamTvTile(

                    item = leadItem,

                    backdropUrl = backdropUrl(leadItem),

                    posterUrl = posterUrl(leadItem),

                    logoUrl = logoUrl(leadItem),

                    metadataParts = metadataParts(leadItem),

                    progress = progressFor(leadItem),

                    resolveTrailer = resolveTrailer,

                    onClick = { onItemClick(leadItem) },

                    focusRequester = leadRequester,

                    focusPropertiesBlock = {

                        applyVerticalRowFocus()

                        // Keep focus on lead; Left/Right only rotate content under this slot.
                        right = FocusRequester.Cancel

                        left = FocusRequester.Cancel

                    },

                    onFocusChanged = { focused ->

                        if (focused) {

                            onFocusedItemChanged?.invoke(leadItem.id)

                            onRowFocused?.invoke()

                            onContentFocused?.invoke()

                        }

                    },

                    isLeadSlot = true,

                    newEpisodeSeriesIds = newEpisodeSeriesIds,

                    showNewEpisodeBadge = showNewEpisodeBadge,

                    top10RankLabel = top10RankLabelFor(focusedIndex, leadItem),

                    top10Rank = top10RankFor(focusedIndex),

                    isBrowseTargetRow = effectiveBrowseTargetRow,

                    browseTargetItemId = effectiveBrowseTargetItemId,

                    modifier = Modifier
                        .then(
                            if (leadBringIntoViewRequester != null) {
                                Modifier.bringIntoViewRequester(leadBringIntoViewRequester)
                            } else {
                                Modifier
                            },
                        )
                        .onPreviewKeyEvent { event ->

                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                        when (event.key) {

                            Key.DirectionLeft -> if (focusedIndex > 0) {

                                focusedIndex--

                                true

                            } else {

                                true

                            }

                            Key.DirectionRight -> when {

                                focusedIndex < lastItemIndex -> {

                                    focusedIndex++

                                    true

                                }

                                onViewAllClick != null -> {

                                    runCatching { viewAllFocusRequester.requestFocus() }

                                    true

                                }

                                else -> false

                            }

                            Key.DirectionUp -> {
                                if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true
                                if (!consumeVerticalNavSlot()) return@onPreviewKeyEvent true
                                resetRowHorizontalFocusForVerticalExit()
                                when {
                                    onNavigateUpToRow != null -> {
                                        onNavigateUpToRow.invoke()
                                        runCatching { upFocusRequester.requestFocus() }
                                    }
                                    onNavigateUpToNav != null -> {
                                        // Host enables tab canFocus then focuses after recomposition.
                                        onNavigateUpToNav.invoke()
                                    }
                                    else -> runCatching { upFocusRequester.requestFocus() }
                                }
                                true
                            }

                            Key.DirectionDown -> {

                                if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true

                                if (!consumeVerticalNavSlot()) return@onPreviewKeyEvent true

                                val target = belowRowFirstTileRequester ?: return@onPreviewKeyEvent true

                                resetRowHorizontalFocusForVerticalExit()

                                onNavigateDown?.invoke()

                                runCatching { target.requestFocus() }

                                true

                            }

                            else -> false

                        }

                    },

                )



                CompositionLocalProvider(LocalBringIntoViewSpec provides DefaultBringIntoViewSpec) {

                    LazyRow(

                        state = tailListState,

                        modifier = Modifier

                            .weight(1f)

                            .graphicsLayer { clip = false },

                        userScrollEnabled = false,

                        verticalAlignment = Alignment.Top,

                        contentPadding = PaddingValues(end = FinStreamDimens.ScreenPadding),

                        horizontalArrangement = Arrangement.spacedBy(effectiveRowSpacing),

                    ) {

                        val tailItems = items.drop(focusedIndex + 1)

                        itemsIndexed(tailItems, key = { _, item -> item.id }) { relIndex, item ->

                            val absoluteIndex = focusedIndex + 1 + relIndex

                            FinStreamTvTile(

                                item = item,

                                backdropUrl = backdropUrl(item),

                                posterUrl = posterUrl(item),

                                logoUrl = logoUrl(item),

                                metadataParts = metadataParts(item),

                                progress = progressFor(item),

                                resolveTrailer = resolveTrailer,

                                onClick = { onItemClick(item) },

                                forceCompact = true,

                                focusEnabled = false,

                                newEpisodeSeriesIds = newEpisodeSeriesIds,

                                showNewEpisodeBadge = showNewEpisodeBadge,

                                top10RankLabel = top10RankLabelFor(absoluteIndex, item),

                                top10Rank = top10RankFor(absoluteIndex),

                                isBrowseTargetRow = false,

                            )

                        }



                        if (onViewAllClick != null) {

                            item(key = "view_all") {

                                FinStreamTvViewAllTile(

                                    onClick = onViewAllClick,

                                    label = viewAllLabel ?: S(Strings.StringKey.VIEW_ALL),

                                    focusRequester = viewAllFocusRequester,

                                    focusPropertiesBlock = {

                                        left = leadRequester

                                        right = FocusRequester.Cancel

                                        applyVerticalRowFocus()

                                    },

                                    modifier = tileVerticalKeyModifier.then(
                                        Modifier.onPreviewKeyEvent { event ->
                                            if (event.type != KeyEventType.KeyDown ||
                                                event.key != Key.DirectionLeft
                                            ) {
                                                return@onPreviewKeyEvent false
                                            }
                                            runCatching { leadRequester.requestFocus() }
                                            true
                                        },
                                    ),

                                    onFocusChanged = { focused ->

                                        if (focused) {

                                            onRowFocused?.invoke()

                                            onContentFocused?.invoke()

                                        }

                                    },

                                )

                            }

                        }

                    }

                }

            }

        } else {

            CompositionLocalProvider(LocalBringIntoViewSpec provides DefaultBringIntoViewSpec) {

                LazyRow(

                    modifier = Modifier.graphicsLayer { clip = false },

                    state = listState,

                    verticalAlignment = Alignment.Top,

                    flingBehavior = ScrollableDefaults.flingBehavior(),

                    contentPadding = PaddingValues(

                        start = FinStreamDimens.ScreenPadding,

                        end = FinStreamDimens.ScreenPadding,

                    ),

                    horizontalArrangement = Arrangement.spacedBy(effectiveRowSpacing),

                ) {

                    itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { index, item ->

                        FinStreamTvTile(

                            item = item,

                            backdropUrl = backdropUrl(item),

                            posterUrl = posterUrl(item),

                            logoUrl = logoUrl(item),

                            metadataParts = metadataParts(item),

                            progress = progressFor(item),

                            resolveTrailer = resolveTrailer,

                            onClick = { onItemClick(item) },

                            focusRequester = when (index) {

                                0 -> firstItemFocusRequester ?: rowFirstTileFocusRequester

                                else -> null

                            },

                            focusPropertiesBlock = {

                                applyVerticalRowFocus()
                                if (index == 0) left = FocusRequester.Cancel
                                if (index == lastItemIndex && onViewAllClick == null) {
                                    right = FocusRequester.Cancel
                                }

                            },

                            modifier = tileVerticalKeyModifier.then(
                                if (leadBringIntoViewRequester != null && index == focusedIndex) {
                                    Modifier.bringIntoViewRequester(leadBringIntoViewRequester)
                                } else {
                                    Modifier
                                },
                            ),

                            onFocusChanged = { focused ->

                                if (focused) {

                                    focusedIndex = index

                                    onFocusedItemChanged?.invoke(item.id)

                                    onRowFocused?.invoke()

                                    onContentFocused?.invoke()

                                }

                            },

                            forceCompact = !isActiveRow && !(showExpandedLead && index == 0),

                            isLeadSlot = showExpandedLead && index == 0,

                            newEpisodeSeriesIds = newEpisodeSeriesIds,

                            showNewEpisodeBadge = showNewEpisodeBadge,

                            top10RankLabel = top10RankLabelFor(index, item),

                            top10Rank = top10RankFor(index),

                            isBrowseTargetRow = effectiveBrowseTargetRow,

                            browseTargetItemId = effectiveBrowseTargetItemId,

                        )

                    }



                    if (onViewAllClick != null) {

                        item(key = "view_all") {

                            FinStreamTvViewAllTile(

                                onClick = onViewAllClick,

                                label = viewAllLabel ?: S(Strings.StringKey.VIEW_ALL),

                                focusPropertiesBlock = {

                                    right = FocusRequester.Cancel

                                    applyVerticalRowFocus()

                                },

                                modifier = tileVerticalKeyModifier,

                                onFocusChanged = { focused ->

                                    if (focused) {

                                        focusedIndex = items.size

                                        onRowFocused?.invoke()

                                        onContentFocused?.invoke()

                                    }

                                },

                            )

                        }

                    }

                }

            }

        }

    }

    }

}


