package com.finstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.finstream.designsystem.theme.FinStreamColors

/**
 * Phone detail hero: autoplays a local Jellyfin trailer muted, with a mute toggle.
 * Falls back to backdrop on missing trailer, error, or end of playback.
 */
@Composable
fun BoxScope.MobileDetailHeroMedia(
    title: String,
    backdropUrl: String?,
    playback: JellyfinTrailerPlayback?,
    muted: Boolean,
    onToggleMute: () -> Unit,
    renderPlayerInHero: Boolean,
) {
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

    if (playback != null && renderPlayerInHero && !playback.loadFailed) {
        JellyfinTrailerPlayerSurface(
            playback = playback,
            showControls = false,
            blockTouchInput = true,
            useTextureView = true,
            modifier = Modifier.fillMaxSize(),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        FinStreamColors.OverlayGradientEnd.copy(alpha = 0.35f),
                        FinStreamColors.Background,
                    ),
                ),
            ),
    )

    if (playback != null && !playback.loadFailed && renderPlayerInHero) {
        MobileDetailTrailerMuteButton(
            muted = muted,
            onToggleMute = onToggleMute,
        )
    }
}
