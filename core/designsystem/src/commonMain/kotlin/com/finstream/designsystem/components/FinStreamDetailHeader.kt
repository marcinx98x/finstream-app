package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.HeroSynopsis
import com.finstream.designsystem.theme.HeroTitleMobile
import com.finstream.designsystem.theme.HeroTitleTv
import com.finstream.shared.model.UserRatingState

@Composable
fun FinStreamDetailHeader(
    title: String,
    subtitle: String? = null,
    overview: String?,
    castLine: String? = null,
    backdropUrl: String?,
    logoUrl: String?,
    metadataParts: List<String>,
    playLabel: String,
    playFromStartLabel: String,
    favoriteLabel: String,
    trailerLabel: String? = null,
    seriesLabel: String? = null,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onFavorite: () -> Unit,
    onTrailer: (() -> Unit)? = null,
    onSeriesClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    useTvSizing: Boolean = false,
    contentPaddingStart: androidx.compose.ui.unit.Dp = FinStreamDimens.NavContentPadding,
    playFocusRequester: FocusRequester? = null,
    trailerFocusRequester: FocusRequester? = null,
    favoriteFocusRequester: FocusRequester? = null,
    contentBelowFocusRequester: FocusRequester? = null,
    backdropHeight: androidx.compose.ui.unit.Dp = FinStreamDimens.DetailBackdropHeightTv,
    onHeroActionFocused: (() -> Unit)? = null,
    onHeroMoveDown: (() -> Boolean)? = null,
    usePillActionButtons: Boolean = false,
    showPlayFromStart: Boolean = true,
    isFavorite: Boolean = false,
    rateLabel: String? = null,
    onUserRatingSelected: ((UserRatingState) -> Unit)? = null,
    isLiked: Boolean = false,
    isPlayed: Boolean = false,
    watchedLabel: String? = null,
    onTogglePlayed: (() -> Unit)? = null,
    downloadLabel: String? = null,
    onDownload: (() -> Unit)? = null,
    downloadSeasonLabel: String? = null,
    onDownloadSeason: (() -> Unit)? = null,
    heroMedia: (@Composable BoxScope.() -> Unit)? = null,
) {
    if (useTvSizing) {
        FinStreamDetailHeaderTv(
            title = title,
            subtitle = subtitle,
            overview = overview,
            castLine = castLine,
            backdropUrl = backdropUrl,
            logoUrl = logoUrl,
            metadataParts = metadataParts,
            playLabel = playLabel,
            playFromStartLabel = playFromStartLabel,
            favoriteLabel = favoriteLabel,
            trailerLabel = trailerLabel,
            seriesLabel = seriesLabel,
            onPlay = onPlay,
            onPlayFromStart = onPlayFromStart,
            onFavorite = onFavorite,
            onTrailer = onTrailer,
            onSeriesClick = onSeriesClick,
            modifier = modifier,
            contentPaddingStart = contentPaddingStart,
            playFocusRequester = playFocusRequester,
            trailerFocusRequester = trailerFocusRequester,
            favoriteFocusRequester = favoriteFocusRequester,
            contentBelowFocusRequester = contentBelowFocusRequester,
            backdropHeight = backdropHeight,
            onHeroActionFocused = onHeroActionFocused,
            onHeroMoveDown = onHeroMoveDown,
        )
    } else {
        FinStreamDetailHeaderMobile(
            title = title,
            subtitle = subtitle,
            overview = overview,
            castLine = castLine,
            backdropUrl = backdropUrl,
            logoUrl = logoUrl,
            metadataParts = metadataParts,
            playLabel = playLabel,
            playFromStartLabel = playFromStartLabel,
            favoriteLabel = favoriteLabel,
            trailerLabel = trailerLabel,
            seriesLabel = seriesLabel,
            onPlay = onPlay,
            onPlayFromStart = onPlayFromStart,
            onFavorite = onFavorite,
            onTrailer = onTrailer,
            onSeriesClick = onSeriesClick,
            modifier = modifier,
            contentPaddingStart = contentPaddingStart,
            playFocusRequester = playFocusRequester,
            usePillActionButtons = usePillActionButtons,
            showPlayFromStart = showPlayFromStart,
            isFavorite = isFavorite,
            rateLabel = rateLabel,
            onUserRatingSelected = onUserRatingSelected,
            isLiked = isLiked,
            isPlayed = isPlayed,
            watchedLabel = watchedLabel,
            onTogglePlayed = onTogglePlayed,
            downloadLabel = downloadLabel,
            onDownload = onDownload,
            downloadSeasonLabel = downloadSeasonLabel,
            onDownloadSeason = onDownloadSeason,
            heroMedia = heroMedia,
        )
    }
}

