package com.finstream.tv.screensaver

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.repository.ScreensaverSlide
import kotlinx.coroutines.delay
import java.util.Date

private const val SLIDE_DURATION_MS = 12_000L
private const val CROSSFADE_MS = 1_500
private const val KEN_BURNS_ZOOM = 0.12f
private val KenBurnsPan = 36.dp
/** After this long the screen may dim or power off per the TV's own settings. */
private const val KEEP_SCREEN_ON_MAX_MS = 2 * 60 * 60 * 1000L

@Composable
fun TvScreensaver(
    loadSlides: suspend () -> List<ScreensaverSlide>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var slides by remember { mutableStateOf<List<ScreensaverSlide>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }

    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(view) {
        delay(KEEP_SCREEN_ON_MAX_MS)
        view.keepScreenOn = false
    }

    LaunchedEffect(Unit) {
        slides = runCatching { loadSlides() }.getOrDefault(emptyList())
    }

    LaunchedEffect(slides) {
        if (slides.size < 2) return@LaunchedEffect
        val imageLoader = SingletonImageLoader.get(context)
        while (true) {
            delay(SLIDE_DURATION_MS)
            val next = (index + 1) % slides.size
            // Wait for the next picture so the crossfade never fades into an empty frame.
            imageLoader.execute(ImageRequest.Builder(context).data(slides[next].backdropUrl).build())
            slides[next].logoUrl?.let { logo ->
                imageLoader.execute(ImageRequest.Builder(context).data(logo).build())
            }
            index = next
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (slides.isNotEmpty()) {
            Crossfade(
                targetState = index.coerceIn(0, slides.lastIndex),
                animationSpec = tween(CROSSFADE_MS),
                label = "screensaverSlide",
            ) { slideIndex ->
                ScreensaverSlideView(slide = slides[slideIndex], panRight = slideIndex % 2 == 0)
            }
        }
        ScreensaverClock(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 40.dp, end = 56.dp),
        )
    }
}

@Composable
private fun ScreensaverSlideView(slide: ScreensaverSlide, panRight: Boolean) {
    val progress = remember { Animatable(0f) }
    val panPx = with(LocalDensity.current) { KenBurnsPan.toPx() }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = (SLIDE_DURATION_MS + CROSSFADE_MS * 2).toInt(),
                easing = LinearEasing,
            ),
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        AsyncImage(
            model = slide.backdropUrl,
            contentDescription = slide.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    val scale = 1f + KEN_BURNS_ZOOM * p
                    scaleX = scale
                    scaleY = scale
                    translationX = (if (panRight) 1f else -1f) * panPx * (p - 0.5f)
                },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.25f to Color.Transparent,
                        0.6f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.8f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 56.dp, bottom = 48.dp)
                .fillMaxWidth(0.45f),
        ) {
            if (slide.logoUrl != null) {
                AsyncImage(
                    model = slide.logoUrl,
                    contentDescription = slide.title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .heightIn(max = 140.dp),
                )
            } else {
                Text(
                    text = slide.title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            val meta = listOfNotNull(slide.year?.toString()) + slide.genres
            if (meta.isNotEmpty()) {
                Text(
                    text = meta.joinToString("  •  "),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ScreensaverClock(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L)
        }
    }
    val timeFormat = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Text(
            text = timeFormat.format(Date(now)),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Light,
            color = Color.White,
        )
        Text(
            text = "FinStream",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = FinStreamColors.Accent,
        )
    }
}
