package com.finstream.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.finstream.designsystem.resources.Res
import com.finstream.designsystem.resources.icon_download
import com.finstream.designsystem.resources.icon_pause
import com.finstream.designsystem.resources.icon_play
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun FinStreamPlayIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    MediaIconImage(
        drawable = Res.drawable.icon_play,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}

@Composable
fun FinStreamPauseIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    MediaIconImage(
        drawable = Res.drawable.icon_pause,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}

@Composable
fun FinStreamDownloadIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    MediaIconImage(
        drawable = Res.drawable.icon_download,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}

@Composable
private fun MediaIconImage(
    drawable: DrawableResource,
    modifier: Modifier,
    size: Dp,
    tint: Color,
) {
    Image(
        painter = painterResource(drawable),
        contentDescription = null,
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(tint),
    )
}
