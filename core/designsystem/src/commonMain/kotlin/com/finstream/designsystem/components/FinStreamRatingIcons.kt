package com.finstream.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.finstream.designsystem.resources.Res
import com.finstream.designsystem.resources.rating_thumb_down
import com.finstream.designsystem.resources.rating_thumb_up
import com.finstream.designsystem.resources.rating_thumb_up_double
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun FinStreamRatingThumbUpIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    contentAlpha: Float = 1f,
) {
    RatingThumbImage(
        drawable = Res.drawable.rating_thumb_up,
        modifier = modifier,
        size = size,
        contentAlpha = contentAlpha,
    )
}

@Composable
fun FinStreamRatingThumbDownIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    contentAlpha: Float = 1f,
) {
    RatingThumbImage(
        drawable = Res.drawable.rating_thumb_down,
        modifier = modifier,
        size = size,
        contentAlpha = contentAlpha,
    )
}

@Composable
fun FinStreamRatingThumbUpDoubleIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    contentAlpha: Float = 1f,
) {
    RatingThumbImage(
        drawable = Res.drawable.rating_thumb_up_double,
        modifier = modifier,
        size = size,
        contentAlpha = contentAlpha,
    )
}

@Composable
private fun RatingThumbImage(
    drawable: DrawableResource,
    modifier: Modifier,
    size: Dp,
    contentAlpha: Float,
) {
    Image(
        painter = painterResource(drawable),
        contentDescription = null,
        modifier = modifier
            .size(size)
            .alpha(contentAlpha),
        contentScale = ContentScale.Fit,
    )
}
