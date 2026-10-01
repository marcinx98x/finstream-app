package com.finstream.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.MetadataLineStyle

@Composable
fun FinStreamMetadataLine(
    parts: List<String>,
    modifier: Modifier = Modifier,
    useLargeText: Boolean = false,
    color: Color? = null,
    maxLines: Int = 2,
    reserveSpaceWhenEmpty: Boolean = false,
) {
    if (parts.isEmpty()) {
        if (!reserveSpaceWhenEmpty) return
        Text(
            text = "",
            style = MetadataLineStyle(large = useLargeText),
            color = color ?: if (useLargeText) FinStreamColors.TextSecondary else FinStreamColors.TextMuted,
            maxLines = maxLines,
            minLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.fillMaxWidth(),
        )
        return
    }
    Text(
        text = parts.filter { it.isNotBlank() }.joinToString(" · "),
        style = MetadataLineStyle(large = useLargeText),
        color = color ?: if (useLargeText) FinStreamColors.TextSecondary else FinStreamColors.TextMuted,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.fillMaxWidth(),
    )
}

fun formatRuntimeMinutes(runTimeTicks: Long?): String? {
    if (runTimeTicks == null || runTimeTicks <= 0) return null
    val minutes = (runTimeTicks / 600_000_000L).toInt()
    if (minutes <= 0) return null
    return "${minutes} min"
}

fun buildMetadataParts(
    year: Int?,
    genres: List<String>,
    runTimeTicks: Long?,
    hdLabel: String? = null,
    extra: String? = null,
): List<String> = buildList {
    year?.let { add(it.toString()) }
    if (genres.isNotEmpty()) add(genres.take(2).joinToString(", "))
    formatRuntimeMinutes(runTimeTicks)?.let { add(it) }
    hdLabel?.let { add(it) }
    extra?.let { add(it) }
}
