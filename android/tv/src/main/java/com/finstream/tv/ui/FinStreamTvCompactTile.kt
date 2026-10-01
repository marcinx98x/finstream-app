package com.finstream.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.designsystem.components.BrowseTileBadgeLayer
import com.finstream.designsystem.components.CompactTileRibbonOverlay
import com.finstream.designsystem.components.TileBadgeScale
import com.finstream.designsystem.components.TilePosterLogoOverlay
import com.finstream.designsystem.components.TileTitleLogoSize
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.components.rememberTvFocusState
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.CompactTileRibbon
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.displayTitleForLogo
import com.finstream.shared.model.isFullyWatched
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resolveCompactTileRibbon
import com.finstream.shared.model.resolveTileFocusBadges

@Composable
fun FinStreamTvCompactTile(
    item: MediaItem,
    backdropUrl: String?,
    posterUrl: String?,
    logoUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    newEpisodeSeriesIds: Set<String> = emptySet(),
    showNewEpisodeBadge: Boolean = true,
    top10RankLabel: String? = null,
    scaleOnFocus: Boolean = true,
    posterWidth: Dp = FinStreamDimens.PosterWidth,
    posterHeight: Dp = FinStreamDimens.PosterHeight,
    showBadges: Boolean = true,
) {
    val focusState = rememberTvFocusState()
    val isFocused = focusState.isFocused
    val localFocusRequester = remember { FocusRequester() }
    val effectiveFocusRequester = focusRequester ?: localFocusRequester
    val displayTitle = item.displayTitleForLogo()
    val top10Lookup = LocalTop10RankLookup.current
    val compactRibbon = remember(item, newEpisodeSeriesIds, showNewEpisodeBadge, top10Lookup) {
        resolveCompactTileRibbon(
            item = item,
            top10 = top10Lookup,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            labels = Strings.compactTileRibbonLabels(),
            showNewContentBadges = showNewEpisodeBadge,
        )
    }
    val effectiveTop10RankLabel = top10RankLabel
        ?: (compactRibbon as? CompactTileRibbon.Top10)?.label

    if (scaleOnFocus) {
        BrowseBackdropOnFocus(
            isFocused = isFocused,
            hero = buildFocusedBrowseHero(
                item = item,
                backdropUrl = backdropUrl,
                posterUrl = posterUrl,
                logoUrl = logoUrl,
                metadataParts = emptyList(),
            ),
        )
    }

    val scale by animateFloatAsState(
        targetValue = if (isFocused && scaleOnFocus) FinStreamDimens.PosterFocusScale else 1f,
        label = "compactTileScale",
    )

    Box(
        modifier = modifier
            .width(posterWidth)
            .height(posterHeight)
            .then(
                if (scaleOnFocus) {
                    Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin.Center
                    }
                } else {
                    Modifier
                },
            )
            .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
            .then(
                if (isFocused) {
                    Modifier.border(
                        2.dp,
                        FinStreamColors.TextPrimary,
                        RoundedCornerShape(FinStreamDimens.TileCorner),
                    )
                } else {
                    Modifier
                },
            )
            .focusRequester(effectiveFocusRequester)
            .then(if (focusPropertiesBlock != null) Modifier.focusProperties(focusPropertiesBlock) else Modifier)
            .focusableClickable(
                onClick = onClick,
                interactionSource = focusState.interactionSource,
                onFocusChanged = { focused ->
                    focusState.isFocused = focused
                    onFocusChanged?.invoke(focused)
                },
            ),
    ) {
        val imageUrl = posterUrl ?: backdropUrl
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FinStreamColors.SurfaceElevated),
            )
        }

        if (logoUrl != null) {
            TilePosterLogoOverlay(
                title = displayTitle,
                logoUrl = logoUrl,
                size = TileTitleLogoSize.Compact,
                showTextFallback = false,
            )
        }

        if (showBadges) {
            if (!isFocused) {
                CompactTileRibbonOverlay(
                    ribbon = compactRibbon,
                    scale = TileBadgeScale.Tv,
                )
            }
            val focusBadges = resolveTileFocusBadges(
                item = item,
                newEpisodeSeriesIds = newEpisodeSeriesIds,
                showNewEpisodeBadge = showNewEpisodeBadge,
                top10RankLabel = effectiveTop10RankLabel,
                labelFor = Strings::tileFocusBadgeLabel,
                newContentLabels = Strings.compactTileRibbonLabels(),
            )
            BrowseTileBadgeLayer(
                badges = focusBadges,
                badgeScale = TileBadgeScale.Tv,
                showWatchAgainOnly = false,
                watchAgainLabel = S(Strings.StringKey.WATCH_AGAIN),
                showFocusBadges = isFocused,
            )
        }

        PosterPlaybackIndicator(progress = item.partialPlaybackProgress())
    }
}
