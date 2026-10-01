package com.finstream.designsystem.theme

import kotlin.test.Test
import kotlin.test.assertTrue

class TvBrowseTileMetricsTest {

    @Test
    fun computesLargerTilesForTypicalTvWidth() {
        val metrics = computeTvBrowseTileMetrics(screenWidthDp = 960f)

        assertTrue(metrics.compactWidth.value in 155f..175f)
        assertTrue(metrics.focusedWidth.value > metrics.compactWidth.value)
        assertTrue(metrics.continueWatchingWidth.value in 310f..340f)
        assertTrue(metrics.continueWatchingHeight.value > metrics.compactHeight.value * 0.5f)
    }

    @Test
    fun tailViewportFitsAboutTwoPointEightCompactTiles() {
        val screenWidth = 960f
        val metrics = computeTvBrowseTileMetrics(screenWidth)
        val sidePadding = FinStreamDimens.ScreenPadding.value
        val spacing = metrics.rowSpacing.value
        val leadWidth = metrics.focusedWidth.value
        val compactWidth = metrics.compactWidth.value
        val tailViewport = screenWidth - (2f * sidePadding) - leadWidth - spacing
        val visibleCompactSlots = tailViewport / (compactWidth + spacing)

        assertTrue(visibleCompactSlots in 2.6f..3.0f)
    }

    @Test
    fun continueWatchingRowFitsAboutTwoPointEightCards() {
        val screenWidth = 960f
        val metrics = computeTvBrowseTileMetrics(screenWidth)
        val sidePadding = FinStreamDimens.ScreenPadding.value
        val spacing = metrics.rowSpacing.value
        val cardWidth = metrics.continueWatchingWidth.value
        val viewport = screenWidth - (2f * sidePadding)
        val visibleCards = viewport / (cardWidth + spacing)

        assertTrue(visibleCards in 2.6f..3.0f)
    }

    @Test
    fun fallsBackForInvalidScreenWidth() {
        val metrics = computeTvBrowseTileMetrics(screenWidthDp = 0f)
        val legacy = legacyTvBrowseTileMetrics()

        assertTrue(metrics.compactWidth == legacy.compactWidth)
        assertTrue(metrics.continueWatchingWidth == legacy.continueWatchingWidth)
    }

    @Test
    fun searchGridVisibleHeightFitsTwoRows() {
        val metrics = computeTvBrowseTileMetrics(screenWidthDp = 960f)
        val height = metrics.searchGridVisibleHeight().value
        val expected = metrics.compactHeight.value * 2f + metrics.rowSpacing.value

        assertTrue(height == expected)
    }

    @Test
    fun searchGridFitsFourColumnsInResultsPanel() {
        val screenWidth = 960f
        val metrics = computeTvBrowseTileMetrics(screenWidth)
        val sidebarWidth = 220f
        val horizontalInsets = FinStreamDimens.ScreenPadding.value * 2f + 16f
        val resultsPanelWidth = screenWidth - sidebarWidth - horizontalInsets
        val gridWidth =
            metrics.compactWidth.value * FinStreamDimens.TvSearchResultsColumns +
                metrics.rowSpacing.value * (FinStreamDimens.TvSearchResultsColumns - 1)

        assertTrue(gridWidth <= resultsPanelWidth)
    }
}
