package com.finstream.desktop

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeDialog
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import com.finstream.designsystem.components.HeroBanner
import com.finstream.designsystem.components.HeroBannerContent
import com.finstream.designsystem.components.HeroBannerLayout
import com.finstream.designsystem.components.HeroVariant
import com.finstream.designsystem.components.TileBadgeScale
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.buildContentMetadataParts
import com.finstream.shared.model.resolveTileFocusBadges
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.model.shouldShowResume
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.PlaybackRepository
import com.finstream.shared.repository.TrailerRepository
import java.awt.Dialog
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseWheelEvent
import java.awt.event.MouseWheelListener
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.java.KoinJavaComponent.getKoin

private const val HERO_TRAILER_START_DELAY_MS = 1_500L
private const val HERO_NO_TRAILER_DWELL_MS = 7_000L
private const val HERO_TRAILER_RESOLVE_MAX_WAIT_MS = 20_000L
private const val HERO_PAGE_DRAG_THRESHOLD_PX = 80

private enum class HeroTrailerPhase {
    Resolving,
    Playing,
    Ended,
    Unavailable,
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DesktopHeroCarousel(
    items: List<MediaItem>,
    newEpisodeSeriesIds: Set<String>,
    libraryRepository: LibraryRepository,
    heroHeight: Dp,
    hostWindow: Window,
    trailerAllowed: Boolean,
    onBrowseWheel: (Float) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onInfoClick: (String) -> Unit,
) {
    if (items.isEmpty()) return
    val itemIds = remember(items) { items.map { it.id } }
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scope = rememberCoroutineScope()
    var completedIds by remember(itemIds) { mutableStateOf(emptySet<String>()) }
    var bannerBounds by remember { mutableStateOf(Rect.Zero) }
    val settledPage = pagerState.settledPage.coerceIn(items.indices)
    val current = items[settledPage]
    var trailerPhase by remember(current.id) { mutableStateOf(HeroTrailerPhase.Resolving) }
    val trailerVisible = trailerAllowed &&
        !pagerState.isScrollInProgress &&
        bannerBounds.width > 1f &&
        bannerBounds.height > 1f

    fun advanceAfter(itemId: String) {
        completedIds = completedIds + itemId
        val next = ((pagerState.settledPage + 1) until items.size)
            .firstOrNull { items[it].id !in completedIds }
            ?: return
        scope.launch { pagerState.animateScrollToPage(next) }
    }

    LaunchedEffect(settledPage, current.id, trailerAllowed, trailerPhase, trailerVisible) {
        if (!trailerAllowed || !trailerVisible) return@LaunchedEffect
        if (current.id in completedIds) return@LaunchedEffect
        when (trailerPhase) {
            HeroTrailerPhase.Resolving, HeroTrailerPhase.Playing -> return@LaunchedEffect
            HeroTrailerPhase.Ended -> advanceAfter(current.id)
            HeroTrailerPhase.Unavailable -> {
                delay(HERO_NO_TRAILER_DWELL_MS)
                if (!trailerAllowed || current.id in completedIds) return@LaunchedEffect
                if (trailerPhase != HeroTrailerPhase.Unavailable) return@LaunchedEffect
                advanceAfter(current.id)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DesktopBrowseInset)
            .height(heroHeight)
            .onGloballyPositioned { bannerBounds = it.boundsInRoot() },
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            DesktopHeroPage(
                hero = items[page],
                newEpisodeSeriesIds = newEpisodeSeriesIds,
                libraryRepository = libraryRepository,
                heroHeight = heroHeight,
                onPlayClick = onPlayClick,
                onInfoClick = onInfoClick,
            )
        }
        DesktopHeroDots(
            count = items.size,
            selected = pagerState.currentPage,
            onSelect = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
        )
    }

    if (trailerVisible) {
        DesktopHeroTrailerWindow(
            hostWindow = hostWindow,
            item = current,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            libraryRepository = libraryRepository,
            boundsInRoot = bannerBounds,
            pageCount = items.size,
            selectedPage = settledPage,
            onBrowseWheel = onBrowseWheel,
            onSelectPage = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
            onPlayClick = onPlayClick,
            onInfoClick = onInfoClick,
            onPhase = { phase ->
                if (items.getOrNull(pagerState.settledPage)?.id == current.id) {
                    trailerPhase = phase
                }
            },
        )
    }
}

@Composable
private fun DesktopHeroPage(
    hero: MediaItem,
    newEpisodeSeriesIds: Set<String>,
    libraryRepository: LibraryRepository,
    heroHeight: Dp,
    onPlayClick: (String, Long) -> Unit,
    onInfoClick: (String) -> Unit,
) {
    val badges = resolveTileFocusBadges(
        item = hero,
        newEpisodeSeriesIds = newEpisodeSeriesIds,
        showNewEpisodeBadge = true,
        top10RankLabel = null,
        labelFor = Strings::tileFocusBadgeLabel,
        newContentLabels = Strings.compactTileRibbonLabels(),
    )
    HeroBanner(
        title = hero.name,
        overview = hero.overview,
        backdropUrl = libraryRepository.backdropUrl(hero),
        logoUrl = libraryRepository.logoUrl(hero),
        variant = HeroVariant.Tv,
        layout = HeroBannerLayout.FullBleedOverlay,
        useHeroPillButtons = true,
        emphasizePlayButton = true,
        focusBadges = badges,
        focusBadgeScale = TileBadgeScale.Tv,
        heroHeightOverride = heroHeight,
        cornerRadiusOverride = 12.dp,
        contentPaddingStartOverride = 36.dp,
        synopsisMaxWidthOverride = 520.dp,
        metadataParts = buildContentMetadataParts(
            item = hero,
            seriesSeasonCount = hero.childCount,
        ),
        onPlayClick = { onPlayClick(hero.id, hero.resumePlaybackTicks()) },
        onInfoClick = { onInfoClick(hero.id) },
        playLabel = if (hero.shouldShowResume()) {
            S(Strings.StringKey.RESUME)
        } else {
            S(Strings.StringKey.PLAY)
        },
        infoLabel = S(Strings.StringKey.MORE_INFO),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DesktopHeroDots(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (count <= 1) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .size(if (active) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (active) Color.White else Color.White.copy(alpha = 0.45f))
                    .clickable { onSelect(index) },
            )
        }
    }
}

