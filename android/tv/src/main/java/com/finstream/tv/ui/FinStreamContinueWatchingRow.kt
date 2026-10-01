package com.finstream.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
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
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.resumePlaybackTicks

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FinStreamContinueWatchingRow(
    title: String,
    items: List<MediaItem>,
    upFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    imageUrl: (MediaItem) -> String?,
    logoUrl: (MediaItem) -> String?,
    metadataParts: (MediaItem) -> List<String>,
    heroTitle: (MediaItem) -> String,
    primaryLine: (MediaItem) -> String,
    timeLeftLine: (MediaItem) -> String?,
    progressFor: (MediaItem) -> Float?,
    onItemClick: (MediaItem) -> Unit,
    resolveTrailer: suspend (String) -> com.finstream.shared.model.PreviewClipSource? = { null },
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
    onNavigateDown: (() -> Unit)? = null,
    onNavigateUpToRow: (() -> Unit)? = null,
    onNavigateUpToNav: (() -> Unit)? = null,
    consumeVerticalNavSlot: () -> Boolean = { true },
    newEpisodeSeriesIds: Set<String> = emptySet(),
) {
    if (items.isEmpty()) return

    val browseMetrics = LocalTvBrowseTileMetrics.current
    val context = LocalContext.current
    val imageLoader = context.imageLoader

    val listState = rememberLazyListState()
    var focusedIndex by remember { mutableIntStateOf(0) }
    val tileFocusRequesters = remember(items.map { it.id }) {
        List(items.size) { FocusRequester() }
    }
    val lastItemIndex = items.lastIndex

    LaunchedEffect(isActiveRow, items, focusedIndex) {
        if (!isActiveRow || items.isEmpty()) return@LaunchedEffect
        val center = focusedIndex.coerceIn(0, items.lastIndex)
        val start = (center - 1).coerceAtLeast(0)
        val end = (center + 3).coerceAtMost(items.lastIndex)
        for (index in start..end) {
            val url = imageUrl(items[index]) ?: continue
            imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(url)
                    .build(),
            )
        }
    }

    // Browse target comes from real focus on the card (onFocusChanged), not from focusedIndex
    // ahead of requestFocus — that desync caused CW tiles 0/1 to blink without playing.

    fun tileFocusRequesterFor(index: Int): FocusRequester {
        val shared = firstItemFocusRequester ?: rowFirstTileFocusRequester
        // Wspolny requester wiersza na aktualnie fokusowanym kafelku - restore po partialu
        // nie skacze na tile 0.
        return when {
            shared != null && index == focusedIndex -> shared
            else -> tileFocusRequesters[index]
        }
    }

    fun FocusProperties.applyVerticalRowFocus() {
        up = upFocusRequester
        down = belowRowFirstTileRequester ?: FocusRequester.Cancel
    }

    fun Modifier.tileHorizontalKeyModifier(index: Int): Modifier = onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.DirectionLeft -> if (index > 0) {
                val targetIndex = index - 1
                focusedIndex = targetIndex
                runCatching { tileFocusRequesterFor(targetIndex).requestFocus() }
                true
            } else {
                true
            }
            Key.DirectionRight -> if (index < lastItemIndex) {
                val targetIndex = index + 1
                focusedIndex = targetIndex
                runCatching { tileFocusRequesterFor(targetIndex).requestFocus() }
                true
            } else {
                true
            }
            else -> false
        }
    }

    val tileUpKeyModifier = Modifier.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionUp) return@onPreviewKeyEvent false
        if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true
        if (!consumeVerticalNavSlot()) return@onPreviewKeyEvent true
        focusedIndex = 0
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
        focusedIndex = 0
        onNavigateDown?.invoke()
        runCatching { target.requestFocus() }
        true
    }

    val tileVerticalKeyModifier = tileUpKeyModifier.then(tileDownKeyModifier)

    if (isActiveRow) {
        LaunchedTvRowFocusScrollEffect(
            listState = listState,
            focusedIndex = focusedIndex,
        )
    } else {
        LaunchedEffect(listState) {
            focusedIndex = 0
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(browseTargetItemId, isActiveRow, items) {
        if (!isActiveRow) return@LaunchedEffect
        val itemId = browseTargetItemId ?: return@LaunchedEffect
        val index = items.indexOfFirst { it.id == itemId }
        if (index >= 0 && index != focusedIndex) {
            focusedIndex = index
        }
    }

    LaunchedEffect(rowVerticalEntryKey, isActiveRow) {
        if (rowVerticalEntryKey == 0) return@LaunchedEffect
        if (!isActiveRow) return@LaunchedEffect
        focusedIndex = 0
        listState.scrollToItem(0)
        runCatching { tileFocusRequesterFor(0).requestFocus() }
    }

    val rowAlpha by animateFloatAsState(
        targetValue = if (isActiveRow || showExpandedLead) 1f else 0.5f,
        animationSpec = tween(durationMillis = 250),
        label = "continueWatchingRowAlpha",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = rowAlpha },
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
        CompositionLocalProvider(LocalBringIntoViewSpec provides DefaultBringIntoViewSpec) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(
                    start = FinStreamDimens.ScreenPadding,
                    end = FinStreamDimens.ScreenPadding,
                ),
                horizontalArrangement = Arrangement.spacedBy(browseMetrics.rowSpacing),
            ) {
                itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { index, item ->
                    val cardBrowseTargetRow = isBrowseTargetRow || (showExpandedLead && index == 0)
                    val cardBrowseTargetItemId = when {
                        showExpandedLead && index == 0 -> item.id
                        isActiveRow && browseTargetItemId == item.id -> item.id
                        else -> null
                    }
                    FinStreamContinueWatchingCard(
                        itemId = item.id,
                        heroTitle = heroTitle(item),
                        overview = item.overview,
                        backdropUrl = imageUrl(item),
                        imageUrl = imageUrl(item),
                        logoUrl = logoUrl(item),
                        metadataParts = metadataParts(item),
                        playbackPositionTicks = item.resumePlaybackTicks(),
                        primaryLine = primaryLine(item),
                        timeLeftLine = timeLeftLine(item),
                        progress = progressFor(item),
                        onClick = { onItemClick(item) },
                        focusRequester = tileFocusRequesterFor(index),
                        focusPropertiesBlock = {
                            applyVerticalRowFocus()
                            if (index > 0) {
                                left = tileFocusRequesterFor(index - 1)
                            } else {
                                left = FocusRequester.Cancel
                            }
                            if (index < lastItemIndex) {
                                right = tileFocusRequesterFor(index + 1)
                            } else {
                                right = FocusRequester.Cancel
                            }
                        },
                        modifier = tileVerticalKeyModifier
                            .tileHorizontalKeyModifier(index)
                            .then(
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
                        item = item,
                        newEpisodeSeriesIds = newEpisodeSeriesIds,
                        resolveTrailer = resolveTrailer,
                        isBrowseTargetRow = cardBrowseTargetRow,
                        browseTargetItemId = cardBrowseTargetItemId,
                    )
                }
            }
        }
    }
}
