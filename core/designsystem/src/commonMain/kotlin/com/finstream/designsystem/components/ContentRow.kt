package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.RowTitleStyle
import com.finstream.shared.model.CompactTileRibbon

data class PosterItem(
    val id: String,
    val title: String,
    val imageUrl: String?,
    val progress: Float? = null,
    val recentlyAdded: Boolean = false,
    val newEpisode: Boolean = false,
    val compactRibbon: CompactTileRibbon? = null,
)

@Composable
fun ContentRow(
    title: String,
    items: List<PosterItem>,
    modifier: Modifier = Modifier,
    onItemClick: (PosterItem) -> Unit = {},
    onViewAllClick: (() -> Unit)? = null,
    viewAllLabel: String? = null,
    onItemFocus: (PosterItem) -> Unit = {},
    wideAspect: Boolean = false,
    showExpandedActions: Boolean = false,
    onItemPlayClick: ((PosterItem) -> Unit)? = null,
    contentPaddingStart: androidx.compose.ui.unit.Dp = FinStreamDimens.NavContentPadding,
    playLabel: String = "Play",
    infoLabel: String = "Info",
    recentlyAddedLabel: String? = null,
    newEpisodeLabel: String? = null,
    firstItemFocusRequester: FocusRequester? = null,
    firstItemFocusProperties: (FocusProperties.() -> Unit)? = null,
    onFirstItemMoveUp: (() -> Boolean)? = null,
    enableTvFocusScroll: Boolean = false,
    posterWidthOverride: androidx.compose.ui.unit.Dp? = null,
    posterHeightOverride: androidx.compose.ui.unit.Dp? = null,
    posterWidthWideOverride: androidx.compose.ui.unit.Dp? = null,
    posterHeightWideOverride: androidx.compose.ui.unit.Dp? = null,
    posterRowSpacing: androidx.compose.ui.unit.Dp = FinStreamDimens.PosterRowSpacing,
    badgeScale: TileBadgeScale = TileBadgeScale.Default,
) {
    if (items.isEmpty()) return

    val listState = rememberLazyListState()
    var focusedIndex by remember { mutableIntStateOf(0) }

    if (enableTvFocusScroll) {
        LaunchedEffect(listState, focusedIndex) {
            if (focusedIndex <= 0) {
                listState.animateScrollToItem(0)
            } else {
                listState.animateScrollToItem(focusedIndex - 1, scrollOffset = 0)
            }
            delay(300)
            if (focusedIndex <= 0) {
                listState.animateScrollToItem(0)
            } else {
                listState.animateScrollToItem(focusedIndex - 1, scrollOffset = 0)
            }
        }
    }

    val prefetchCenter = if (enableTvFocusScroll) {
        focusedIndex
    } else {
        listState.firstVisibleItemIndex
    }.coerceIn(0, items.lastIndex)
    val prefetchUrls = remember(items, prefetchCenter) {
        val start = (prefetchCenter - 1).coerceAtLeast(0)
        val end = (prefetchCenter + 3).coerceAtMost(items.lastIndex)
        (start..end).mapNotNull { items[it].imageUrl }
    }
    PrefetchPosterImages(prefetchUrls)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = RowTitleStyle(),
            color = FinStreamColors.TextPrimary,
            modifier = Modifier.padding(
                start = contentPaddingStart,
                bottom = 8.dp,
            ),
        )
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(start = contentPaddingStart, end = FinStreamDimens.ScreenPadding),
            horizontalArrangement = Arrangement.spacedBy(posterRowSpacing),
            modifier = Modifier.lazyRowMouseDragScroll(listState),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                val isFirst = index == 0
                PosterCard(
                    title = item.title,
                    imageUrl = item.imageUrl,
                    progress = item.progress,
                    aspect = if (wideAspect) PosterAspect.Wide else PosterAspect.Standard,
                    showExpandedActions = showExpandedActions,
                    onClick = { onItemClick(item) },
                    onFocus = {
                        onItemFocus(item)
                        if (enableTvFocusScroll) focusedIndex = index
                    },
                    onPlayClick = onItemPlayClick?.let { callback -> { callback(item) } },
                    onInfoClick = { onItemClick(item) },
                    playLabel = playLabel,
                    infoLabel = infoLabel,
                    showRecentlyAddedBadge = item.compactRibbon == null &&
                        item.recentlyAdded && recentlyAddedLabel != null && !item.newEpisode,
                    recentlyAddedLabel = recentlyAddedLabel.orEmpty(),
                    showNewEpisodeBadge = item.compactRibbon == null &&
                        item.newEpisode && newEpisodeLabel != null,
                    newEpisodeLabel = newEpisodeLabel.orEmpty(),
                    compactRibbon = item.compactRibbon,
                    focusRequester = if (isFirst) firstItemFocusRequester else null,
                    focusPropertiesBlock = if (isFirst) firstItemFocusProperties else null,
                    onNavigateUp = if (isFirst) onFirstItemMoveUp else null,
                    posterWidthOverride = if (wideAspect) posterWidthWideOverride else posterWidthOverride,
                    posterHeightOverride = if (wideAspect) posterHeightWideOverride else posterHeightOverride,
                    badgeScale = badgeScale,
                )
            }
            if (onViewAllClick != null) {
                item(key = "view_all") {
                    ViewAllPosterCard(
                        label = viewAllLabel.orEmpty(),
                        onClick = onViewAllClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewAllPosterCard(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(FinStreamDimens.PosterWidth)
            .height(FinStreamDimens.PosterHeight)
            .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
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
