package com.finstream.tv.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

@Composable
fun FinStreamTvSearchQueryDisplay(
    query: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = query,
        color = FinStreamColors.TextPrimary,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
    )
}

@Composable
fun FinStreamTvSearchResultsHeader(
    modifier: Modifier = Modifier,
) {
    Text(
        text = S(Strings.StringKey.SEARCH_RECOMMENDATIONS_SUBTITLE),
        color = FinStreamColors.TextSecondary,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
    )
}
