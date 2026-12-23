package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.awt.ComposeDialog
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import coil3.compose.AsyncImage
import java.awt.Component
import java.awt.Container
import java.awt.Dialog
import java.awt.MouseInfo
import java.awt.Rectangle
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseWheelEvent
import java.awt.event.MouseWheelListener
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.formatEpisodeCode
import com.finstream.shared.model.formatRuntimeHoursMinutes
import com.finstream.shared.model.formatSeasonCountLabel
import com.finstream.shared.model.formatUkAgeRating
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resumePlaybackTicks
import com.finstream.shared.model.videoQualityLabel
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.PlaybackRepository
import com.finstream.shared.repository.TrailerRepository
import kotlinx.coroutines.delay
import org.koin.java.KoinJavaComponent.getKoin
import kotlin.math.abs
import kotlin.math.roundToInt

internal val LocalDesktopHover = staticCompositionLocalOf<DesktopHoverController?> { null }

private val DesktopHoverCardWidth = 420.dp
private const val DesktopHoverOpenDelayMs = 400L
private const val DesktopHoverCloseDelayMs = 180L

internal data class DesktopHoverTarget(
    val key: String,
    val item: MediaItem,
    val imageUrl: String?,
    val continueWatching: Boolean,
    val boundsInRoot: Rect,
)

internal class DesktopHoverController {
    var visible by mutableStateOf<DesktopHoverTarget?>(null)
        private set
    var pending by mutableStateOf<DesktopHoverTarget?>(null)
        private set
    var tileKey by mutableStateOf<String?>(null)
        private set
    var cardInside by mutableStateOf(false)
        private set
    var hideNonce by mutableIntStateOf(0)
        private set

    fun tileEntered(target: DesktopHoverTarget) {
        tileKey = target.key
        pending = target
        if (visible?.key == target.key) {
            visible = target
        }
    }

    fun tileMoved(key: String, bounds: Rect) {
        if (pending?.key == key) pending = pending?.copy(boundsInRoot = bounds)
        if (visible?.key == key) visible = visible?.copy(boundsInRoot = bounds)
    }

    fun tileExited(key: String) {
        if (tileKey == key) tileKey = null
        if (pending?.key == key && visible?.key != key) pending = null
        hideNonce++
    }

    fun cardEntered() {
        cardInside = true
    }

    fun cardExited() {
        cardInside = false
        hideNonce++
    }

    fun showPending() {
        val next = pending ?: return
        if (tileKey == next.key || cardInside || visible != null) {
            visible = next
        }
    }

    fun hideIfIdle() {
        if (tileKey == null && !cardInside) {
            visible = null
            pending = null
        }
    }

    fun dismiss() {
        tileKey = null
        cardInside = false
        pending = null
        visible = null
    }
}

@Composable
internal fun Modifier.desktopTileHover(
    key: String,
    item: MediaItem,
    imageUrl: String?,
    continueWatching: Boolean,
): Modifier {
    val controller = LocalDesktopHover.current ?: return this
    val interaction = remember(key) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var bounds by remember(key) { mutableStateOf(Rect.Zero) }

    LaunchedEffect(hovered, bounds, item.id, imageUrl, continueWatching) {
        if (hovered && bounds.width > 0f && bounds.height > 0f) {
            controller.tileEntered(
                DesktopHoverTarget(
                    key = key,
                    item = item,
                    imageUrl = imageUrl,
                    continueWatching = continueWatching,
                    boundsInRoot = bounds,
                ),
            )
        }
    }
    LaunchedEffect(hovered) {
        if (!hovered) controller.tileExited(key)
    }
    LaunchedEffect(bounds) {
        if (bounds.width > 0f) controller.tileMoved(key, bounds)
    }

    return this
        .onGloballyPositioned { bounds = it.boundsInRoot() }
        .hoverable(interaction)
}

