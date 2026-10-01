package com.finstream.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.theme.FinStreamColors

@Composable
fun FinStreamWatchedBadge(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(Color(0xCC000000), CircleShape)
            .border(1.dp, FinStreamColors.TextPrimary.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "✓",
            color = FinStreamColors.TextPrimary,
            fontSize = (size.value * 0.5f).sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun PosterPlaybackIndicator(
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    if (progress == null || progress !in 0.01f..0.99f) return
    Box(modifier = modifier.fillMaxSize()) {
        FinStreamProgressBar(
            progress = progress,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
