package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.PosterItem
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.designsystem.components.RecentlyAddedBadgeOverlay
import com.finstream.designsystem.components.Top10RankImage
import com.finstream.designsystem.components.LazyRowMouseDragSession
import com.finstream.designsystem.components.lazyRowMouseDragScroll
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.RowTitleStyle
import com.finstream.shared.model.MediaItem

internal val DesktopPosterWideWidth = 280.dp
internal val DesktopPosterWideHeight = 158.dp
internal val DesktopTop10PosterWidth = 116.dp
internal val DesktopTop10PosterHeight = 174.dp
private val DesktopTop10BadgeOverhang = 7.dp
private const val RankDigitHeightFraction = 0.73f

internal class DesktopRowScrollRegistry {
    private val states = HashMap<String, LazyListState>()

    fun bind(rowId: String, state: LazyListState) {
        states[rowId] = state
    }

    fun unbind(rowId: String, state: LazyListState) {
        if (states[rowId] === state) states.remove(rowId)
    }

    fun dragBy(rowId: String, deltaPx: Float) {
        states[rowId]?.dispatchRawDelta(deltaPx)
    }
}

@Composable
private fun ReportRowScrollState(
    rowId: String,
    listState: LazyListState,
    rowScroll: DesktopRowScrollRegistry?,
) {
    if (rowScroll == null) return
    DisposableEffect(rowId, listState, rowScroll) {
        rowScroll.bind(rowId, listState)
        onDispose { rowScroll.unbind(rowId, listState) }
    }
}

private fun Modifier.clearRowDragOnPress(session: LazyRowMouseDragSession): Modifier =
    pointerInput(session) {
        awaitPointerEventScope {
            while (true) {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                session.draggedPastThreshold = false
            }
        }
    }

private fun LazyRowMouseDragSession.skipClickAfterDrag(action: () -> Unit) {
    if (!draggedPastThreshold) action()
}

