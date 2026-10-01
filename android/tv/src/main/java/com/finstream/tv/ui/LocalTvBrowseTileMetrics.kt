package com.finstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import com.finstream.designsystem.theme.TvBrowseTileMetrics
import com.finstream.designsystem.theme.computeTvBrowseTileMetrics
import com.finstream.designsystem.theme.legacyTvBrowseTileMetrics

val LocalTvBrowseTileMetrics = compositionLocalOf { legacyTvBrowseTileMetrics() }

@Composable
fun rememberTvBrowseTileMetrics(): TvBrowseTileMetrics {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
    return remember(screenWidthDp) { computeTvBrowseTileMetrics(screenWidthDp) }
}
