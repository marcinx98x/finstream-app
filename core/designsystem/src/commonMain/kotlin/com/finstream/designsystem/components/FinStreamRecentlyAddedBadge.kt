package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

enum class TileBadgeScale {
    Default,
    Tv,
    Tablet,
}

@Composable
fun FinStreamRecentlyAddedBadge(
    label: String,
    modifier: Modifier = Modifier,
    useLargeText: Boolean = false,
) {
    val scale = if (useLargeText) TileBadgeScale.Tv else TileBadgeScale.Default
    FinStreamRecentlyAddedBadge(label = label, modifier = modifier, scale = scale)
}

@Composable
fun FinStreamRecentlyAddedBadge(
    label: String,
    modifier: Modifier = Modifier,
    scale: TileBadgeScale = TileBadgeScale.Default,
) {
    Text(
        text = label,
        color = FinStreamColors.TextPrimary,
        fontSize = when (scale) {
            TileBadgeScale.Default -> 10.sp
            TileBadgeScale.Tv -> 13.sp
            TileBadgeScale.Tablet -> 22.sp
        },
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(
                color = FinStreamColors.SurfaceElevated,
                shape = RoundedCornerShape(FinStreamDimens.TileBadgeCorner),
            )
            .padding(
                horizontal = when (scale) {
                    TileBadgeScale.Default -> 7.dp
                    TileBadgeScale.Tv -> 9.dp
                    TileBadgeScale.Tablet -> 14.dp
                },
                vertical = when (scale) {
                    TileBadgeScale.Default -> 5.dp
                    TileBadgeScale.Tv -> 6.dp
                    TileBadgeScale.Tablet -> 9.dp
                },
            ),
    )
}

@Composable
fun RecentlyAddedBadgeOverlay(
    show: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    useLargeText: Boolean = false,
) {
    val scale = if (useLargeText) TileBadgeScale.Tv else TileBadgeScale.Default
    RecentlyAddedBadgeOverlay(
        show = show,
        label = label,
        modifier = modifier,
        scale = scale,
    )
}

@Composable
fun RecentlyAddedBadgeOverlay(
    show: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    scale: TileBadgeScale = TileBadgeScale.Default,
) {
    if (!show) return
    Box(modifier = modifier.fillMaxSize()) {
        FinStreamRecentlyAddedBadge(
            label = label,
            scale = scale,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = when (scale) {
                        TileBadgeScale.Default -> FinStreamDimens.TileBadgeInset
                        TileBadgeScale.Tv -> FinStreamDimens.TileBadgeInsetLarge
                        TileBadgeScale.Tablet -> FinStreamDimens.TileBadgeInsetTablet
                    },
                    end = when (scale) {
                        TileBadgeScale.Default -> FinStreamDimens.TileBadgeInset
                        TileBadgeScale.Tv -> FinStreamDimens.TileBadgeInsetLarge
                        TileBadgeScale.Tablet -> FinStreamDimens.TileBadgeInsetTablet
                    },
                    bottom = when (scale) {
                        TileBadgeScale.Default -> FinStreamDimens.TileBadgeInset
                        TileBadgeScale.Tv -> FinStreamDimens.TileBadgeInsetLarge
                        TileBadgeScale.Tablet -> FinStreamDimens.TileBadgeInsetTablet
                    },
                ),
        )
    }
}
