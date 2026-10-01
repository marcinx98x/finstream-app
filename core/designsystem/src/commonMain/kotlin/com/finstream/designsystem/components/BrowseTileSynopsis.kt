package com.finstream.designsystem.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.finstream.designsystem.theme.BrowseTileSynopsisStyle
import com.finstream.designsystem.theme.FinStreamColors

@Composable
fun BrowseTileSynopsis(
    overview: String?,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
    minLines: Int = 1,
    useLargeText: Boolean = false,
    reserveSpaceWhenEmpty: Boolean = false,
) {
    if (overview.isNullOrBlank()) {
        if (!reserveSpaceWhenEmpty) return
        Text(
            text = "",
            style = BrowseTileSynopsisStyle(large = useLargeText),
            color = FinStreamColors.TextMuted,
            maxLines = maxLines,
            minLines = minLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
        return
    }

    Text(
        text = overview,
        style = BrowseTileSynopsisStyle(large = useLargeText),
        color = FinStreamColors.TextMuted,
        maxLines = maxLines,
        minLines = minLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
