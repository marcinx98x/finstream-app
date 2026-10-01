package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

data class SeriesSidebarSeasonItem(
    val id: String,
    val label: String,
    val episodeCountLabel: String,
    val completed: Boolean,
)

@Composable
fun FinStreamSeriesEpisodesPanel(
    title: String,
    logoUrl: String?,
    metadataParts: List<String>,
    seasons: List<SeriesSidebarSeasonItem>,
    showSeasonSidebar: Boolean,
    selectedSidebarSeasonId: String?,
    trailersSelected: Boolean,
    trailersLabel: String,
    trailersCountLabel: String,
    showTrailersEntry: Boolean,
    similarSelected: Boolean = false,
    similarLabel: String = "",
    similarCountLabel: String = "",
    showSimilarEntry: Boolean = false,
    collectionSelected: Boolean = false,
    collectionLabel: String = "",
    collectionCountLabel: String = "",
    showCollectionEntry: Boolean = false,
    onSeasonSelected: (String) -> Unit,
    onSeasonTogglePlayed: ((String) -> Unit)? = null,
    onTrailersSelected: () -> Unit,
    onSimilarSelected: () -> Unit = {},
    onCollectionSelected: () -> Unit = {},
    episodesContent: @Composable () -> Unit,
    trailerContent: (@Composable () -> Unit)?,
    similarContent: (@Composable () -> Unit)? = null,
    collectionContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    contentPaddingStart: Dp = FinStreamDimens.NavContentPadding,
    seasonFocusRequesters: List<FocusRequester> = emptyList(),
    trailersFocusRequester: FocusRequester? = null,
    similarFocusRequester: FocusRequester? = null,
    collectionFocusRequester: FocusRequester? = null,
    firstEpisodeFocusRequester: FocusRequester? = null,
    firstSimilarFocusRequester: FocusRequester? = null,
    firstCollectionFocusRequester: FocusRequester? = null,
    trailerTileFocusRequester: FocusRequester? = null,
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
                    fontWeight = FontWeight.Bold,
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
                if (showSeasonSidebar) {
                    itemsIndexed(
                        items = seasons,
                        key = { _, season -> season.id },
                    ) { index, season ->
                        val focusRequester = seasonFocusRequesters.getOrElse(index) { FocusRequester() }
                        val selected = !trailersSelected && !collectionSelected && !similarSelected &&
                            season.id == selectedSidebarSeasonId
                        val exitRight = when {
                            trailersSelected -> trailerTileFocusRequester
                            collectionSelected -> firstCollectionFocusRequester
                            similarSelected -> firstSimilarFocusRequester
                            else -> firstEpisodeFocusRequester
                        }
                        SeriesSidebarRow(
                            title = season.label,
                            subtitle = season.episodeCountLabel,
                            selected = selected,
                            completed = season.completed,
                            onClick = { onSeasonSelected(season.id) },
                            onTogglePlayed = onSeasonTogglePlayed?.let { toggle ->
                                { toggle(season.id) }
                            },
                            exitRightFocusRequester = exitRight,
                            focusRequester = focusRequester,
                            onFocusChanged = { focused ->
                                if (focused) {
                                    sidebarScrollScope.launch {
                                        sidebarListState.animateScrollToItem(index)
                                    }
                                }
                            },
                            focusPropertiesBlock = {
                                seasonFocusRequesters.getOrNull(index - 1)?.let { up = it }
                                when {
                                    index < seasons.lastIndex -> {
                                        seasonFocusRequesters.getOrNull(index + 1)?.let { down = it }
                                    }
                                    showTrailersEntry && trailersFocusRequester != null -> {
                                        down = trailersFocusRequester
                                    }
                                    showCollectionEntry && collectionFocusRequester != null -> {
                                        down = collectionFocusRequester
                                    }
                                    showSimilarEntry && similarFocusRequester != null -> {
                                        down = similarFocusRequester
                                    }
                                }
                            },
                        )
                    }
                }

                if (showTrailersEntry && trailersFocusRequester != null) {
                    item(key = "trailers") {
                        val trailersIndex = if (showSeasonSidebar) seasons.size else 0
                        SeriesSidebarRow(
                            title = trailersLabel,
                            subtitle = trailersCountLabel,
                            selected = trailersSelected,
                            completed = false,
                            onClick = onTrailersSelected,
                            focusRequester = trailersFocusRequester,
                            onFocusChanged = { focused ->
                                if (focused) {
                                    sidebarScrollScope.launch {
                                        sidebarListState.animateScrollToItem(trailersIndex)
                                    }
                                }
                            },
                            focusPropertiesBlock = {
                                if (showSeasonSidebar && seasonFocusRequesters.isNotEmpty()) {
                                    up = seasonFocusRequesters.last()
                                }
                                when {
                                    showCollectionEntry && collectionFocusRequester != null -> {
                                        down = collectionFocusRequester
                                    }
                                    showSimilarEntry && similarFocusRequester != null -> down = similarFocusRequester
                                }
                                val rightTarget = when {
                                    trailersSelected -> trailerTileFocusRequester
                                    collectionSelected -> firstCollectionFocusRequester
                                    similarSelected -> firstSimilarFocusRequester
                                    else -> firstEpisodeFocusRequester
                                }
                                rightTarget?.let { right = it }
                            },
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                if (showCollectionEntry && collectionFocusRequester != null) {
                    item(key = "collection") {
                        val collectionIndex = (if (showSeasonSidebar) seasons.size else 0) +
                            if (showTrailersEntry) 1 else 0
                        SeriesSidebarRow(
                            title = collectionLabel,
                            subtitle = collectionCountLabel,
                            selected = collectionSelected,
                            completed = false,
                            onClick = onCollectionSelected,
                            focusRequester = collectionFocusRequester,
                            onFocusChanged = { focused ->
                                if (focused) {
                                    sidebarScrollScope.launch {
                                        sidebarListState.animateScrollToItem(collectionIndex)
                                    }
                                }
                            },
                            focusPropertiesBlock = {
                                when {
                                    showTrailersEntry && trailersFocusRequester != null -> {
                                        up = trailersFocusRequester
                                    }
                                    showSeasonSidebar && seasonFocusRequesters.isNotEmpty() -> {
                                        up = seasonFocusRequesters.last()
                                    }
                                }
                                when {
                                    showSimilarEntry && similarFocusRequester != null -> {
                                        down = similarFocusRequester
                                    }
                                }
                                val rightTarget = when {
                                    collectionSelected -> firstCollectionFocusRequester
                                    similarSelected -> firstSimilarFocusRequester
                                    trailersSelected -> trailerTileFocusRequester
                                    else -> firstEpisodeFocusRequester
                                }
                                rightTarget?.let { right = it }
                            },
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                if (showSimilarEntry && similarFocusRequester != null) {
                    item(key = "similar") {
                        val similarIndex = (if (showSeasonSidebar) seasons.size else 0) +
                            (if (showTrailersEntry) 1 else 0) +
                            if (showCollectionEntry) 1 else 0
                        SeriesSidebarRow(
                            title = similarLabel,
                            subtitle = similarCountLabel,
                            selected = similarSelected,
                            completed = false,
                            onClick = onSimilarSelected,
                            focusRequester = similarFocusRequester,
                            onFocusChanged = { focused ->
                                if (focused) {
                                    sidebarScrollScope.launch {
                                        sidebarListState.animateScrollToItem(similarIndex)
                                    }
                                }
                            },
                            focusPropertiesBlock = {
                                when {
                                    showCollectionEntry && collectionFocusRequester != null -> {
                                        up = collectionFocusRequester
                                    }
                                    showTrailersEntry && trailersFocusRequester != null -> up = trailersFocusRequester
                                    showSeasonSidebar && seasonFocusRequesters.isNotEmpty() -> {
                                        up = seasonFocusRequesters.last()
                                    }
                                }
                                firstSimilarFocusRequester?.let { right = it }
                            },
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 48.dp, end = contentPaddingStart),
        ) {
            when {
                trailersSelected && trailerContent != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 8.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        trailerContent()
                    }
                }
                collectionSelected && collectionContent != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 8.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        collectionContent()
                    }
                }
                similarSelected && similarContent != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 8.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        similarContent()
                    }
                }
                else -> episodesContent()
            }
        }
    }
}

