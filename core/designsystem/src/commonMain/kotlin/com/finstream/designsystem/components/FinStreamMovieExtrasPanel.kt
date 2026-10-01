package com.finstream.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

data class MovieSidebarItem(
    val id: String,
    val label: String,
    val subtitle: String,
)

@Composable
fun FinStreamMovieExtrasPanel(
    title: String,
    logoUrl: String?,
    metadataParts: List<String>,
    sidebarItems: List<MovieSidebarItem>,
    selectedItemId: String?,
    isLoading: Boolean,
    onItemSelected: (String) -> Unit,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentPaddingStart: Dp = FinStreamDimens.NavContentPadding,
    sidebarFocusRequesters: List<FocusRequester> = emptyList(),
    firstContentFocusRequester: FocusRequester? = null,
) {
    val sidebarListState = rememberLazyListState()
    val sidebarScrollScope = rememberCoroutineScope()

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(FinStreamColors.Background)
            .padding(top = 24.dp, bottom = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .width(FinStreamDimens.DetailHeroSidebarWidth)
                .fillMaxHeight()
                .padding(start = contentPaddingStart),
        ) {
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .width(FinStreamDimens.DetailHeroLogoWidth)
                        .height(FinStreamDimens.DetailHeroLogoHeight)
                        .padding(bottom = 12.dp),
                )
            } else {
                Text(
                    text = title,
                    color = FinStreamColors.TextPrimary,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            if (metadataParts.isNotEmpty()) {
                FinStreamMetadataLine(
                    parts = metadataParts,
                    modifier = Modifier.padding(bottom = 20.dp),
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                state = sidebarListState,
            ) {
                itemsIndexed(
                    items = sidebarItems,
                    key = { _, item -> item.id },
                ) { index, item ->
                    val focusRequester = sidebarFocusRequesters.getOrElse(index) { FocusRequester() }
                    val selected = item.id == selectedItemId
                    SeriesSidebarRow(
                        title = item.label,
                        subtitle = item.subtitle,
                        selected = selected,
                        completed = false,
                        onClick = { onItemSelected(item.id) },
                        focusRequester = focusRequester,
                        onFocusChanged = { focused ->
                            if (focused) {
                                sidebarScrollScope.launch {
                                    sidebarListState.animateScrollToItem(index)
                                }
                            }
                        },
                        focusPropertiesBlock = {
                            sidebarFocusRequesters.getOrNull(index - 1)?.let { up = it }
                            sidebarFocusRequesters.getOrNull(index + 1)?.let { down = it }
                            firstContentFocusRequester?.let { right = it }
                        },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 48.dp, end = contentPaddingStart),
        ) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = FinStreamColors.Accent)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun MovieExtraItemRow(
    title: String,
    imageUrl: String?,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        label = "movieExtraRowScale",
    )
    val shape = RoundedCornerShape(FinStreamDimens.TileCorner)
    val thumbnailHeight = FinStreamDimens.PosterHeightWide

    Row(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .padding(vertical = 8.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .then(
                    if (isFocused) {
                        Modifier.border(2.dp, FinStreamColors.TextPrimary, shape)
                    } else {
                        Modifier
                    },
                )
                .width(FinStreamDimens.PosterWidthWide)
                .height(thumbnailHeight)
                .clip(shape)
                .background(FinStreamColors.SurfaceElevated),
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            PosterPlaybackIndicator(progress = progress)
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = FinStreamColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp),
        )
    }
}
