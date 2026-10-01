package com.finstream.designsystem.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

data class TvBrowseTileMetrics(
    val compactWidth: Dp,
    val compactHeight: Dp,
    val focusedWidth: Dp,
    val continueWatchingWidth: Dp,
    val continueWatchingHeight: Dp,
    val rowSpacing: Dp,
)

fun legacyTvBrowseTileMetrics(): TvBrowseTileMetrics = TvBrowseTileMetrics(
    compactWidth = FinStreamDimens.TvBrowsePosterWidth,
    compactHeight = FinStreamDimens.TvBrowsePosterHeight,
    focusedWidth = FinStreamDimens.TvBrowseFocusedWidth,
    continueWatchingWidth = FinStreamDimens.ContinueWatchingCardWidth,
    continueWatchingHeight = FinStreamDimens.ContinueWatchingCardHeight,
    rowSpacing = FinStreamDimens.TvBrowsePosterRowSpacing,
)

fun computeTvBrowseTileMetrics(screenWidthDp: Float): TvBrowseTileMetrics {
    if (screenWidthDp <= 0f) {
        return legacyTvBrowseTileMetrics()
    }

    val sidePadding = FinStreamDimens.ScreenPadding.value
    val rowSpacing = FinStreamDimens.TvBrowsePosterRowSpacing.value
    val tailVisibleSlots = FinStreamDimens.TvBrowseTailVisibleSlots
    val leadRatio = FinStreamDimens.TvBrowseLeadToCompactRatio
    val posterAspect = FinStreamDimens.TvBrowsePosterAspectRatio
    val cwAspect = FinStreamDimens.ContinueWatchingCardAspectRatio

    val available = screenWidthDp - (2f * sidePadding) - rowSpacing
    val compactWidth = max(
        80f,
        (available - rowSpacing * (tailVisibleSlots + 1f)) / (leadRatio + tailVisibleSlots),
    )
    val focusedWidth = compactWidth * leadRatio
    val compactHeight = compactWidth * posterAspect

    val cwAvailable = screenWidthDp - (2f * sidePadding)
    val continueWatchingWidth = max(
        120f,
        (cwAvailable - rowSpacing * tailVisibleSlots) / tailVisibleSlots,
    )
    val continueWatchingHeight = continueWatchingWidth * cwAspect

    return TvBrowseTileMetrics(
        compactWidth = compactWidth.dp,
        compactHeight = compactHeight.dp,
        focusedWidth = focusedWidth.dp,
        continueWatchingWidth = continueWatchingWidth.dp,
        continueWatchingHeight = continueWatchingHeight.dp,
        rowSpacing = FinStreamDimens.TvBrowsePosterRowSpacing,
    )
}

fun TvBrowseTileMetrics.searchGridVisibleHeight(
    visibleRows: Int = FinStreamDimens.TvSearchVisibleRows,
): Dp = compactHeight * visibleRows + rowSpacing * (visibleRows - 1)
