package com.finstream.tv.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.finstream.designsystem.components.BrowseTileBadgeLayer
import com.finstream.designsystem.components.FinStreamProgressBar
import com.finstream.designsystem.components.PosterPlaybackIndicator
import com.finstream.designsystem.components.TileBadgeScale
import com.finstream.designsystem.components.TilePosterLogoOverlay
import com.finstream.designsystem.components.TileTitleLogoSize
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.ui.components.JellyfinTrailerPlayer

@Composable
fun BrowseTileTrailerOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    val controller = LocalTrailerPreviewController.current ?: return
    val overlay by controller.tileTrailerOverlay
    val overlayState = overlay ?: return
    val density = LocalDensity.current
    val shape = RoundedCornerShape(FinStreamDimens.TileCorner)

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        overlayState.leftPx.roundToInt(),
                        overlayState.topPx.roundToInt(),
                    )
                }
                .size(
                    width = with(density) { overlayState.widthPx.toDp() },
                    height = with(density) { overlayState.heightPx.toDp() },
                )
                .clip(shape)
                .border(2.dp, FinStreamColors.TextPrimary, shape),
        ) {
            key(overlayState.trailerItemId, overlayState.startPositionTicks) {
                JellyfinTrailerPlayer(
                    trailerItemId = overlayState.trailerItemId,
                    modifier = Modifier.fillMaxSize(),
                    useTextureView = true,
                    blockTouchInput = false,
                    startPositionTicks = overlayState.startPositionTicks,
                    maxDurationMs = overlayState.maxDurationMs,
                    reportPlayback = overlayState.reportPlayback,
                    onPlayingChanged = controller::notifyTileTrailerPlayingChanged,
                    onPlaybackEnded = { controller.notifyTileTrailerEnded(overlayState.ownerId) },
                    onError = { controller.notifyTileTrailerEnded(overlayState.ownerId) },
                )
            }

            TilePosterLogoOverlay(
                title = overlayState.title,
                logoUrl = overlayState.logoUrl,
                size = TileTitleLogoSize.Focused,
            )

            if (overlayState.continueWatchingStyle) {
                val progress = overlayState.progress
                if (progress != null && progress in 0.01..0.99) {
                    FinStreamProgressBar(
                        progress = progress,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            } else {
                BrowseTileBadgeLayer(
                    badges = overlayState.focusBadges,
                    badgeScale = TileBadgeScale.Tv,
                    showFocusBadges = true,
                    watchAgainLabel = S(Strings.StringKey.WATCH_AGAIN),
                )
                PosterPlaybackIndicator(progress = overlayState.progress)
            }
        }
    }
}
