package com.finstream.tv.ui

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import com.finstream.designsystem.theme.FinStreamColors

private val BackdropBlurRadius = 52.dp
private const val BackdropScale = 1.18f
private const val BackdropDimAlpha = 0.35f
private const val BackdropDecodeWidthPx = 960
private const val BackdropDecodeHeightPx = 540

@Composable
fun BrowseBackgroundHost(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val controller = LocalTrailerPreviewController.current ?: return
    val backdropUrl by controller.backdropUrl

    Box(modifier = modifier.fillMaxSize()) {
        if (!visible || backdropUrl == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FinStreamColors.Background),
            )
        } else {
            Crossfade(
                targetState = backdropUrl,
                animationSpec = tween(durationMillis = 400),
                label = "browseBackdrop",
            ) { url ->
                if (url != null) {
                    BlurredBrowseBackdrop(url = url)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(FinStreamColors.Background),
                    )
                }
            }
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
                        colorStops = arrayOf(
                            0f to FinStreamColors.NavBackground.copy(alpha = 0.85f),
                            0.2f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to FinStreamColors.OverlayGradientEnd,
                        ),
                    ),
                ),
        )
    }
}

@Composable
private fun BlurredBrowseBackdrop(url: String) {
    val context = LocalContext.current
    val useComposeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var blurFailed by remember(url) { mutableStateOf(false) }
    val sizedRequest = remember(url) {
        ImageRequest.Builder(context)
            .data(url)
            .size(BackdropDecodeWidthPx, BackdropDecodeHeightPx)
            .build()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Single image request: blur path OR plain fallback — never both at once.
        when {
            blurFailed -> {
                PlainScaledBackdrop(url = url)
            }
            useComposeBlur -> {
                SubcomposeAsyncImage(
                    model = sizedRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = scaledBackdropModifier().blur(BackdropBlurRadius),
                    error = {
                        blurFailed = true
                    },
                )
            }
            else -> {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(url)
                        .size(BackdropDecodeWidthPx, BackdropDecodeHeightPx)
                        .transformations(BlurTransformation(radius = 25f, sampling = 2f))
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = scaledBackdropModifier(),
                    error = {
                        blurFailed = true
                    },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = BackdropDimAlpha)),
        )
    }
}

@Composable
private fun PlainScaledBackdrop(url: String) {
    val context = LocalContext.current
    AsyncImage(
        model = remember(url) {
            ImageRequest.Builder(context)
                .data(url)
                .size(BackdropDecodeWidthPx, BackdropDecodeHeightPx)
                .build()
        },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter,
        modifier = scaledBackdropModifier(),
    )
}

private fun scaledBackdropModifier(): Modifier = Modifier
    .fillMaxSize()
    .graphicsLayer {
        scaleX = BackdropScale
        scaleY = BackdropScale
    }
