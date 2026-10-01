package com.finstream.tv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.finstream.android.core.viewmodel.BrowseViewModel
import com.finstream.designsystem.components.HeroBannerContent
import com.finstream.designsystem.components.HeroBannerLayout
import com.finstream.designsystem.components.HeroVariant
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.designsystem.components.TileBadgeScale
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resolveTileFocusBadges
import com.finstream.ui.components.JellyfinTrailerPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val HERO_TRAILER_RESOLVE_MAX_WAIT_MS = 20_000L
private const val HERO_NO_TRAILER_DWELL_MS = 7_000L

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FinStreamTvBrowseHeroRow(
    carouselItems: List<MediaItem>,
    viewModel: BrowseViewModel,
    newEpisodeSeriesIds: Set<String> = emptySet(),
    onPlay: (MediaItem) -> Unit,
    onInfo: (MediaItem) -> Unit,
    onTileClick: (MediaItem) -> Unit,
    panelFocusRequester: FocusRequester,
    heroPlayFocusRequester: FocusRequester,
    heroInfoFocusRequester: FocusRequester,
    firstRowFocusRequester: FocusRequester,
    onContentFocused: () -> Unit = {},
    onHeroZoneFocused: (Boolean) -> Unit = {},
    onHeroInternalFocusChanged: (Boolean) -> Unit = {},
    onHeroNavigateDown: () -> Boolean = { true },
    onHeroNavigateUpToNav: () -> Boolean = { true },
    initialSelectedItemId: String? = null,
    modifier: Modifier = Modifier,
) {
    if (carouselItems.isEmpty()) return

    val heroZoneHeight = FinStreamDimens.TvBrowseHeroZoneHeight

    val itemIds = remember(carouselItems) { carouselItems.map { it.id } }
    var selectedIndex by remember(itemIds) {
        val initial = initialSelectedItemId
            ?.let { id -> itemIds.indexOf(id) }
            ?.takeIf { it >= 0 }
            ?: 0
        mutableIntStateOf(initial)
    }
    val currentItem = carouselItems[selectedIndex]
    val hero = viewModel.toFocusedBrowseHero(currentItem)
    val heroFocusBadges = resolveTileFocusBadges(
        item = currentItem,
        newEpisodeSeriesIds = newEpisodeSeriesIds,
        showNewEpisodeBadge = true,
        top10RankLabel = null,
        labelFor = Strings::tileFocusBadgeLabel,
        newContentLabels = Strings.compactTileRibbonLabels(),
    )
    val previewController = LocalTrailerPreviewController.current
    val heroTrailerKeyOverlayRequester = remember { FocusRequester() }
    val panelShape = RoundedCornerShape(FinStreamDimens.TvHeroPanelCorner)

    val panelInteractionSource = remember { MutableInteractionSource() }
    val isPanelFocused by panelInteractionSource.collectIsFocusedAsState()
    var isPlayFocused by remember { mutableStateOf(false) }
    var isInfoFocused by remember { mutableStateOf(false) }
    // Crossfade remounts Play/Info on carousel change; reclaim CTA focus so L/R cannot
    // leak to top nav when the focused pill is disposed.
    var pendingHeroCtaFocus by remember { mutableStateOf<HeroCtaFocus?>(null) }
    val isHeroInputFocused = isPanelFocused || isPlayFocused || isInfoFocused ||
        pendingHeroCtaFocus != null
    var trailerFocusHold by remember { mutableStateOf(false) }
    var heroAutoplayChainActive by remember(itemIds) { mutableStateOf(false) }
    val completedTrailerItemIds = remember(itemIds) { mutableSetOf<String>() }

    val trailerState = rememberTileTrailerPreviewState(
        active = previewController != null && (isPanelFocused || trailerFocusHold),
        itemId = currentItem.id,
        resolveTrailer = viewModel::resolveTrailer,
        completedItemIds = completedTrailerItemIds,
        previewDelayMs = 1_500L,
    )
    val isHeroZoneFocused = isHeroInputFocused || trailerState.isPlaying
    val isHeroZoneActive = isHeroInputFocused || trailerState.isPlaying || trailerFocusHold

    val rememberCtaFocusForCarouselNav: () -> Unit = {
        pendingHeroCtaFocus = when {
            isPlayFocused -> HeroCtaFocus.Play
            isInfoFocused -> HeroCtaFocus.Info
            else -> pendingHeroCtaFocus
        }
    }

    val navigatePrevious: () -> Boolean = {
        heroAutoplayChainActive = false
        rememberCtaFocusForCarouselNav()
        selectedIndex = (selectedIndex - 1 + carouselItems.size) % carouselItems.size
        true
    }
    val navigateNext: () -> Boolean = {
        heroAutoplayChainActive = false
        rememberCtaFocusForCarouselNav()
        selectedIndex = (selectedIndex + 1) % carouselItems.size
        true
    }

    fun advanceHeroCarouselForAutoplay() {
        if (carouselItems.all { it.id in completedTrailerItemIds }) {
            heroAutoplayChainActive = false
            return
        }
        val nextIndex = (selectedIndex + 1 until carouselItems.size)
            .firstOrNull { carouselItems[it].id !in completedTrailerItemIds }
            ?: run {
                heroAutoplayChainActive = false
                return
            }
        selectedIndex = nextIndex
    }

    LaunchedEffect(selectedIndex, currentItem.id) {
        trailerFocusHold = false
        previewController?.setFocusedBrowseItem(hero)
    }

    LaunchedEffect(pendingHeroCtaFocus, selectedIndex, currentItem.id) {
        val target = pendingHeroCtaFocus ?: return@LaunchedEffect
        // Wait for Crossfade to attach the new Play/Info focusRequester.
        withFrameNanos { }
        withFrameNanos { }
        val reclaimed = when (target) {
            HeroCtaFocus.Play ->
                runCatching { heroPlayFocusRequester.requestFocus() }.getOrDefault(false)
            HeroCtaFocus.Info ->
                runCatching { heroInfoFocusRequester.requestFocus() }.getOrDefault(false)
        }
        if (!reclaimed) {
            runCatching { panelFocusRequester.requestFocus() }
        }
        pendingHeroCtaFocus = null
    }

    LaunchedEffect(isPlayFocused, isInfoFocused) {
        if (isPlayFocused || isInfoFocused) {
            trailerFocusHold = false
            trailerState.resetPlayback()
        }
    }

    val hideHeroBackdrop = trailerState.isPlaying

    val handleHeroDpadKey: (Key) -> Boolean = { key ->
        when (key) {
            Key.DirectionRight -> navigateNext()
            Key.DirectionLeft -> navigatePrevious()
            Key.DirectionUp -> {
                if (!onHeroNavigateUpToNav()) {
                    true
                } else {
                    // Leave hero completely: stop trailer so zone focus clears for nav return.
                    trailerFocusHold = false
                    trailerState.resetPlayback()
                    true
                }
            }
            Key.DirectionDown -> when {
                // Fokus na Odtwórz / Więcej informacji: zejdź na kategorie.
                isPlayFocused || isInfoFocused -> {
                    if (!onHeroNavigateDown()) {
                        true
                    } else {
                        runCatching { firstRowFocusRequester.requestFocus() }.isSuccess
                    }
                }
                // Panel lub zwiastun: zejdź na Odtwórz (content banera zostaje widoczny).
                else -> {
                    runCatching { heroPlayFocusRequester.requestFocus() }.isSuccess
                }
            }
            else -> false
        }
    }

    SideEffect {
        previewController?.setHeroTrailerPlaying(hideHeroBackdrop)
    }

    LaunchedEffect(isHeroZoneActive) {
        if (!isHeroZoneActive) {
            heroAutoplayChainActive = false
            trailerFocusHold = false
            trailerState.resetPlayback()
        }
    }

    // Rotacja banera bez zwiastuna: po ~7 s przejdź dalej, także gdy łańcuch jeszcze nie
    // wystartował (np. pierwszy baner nie ma lokalnego trailera).
    val heroTrailerPreviewActive = previewController != null && (isPanelFocused || trailerFocusHold)
    LaunchedEffect(selectedIndex, currentItem.id, heroTrailerPreviewActive) {
        if (!heroTrailerPreviewActive) return@LaunchedEffect
        val startedAtMs = System.currentTimeMillis()
        withTimeoutOrNull(HERO_TRAILER_RESOLVE_MAX_WAIT_MS) {
            snapshotFlow { trailerState.trailerResolveFinished }
                .first { it }
        }
        if (!heroTrailerPreviewActive) return@LaunchedEffect
        if (trailerState.trailerItemId != null || trailerState.isPlaying) return@LaunchedEffect
        if (currentItem.id in completedTrailerItemIds) return@LaunchedEffect

        val elapsedMs = System.currentTimeMillis() - startedAtMs
        val remainingDwellMs = HERO_NO_TRAILER_DWELL_MS - elapsedMs
        if (remainingDwellMs > 0L) {
            delay(remainingDwellMs)
        }
        if (!heroTrailerPreviewActive) return@LaunchedEffect
        if (trailerState.trailerItemId != null || trailerState.isPlaying) return@LaunchedEffect
        if (currentItem.id in completedTrailerItemIds) return@LaunchedEffect

        completedTrailerItemIds.add(currentItem.id)
        heroAutoplayChainActive = true
        advanceHeroCarouselForAutoplay()
    }

    var wasTrailerPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(trailerState.isPlaying) {
        if (trailerState.isPlaying) {
            wasTrailerPlaying = true
            runCatching { heroTrailerKeyOverlayRequester.requestFocus() }
        } else if (wasTrailerPlaying) {
            wasTrailerPlaying = false
            val shouldReclaimPanel = trailerFocusHold || isPanelFocused
            trailerFocusHold = false
            // Reclaim panel after trailer only if hero still owns focus (#6).
            if (shouldReclaimPanel && !isPlayFocused && !isInfoFocused) {
                runCatching { panelFocusRequester.requestFocus() }
            }
        }
    }

    LaunchedEffect(isHeroZoneFocused) {
        onHeroZoneFocused(isHeroZoneFocused)
        if (isHeroZoneFocused) {
            onContentFocused()
        }
    }

    LaunchedEffect(isPanelFocused, isPlayFocused, isInfoFocused) {
        onHeroInternalFocusChanged(isPanelFocused || isPlayFocused || isInfoFocused)
    }

    val handleCarouselKey = isPanelFocused || trailerState.isPlaying

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = FinStreamDimens.NavTopBarHeight,
                start = FinStreamDimens.ScreenPadding,
                end = FinStreamDimens.ScreenPadding,
                bottom = FinStreamDimens.RowSpacing,
            )
            .onPreviewKeyEvent { event ->
                if (!isHeroZoneFocused) return@onPreviewKeyEvent false
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft, Key.DirectionRight -> {
                        when {
                            // Panel / trailer: rotate carousel under sealed focus.
                            handleCarouselKey -> handleHeroDpadKey(event.key)
                            // Play left edge / Info right edge: carousel instead of escaping to top nav.
                            isPlayFocused && event.key == Key.DirectionLeft -> {
                                handleHeroDpadKey(event.key)
                                true
                            }
                            isInfoFocused && event.key == Key.DirectionRight -> {
                                handleHeroDpadKey(event.key)
                                true
                            }
                            // Play↔Info via focusProperties.
                            isPlayFocused || isInfoFocused -> false
                            // Seal stray L/R while hero zone reports focus.
                            else -> true
                        }
                    }
                    // Up from anywhere in hero (panel / trailer / Play / Info) → top nav.
                    Key.DirectionUp -> {
                        if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true
                        handleHeroDpadKey(event.key)
                    }
                    Key.DirectionDown -> {
                        if (event.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true
                        handleHeroDpadKey(event.key)
                    }
                    else -> false
                }
            },
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoBringIntoViewSpec) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroZoneHeight)
                .clip(panelShape)
                .border(
                    width = 1.dp,
                    color = FinStreamColors.TextPrimary.copy(alpha = 0.25f),
                    shape = panelShape,
                )
                .then(
                    if (isPanelFocused) {
                        Modifier.border(
                            width = 2.dp,
                            color = FinStreamColors.TextPrimary,
                            shape = panelShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .focusRestorer()
                .focusRequester(panelFocusRequester)
                .focusProperties {
                    // Up→nav only via onPreviewKeyEvent → onHeroNavigateUpToNav (controlled reclaim).
                    up = FocusRequester.Cancel
                    // Down z banera zawsze na Odtwórz — na kategorie dopiero z przycisków.
                    down = heroPlayFocusRequester
                    // Seal horizontal focus; L/R rotate carousel via onPreviewKeyEvent.
                    left = FocusRequester.Cancel
                    right = FocusRequester.Cancel
                }
                .focusableClickable(
                    onClick = { onTileClick(currentItem) },
                    interactionSource = panelInteractionSource,
                )
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (!isPanelFocused && !trailerState.isPlaying) return@onPreviewKeyEvent false
                    // Always allow Up to nav even while trailer plays.
                    handleHeroDpadKey(event.key)
                },
        ) {
            if (!hideHeroBackdrop) {
                Crossfade(
                    targetState = currentItem.id,
                    label = "heroBackdrop",
                ) { itemId ->
                    val item = carouselItems.firstOrNull { it.id == itemId } ?: return@Crossfade
                    val imageUrl = viewModel.backdropUrl(item) ?: viewModel.posterUrl(item)
                    if (imageUrl != null) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = item.name,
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
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0f to FinStreamColors.HeroVignetteStart,
                                    0.55f to Color.Transparent,
                                    1f to Color.Transparent,
                                ),
                            ),
                        ),
                )
            }

            if (trailerState.showPlayer && trailerState.previewClip != null && isHeroZoneFocused) {
                val clip = trailerState.previewClip!!
                key(clip.playbackItemId, clip.startPositionTicks) {
                    JellyfinTrailerPlayer(
                        trailerItemId = clip.playbackItemId,
                        modifier = Modifier.fillMaxSize(),
                        useTextureView = true,
                        startPositionTicks = clip.startPositionTicks,
                        maxDurationMs = clip.maxDurationMs,
                        reportPlayback = clip.reportPlayback,
                        onPlayingChanged = { playing ->
                            trailerFocusHold = playing
                            trailerState.onPlayingChanged(playing)
                        },
                        onPlaybackEnded = {
                            val shouldReclaimPanel = trailerFocusHold || isPanelFocused
                            trailerFocusHold = false
                            trailerState.onTrailerEnded(completedTrailerItemIds, currentItem.id)
                            heroAutoplayChainActive = true
                            advanceHeroCarouselForAutoplay()
                            if (shouldReclaimPanel && !isPlayFocused && !isInfoFocused) {
                                runCatching { panelFocusRequester.requestFocus() }
                            }
                        },
                        onError = {
                            trailerFocusHold = false
                            trailerState.onTrailerEnded(completedTrailerItemIds, currentItem.id)
                        },
                    )
                }
            }

            if (trailerState.isPlaying && isHeroZoneFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    0.55f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.85f),
                                ),
                            ),
                        ),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(),
            ) {
                Crossfade(
                    targetState = currentItem.id,
                    label = "heroContent",
                ) {
                    HeroBannerContent(
                        title = hero.title,
                        overview = hero.overview,
                        logoUrl = hero.logoUrl,
                        metadataParts = hero.metadataParts,
                        onPlayClick = {
                            if (currentItem.type == com.finstream.shared.model.JellyfinItemType.Series) {
                                onInfo(currentItem)
                            } else {
                                onPlay(currentItem)
                            }
                        },
                        onInfoClick = { onInfo(currentItem) },
                        variant = HeroVariant.Tv,
                        playLabel = if (
                            currentItem.type != com.finstream.shared.model.JellyfinItemType.Series &&
                            hero.playbackPositionTicks > 0L
                        ) {
                            S(Strings.StringKey.RESUME)
                        } else {
                            S(Strings.StringKey.PLAY)
                        },
                        infoLabel = S(Strings.StringKey.MORE_INFO),
                        layout = HeroBannerLayout.FullBleedOverlay,
                        useHeroPillButtons = true,
                        playFocusRequester = heroPlayFocusRequester,
                        playFocusProperties = {
                            up = FocusRequester.Cancel
                            down = firstRowFocusRequester
                            left = FocusRequester.Cancel
                            right = heroInfoFocusRequester
                        },
                        playOnFocusChanged = { isPlayFocused = it },
                        infoFocusRequester = heroInfoFocusRequester,
                        infoFocusProperties = {
                            up = FocusRequester.Cancel
                            down = firstRowFocusRequester
                            left = heroPlayFocusRequester
                            right = FocusRequester.Cancel
                        },
                        infoOnFocusChanged = { isInfoFocused = it },
                        // Edge L/R only: Play left / Info right carousel; Play↔Info via focusProperties.
                        onNavigatePrevious = {
                            if (isPlayFocused) navigatePrevious() else false
                        },
                        onNavigateNext = {
                            if (isInfoFocused) navigateNext() else false
                        },
                        focusBadges = heroFocusBadges,
                        focusBadgeScale = TileBadgeScale.Tv,
                    )
                }
            }

            PosterPlaybackIndicator(progress = currentItem.partialPlaybackProgress())

            if (trailerState.isPlaying && isHeroZoneFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(heroTrailerKeyOverlayRequester)
                        .focusable()
                        .focusProperties {
                            up = panelFocusRequester
                            down = heroPlayFocusRequester
                            left = FocusRequester.Cancel
                            right = FocusRequester.Cancel
                        },
                )
            }
        }
        }
    }
}

private enum class HeroCtaFocus {
    Play,
    Info,
}