@Composable
internal fun DesktopHoverCardLayer(
    hostWindow: Window,
    controller: DesktopHoverController,
    overlayOrigin: Offset,
    overlayWidthPx: Float,
    overlayHeightPx: Float,
    latestItem: (DesktopHoverTarget) -> MediaItem,
    libraryRepository: LibraryRepository,
    hoverEnabled: Boolean,
    onBrowseWheel: (Float) -> Unit,
    onRowDrag: (String, Float) -> Unit,
    onPlay: (MediaItem) -> Unit,
    onInfo: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
) {
    val onBrowseWheelState = rememberUpdatedState(onBrowseWheel)
    val onRowDragState = rememberUpdatedState(onRowDrag)
    var dragHoldTarget by remember { mutableStateOf<DesktopHoverTarget?>(null) }
    var previewHiddenForDrag by remember { mutableStateOf(false) }
    var dragClickPending by remember { mutableStateOf(false) }
    val dragConsumedClick = remember { AtomicBoolean(false) }
    val rowDragSession = remember { HoverRowDragSession() }
    LaunchedEffect(hoverEnabled) {
        if (!hoverEnabled) {
            controller.dismiss()
            dragHoldTarget = null
            previewHiddenForDrag = false
            dragClickPending = false
            rowDragSession.reset()
        }
    }
    LaunchedEffect(controller.pending?.key, controller.visible?.key, hoverEnabled) {
        if (!hoverEnabled) return@LaunchedEffect
        val pending = controller.pending ?: return@LaunchedEffect
        if (controller.visible == null) delay(DesktopHoverOpenDelayMs)
        if (controller.pending?.key == pending.key) controller.showPending()
    }
    LaunchedEffect(controller.hideNonce) {
        delay(DesktopHoverCloseDelayMs)
        controller.hideIfIdle()
    }

    val target = controller.visible ?: dragHoldTarget ?: return
    if (!hoverEnabled) return
    LaunchedEffect(dragClickPending) {
        if (!dragClickPending) return@LaunchedEffect
        delay(120)
        dragHoldTarget = null
        previewHiddenForDrag = false
        dragClickPending = false
    }
    val browseItem = latestItem(target)
    var enrichedItem by remember(browseItem.id) { mutableStateOf(browseItem) }
    var favoriteOverride by remember(browseItem.id) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(browseItem.id) {
        enrichedItem = browseItem
        val full = runCatching { libraryRepository.getItem(browseItem.id) }.getOrNull()
        if (full != null && controller.visible?.item?.id == browseItem.id) {
            enrichedItem = full.copy(
                isFavorite = browseItem.isFavorite,
                playedPercentage = full.playedPercentage ?: browseItem.playedPercentage,
                playbackPositionTicks = full.playbackPositionTicks.takeIf { it > 0L }
                    ?: browseItem.playbackPositionTicks,
            )
        }
    }
    val item = enrichedItem.copy(isFavorite = favoriteOverride ?: enrichedItem.isFavorite)
    val density = LocalDensity.current
    val cardWidthPx = with(density) { DesktopHoverCardWidth.toPx() }
    val imageHeightPx = cardWidthPx * 9f / 16f
    val infoHeightPx = with(density) { 168.dp.toPx() }
    var measuredHeightPx by remember(target.key) { mutableStateOf(imageHeightPx + infoHeightPx) }
    val cardHeightPx = measuredHeightPx
    val marginPx = with(density) { 12.dp.toPx() }

    val tile = target.boundsInRoot
    val tileCenterX = (tile.left + tile.right) / 2f - overlayOrigin.x
    val tileTop = tile.top - overlayOrigin.y
    val rawLeft = tileCenterX - cardWidthPx / 2f
    val rawTop = tileTop - with(density) { 18.dp.toPx() }
    val maxLeft = (overlayWidthPx - cardWidthPx - marginPx).coerceAtLeast(marginPx)
    val maxTop = (overlayHeightPx - cardHeightPx - marginPx).coerceAtLeast(marginPx)
    val left = rawLeft.coerceIn(marginPx, maxLeft)
    val top = rawTop.coerceIn(marginPx, maxTop)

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

    val cardRootLeft = overlayOrigin.x + left
    val cardRootTop = overlayOrigin.y + top
    val tileRoot = target.boundsInRoot
    LaunchedEffect(target.key, cardRootLeft, cardRootTop, cardWidthPx, cardHeightPx, boundsEpoch) {
        while (true) {
            delay(50)
            val content = hostWindow.contentBoundsOrNull() ?: continue
            val pointer = MouseInfo.getPointerInfo()?.location ?: continue
            val cardBounds = Rectangle(
                content.x + cardRootLeft.roundToInt(),
                content.y + cardRootTop.roundToInt(),
                cardWidthPx.roundToInt(),
                cardHeightPx.roundToInt(),
            )
            val tileBounds = Rectangle(
                content.x + tileRoot.left.roundToInt(),
                content.y + tileRoot.top.roundToInt(),
                tileRoot.width.roundToInt().coerceAtLeast(1),
                tileRoot.height.roundToInt().coerceAtLeast(1),
            )
            if (cardBounds.contains(pointer) || tileBounds.contains(pointer)) {
                controller.cardEntered()
            } else if (controller.cardInside) {
                controller.cardExited()
            }
        }
    }

    var imageOffsetX by remember(item.id) { mutableStateOf(0) }
    var imageOffsetY by remember(item.id) { mutableStateOf(0) }
    var imageWidthPx by remember(item.id) { mutableStateOf(cardWidthPx.roundToInt()) }
    var imageBoxHeightPx by remember(item.id) { mutableStateOf(imageHeightPx.roundToInt()) }
    var muted by remember(item.id) { mutableStateOf(true) }
    var trailerUrl by remember(item.id) { mutableStateOf<String?>(null) }
    var trailerAuth by remember(item.id) { mutableStateOf<String?>(null) }
    var trailerFailed by remember(item.id) { mutableStateOf(false) }
    var trailerReady by remember(item.id) { mutableStateOf(false) }
    val trailerRepository = remember { getKoin().get<TrailerRepository>() }
    val playbackRepository = remember { getKoin().get<PlaybackRepository>() }
    val vlcController = remember(item.id) { VlcPlaybackController() }

    LaunchedEffect(item.id) {
        trailerUrl = null
        trailerAuth = null
        trailerFailed = false
        trailerReady = false
        muted = true
        delay(500)
        trailerReady = true
        val trailer = runCatching { trailerRepository.resolveTrailer(item) }.getOrNull()
        val trailerItemId = trailer?.trailerItemId ?: return@LaunchedEffect
        val session = runCatching {
            playbackRepository.getTrailerPlaybackSession(trailerItemId)
        }.getOrNull()
        if (session == null) {
            trailerFailed = true
            return@LaunchedEffect
        }
        trailerUrl = session.stream.url
        trailerAuth = session.stream.authorizationHeader
    }
    DisposableEffect(item.id) {
        onDispose { vlcController.stop() }
    }
    val showTrailer = trailerReady && !trailerUrl.isNullOrBlank() && !trailerFailed
    val mutedState = rememberUpdatedState(muted)
    val videoWindowRaised = remember(item.id) { AtomicBoolean(false) }
    val videoDialog = remember(item.id) { AtomicReference<ComposeDialog?>(null) }
    var videoSurfaceEpoch by remember(item.id) { mutableIntStateOf(0) }
    fun handleHoverWheel(deltaPx: Float) {
        if (deltaPx == 0f) return
        controller.dismiss()
        onBrowseWheelState.value(deltaPx)
    }
    fun hoverClickBlocked(): Boolean = dragConsumedClick.get() || rowDragSession.dragging
    fun handleHoverPress(event: MouseEvent) {
        if (event.button != MouseEvent.BUTTON1) return
        if (rowDragSession.sameEvent(event)) return
        rowDragSession.markEvent(event)
        dragConsumedClick.set(false)
        rowDragSession.pressed = true
        rowDragSession.dragging = false
        rowDragSession.lastScreenX = event.xOnScreen
        rowDragSession.accumulatedX = 0f
        rowDragSession.hoverKey = target.key
    }
    fun handleHoverDrag(event: MouseEvent) {
        if (!rowDragSession.pressed) return
        if (rowDragSession.sameEvent(event)) return
        rowDragSession.markEvent(event)
        val screenX = event.xOnScreen
        val dx = screenX - rowDragSession.lastScreenX
        rowDragSession.lastScreenX = screenX
        rowDragSession.accumulatedX += dx
        if (!rowDragSession.dragging && abs(rowDragSession.accumulatedX) >= 10f) {
            rowDragSession.dragging = true
            dragConsumedClick.set(true)
            dragHoldTarget = controller.visible ?: dragHoldTarget ?: target
            previewHiddenForDrag = true
            controller.dismiss()
        }
        val hoverKey = rowDragSession.hoverKey
        if (rowDragSession.dragging && dx != 0 && hoverKey != null) {
            onRowDragState.value(hoverKey, -dx.toFloat())
        }
    }
    fun handleHoverRelease(event: MouseEvent) {
        if (event.button != MouseEvent.BUTTON1) return
        if (!rowDragSession.pressed && !previewHiddenForDrag) return
        if (rowDragSession.sameEvent(event)) return
        rowDragSession.markEvent(event)
        val dragged = rowDragSession.dragging
        rowDragSession.pressed = false
        rowDragSession.dragging = false
        rowDragSession.accumulatedX = 0f
        if (dragged) {
            dragConsumedClick.set(true)
            dragClickPending = true
        }
    }
    fun handleHoverClickAfterDrag() {
        if (!dragConsumedClick.get() && !dragClickPending) return
        dragConsumedClick.set(true)
        dragHoldTarget = null
        previewHiddenForDrag = false
        dragClickPending = false
    }
    val hoverDragListener = remember(item.id) {
        object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                handleHoverPress(e)
            }

            override fun mouseDragged(e: MouseEvent) {
                handleHoverDrag(e)
            }

            override fun mouseReleased(e: MouseEvent) {
                handleHoverRelease(e)
            }

            override fun mouseClicked(e: MouseEvent) {
                handleHoverClickAfterDrag()
            }
        }
    }
    val hoverWheelListener = remember(item.id) {
        MouseWheelListener { event ->
            val deltaPx = hoverWheelDeltaPx(event)
            if (deltaPx != 0f) {
                handleHoverWheel(deltaPx)
                event.consume()
            }
        }
    }
    fun wakeTrailerSurface() {
        videoSurfaceEpoch++
        val dialog = videoDialog.get() ?: return
        SwingUtilities.invokeLater {
            runCatching {
                dialog.toFront()
                dialog.repaint()
            }
        }
    }
    LaunchedEffect(showTrailer, muted) {
        if (showTrailer) {
            vlcController.setMute(muted)
            vlcController.setVolume(if (muted) 0 else 80)
            wakeTrailerSurface()
        } else {
            videoWindowRaised.set(false)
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
                isTransparent = true
                isFocusable = false
                isResizable = false
            }
        },
        dispose = ComposeDialog::dispose,
        update = { dialog ->
            attachHoverWheelForwarding(dialog, hoverWheelListener)
            attachHoverDragForwarding(dialog, hoverDragListener)
            applyHoverPreviewDragVisibility(dialog, previewHiddenForDrag)
            @Suppress("UNUSED_EXPRESSION")
            boundsEpoch
            runCatching {
                val content = hostWindow.contentBoundsOrNull() ?: return@runCatching
                val x = content.x + cardRootLeft.roundToInt()
                val y = content.y + cardRootTop.roundToInt()
                val w = cardWidthPx.roundToInt().coerceAtLeast(1)
                val h = cardHeightPx.roundToInt().coerceAtLeast(1)
                if (dialog.x != x || dialog.y != y || dialog.width != w || dialog.height != h) {
                    dialog.setBounds(x, y, w, h)
                }
            }
        },
    ) {
        Box(
            modifier = Modifier
                .width(DesktopHoverCardWidth)
                .onGloballyPositioned { measuredHeightPx = it.size.height.toFloat() }
                .shadow(18.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF181818)),
        ) {
            DesktopHoverCardContent(
                item = item,
                imageUrl = libraryRepository.backdropUrl(item)
                    ?: libraryRepository.thumbUrl(item)
                    ?: target.imageUrl
                    ?: libraryRepository.posterUrl(item),
                logoUrl = libraryRepository.logoUrl(item),
                continueWatching = target.continueWatching,
                trailerShowing = showTrailer,
                muted = muted,
                onToggleMute = {
                    if (!hoverClickBlocked()) {
                        muted = !muted
                        wakeTrailerSurface()
                    }
                },
                onPlay = { if (!hoverClickBlocked()) onPlay(item) },
                onInfo = { if (!hoverClickBlocked()) onInfo(item) },
                onToggleFavorite = {
                    if (!hoverClickBlocked()) {
                        favoriteOverride = !item.isFavorite
                        onToggleFavorite(item)
                    }
                },
                onImagePlaced = { x, y, w, h ->
                    if (imageOffsetX != x) imageOffsetX = x
                    if (imageOffsetY != y) imageOffsetY = y
                    if (imageWidthPx != w) imageWidthPx = w
                    if (imageBoxHeightPx != h) imageBoxHeightPx = h
                },
            )
        }
    }

    if (showTrailer) {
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
                videoDialog.set(dialog)
                attachHoverWheelForwarding(dialog, hoverWheelListener)
                applyHoverPreviewDragVisibility(dialog, previewHiddenForDrag)
                @Suppress("UNUSED_EXPRESSION")
                boundsEpoch
                @Suppress("UNUSED_EXPRESSION")
                videoSurfaceEpoch
                runCatching {
                    val content = hostWindow.contentBoundsOrNull() ?: return@runCatching
                    val x = content.x + cardRootLeft.roundToInt() + imageOffsetX
                    val y = content.y + cardRootTop.roundToInt() + imageOffsetY
                    val w = imageWidthPx.coerceAtLeast(1)
                    val h = imageBoxHeightPx.coerceAtLeast(1)
                    val boundsChanged = dialog.x != x || dialog.y != y || dialog.width != w || dialog.height != h
                    if (boundsChanged) {
                        dialog.setBounds(x, y, w, h)
                    }
                    if (boundsChanged || videoWindowRaised.compareAndSet(false, true) || videoSurfaceEpoch > 0) {
                        dialog.toFront()
                    }
                    dialog.repaint()
                }
            },
        ) {
            DesktopEmbeddedVideoPlayer(
                streamUrl = trailerUrl.orEmpty(),
                authorizationHeader = trailerAuth,
                controller = vlcController,
                modifier = Modifier.fillMaxSize(),
                surfaceEpoch = videoSurfaceEpoch,
                onPlayingChanged = { playing ->
                    if (playing) {
                        val silent = mutedState.value
                        vlcController.setMute(silent)
                        vlcController.setVolume(if (silent) 0 else 80)
                    }
                },
                onEnded = { trailerFailed = true },
                onPlaybackError = { _, _ -> trailerFailed = true },
                onMouseActivity = { controller.cardEntered() },
                onMouseExit = { controller.cardExited() },
                onVideoClick = {
                    if (hoverClickBlocked()) {
                        handleHoverClickAfterDrag()
                    } else {
                        onInfo(item)
                    }
                },
                onMouseWheel = ::handleHoverWheel,
                onMousePress = ::handleHoverPress,
                onMouseDragScreen = ::handleHoverDrag,
                onMouseRelease = ::handleHoverRelease,
            )
        }
    }
}

