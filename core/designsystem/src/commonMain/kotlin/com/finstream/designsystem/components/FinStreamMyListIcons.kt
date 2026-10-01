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
import com.finstream.designsystem.resources.icon_add
import com.finstream.designsystem.resources.icon_check
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun FinStreamAddIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    MyListIconImage(
        drawable = Res.drawable.icon_add,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}

@Composable
fun FinStreamCheckIcon(
    modifier: Modifier = Modifier,
    size: Dp,
    tint: Color,
) {
    MyListIconImage(
        drawable = Res.drawable.icon_check,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}

@Composable
private fun MyListIconImage(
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
