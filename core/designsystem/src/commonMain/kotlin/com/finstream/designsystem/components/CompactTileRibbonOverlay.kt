package com.finstream.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.resources.Res
import com.finstream.designsystem.resources.badge_top10
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.model.CompactTileRibbon
import org.jetbrains.compose.resources.painterResource

@Composable
fun CompactTileRibbonOverlay(
    ribbon: CompactTileRibbon?,
    modifier: Modifier = Modifier,
    scale: TileBadgeScale = TileBadgeScale.Tv,
    bottomExtraPadding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    if (ribbon == null) return
    Box(modifier = modifier.fillMaxSize()) {
        CompactTileRibbonBadge(
            ribbon = ribbon,
            scale = scale,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = FinStreamDimens.TileBadgeInset,
                    end = FinStreamDimens.TileBadgeInset,
                    bottom = bottomExtraPadding + when (scale) {
                        TileBadgeScale.Default -> FinStreamDimens.TileBadgeInset
                        TileBadgeScale.Tv -> FinStreamDimens.TileBadgeInsetLarge
                        TileBadgeScale.Tablet -> FinStreamDimens.TileBadgeInsetTablet
                    },
                ),
        )
    }
}

@Composable
fun CompactTileRibbonBadge(
    ribbon: CompactTileRibbon,
    modifier: Modifier = Modifier,
    scale: TileBadgeScale = TileBadgeScale.Tv,
) {
    val fontSize = when (scale) {
        TileBadgeScale.Default -> 10.sp
        TileBadgeScale.Tv -> 12.sp
        TileBadgeScale.Tablet -> 18.sp
    }
    val iconSize = when (scale) {
        TileBadgeScale.Default -> 14.dp
        TileBadgeScale.Tv -> 16.dp
        TileBadgeScale.Tablet -> 22.dp
    }
    val horizontalPadding = when (scale) {
        TileBadgeScale.Default -> 7.dp
        TileBadgeScale.Tv -> 8.dp
        TileBadgeScale.Tablet -> 12.dp
    }
    val verticalPadding = when (scale) {
        TileBadgeScale.Default -> 4.dp
        TileBadgeScale.Tv -> 5.dp
        TileBadgeScale.Tablet -> 7.dp
    }
    val label = when (ribbon) {
        is CompactTileRibbon.Top10 -> ribbon.label
        is CompactTileRibbon.Text -> ribbon.label
    }

    Row(
        modifier = modifier
            .background(
                color = FinStreamColors.SurfaceElevated.copy(alpha = 0.6f),
                shape = RoundedCornerShape(FinStreamDimens.TileBadgeCorner),
            )
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (ribbon is CompactTileRibbon.Top10) {
            Image(
                painter = painterResource(Res.drawable.badge_top10),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                contentScale = ContentScale.Fit,
            )
        }
        Text(
            text = label,
            color = FinStreamColors.TextPrimary,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
