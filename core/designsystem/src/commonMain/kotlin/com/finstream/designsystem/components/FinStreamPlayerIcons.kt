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
import com.finstream.designsystem.resources.player_icon_back
import com.finstream.designsystem.resources.player_icon_next_episode
import com.finstream.designsystem.resources.player_icon_restart
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun FinStreamPlayerBackIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    PlayerIconImage(
        drawable = Res.drawable.player_icon_back,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}

@Composable
fun FinStreamPlayerRestartIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    PlayerIconImage(
        drawable = Res.drawable.player_icon_restart,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}

@Composable
fun FinStreamPlayerNextEpisodeIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    PlayerIconImage(
        drawable = Res.drawable.player_icon_next_episode,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}

@Composable
private fun PlayerIconImage(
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
