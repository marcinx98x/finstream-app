package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.PosterItem
import com.finstream.designsystem.components.Top10RankImage
import com.finstream.designsystem.components.lazyRowMouseDragScroll
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.RowTitleStyle
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

@Composable
fun DesktopTop10Row(
    title: String,
    items: List<PosterItem>,
    onItemClick: (PosterItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = RowTitleStyle(),
            color = FinStreamColors.TextPrimary,
            modifier = Modifier.padding(start = FinStreamDimens.ScreenPadding, bottom = 12.dp),
        )
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = FinStreamDimens.ScreenPadding),
            horizontalArrangement = Arrangement.spacedBy(FinStreamDimens.Top10SlotSpacing),
            modifier = Modifier.lazyRowMouseDragScroll(listState),
        ) {
            itemsIndexed(items.take(10), key = { _, item -> item.id }) { index, item ->
                DesktopTop10Slot(
                    rank = index + 1,
                    item = item,
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

@Composable
private fun DesktopTop10Slot(
    rank: Int,
    item: PosterItem,
    onClick: () -> Unit,
) {
    val posterW = FinStreamDimens.Top10PosterWidth
    val posterH = FinStreamDimens.Top10PosterHeight

    Box(
        modifier = Modifier
            .width(posterW + 48.dp)
            .height(posterH),
    ) {
        Top10RankImage(
            rank = rank,
            height = posterH * 0.92f,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-4).dp),
        )
        AsyncImage(
            model = item.imageUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(posterW)
                .height(posterH)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onClick),
        )
    }
}

@Composable
fun DesktopHoverPoster(
    item: PosterItem,
    wideAspect: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val (w, h) = if (wideAspect) {
        FinStreamDimens.PosterWidthWide to FinStreamDimens.PosterHeightWide
    } else {
        FinStreamDimens.PosterWidth to FinStreamDimens.PosterHeight
    }

    Box(
        modifier = modifier
            .zIndex(if (hovered) 8f else 0f)
            .hoverable(interaction),
    ) {
        Column(
            modifier = Modifier
                .then(if (hovered) Modifier.shadow(16.dp, RoundedCornerShape(8.dp)) else Modifier)
                .width(if (hovered) w * 1.15f else w)
                .clip(RoundedCornerShape(8.dp))
                .background(FinStreamColors.Surface)
                .clickable(onClick = onClick),
        ) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (hovered) h * 1.05f else h),
            )
            if (hovered) {
                HoverActions(onPlay = onPlay, onInfo = onClick)
                Text(
                    text = item.title,
                    color = FinStreamColors.TextPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun HoverActions(
    onPlay: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleAction(Icons.Default.PlayArrow, S(Strings.StringKey.PLAY), filled = true, onClick = onPlay)
        CircleAction(Icons.Default.Add, S(Strings.StringKey.FAVORITE_ADD), filled = false, onClick = {})
        CircleAction(Icons.Default.ThumbUp, "Like", filled = false, onClick = {})
        Spacer(Modifier.weight(1f))
        CircleAction(Icons.Default.Info, S(Strings.StringKey.MORE_INFO), filled = false, onClick = onInfo)
    }
}

@Composable
private fun CircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    filled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (filled) Color.White else Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (filled) Color.Black else Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}
