package com.finstream.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.resources.Res
import com.finstream.designsystem.resources.badge_award_winning
import com.finstream.designsystem.resources.badge_megaphone
import com.finstream.designsystem.resources.badge_new
import com.finstream.designsystem.resources.badge_stellar_cast
import com.finstream.designsystem.resources.badge_top10
import com.finstream.designsystem.resources.badge_watch_again
import com.finstream.designsystem.resources.badge_you_will_like
import com.finstream.designsystem.resources.badge_you_will_love
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.model.TileFocusBadge
import com.finstream.shared.model.TileFocusBadgeKind
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val FocusBadgeTextShadow = Shadow(
    color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.75f),
    blurRadius = 4f,
)

fun tileFocusBadgeDrawable(kind: TileFocusBadgeKind): DrawableResource = when (kind) {
    TileFocusBadgeKind.NewEpisode -> Res.drawable.badge_new
    TileFocusBadgeKind.RecentlyAdded -> Res.drawable.badge_megaphone
    TileFocusBadgeKind.Top10 -> Res.drawable.badge_top10
    TileFocusBadgeKind.YouWillLove -> Res.drawable.badge_you_will_love
    TileFocusBadgeKind.YouWillLike -> Res.drawable.badge_you_will_like
    TileFocusBadgeKind.StellarCast -> Res.drawable.badge_stellar_cast
    TileFocusBadgeKind.AwardWinning -> Res.drawable.badge_award_winning
    TileFocusBadgeKind.WatchAgain -> Res.drawable.badge_watch_again
}

@Composable
fun FinStreamTileFocusBadgesOverlay(
    visible: Boolean,
    badges: List<TileFocusBadge>,
    modifier: Modifier = Modifier,
    badgeScale: TileBadgeScale = TileBadgeScale.Tv,
) {
    if (!visible || badges.isEmpty()) return

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomEnd,
    ) {
        FinStreamFocusBadgesRow(
            badges = badges,
            badgeScale = badgeScale,
            modifier = Modifier
                .padding(FinStreamDimens.FocusBadgeInset)
                .widthIn(max = if (badgeScale == TileBadgeScale.Tablet) 336.dp else 256.dp),
        )
    }
}

@Composable
fun FinStreamFocusBadgesRow(
    badges: List<TileFocusBadge>,
    badgeScale: TileBadgeScale = TileBadgeScale.Tv,
    modifier: Modifier = Modifier,
) {
    if (badges.isEmpty()) return

    val fontSize = focusBadgeFontSize(badgeScale)
    val iconTextSpacing = focusBadgeIconTextSpacing(badgeScale)
    val iconSize = focusBadgeIconSize(badgeScale)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(FinStreamDimens.FocusBadgeSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        badges.forEach { badge ->
            FinStreamFocusBadge(
                label = badge.label,
                fontSize = fontSize,
                iconTextSpacing = iconTextSpacing,
                iconSize = iconSize,
                badgeScale = badgeScale,
                leading = { BadgeLeadingIcon(tileFocusBadgeDrawable(badge.kind), iconSize) },
            )
        }
    }
}

private fun focusBadgeFontSize(badgeScale: TileBadgeScale) = when (badgeScale) {
    TileBadgeScale.Tablet -> 13.sp
    TileBadgeScale.Tv -> 10.sp
    TileBadgeScale.Default -> 11.sp
}

private fun focusBadgeIconTextSpacing(badgeScale: TileBadgeScale): Dp = when (badgeScale) {
    TileBadgeScale.Tablet -> 6.dp
    TileBadgeScale.Tv -> 5.dp
    TileBadgeScale.Default -> 4.dp
}

private fun focusBadgeIconSize(badgeScale: TileBadgeScale): Dp = when (badgeScale) {
    TileBadgeScale.Tablet -> FinStreamDimens.FocusBadgeIconSizeTablet
    TileBadgeScale.Tv -> FinStreamDimens.FocusBadgeIconSizeTv
    TileBadgeScale.Default -> FinStreamDimens.FocusBadgeIconSizeDefault
}

private fun focusBadgePaddingHorizontal(badgeScale: TileBadgeScale): Dp = when (badgeScale) {
    TileBadgeScale.Tablet -> FinStreamDimens.FocusBadgePaddingHTablet
    TileBadgeScale.Tv -> FinStreamDimens.FocusBadgePaddingHTv
    TileBadgeScale.Default -> FinStreamDimens.FocusBadgePaddingHDefault
}

private fun focusBadgePaddingVertical(badgeScale: TileBadgeScale): Dp = when (badgeScale) {
    TileBadgeScale.Tablet -> FinStreamDimens.FocusBadgePaddingVTablet
    TileBadgeScale.Tv -> FinStreamDimens.FocusBadgePaddingVTv
    TileBadgeScale.Default -> FinStreamDimens.FocusBadgePaddingVDefault
}

@Composable
private fun BadgeLeadingIcon(
    drawable: DrawableResource,
    iconSize: Dp,
) {
    Box(
        modifier = Modifier.size(iconSize),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(drawable),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun FinStreamFocusBadge(
    label: String,
    fontSize: TextUnit,
    iconTextSpacing: Dp,
    iconSize: Dp,
    badgeScale: TileBadgeScale,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .background(
                color = FinStreamColors.FocusBadgeBackground,
                shape = RoundedCornerShape(FinStreamDimens.FocusBadgeCorner),
            )
            .padding(
                horizontal = focusBadgePaddingHorizontal(badgeScale),
                vertical = focusBadgePaddingVertical(badgeScale),
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(iconTextSpacing),
    ) {
        Box(modifier = Modifier.size(iconSize), contentAlignment = Alignment.Center) {
            leading()
        }
        Text(
            text = label,
            color = FinStreamColors.TextPrimary,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = androidx.compose.ui.text.TextStyle(shadow = FocusBadgeTextShadow),
        )
    }
}

@Composable
fun WatchAgainBadgeOverlay(
    show: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    badgeScale: TileBadgeScale = TileBadgeScale.Tv,
) {
    if (!show) return

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomEnd,
    ) {
        FinStreamFocusBadgesRow(
            badges = listOf(TileFocusBadge(TileFocusBadgeKind.WatchAgain, label)),
            badgeScale = badgeScale,
            modifier = Modifier
                .padding(FinStreamDimens.FocusBadgeInset)
                .widthIn(max = if (badgeScale == TileBadgeScale.Tablet) 336.dp else 256.dp),
        )
    }
}

@Composable
fun BrowseTileBadgeLayer(
    badges: List<TileFocusBadge>,
    modifier: Modifier = Modifier,
    badgeScale: TileBadgeScale = TileBadgeScale.Tv,
    showWatchAgainOnly: Boolean = false,
    watchAgainLabel: String = "",
    showFocusBadges: Boolean = false,
) {
    when {
        showWatchAgainOnly -> {
            WatchAgainBadgeOverlay(
                show = true,
                label = watchAgainLabel,
                badgeScale = badgeScale,
                modifier = modifier,
            )
        }
        showFocusBadges -> {
            FinStreamTileFocusBadgesOverlay(
                visible = true,
                badges = badges,
                badgeScale = badgeScale,
                modifier = modifier,
            )
        }
    }
}
