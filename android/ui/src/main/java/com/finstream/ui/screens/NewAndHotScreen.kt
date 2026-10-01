package com.finstream.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.android.core.viewmodel.BrowseViewModel
import androidx.compose.runtime.remember
import com.finstream.designsystem.components.FinStreamActionButton
import com.finstream.designsystem.components.FinStreamButtonIcon
import com.finstream.designsystem.components.FinStreamButtonVariant
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.ContentRow
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.resolveDetailNavigationTarget
import com.finstream.shared.presentation.BrowseSection
import com.finstream.ui.components.lazyBottomContentPadding
import org.koin.androidx.compose.koinViewModel

private enum class NewAndHotFilter { Movies, Episodes }

private val NewAndHotCardShape = RoundedCornerShape(8.dp)
private const val TabletMinSmallestWidthDp = 600

@Composable
fun NewAndHotScreen(
    onItemClick: (DetailNavigationTarget) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    contentReloadKey: Int = 0,
    viewModel: BrowseViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) { viewModel.load(BrowseSection.NewAndHot) }
    LaunchedEffect(contentReloadKey) { viewModel.onReloadKey(contentReloadKey) }

    var filter by rememberSaveable { mutableStateOf(NewAndHotFilter.Movies) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinStreamDimens.ScreenPadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = filter == NewAndHotFilter.Movies,
                onClick = { filter = NewAndHotFilter.Movies },
                label = { Text(S(Strings.StringKey.NEW_MOVIES)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = FinStreamColors.TextPrimary,
                    selectedLabelColor = FinStreamColors.Background,
                    containerColor = FinStreamColors.SurfaceElevated,
                    labelColor = FinStreamColors.TextPrimary,
                ),
            )
            FilterChip(
                selected = filter == NewAndHotFilter.Episodes,
                onClick = { filter = NewAndHotFilter.Episodes },
                label = { Text(S(Strings.StringKey.NEW_AND_HOT_EPISODES)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = FinStreamColors.TextPrimary,
                    selectedLabelColor = FinStreamColors.Background,
                    containerColor = FinStreamColors.SurfaceElevated,
                    labelColor = FinStreamColors.TextPrimary,
                ),
            )
        }

        val data = state.data
        if (state.isLoading && data == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FinStreamColors.Accent)
            }
            return
        }

        val rowId = when (filter) {
            NewAndHotFilter.Movies -> "new_and_hot_added"
            NewAndHotFilter.Episodes -> "new_and_hot_episodes"
        }
        val items = data?.rows?.find { it.id == rowId }?.items.orEmpty()

        val addedListState = rememberLazyListState()
        val episodesListState = rememberLazyListState()
        val listState = when (filter) {
            NewAndHotFilter.Movies -> addedListState
            NewAndHotFilter.Episodes -> episodesListState
        }

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = S(Strings.StringKey.NO_RESULTS),
                    color = FinStreamColors.TextSecondary,
                )
            }
            return
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = lazyBottomContentPadding(extra = 0.dp),
        ) {
            items(items, key = { it.id }) { item ->
                NewAndHotCard(
                    item = item,
                    backdropUrl = viewModel.backdropUrl(item),
                    logoUrl = viewModel.logoUrl(item),
                    viewModel = viewModel,
                    onItemClick = { onItemClick(item.resolveDetailNavigationTarget()) },
                    onPlayClick = { onPlayClick(item.id, 0L) },
                )
            }
        }
    }
}

@Composable
private fun NewAndHotCard(
    item: MediaItem,
    backdropUrl: String?,
    logoUrl: String?,
    viewModel: BrowseViewModel,
    onItemClick: () -> Unit,
    onPlayClick: () -> Unit,
) {
    var isFavorite by remember(item.id) { mutableStateOf(item.isFavorite) }
    LaunchedEffect(item.id, item.isFavorite) {
        isFavorite = item.isFavorite
    }

    val onToggleFavorite = {
        viewModel.toggleFavorite(item.copy(isFavorite = isFavorite))
        isFavorite = !isFavorite
    }

    val configuration = LocalConfiguration.current
    val sideBySide = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuration.smallestScreenWidthDp >= TabletMinSmallestWidthDp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinStreamDimens.ScreenPadding, vertical = 8.dp),
    ) {
        val cardModifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = FinStreamColors.TextPrimary.copy(alpha = 0.25f),
                shape = NewAndHotCardShape,
            )
            .padding(12.dp)
        if (sideBySide) {
            Row(
                modifier = cardModifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                NewAndHotBackdrop(
                    item = item,
                    backdropUrl = backdropUrl,
                    onItemClick = onItemClick,
                    modifier = Modifier.weight(0.55f),
                )
                NewAndHotDetails(
                    item = item,
                    logoUrl = logoUrl,
                    isFavorite = isFavorite,
                    overviewMaxLines = 5,
                    onItemClick = onItemClick,
                    onPlayClick = onPlayClick,
                    onToggleFavorite = onToggleFavorite,
                    modifier = Modifier.weight(0.45f).fillMaxHeight(),
                    buttonsModifier = Modifier.widthIn(max = 420.dp),
                    pinButtonsToBottom = true,
                )
            }
        } else {
            Column(modifier = cardModifier) {
                NewAndHotBackdrop(
                    item = item,
                    backdropUrl = backdropUrl,
                    onItemClick = onItemClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                NewAndHotDetails(
                    item = item,
                    logoUrl = logoUrl,
                    isFavorite = isFavorite,
                    overviewMaxLines = 3,
                    onItemClick = onItemClick,
                    onPlayClick = onPlayClick,
                    onToggleFavorite = onToggleFavorite,
                )
            }
        }
    }
}

@Composable
private fun NewAndHotBackdrop(
    item: MediaItem,
    backdropUrl: String?,
    onItemClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(NewAndHotCardShape)
            .clickable(onClick = onItemClick),
    ) {
        AsyncImage(
            model = backdropUrl,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)),
                        startY = 200f,
                    ),
                ),
        )
    }
}

@Composable
private fun NewAndHotDetails(
    item: MediaItem,
    logoUrl: String?,
    isFavorite: Boolean,
    overviewMaxLines: Int,
    onItemClick: () -> Unit,
    onPlayClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    buttonsModifier: Modifier = Modifier,
    pinButtonsToBottom: Boolean = false,
) {
    Column(modifier = modifier) {
        Column(modifier = Modifier.clickable(onClick = onItemClick)) {
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(32.dp)
                        .padding(bottom = 4.dp),
                )
            } else {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = FinStreamColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            item.dateCreated?.take(10)?.let { date ->
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodySmall,
                    color = FinStreamColors.TextSecondary,
                )
            }
            val overview = item.overview
            if (!overview.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = FinStreamColors.TextSecondary,
                    maxLines = overviewMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = if (pinButtonsToBottom) Modifier.weight(1f) else Modifier.height(12.dp))
        Row(
            modifier = buttonsModifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FinStreamActionButton(
                text = S(Strings.StringKey.PLAY),
                onClick = onPlayClick,
                modifier = Modifier.weight(1f),
                variant = FinStreamButtonVariant.Primary,
                icon = FinStreamButtonIcon.Play,
                useTvSizing = false,
                focusable = false,
            )
            FinStreamActionButton(
                text = S(Strings.StringKey.MY_LIST),
                onClick = onToggleFavorite,
                modifier = Modifier.weight(1f),
                variant = FinStreamButtonVariant.Secondary,
                icon = if (isFavorite) FinStreamButtonIcon.Check else FinStreamButtonIcon.Add,
                useTvSizing = false,
                focusable = false,
            )
        }
    }
}