@Composable
internal fun DesktopBrowseRow(
    title: String,
    items: List<PosterItem>,
    onItemClick: (PosterItem) -> Unit,
    onItemPlayClick: (PosterItem) -> Unit,
    modifier: Modifier = Modifier,
    recentlyAddedLabel: String? = null,
    newEpisodeLabel: String? = null,
    viewAllLabel: String? = null,
    onViewAllClick: (() -> Unit)? = null,
    hoverKeyPrefix: String = title,
    hoverItem: (PosterItem) -> MediaItem? = { null },
    continueWatching: Boolean = false,
    rowScroll: DesktopRowScrollRegistry? = null,
) {
    if (items.isEmpty()) return
    val listState = rememberLazyListState()
    val dragSession = remember { LazyRowMouseDragSession() }
    ReportRowScrollState(hoverKeyPrefix, listState, rowScroll)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = RowTitleStyle(),
            color = FinStreamColors.TextPrimary,
            modifier = Modifier.padding(start = DesktopBrowseInset, bottom = 10.dp),
        )
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = DesktopBrowseInset),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .clearRowDragOnPress(dragSession)
                .lazyRowMouseDragScroll(listState, dragSession = dragSession),
        ) {
            items(items, key = { it.id }) { item ->
                DesktopHoverPoster(
                    item = item,
                    wideAspect = true,
                    onClick = { dragSession.skipClickAfterDrag { onItemClick(item) } },
                    onPlay = { onItemPlayClick(item) },
                    recentlyAddedLabel = recentlyAddedLabel,
                    newEpisodeLabel = newEpisodeLabel,
                    hoverKey = "$hoverKeyPrefix:${item.id}",
                    hoverMedia = hoverItem(item),
                    continueWatching = continueWatching,
                )
            }
            if (onViewAllClick != null && !viewAllLabel.isNullOrBlank()) {
                item(key = "view_all") {
                    DesktopViewAllCard(
                        label = viewAllLabel,
                        onClick = { dragSession.skipClickAfterDrag(onViewAllClick) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun DesktopTop10Row(
    title: String,
    items: List<PosterItem>,
    onItemClick: (PosterItem) -> Unit,
    modifier: Modifier = Modifier,
    recentlyAddedLabel: String? = null,
    hoverKeyPrefix: String = title,
    hoverItem: (PosterItem) -> MediaItem? = { null },
    rowScroll: DesktopRowScrollRegistry? = null,
) {
    if (items.isEmpty()) return
    val listState = rememberLazyListState()
    val dragSession = remember { LazyRowMouseDragSession() }
    ReportRowScrollState(hoverKeyPrefix, listState, rowScroll)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = RowTitleStyle(),
            color = FinStreamColors.TextPrimary,
            modifier = Modifier.padding(start = DesktopBrowseInset, bottom = 8.dp),
        )
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = DesktopBrowseInset),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .clearRowDragOnPress(dragSession)
                .lazyRowMouseDragScroll(listState, dragSession = dragSession),
        ) {
            itemsIndexed(items.take(10), key = { _, item -> item.id }) { index, item ->
                DesktopTop10Slot(
                    rank = index + 1,
                    item = item,
                    recentlyAddedLabel = recentlyAddedLabel,
                    onClick = { dragSession.skipClickAfterDrag { onItemClick(item) } },
                    hoverKey = "$hoverKeyPrefix:${item.id}",
                    hoverMedia = hoverItem(item),
                )
            }
        }
    }
}

@Composable
private fun DesktopTop10Slot(
    rank: Int,
    item: PosterItem,
    recentlyAddedLabel: String?,
    onClick: () -> Unit,
    hoverKey: String,
    hoverMedia: MediaItem?,
) {
    val posterW = DesktopTop10PosterWidth
    val posterH = DesktopTop10PosterHeight
    // Rank PNGs keep transparent padding; scale the square so the digit
    // itself matches the poster height, then clip the padding.
    val rankSize = posterH / RankDigitHeightFraction
    val bounds = rankDigitBounds(rank)
    val digitLeft = rankSize * bounds.left
    val digitRight = rankSize * bounds.right
    val digitW = digitRight - digitLeft
    val overlapFraction = when {
        rank == 1 -> 0.48f
        rank >= 10 -> 0.24f
        else -> 0.36f
    }
    val minVisible = if (rank >= 10) 0.62f else 0.46f
    val posterLeft = maxOf(digitRight - digitW * overlapFraction, digitLeft + digitW * minVisible)
    val slotW = posterLeft + posterW

    Box(
        modifier = Modifier
            .width(slotW)
            .height(posterH + DesktopTop10BadgeOverhang),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(posterH)
                .clipToBounds(),
        ) {
            Top10RankImage(
                rank = rank,
                height = rankSize,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .requiredSize(rankSize),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = posterLeft)
                .width(posterW)
                .height(posterH)
                .clip(RoundedCornerShape(4.dp))
                .then(
                    if (hoverMedia != null) {
                        Modifier.desktopTileHover(
                            key = hoverKey,
                            item = hoverMedia,
                            imageUrl = item.imageUrl,
                            continueWatching = false,
                        )
                    } else {
                        Modifier
                    },
                )
                .clickable(onClick = onClick),
        ) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (item.recentlyAdded && !recentlyAddedLabel.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = posterLeft, y = posterH - 16.dp)
                    .width(posterW),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = recentlyAddedLabel,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(FinStreamColors.Accent, RoundedCornerShape(2.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

private data class RankDigitBounds(val left: Float, val right: Float)

private fun rankDigitBounds(rank: Int): RankDigitBounds = when (rank) {
    1 -> RankDigitBounds(150f / 512f, 325f / 512f)
    2 -> RankDigitBounds(114f / 512f, 392f / 512f)
    3 -> RankDigitBounds(110f / 512f, 395f / 512f)
    4 -> RankDigitBounds(103f / 512f, 407f / 512f)
    5 -> RankDigitBounds(114f / 512f, 397f / 512f)
    6 -> RankDigitBounds(110f / 512f, 403f / 512f)
    7 -> RankDigitBounds(120f / 512f, 391f / 512f)
    8 -> RankDigitBounds(110f / 512f, 401f / 512f)
    9 -> RankDigitBounds(108f / 512f, 400f / 512f)
    else -> RankDigitBounds(14f / 512f, 498f / 512f)
}

@Composable
fun DesktopHoverPoster(
    item: PosterItem,
    wideAspect: Boolean,
    onClick: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    recentlyAddedLabel: String? = null,
    newEpisodeLabel: String? = null,
    widthOverride: Dp? = null,
    heightOverride: Dp? = null,
    hoverKey: String = item.id,
    hoverMedia: MediaItem? = null,
    continueWatching: Boolean = false,
) {
    val (w, h) = if (wideAspect) {
        (widthOverride ?: DesktopPosterWideWidth) to (heightOverride ?: DesktopPosterWideHeight)
    } else {
        (widthOverride ?: DesktopTop10PosterWidth) to (heightOverride ?: DesktopTop10PosterHeight)
    }

    Box(
        modifier = modifier
            .width(w)
            .height(h)
            .clip(RoundedCornerShape(8.dp))
            .background(FinStreamColors.Surface)
            .then(
                if (hoverMedia != null) {
                    Modifier.desktopTileHover(
                        key = hoverKey,
                        item = hoverMedia,
                        imageUrl = item.imageUrl,
                        continueWatching = continueWatching,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = item.imageUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        RecentlyAddedBadgeOverlay(
            show = item.recentlyAdded && recentlyAddedLabel != null && !item.newEpisode,
            label = recentlyAddedLabel.orEmpty(),
            useLargeText = false,
        )
        RecentlyAddedBadgeOverlay(
            show = item.newEpisode && newEpisodeLabel != null,
            label = newEpisodeLabel.orEmpty(),
            useLargeText = false,
        )
        PosterPlaybackIndicator(progress = item.progress)
    }
}

@Composable
private fun DesktopViewAllCard(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(DesktopPosterWideWidth)
            .height(DesktopPosterWideHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(FinStreamColors.SurfaceElevated)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = FinStreamColors.TextSecondary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = label,
                color = FinStreamColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}