@Composable
private fun DesktopHeroTrailerWindow(
    hostWindow: Window,
    item: MediaItem,
    newEpisodeSeriesIds: Set<String>,
    libraryRepository: LibraryRepository,
    boundsInRoot: Rect,
    pageCount: Int,
    selectedPage: Int,
    onBrowseWheel: (Float) -> Unit,
    onSelectPage: (Int) -> Unit,
    onPlayClick: (String, Long) -> Unit,
    onInfoClick: (String) -> Unit,
    onPhase: (HeroTrailerPhase) -> Unit,
) {
    val trailerRepository = remember { getKoin().get<TrailerRepository>() }
    val playbackRepository = remember { getKoin().get<PlaybackRepository>() }
    val vlcController = remember(item.id) { VlcPlaybackController() }
    var trailerUrl by remember(item.id) { mutableStateOf<String?>(null) }
    var trailerAuth by remember(item.id) { mutableStateOf<String?>(null) }
    var muted by remember(item.id) { mutableStateOf(true) }
    var phase by remember(item.id) { mutableStateOf(HeroTrailerPhase.Resolving) }
    val onPhaseState = rememberUpdatedState(onPhase)
    val onBrowseWheelState = rememberUpdatedState(onBrowseWheel)
    val onSelectPageState = rememberUpdatedState(onSelectPage)
    val mutedState = rememberUpdatedState(muted)

    fun publish(next: HeroTrailerPhase) {
        phase = next
        onPhaseState.value(next)
    }

    LaunchedEffect(item.id) {
        publish(HeroTrailerPhase.Resolving)
        trailerUrl = null
        trailerAuth = null
        muted = true
        delay(HERO_TRAILER_START_DELAY_MS)
        val resolved = withTimeoutOrNull(HERO_TRAILER_RESOLVE_MAX_WAIT_MS) {
            val trailer = runCatching { trailerRepository.resolveTrailer(item) }.getOrNull()
            val trailerItemId = trailer?.trailerItemId ?: return@withTimeoutOrNull null
            runCatching { playbackRepository.getTrailerPlaybackSession(trailerItemId) }.getOrNull()
        }
        if (resolved == null) {
            publish(HeroTrailerPhase.Unavailable)
            return@LaunchedEffect
        }
        trailerUrl = resolved.stream.url
        trailerAuth = resolved.stream.authorizationHeader
    }
    DisposableEffect(item.id) {
        onDispose { vlcController.stop() }
    }
    LaunchedEffect(phase, muted) {
        if (phase == HeroTrailerPhase.Playing) {
            vlcController.setMute(muted)
            vlcController.setVolume(if (muted) 0 else 80)
        }
    }
    LaunchedEffect(phase, boundsInRoot) {
        if (phase != HeroTrailerPhase.Playing) return@LaunchedEffect
        val width = boundsInRoot.width.roundToInt().coerceAtLeast(1)
        val height = boundsInRoot.height.roundToInt().coerceAtLeast(1)
        while (true) {
            vlcController.fillSurface(width, height)
            delay(400)
        }
    }

    val streamUrl = trailerUrl
    if (phase == HeroTrailerPhase.Unavailable || phase == HeroTrailerPhase.Ended || streamUrl.isNullOrBlank()) {
        return
    }

    var boundsEpoch by remember { mutableIntStateOf(0) }
    DisposableEffect(hostWindow) {
        val listener = object : ComponentAdapter() {
            override fun componentResized(e: ComponentEvent?) {
                boundsEpoch++
            }

            override fun componentMoved(e: ComponentEvent?) {
                boundsEpoch++
            }
        }
        hostWindow.addComponentListener(listener)
        onDispose { hostWindow.removeComponentListener(listener) }
    }

    val drag = remember(item.id) { HeroBannerDragSession() }
    val wheelListener = remember {
        MouseWheelListener { event ->
            val unit = if (event.scrollType == MouseWheelEvent.WHEEL_BLOCK_SCROLL) 320f else 64f
            val deltaPx = event.preciseWheelRotation.toFloat() * unit
            if (deltaPx != 0f) {
                onBrowseWheelState.value(deltaPx)
                event.consume()
            }
        }
    }

    fun placeBannerDialog(dialog: ComposeDialog) {
        attachHeroWheelForwarding(dialog, wheelListener)
        @Suppress("UNUSED_EXPRESSION")
        boundsEpoch
        runCatching {
            val content = hostWindow.contentBoundsOrNull() ?: return@runCatching
            val x = content.x + boundsInRoot.left.roundToInt()
            val y = content.y + boundsInRoot.top.roundToInt()
            val w = boundsInRoot.width.roundToInt().coerceAtLeast(1)
            val h = boundsInRoot.height.roundToInt().coerceAtLeast(1)
            if (dialog.x != x || dialog.y != y || dialog.width != w || dialog.height != h) {
                dialog.setBounds(x, y, w, h)
            }
            dialog.repaint()
        }
    }

    DialogWindow(
        visible = true,
        onPreviewKeyEvent = { false },
        onKeyEvent = { false },
        create = {
            ComposeDialog(
                hostWindow,
                Dialog.ModalityType.MODELESS,
                hostWindow.graphicsConfiguration,
            ).apply {
                isUndecorated = true
                isTransparent = false
                background = java.awt.Color.BLACK
                isFocusable = false
                isResizable = false
            }
        },
        dispose = ComposeDialog::dispose,
        update = { dialog -> placeBannerDialog(dialog) },
    ) {
        DesktopEmbeddedVideoPlayer(
            streamUrl = streamUrl,
            authorizationHeader = trailerAuth,
            controller = vlcController,
            modifier = Modifier.fillMaxSize(),
            onPlayingChanged = { playing ->
                if (playing) {
                    val silent = mutedState.value
                    vlcController.setMute(silent)
                    vlcController.setVolume(if (silent) 0 else 80)
                    publish(HeroTrailerPhase.Playing)
                }
            },
            onEnded = { publish(HeroTrailerPhase.Ended) },
            onPlaybackError = { _, _ -> publish(HeroTrailerPhase.Unavailable) },
            onMouseWheel = { deltaPx -> onBrowseWheelState.value(deltaPx) },
            onMousePress = { event -> drag.press(event) },
            onMouseDragScreen = { event -> drag.drag(event) },
            onMouseRelease = {
                val delta = drag.release()
                if (delta <= -HERO_PAGE_DRAG_THRESHOLD_PX && selectedPage < pageCount - 1) {
                    onSelectPageState.value(selectedPage + 1)
                } else if (delta >= HERO_PAGE_DRAG_THRESHOLD_PX && selectedPage > 0) {
                    onSelectPageState.value(selectedPage - 1)
                }
            },
        )
    }

    DialogWindow(
        visible = true,
        onPreviewKeyEvent = { false },
        onKeyEvent = { false },
        create = {
            ComposeDialog(
                hostWindow,
                Dialog.ModalityType.MODELESS,
                hostWindow.graphicsConfiguration,
            ).apply {
                isUndecorated = true
                isTransparent = true
                isFocusable = false
                isResizable = false
            }
        },
        dispose = ComposeDialog::dispose,
        update = { dialog ->
            placeBannerDialog(dialog)
            dialog.toFront()
        },
    ) {
        val badges = resolveTileFocusBadges(
            item = item,
            newEpisodeSeriesIds = newEpisodeSeriesIds,
            showNewEpisodeBadge = true,
            top10RankLabel = null,
            labelFor = Strings::tileFocusBadgeLabel,
            newContentLabels = Strings.compactTileRibbonLabels(),
        )
        val density = LocalDensity.current
        val overlayWidth = with(density) { boundsInRoot.width.toDp() }
        val overlayHeight = with(density) { boundsInRoot.height.toDp() }
        Box(
            modifier = Modifier
                .size(overlayWidth, overlayHeight)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(FinStreamColors.HeroVignetteStart, Color.Transparent),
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
            HeroBannerContent(
                title = item.name,
                overview = item.overview,
                logoUrl = libraryRepository.logoUrl(item),
                metadataParts = buildContentMetadataParts(
                    item = item,
                    seriesSeasonCount = item.childCount,
                ),
                onPlayClick = { onPlayClick(item.id, item.resumePlaybackTicks()) },
                onInfoClick = { onInfoClick(item.id) },
                modifier = Modifier.align(Alignment.BottomStart),
                variant = HeroVariant.Tv,
                playLabel = if (item.shouldShowResume()) {
                    S(Strings.StringKey.RESUME)
                } else {
                    S(Strings.StringKey.PLAY)
                },
                infoLabel = S(Strings.StringKey.MORE_INFO),
                useHeroPillButtons = true,
                emphasizePlayButton = true,
                layout = HeroBannerLayout.FullBleedOverlay,
                contentPaddingStartOverride = 36.dp,
                synopsisMaxWidthOverride = 520.dp,
                focusBadges = badges,
                focusBadgeScale = TileBadgeScale.Tv,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = 28.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xE6181818))
                    .clickable { muted = !muted },
                contentAlignment = Alignment.Center,
            ) {
                DesktopVolumeIcon(muted = muted, modifier = Modifier.size(20.dp))
            }
            DesktopHeroDots(
                count = pageCount,
                selected = selectedPage,
                onSelect = onSelectPage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp),
            )
        }
    }
}

private class HeroBannerDragSession {
    private var pressed = false
    private var startX = 0
    private var lastX = 0

    fun press(event: MouseEvent) {
        if (event.button != MouseEvent.BUTTON1) return
        pressed = true
        startX = event.xOnScreen
        lastX = event.xOnScreen
    }

    fun drag(event: MouseEvent) {
        if (!pressed) return
        lastX = event.xOnScreen
    }

    fun release(): Int {
        if (!pressed) return 0
        pressed = false
        return lastX - startX
    }
}

private val heroWheelAttached = java.util.Collections.newSetFromMap(
    java.util.IdentityHashMap<java.awt.Component, Boolean>(),
)

private fun attachHeroWheelForwarding(root: java.awt.Component, listener: MouseWheelListener) {
    fun walk(component: java.awt.Component) {
        if (heroWheelAttached.add(component)) {
            component.addMouseWheelListener(listener)
        }
        if (component is java.awt.Container) {
            component.components.forEach(::walk)
        }
    }
    walk(root)
}