/**
 * streaming-style detail hero for TV: title/metadata/synopsis/buttons overlaid on the
 * backdrop image at the bottom-left, with left + bottom gradients for readability.
 */
@Composable
private fun FinStreamDetailHeaderTv(
    title: String,
    subtitle: String?,
    overview: String?,
    castLine: String?,
    backdropUrl: String?,
    logoUrl: String?,
    metadataParts: List<String>,
    playLabel: String,
    playFromStartLabel: String,
    favoriteLabel: String,
    trailerLabel: String?,
    seriesLabel: String?,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onFavorite: () -> Unit,
    onTrailer: (() -> Unit)?,
    onSeriesClick: (() -> Unit)?,
    modifier: Modifier,
    contentPaddingStart: androidx.compose.ui.unit.Dp,
    playFocusRequester: FocusRequester?,
    trailerFocusRequester: FocusRequester?,
    favoriteFocusRequester: FocusRequester?,
    contentBelowFocusRequester: FocusRequester?,
    backdropHeight: androidx.compose.ui.unit.Dp,
    onHeroActionFocused: (() -> Unit)? = null,
    onHeroMoveDown: (() -> Boolean)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(backdropHeight),
    ) {
        if (backdropUrl != null) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FinStreamColors.SurfaceElevated),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to FinStreamColors.HeroVignetteStart,
                            0.5f to Color.Transparent,
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            0.85f to FinStreamColors.OverlayGradientEnd.copy(alpha = 0.85f),
                            1f to FinStreamColors.Background,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = contentPaddingStart, end = contentPaddingStart)
                .padding(bottom = FinStreamDimens.DetailContentBottomPaddingTv),
        ) {
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    modifier = Modifier
                        .width(360.dp)
                        .height(120.dp)
                        .padding(bottom = 16.dp),
                )
            } else {
                Text(
                    text = title,
                    style = HeroTitleTv(),
                    color = FinStreamColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = FinStreamColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            Spacer(modifier = Modifier.height(FinStreamDimens.HeroMetadataSpacing))

            FinStreamMetadataLine(parts = metadataParts)

            if (!overview.isNullOrBlank()) {
                Text(
                    text = overview,
                    style = HeroSynopsis(),
                    color = FinStreamColors.TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .width(FinStreamDimens.SynopsisMaxWidthTv),
                )
            }

            if (!castLine.isNullOrBlank()) {
                Text(
                    text = castLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = FinStreamColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            DetailActionsRow(
                playLabel = playLabel,
                playFromStartLabel = playFromStartLabel,
                favoriteLabel = favoriteLabel,
                trailerLabel = trailerLabel,
                seriesLabel = seriesLabel,
                onPlay = onPlay,
                onPlayFromStart = onPlayFromStart,
                onFavorite = onFavorite,
                onTrailer = onTrailer,
                onSeriesClick = onSeriesClick,
                useTvSizing = true,
                playFocusRequester = playFocusRequester,
                trailerFocusRequester = trailerFocusRequester,
                favoriteFocusRequester = favoriteFocusRequester,
                contentBelowFocusRequester = contentBelowFocusRequester,
                onHeroActionFocused = onHeroActionFocused,
                onHeroMoveDown = onHeroMoveDown,
                modifier = Modifier.padding(top = 22.dp),
            )
        }
    }
}

@Composable
private fun FinStreamDetailHeaderMobile(
    title: String,
    subtitle: String?,
    overview: String?,
    castLine: String?,
    backdropUrl: String?,
    logoUrl: String?,
    metadataParts: List<String>,
    playLabel: String,
    playFromStartLabel: String,
    favoriteLabel: String,
    trailerLabel: String?,
    seriesLabel: String?,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onFavorite: () -> Unit,
    onTrailer: (() -> Unit)?,
    onSeriesClick: (() -> Unit)?,
    modifier: Modifier,
    contentPaddingStart: androidx.compose.ui.unit.Dp,
    playFocusRequester: FocusRequester?,
    usePillActionButtons: Boolean = false,
    showPlayFromStart: Boolean = true,
    isFavorite: Boolean = false,
    rateLabel: String? = null,
    onUserRatingSelected: ((UserRatingState) -> Unit)? = null,
    isLiked: Boolean = false,
    isPlayed: Boolean = false,
    watchedLabel: String? = null,
    onTogglePlayed: (() -> Unit)? = null,
    downloadLabel: String? = null,
    onDownload: (() -> Unit)? = null,
    downloadSeasonLabel: String? = null,
    onDownloadSeason: (() -> Unit)? = null,
    heroMedia: (@Composable BoxScope.() -> Unit)? = null,
) {
    val mobileLogoHeight = 90.dp
    val mobileLogoOverlap = mobileLogoHeight * 0.2f
    val mobileLogoBelowHero = mobileLogoHeight - mobileLogoOverlap

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            ) {
                if (heroMedia != null) {
                    heroMedia()
                } else {
                    if (backdropUrl != null) {
                        AsyncImage(
                            model = backdropUrl,
                            contentDescription = title,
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        FinStreamColors.OverlayGradientEnd.copy(alpha = 0.5f),
                                        FinStreamColors.Background,
                                    ),
                                ),
                            ),
                    )
                }
            }
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = contentPaddingStart)
                        .offset(y = mobileLogoBelowHero)
                        .width(280.dp)
                        .height(mobileLogoHeight),
                )
            }
        }
        if (logoUrl != null) {
            Spacer(modifier = Modifier.height(mobileLogoBelowHero))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = contentPaddingStart)
                .padding(bottom = FinStreamDimens.RowSpacing),
        ) {
            if (logoUrl == null) {
                Text(
                    text = title,
                    style = HeroTitleMobile(),
                    color = FinStreamColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = FinStreamColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            Spacer(modifier = Modifier.height(FinStreamDimens.HeroMetadataSpacing))

            FinStreamMetadataLine(parts = metadataParts)

            if (!overview.isNullOrBlank()) {
                Text(
                    text = overview,
                    style = HeroSynopsis(),
                    color = FinStreamColors.TextSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(),
                )
            }

            if (!castLine.isNullOrBlank()) {
                Text(
                    text = castLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = FinStreamColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            if (usePillActionButtons) {
                DetailActionsRow(
                    playLabel = playLabel,
                    playFromStartLabel = playFromStartLabel,
                    favoriteLabel = favoriteLabel,
                    trailerLabel = trailerLabel,
                    seriesLabel = seriesLabel,
                    onPlay = onPlay,
                    onPlayFromStart = onPlayFromStart,
                    onFavorite = onFavorite,
                    onTrailer = onTrailer,
                    onSeriesClick = onSeriesClick,
                    useTvSizing = true,
                    playFocusRequester = playFocusRequester,
                    modifier = Modifier.padding(top = 20.dp),
                )
            } else {
                MobileDetailActionsStack(
                    playLabel = playLabel,
                    downloadLabel = downloadLabel ?: playFromStartLabel,
                    favoriteLabel = favoriteLabel,
                    rateLabel = rateLabel,
                    watchedLabel = watchedLabel,
                    isFavorite = isFavorite,
                    isLiked = isLiked,
                    isPlayed = isPlayed,
                    onPlay = onPlay,
                    onDownload = onDownload ?: onPlayFromStart,
                    onFavorite = onFavorite,
                    onUserRatingSelected = onUserRatingSelected,
                    onTogglePlayed = onTogglePlayed,
                    downloadSeasonLabel = downloadSeasonLabel,
                    onDownloadSeason = onDownloadSeason,
                    playFocusRequester = playFocusRequester,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun MobileDetailActionsStack(
    playLabel: String,
    downloadLabel: String,
    favoriteLabel: String,
    rateLabel: String?,
    watchedLabel: String?,
    isFavorite: Boolean,
    isLiked: Boolean,
    isPlayed: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onFavorite: () -> Unit,
    onUserRatingSelected: ((UserRatingState) -> Unit)?,
    onTogglePlayed: (() -> Unit)?,
    downloadSeasonLabel: String?,
    onDownloadSeason: (() -> Unit)?,
    playFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FinStreamActionButton(
            text = playLabel,
            onClick = onPlay,
            modifier = Modifier.fillMaxWidth(),
            variant = FinStreamButtonVariant.Primary,
            icon = FinStreamButtonIcon.Play,
            useTvSizing = false,
            focusRequester = playFocusRequester,
        )
        FinStreamActionButton(
            text = downloadLabel,
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            variant = FinStreamButtonVariant.Secondary,
            icon = FinStreamButtonIcon.Download,
            useTvSizing = false,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FinStreamActionButton(
                    text = null,
                    onClick = onFavorite,
                    variant = FinStreamButtonVariant.IconCircle,
                    icon = if (isFavorite) FinStreamButtonIcon.Check else FinStreamButtonIcon.Add,
                    useTvSizing = false,
                    selected = isFavorite,
                )
                Text(
                    text = favoriteLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = FinStreamColors.TextSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (onUserRatingSelected != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FinStreamActionButton(
                        text = null,
                        onClick = { onUserRatingSelected(UserRatingState.Like) },
                        variant = FinStreamButtonVariant.IconCircle,
                        icon = FinStreamButtonIcon.ThumbUp,
                        useTvSizing = false,
                        selected = isLiked,
                    )
                    if (!rateLabel.isNullOrBlank()) {
                        Text(
                            text = rateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = FinStreamColors.TextSecondary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            if (onTogglePlayed != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FinStreamActionButton(
                        text = null,
                        onClick = onTogglePlayed,
                        variant = FinStreamButtonVariant.IconCircle,
                        icon = if (isPlayed) FinStreamButtonIcon.EyeOff else FinStreamButtonIcon.Eye,
                        useTvSizing = false,
                        selected = isPlayed,
                    )
                    if (!watchedLabel.isNullOrBlank()) {
                        Text(
                            text = watchedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = FinStreamColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            if (onDownloadSeason != null && !downloadSeasonLabel.isNullOrBlank()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FinStreamActionButton(
                        text = null,
                        onClick = onDownloadSeason,
                        variant = FinStreamButtonVariant.IconCircle,
                        icon = FinStreamButtonIcon.Download,
                        useTvSizing = false,
                    )
                    Text(
                        text = downloadSeasonLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = FinStreamColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailActionsRow(
    playLabel: String,
    playFromStartLabel: String,
    favoriteLabel: String,
    trailerLabel: String?,
    seriesLabel: String? = null,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onFavorite: () -> Unit,
    onTrailer: (() -> Unit)?,
    onSeriesClick: (() -> Unit)? = null,
    useTvSizing: Boolean,
    playFocusRequester: FocusRequester?,
    trailerFocusRequester: FocusRequester? = null,
    favoriteFocusRequester: FocusRequester? = null,
    contentBelowFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
    onHeroActionFocused: (() -> Unit)? = null,
    onHeroMoveDown: (() -> Boolean)? = null,
) {
    val onHeroFocused = onHeroActionFocused?.let { callback ->
        { focused: Boolean -> if (focused) callback() }
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (useTvSizing) {
            val playFromStartFocusRequester = remember { FocusRequester() }
            val trailerFocus = trailerFocusRequester ?: remember { FocusRequester() }
            val seriesFocus = remember { FocusRequester() }
            val favoriteFocus = favoriteFocusRequester ?: remember { FocusRequester() }
            val showTrailer = trailerLabel != null && onTrailer != null
            val showSeries = seriesLabel != null && onSeriesClick != null

            HeroPillButton(
                text = playLabel,
                onClick = onPlay,
                icon = FinStreamButtonIcon.Play,
                focusRequester = playFocusRequester,
                focusPropertiesBlock = {
                    right = playFromStartFocusRequester
                    contentBelowFocusRequester?.let { down = it }
                },
                onNavigateDown = onHeroMoveDown,
                onFocusChanged = onHeroFocused,
            )
            Spacer(modifier = Modifier.width(8.dp))
            HeroPillButton(
                text = playFromStartLabel,
                onClick = onPlayFromStart,
                icon = FinStreamButtonIcon.Restart,
                focusRequester = playFromStartFocusRequester,
                focusPropertiesBlock = {
                    playFocusRequester?.let { left = it }
                    right = when {
                        showTrailer -> trailerFocus
                        showSeries -> seriesFocus
                        else -> favoriteFocus
                    }
                    contentBelowFocusRequester?.let { down = it }
                },
                onNavigateDown = onHeroMoveDown,
                onFocusChanged = onHeroFocused,
            )
            if (showTrailer) {
                Spacer(modifier = Modifier.width(8.dp))
                HeroPillButton(
                    text = trailerLabel,
                    onClick = onTrailer,
                    icon = FinStreamButtonIcon.Trailer,
                    focusRequester = trailerFocus,
                    focusPropertiesBlock = {
                        left = playFromStartFocusRequester
                        right = if (showSeries) seriesFocus else favoriteFocus
                        contentBelowFocusRequester?.let { down = it }
                    },
                    onNavigateDown = onHeroMoveDown,
                    onFocusChanged = onHeroFocused,
                )
            }
            if (showSeries) {
                Spacer(modifier = Modifier.width(8.dp))
                HeroPillButton(
                    text = seriesLabel,
                    onClick = onSeriesClick,
                    focusRequester = seriesFocus,
                    focusPropertiesBlock = {
                        left = if (showTrailer) trailerFocus else playFromStartFocusRequester
                        right = favoriteFocus
                        contentBelowFocusRequester?.let { down = it }
                    },
                    onNavigateDown = onHeroMoveDown,
                    onFocusChanged = onHeroFocused,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            HeroPillButton(
                text = favoriteLabel,
                onClick = onFavorite,
                icon = FinStreamButtonIcon.Add,
                focusRequester = favoriteFocus,
                focusPropertiesBlock = {
                    left = when {
                        showSeries -> seriesFocus
                        showTrailer -> trailerFocus
                        else -> playFromStartFocusRequester
                    }
                    contentBelowFocusRequester?.let { down = it }
                },
                onNavigateDown = onHeroMoveDown,
                onFocusChanged = onHeroFocused,
            )
        } else {
            FinStreamActionButton(
                text = playLabel,
                onClick = onPlay,
                variant = FinStreamButtonVariant.Primary,
                icon = FinStreamButtonIcon.Play,
                useTvSizing = false,
                focusRequester = playFocusRequester,
            )
            Spacer(modifier = Modifier.width(12.dp))
            FinStreamActionButton(
                text = playFromStartLabel,
                onClick = onPlayFromStart,
                variant = FinStreamButtonVariant.Secondary,
                icon = FinStreamButtonIcon.Restart,
                useTvSizing = false,
            )
            if (trailerLabel != null && onTrailer != null) {
                Spacer(modifier = Modifier.width(12.dp))
                FinStreamActionButton(
                    text = trailerLabel,
                    onClick = onTrailer,
                    variant = FinStreamButtonVariant.Secondary,
                    icon = FinStreamButtonIcon.Trailer,
                    useTvSizing = false,
                )
            }
            if (seriesLabel != null && onSeriesClick != null) {
                Spacer(modifier = Modifier.width(12.dp))
                FinStreamActionButton(
                    text = seriesLabel,
                    onClick = onSeriesClick,
                    variant = FinStreamButtonVariant.Secondary,
                    useTvSizing = false,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            FinStreamActionButton(
                text = null,
                onClick = onFavorite,
                variant = FinStreamButtonVariant.IconCircle,
                icon = FinStreamButtonIcon.Add,
                useTvSizing = false,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = favoriteLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = FinStreamColors.TextSecondary,
            )
        }
    }
}