@Composable
fun SeriesSidebarRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    completed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onTogglePlayed: (() -> Unit)? = null,
    /** When [onTogglePlayed] is set, Right from the row goes to the eye; eye Right uses this. */
    exitRightFocusRequester: FocusRequester? = null,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val watchedInteractionSource = remember { MutableInteractionSource() }
    val isWatchedFocused by watchedInteractionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(FinStreamDimens.NavPillCorner)
    val rowFocus = focusRequester ?: remember { FocusRequester() }
    val watchedFocus = remember { FocusRequester() }
    val highlighted = selected || isFocused || isWatchedFocused

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .focusRequester(rowFocus)
            .focusProperties {
                focusPropertiesBlock?.invoke(this)
                if (onTogglePlayed != null) {
                    right = watchedFocus
                } else {
                    exitRightFocusRequester?.let { right = it }
                }
            }
            .clip(shape)
            .background(
                if (highlighted) FinStreamColors.SurfaceElevated else FinStreamColors.Background,
            )
            .then(
                if (isFocused || isWatchedFocused) {
                    Modifier.border(2.dp, FinStreamColors.TextPrimary, shape)
                } else {
                    Modifier
                },
            )
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
                onFocusChanged = onFocusChanged,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = if (highlighted) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
            fontSize = MaterialTheme.typography.titleMedium.fontSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onTogglePlayed != null) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(36.dp)
                    .focusRequester(watchedFocus)
                    .focusProperties {
                        left = rowFocus
                        exitRightFocusRequester?.let { right = it }
                    }
                    .focusableClickable(
                        onClick = onTogglePlayed,
                        interactionSource = watchedInteractionSource,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                FinStreamButtonIconContent(
                    icon = if (completed) FinStreamButtonIcon.EyeOff else FinStreamButtonIcon.Eye,
                    tint = if (highlighted) FinStreamColors.TextPrimary else FinStreamColors.TextMuted,
                    size = 20.dp,
                )
            }
        } else if (completed) {
            Text(
                text = "✓",
                color = if (highlighted) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = MaterialTheme.typography.titleMedium.fontSize,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        Text(
            text = subtitle,
            color = FinStreamColors.TextMuted,
            fontSize = MaterialTheme.typography.bodySmall.fontSize,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
fun SeriesTrailerTile(
    title: String,
    backdropUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(FinStreamDimens.TileCorner)

    Box(
        modifier = modifier
            .width(FinStreamDimens.PosterWidthWide)
            .height(FinStreamDimens.PosterHeightWide)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusPropertiesBlock != null) {
                    Modifier.focusProperties(focusPropertiesBlock)
                } else {
                    Modifier
                },
            )
            .then(
                if (isFocused) {
                    Modifier.border(2.dp, FinStreamColors.TextPrimary, shape)
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(FinStreamColors.SurfaceElevated)
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
            ),
    ) {
        if (backdropUrl != null) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FinStreamColors.OverlayGradientEnd.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            FinStreamButtonIconContent(
                icon = FinStreamButtonIcon.Play,
                tint = FinStreamColors.TextPrimary,
                size = 32.dp,
            )
        }
        Text(
            text = title,
            color = FinStreamColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        )
    }
}
