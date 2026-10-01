package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(FinStreamDimens.TileCorner))
            .background(FinStreamColors.SurfaceElevated),
    )
}

@Composable
fun HomeSkeleton(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().background(FinStreamColors.Background)) {
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(FinStreamDimens.HeroHeight),
        )
    }
}

@Composable
fun BrowseCategoryShellRow(
    title: String,
    modifier: Modifier = Modifier,
    posterWidth: Dp = FinStreamDimens.PosterWidth,
    posterHeight: Dp = FinStreamDimens.PosterHeight,
    placeholderCount: Int = 6,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = FinStreamDimens.RowSpacing),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = FinStreamColors.TextPrimary,
            modifier = Modifier.padding(
                start = FinStreamDimens.ScreenPadding,
                bottom = 8.dp,
            ),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(FinStreamDimens.PosterRowSpacing),
            modifier = Modifier.padding(horizontal = FinStreamDimens.ScreenPadding),
        ) {
            repeat(placeholderCount) {
                SkeletonBox(
                    modifier = Modifier
                        .width(posterWidth)
                        .height(posterHeight),
                )
            }
        }
    }
}
