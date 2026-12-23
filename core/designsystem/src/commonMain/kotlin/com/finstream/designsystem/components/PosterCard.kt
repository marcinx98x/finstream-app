package com.finstream.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.designsystem.theme.HeroSynopsis
import com.finstream.designsystem.theme.HeroTitleMobile
import com.finstream.designsystem.theme.HeroTitleTv
import com.finstream.shared.model.CompactTileRibbon
import com.finstream.shared.model.TileFocusBadge

enum class HeroVariant {
    Mobile,
    Tv,
}

enum class HeroBannerLayout {
    Standard,
    FullBleedOverlay,
}

enum class TileTitleLogoSize {
    Compact,
    Focused,
}

enum class PosterAspect {
    Standard,
    Wide,
}

@Composable
fun PosterCard(
    title: String,
    imageUrl: String?,
    progress: Float? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onFocus: () -> Unit = {},
    aspect: PosterAspect = PosterAspect.Standard,
    showExpandedActions: Boolean = false,
    onPlayClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    playLabel: String = "Play",
    infoLabel: String = "Info",
    focusRequester: FocusRequester? = null,
    focusPropertiesBlock: (FocusProperties.() -> Unit)? = null,
    onNavigateUp: (() -> Boolean)? = null,
    posterWidthOverride: androidx.compose.ui.unit.Dp? = null,
    posterHeightOverride: androidx.compose.ui.unit.Dp? = null,
    showRecentlyAddedBadge: Boolean = false,
    recentlyAddedLabel: String = "",
    showNewEpisodeBadge: Boolean = false,
    newEpisodeLabel: String = "",
    compactRibbon: CompactTileRibbon? = null,
    badgeScale: TileBadgeScale = TileBadgeScale.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused) FinStreamDimens.PosterFocusScale else 1f,
        label = "posterScale",
    )

    LaunchedEffect(isFocused) {
        if (isFocused) onFocus()
    }

    val (width, height) = when (aspect) {
        PosterAspect.Standard -> (posterWidthOverride ?: FinStreamDimens.PosterWidth) to (posterHeightOverride ?: FinStreamDimens.PosterHeight)
        PosterAspect.Wide -> (posterWidthOverride ?: FinStreamDimens.PosterWidthWide) to (posterHeightOverride ?: FinStreamDimens.PosterHeightWide)
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
                .then(
                    if (isFocused) {
                        Modifier.border(2.dp, FinStreamColors.TextPrimary, RoundedCornerShape(FinStreamDimens.TileCorner))
                    } else {
                        Modifier
                    },
                )
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .then(if (focusPropertiesBlock != null) Modifier.focusProperties(focusPropertiesBlock) else Modifier)
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> onNavigateUp?.invoke() ?: false
                        else -> false
                    }
                }
                .focusableClickable(onClick = onClick, interactionSource = interactionSource),
        ) {
            if (imageUrl != null) {
                val platformContext = LocalPlatformContext.current
                val density = LocalDensity.current
                val decodeW = with(density) { width.roundToPx().coerceAtLeast(1) }
                val decodeH = with(density) { height.roundToPx().coerceAtLeast(1) }
                AsyncImage(
                    model = remember(imageUrl, decodeW, decodeH) {
                        ImageRequest.Builder(platformContext)
                            .data(imageUrl)
                            .size(decodeW, decodeH)
                            .build()
                    },
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(FinStreamColors.SurfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title.take(1),
                        style = MaterialTheme.typography.headlineMedium,
                        color = FinStreamColors.TextSecondary,
                    )
                }
            }

            RecentlyAddedBadgeOverlay(
                show = compactRibbon == null && showRecentlyAddedBadge,
                label = recentlyAddedLabel,
                scale = badgeScale,
            )

            RecentlyAddedBadgeOverlay(
                show = compactRibbon == null && showNewEpisodeBadge,
                label = newEpisodeLabel,
                scale = badgeScale,
            )

            CompactTileRibbonOverlay(
                ribbon = compactRibbon,
                scale = badgeScale,
            )

            PosterPlaybackIndicator(progress = progress)
        }

        if (showExpandedActions && isFocused) {
            Column(
                modifier = Modifier
                    .width(width)
                    .padding(top = 8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinStreamColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onPlayClick != null) {
                        FinStreamActionButton(
                            text = playLabel,
                            onClick = onPlayClick,
                            variant = FinStreamButtonVariant.Primary,
                            icon = FinStreamButtonIcon.Play,
                            useTvSizing = true,
                        )
                    }
                    if (onInfoClick != null) {
                        FinStreamActionButton(
                            text = infoLabel,
                            onClick = onInfoClick,
                            variant = FinStreamButtonVariant.Secondary,
                            icon = FinStreamButtonIcon.Info,
                            useTvSizing = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HeroBannerContent(
    title: String,
    overview: String?,
    logoUrl: String?,
    metadataParts: List<String>,
    onPlayClick: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: HeroVariant = HeroVariant.Mobile,
    playLabel: String = "Play",
    infoLabel: String = "More Info",
    listLabel: String? = null,
    onListClick: (() -> Unit)? = null,
    isFavorite: Boolean = false,
    playFocusRequester: FocusRequester? = null,
    playFocusProperties: (FocusProperties.() -> Unit)? = null,
    playOnFocusChanged: ((Boolean) -> Unit)? = null,
    infoFocusRequester: FocusRequester? = null,
    infoFocusProperties: (FocusProperties.() -> Unit)? = null,
    infoOnFocusChanged: ((Boolean) -> Unit)? = null,
    useNavPillButtons: Boolean = false,
    useHeroPillButtons: Boolean = false,
    layout: HeroBannerLayout = HeroBannerLayout.Standard,
    onNavigatePrevious: (() -> Boolean)? = null,
    onNavigateNext: (() -> Boolean)? = null,
    contentPaddingStartOverride: androidx.compose.ui.unit.Dp? = null,
    synopsisMaxWidthOverride: androidx.compose.ui.unit.Dp? = null,
    focusBadges: List<TileFocusBadge> = emptyList(),
    focusBadgeScale: TileBadgeScale = TileBadgeScale.Tv,
    emphasizePlayButton: Boolean = false,
) {
    val isFullBleedOverlay = layout == HeroBannerLayout.FullBleedOverlay
    val contentPaddingStart = contentPaddingStartOverride ?: when {
        isFullBleedOverlay -> FinStreamDimens.TvHeroPanelContentPadding
        variant == HeroVariant.Tv -> FinStreamDimens.NavContentPadding
        else -> FinStreamDimens.ScreenPadding
    }
    val contentPaddingBottom = if (isFullBleedOverlay) {
        FinStreamDimens.TvHeroPanelContentPadding
    } else {
        FinStreamDimens.ScreenPadding
    }
    val synopsisWidth = synopsisMaxWidthOverride ?: if (variant == HeroVariant.Tv || isFullBleedOverlay) {
        FinStreamDimens.SynopsisMaxWidthTv
    } else {
        FinStreamDimens.SynopsisMaxWidthMobile
    }
    val synopsisColor = if (isFullBleedOverlay) {
        FinStreamColors.TextPrimary
    } else {
        FinStreamColors.TextSecondary
    }

    Column(
        modifier = modifier.padding(
            start = contentPaddingStart,
            end = FinStreamDimens.ScreenPadding,
            bottom = contentPaddingBottom,
        ),
    ) {
        HeroTitleLogo(
            title = title,
            logoUrl = logoUrl,
            variant = variant,
        )

        if (metadataParts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(FinStreamDimens.HeroMetadataSpacing))
            FinStreamMetadataLine(parts = metadataParts)
        }

        if (!overview.isNullOrBlank()) {
            Text(
                text = overview,
                style = HeroSynopsis(),
                color = synopsisColor,
                maxLines = if (variant == HeroVariant.Tv || isFullBleedOverlay) 2 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 16.dp)
                    .width(synopsisWidth),
            )
        } else if (variant == HeroVariant.Tv) {
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (useHeroPillButtons && focusBadges.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HeroPillButton(
                        text = playLabel,
                        onClick = onPlayClick,
                        icon = FinStreamButtonIcon.Play,
                        focusRequester = playFocusRequester,
                        focusPropertiesBlock = playFocusProperties,
                        onNavigatePrevious = onNavigatePrevious,
                        onNavigateNext = onNavigateNext,
                        onFocusChanged = playOnFocusChanged,
                        emphasized = emphasizePlayButton,
                    )
                    if (onListClick != null && !listLabel.isNullOrBlank()) {
                        HeroPillButton(
                            text = listLabel,
                            onClick = onListClick,
                            icon = if (isFavorite) FinStreamButtonIcon.Check else FinStreamButtonIcon.Add,
                            focusRequester = infoFocusRequester,
                            focusPropertiesBlock = infoFocusProperties,
                            onNavigatePrevious = onNavigatePrevious,
                            onNavigateNext = onNavigateNext,
                            onFocusChanged = infoOnFocusChanged,
                        )
                    } else {
                        HeroPillButton(
                            text = infoLabel,
                            onClick = onInfoClick,
                            showIcon = false,
                            focusRequester = infoFocusRequester,
                            focusPropertiesBlock = infoFocusProperties,
                            onNavigatePrevious = onNavigatePrevious,
                            onNavigateNext = onNavigateNext,
                            onFocusChanged = infoOnFocusChanged,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                FinStreamFocusBadgesRow(
                    badges = focusBadges,
                    badgeScale = focusBadgeScale,
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    useHeroPillButtons -> {
                        HeroPillButton(
                            text = playLabel,
                            onClick = onPlayClick,
                            icon = FinStreamButtonIcon.Play,
                            focusRequester = playFocusRequester,
                            focusPropertiesBlock = playFocusProperties,
                            onNavigatePrevious = onNavigatePrevious,
                            onNavigateNext = onNavigateNext,
                            onFocusChanged = playOnFocusChanged,
                            emphasized = emphasizePlayButton,
                        )
                        if (onListClick != null && !listLabel.isNullOrBlank()) {
                            HeroPillButton(
                                text = listLabel,
                                onClick = onListClick,
                                icon = if (isFavorite) FinStreamButtonIcon.Check else FinStreamButtonIcon.Add,
                                focusRequester = infoFocusRequester,
                                focusPropertiesBlock = infoFocusProperties,
                                onNavigatePrevious = onNavigatePrevious,
                                onNavigateNext = onNavigateNext,
                                onFocusChanged = infoOnFocusChanged,
                            )
                        } else {
                            HeroPillButton(
                                text = infoLabel,
                                onClick = onInfoClick,
                                showIcon = false,
                                focusRequester = infoFocusRequester,
                                focusPropertiesBlock = infoFocusProperties,
                                onNavigatePrevious = onNavigatePrevious,
                                onNavigateNext = onNavigateNext,
                                onFocusChanged = infoOnFocusChanged,
                            )
                        }
                    }
                    useNavPillButtons -> {
                        NavPillButton(
                            text = playLabel,
                            onClick = onPlayClick,
                            icon = FinStreamButtonIcon.Play,
                            focusRequester = playFocusRequester,
                            focusPropertiesBlock = playFocusProperties,
                        )
                        NavPillButton(
                            text = infoLabel,
                            onClick = onInfoClick,
                            icon = FinStreamButtonIcon.Info,
                            focusRequester = infoFocusRequester,
                            focusPropertiesBlock = infoFocusProperties,
                        )
                    }
                    else -> {
                        val showListButton = onListClick != null && !listLabel.isNullOrBlank()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FinStreamActionButton(
                                text = playLabel,
                                onClick = onPlayClick,
                                modifier = Modifier.weight(1f),
                                variant = FinStreamButtonVariant.Primary,
                                icon = FinStreamButtonIcon.Play,
                                useTvSizing = false,
                                focusRequester = playFocusRequester,
                                focusPropertiesBlock = playFocusProperties,
                            )
                            if (showListButton) {
                                FinStreamActionButton(
                                    text = listLabel,
                                    onClick = onListClick,
                                    modifier = Modifier.weight(1f),
                                    variant = FinStreamButtonVariant.Secondary,
                                    icon = if (isFavorite) {
                                        FinStreamButtonIcon.Check
                                    } else {
                                        FinStreamButtonIcon.Add
                                    },
                                    useTvSizing = false,
                                )
                            } else {
                                FinStreamActionButton(
                                    text = infoLabel,
                                    onClick = onInfoClick,
                                    modifier = Modifier.weight(1f),
                                    variant = FinStreamButtonVariant.Secondary,
                                    icon = FinStreamButtonIcon.Info,
                                    useTvSizing = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeroTitleLogo(
    title: String,
    logoUrl: String?,
    modifier: Modifier = Modifier,
    variant: HeroVariant = HeroVariant.Tv,
    logoWidth: androidx.compose.ui.unit.Dp? = null,
    logoHeight: androidx.compose.ui.unit.Dp? = null,
) {
    val titleStyle = if (variant == HeroVariant.Tv) HeroTitleTv() else HeroTitleMobile()
    val resolvedLogoWidth = logoWidth ?: if (variant == HeroVariant.Tv) {
        FinStreamDimens.HeroLogoWidthTv
    } else {
        240.dp
    }
    val resolvedLogoHeight = logoHeight ?: if (variant == HeroVariant.Tv) {
        FinStreamDimens.HeroLogoHeightTv
    } else {
        80.dp
    }
    var logoFailed by remember(logoUrl) { mutableStateOf(false) }

    if (logoUrl != null && !logoFailed) {
        AsyncImage(
            model = logoUrl,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            onError = { logoFailed = true },
            modifier = modifier
                .width(resolvedLogoWidth)
                .height(resolvedLogoHeight)
                .padding(bottom = 12.dp),
        )
    } else {
        HeroTitleText(
            title = title,
            style = titleStyle,
            modifier = modifier,
        )
    }
}

@Composable
private fun HeroTitleText(
    title: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = style,
        color = FinStreamColors.TextPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun TileTitleLogo(
    title: String,
    logoUrl: String?,
    modifier: Modifier = Modifier,
    size: TileTitleLogoSize = TileTitleLogoSize.Focused,
    showTextFallback: Boolean = true,
    useLargeText: Boolean = false,
) {
    val logoWidth = when (size) {
        TileTitleLogoSize.Compact -> if (useLargeText) {
            FinStreamDimens.TabletTileLogoWidthCompact
        } else {
            FinStreamDimens.TileLogoWidthCompact
        }
        TileTitleLogoSize.Focused -> if (useLargeText) {
            FinStreamDimens.TabletTileLogoWidthFocused
        } else {
            FinStreamDimens.TileLogoWidthFocused
        }
    }
    val logoHeight = when (size) {
        TileTitleLogoSize.Compact -> if (useLargeText) {
            FinStreamDimens.TabletTileLogoHeightCompact
        } else {
            FinStreamDimens.TileLogoHeightCompact
        }
        TileTitleLogoSize.Focused -> if (useLargeText) {
            FinStreamDimens.TabletTileLogoHeightFocused
        } else {
            FinStreamDimens.TileLogoHeightFocused
        }
    }
    var logoFailed by remember(logoUrl) { mutableStateOf(false) }

    if (logoUrl != null && !logoFailed) {
        AsyncImage(
            model = logoUrl,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            onError = { logoFailed = true },
            modifier = modifier
                .width(logoWidth)
                .height(logoHeight),
        )
    } else if (showTextFallback) {
        Text(
            text = title,
            color = FinStreamColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = when (size) {
                TileTitleLogoSize.Compact -> if (useLargeText) 18.sp else 14.sp
                TileTitleLogoSize.Focused -> if (useLargeText) 22.sp else 18.sp
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
    }
}

@Composable
fun TilePosterLogoOverlay(
    title: String,
    logoUrl: String?,
    modifier: Modifier = Modifier,
    size: TileTitleLogoSize = TileTitleLogoSize.Focused,
    showTextFallback: Boolean = true,
    showGradient: Boolean = true,
    logoAlignment: Alignment = Alignment.BottomStart,
    useLargeText: Boolean = false,
) {
    if (size == TileTitleLogoSize.Compact) return

    val hasLogo = logoUrl != null
    if (!hasLogo && !showTextFallback) return

    Box(modifier = modifier.fillMaxSize()) {
        if (showGradient && (hasLogo || showTextFallback)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            when (logoAlignment) {
                                Alignment.TopStart -> listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent,
                                )
                                else -> listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.85f),
                                )
                            },
                        ),
                    ),
            )
        }
        TileTitleLogo(
            title = title,
            logoUrl = logoUrl,
            size = size,
            showTextFallback = showTextFallback,
            useLargeText = useLargeText,
            modifier = Modifier
                .align(logoAlignment)
                .padding(
                    if (useLargeText) {
                        FinStreamDimens.TabletTileLogoPadding
                    } else {
                        FinStreamDimens.TileLogoPadding
                    },
                ),
        )
    }
}

@Composable
fun HeroBanner(
    title: String,
    overview: String?,
    backdropUrl: String?,
    logoUrl: String?,
    modifier: Modifier = Modifier,
    variant: HeroVariant = HeroVariant.Mobile,
    metadataParts: List<String> = emptyList(),
    onPlayClick: () -> Unit = {},
    onInfoClick: () -> Unit = {},
    playLabel: String = "Play",
    infoLabel: String = "More Info",
    listLabel: String? = null,
    onListClick: (() -> Unit)? = null,
    isFavorite: Boolean = false,
    playFocusRequester: FocusRequester? = null,
    playFocusProperties: (FocusProperties.() -> Unit)? = null,
    heroHeightOverride: androidx.compose.ui.unit.Dp? = null,
    contentPaddingStartOverride: androidx.compose.ui.unit.Dp? = null,
    synopsisMaxWidthOverride: androidx.compose.ui.unit.Dp? = null,
    cornerRadiusOverride: androidx.compose.ui.unit.Dp? = null,
    useHeroPillButtons: Boolean = false,
    emphasizePlayButton: Boolean = false,
    layout: HeroBannerLayout = HeroBannerLayout.Standard,
    focusBadges: List<TileFocusBadge> = emptyList(),
    focusBadgeScale: TileBadgeScale = TileBadgeScale.Tv,
) {
    val sizeModifier = when {
        heroHeightOverride != null -> Modifier.height(heroHeightOverride)
        variant == HeroVariant.Mobile -> Modifier.aspectRatio(2f / 3f)
        else -> Modifier.height(FinStreamDimens.HeroHeightTv)
    }
    val cornerRadius = cornerRadiusOverride ?: if (variant == HeroVariant.Mobile) {
        FinStreamDimens.HeroBannerCornerMobile
    } else {
        null
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(sizeModifier)
            .then(
                if (cornerRadius != null) {
                    Modifier.clip(RoundedCornerShape(cornerRadius))
                } else {
                    Modifier
                },
            ),
    ) {
        if (backdropUrl != null) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                alignment = if (variant == HeroVariant.Tv) Alignment.TopCenter else Alignment.Center,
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
                        colors = listOf(
                            FinStreamColors.HeroVignetteStart,
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            FinStreamColors.OverlayGradientEnd.copy(alpha = 0.35f),
                            FinStreamColors.OverlayGradientEnd,
                        ),
                    ),
                ),
        )

        if (variant == HeroVariant.Mobile) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onInfoClick),
            )
        }

        HeroBannerContent(
            title = title,
            overview = overview,
            logoUrl = logoUrl,
            metadataParts = metadataParts,
            onPlayClick = onPlayClick,
            onInfoClick = onInfoClick,
            modifier = Modifier.align(Alignment.BottomStart),
            variant = variant,
            playLabel = playLabel,
            infoLabel = infoLabel,
            listLabel = listLabel,
            onListClick = onListClick,
            isFavorite = isFavorite,
            playFocusRequester = playFocusRequester,
            playFocusProperties = playFocusProperties,
            contentPaddingStartOverride = contentPaddingStartOverride,
            synopsisMaxWidthOverride = synopsisMaxWidthOverride,
            useHeroPillButtons = useHeroPillButtons,
            emphasizePlayButton = emphasizePlayButton,
            layout = layout,
            focusBadges = focusBadges,
            focusBadgeScale = focusBadgeScale,
        )
    }
}