@Composable
private fun DesktopHoverCardContent(
    item: MediaItem,
    imageUrl: String?,
    logoUrl: String?,
    continueWatching: Boolean,
    trailerShowing: Boolean,
    muted: Boolean,
    onToggleMute: () -> Unit,
    onPlay: () -> Unit,
    onInfo: () -> Unit,
    onToggleFavorite: () -> Unit,
    onImagePlaced: (Int, Int, Int, Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DesktopHoverCardWidth * 9f / 16f)
                .background(Color.Black)
                .onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInWindow()
                    onImagePlaced(
                        position.x.roundToInt(),
                        position.y.roundToInt(),
                        coordinates.size.width,
                        coordinates.size.height,
                    )
                }
                .clickable(onClick = onInfo),
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (!trailerShowing && !logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 12.dp)
                        .height(42.dp)
                        .width(160.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HoverCircleButton(
                    filled = true,
                    onClick = onPlay,
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = S(Strings.StringKey.PLAY),
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp),
                    )
                }
                HoverCircleButton(
                    filled = false,
                    onClick = onToggleFavorite,
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = if (item.isFavorite) {
                            S(Strings.StringKey.FAVORITE_REMOVE)
                        } else {
                            S(Strings.StringKey.FAVORITE_ADD)
                        },
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (trailerShowing) {
                    HoverCircleButton(
                        filled = false,
                        onClick = onToggleMute,
                    ) {
                        DesktopVolumeIcon(
                            muted = muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                HoverCircleButton(
                    filled = false,
                    onClick = onInfo,
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = S(Strings.StringKey.MORE_INFO),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (continueWatching) {
                val code = if (item.type == JellyfinItemType.Episode) formatEpisodeCode(item) else null
                Text(
                    text = listOfNotNull(code, item.name).joinToString(" "),
                    color = FinStreamColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val progress = item.partialPlaybackProgress()
                if (progress != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.28f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(3.dp)
                                .background(FinStreamColors.Accent),
                        )
                    }
                }
                remainingPlaybackLabel(item)?.let { remaining ->
                    Text(
                        text = remaining,
                        color = FinStreamColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            } else {
                HoverMetadataLine(item)
            }

            val genres = item.genres.take(3)
            if (genres.isNotEmpty()) {
                Text(
                    text = genres.joinToString(" • "),
                    color = FinStreamColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HoverMetadataLine(item: MediaItem) {
    val parts = buildList {
        formatUkAgeRating(item.officialRating)?.let { add(it) }
        when (item.type) {
            JellyfinItemType.Series -> formatSeasonCountLabel(item.childCount ?: 0)?.let { add(it) }
            else -> formatRuntimeHoursMinutes(item.runTimeTicks)?.let { add(it) }
        }
        videoQualityLabel(item)?.let { add(it) }
    }
    if (parts.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        parts.forEachIndexed { index, part ->
            if (index == 0 && formatUkAgeRating(item.officialRating) == part) {
                Text(
                    text = part,
                    color = FinStreamColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            } else {
                Text(
                    text = part,
                    color = FinStreamColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun HoverCircleButton(
    filled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (filled) Color.White else Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun hoverWheelDeltaPx(event: MouseWheelEvent): Float {
    val unit = if (event.scrollType == MouseWheelEvent.WHEEL_BLOCK_SCROLL) 320f else 64f
    return event.preciseWheelRotation.toFloat() * unit
}

private val hoverWheelAttachedComponents =
    Collections.newSetFromMap(IdentityHashMap<Component, Boolean>())

private fun attachHoverWheelForwarding(
    root: Component,
    listener: MouseWheelListener,
) {
    fun walk(component: Component) {
        if (hoverWheelAttachedComponents.add(component)) {
            component.addMouseWheelListener(listener)
        }
        if (component is Container) {
            component.components.forEach(::walk)
        }
    }
    walk(root)
}

private class HoverRowDragSession {
    var pressed = false
    var dragging = false
    var lastScreenX = 0
    var accumulatedX = 0f
    var hoverKey: String? = null
    private var lastEventTime = -1L
    private var lastEventX = Int.MIN_VALUE
    private var lastEventId = -1

    fun sameEvent(event: MouseEvent): Boolean {
        return event.`when` == lastEventTime && event.xOnScreen == lastEventX && event.id == lastEventId
    }

    fun markEvent(event: MouseEvent) {
        lastEventTime = event.`when`
        lastEventX = event.xOnScreen
        lastEventId = event.id
    }

    fun reset() {
        pressed = false
        dragging = false
        accumulatedX = 0f
        hoverKey = null
        lastEventTime = -1L
        lastEventX = Int.MIN_VALUE
        lastEventId = -1
    }
}

private val hoverDragAttachedComponents =
    Collections.newSetFromMap(IdentityHashMap<Component, Boolean>())

private fun attachHoverDragForwarding(
    root: Component,
    listener: MouseAdapter,
) {
    fun walk(component: Component) {
        if (hoverDragAttachedComponents.add(component)) {
            component.addMouseListener(listener)
            component.addMouseMotionListener(listener)
        }
        if (component is Container) {
            component.components.forEach(::walk)
        }
    }
    walk(root)
}

private fun applyHoverPreviewDragVisibility(dialog: ComposeDialog, hidden: Boolean) {
    runCatching {
        val opacity = if (hidden) 0f else 1f
        if (dialog.opacity != opacity) dialog.opacity = opacity
    }
}

private fun remainingPlaybackLabel(item: MediaItem): String? {
    val runtime = item.runTimeTicks ?: return null
    val position = item.resumePlaybackTicks()
    if (runtime <= 0L || position <= 0L) return formatRuntimeHoursMinutes(runtime)
    return formatRuntimeHoursMinutes((runtime - position).coerceAtLeast(0L))
}
