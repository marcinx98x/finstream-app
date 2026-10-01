package com.finstream.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.finstream.designsystem.theme.FinStreamColors
import kotlinx.coroutines.delay

private const val STINGER_HOLD_MS = 2_000L

@Composable
fun TvIntroStingerScreen(
    onFinished: () -> Unit,
) {
    val latestOnFinished by rememberUpdatedState(onFinished)

    BackHandler(enabled = true) {
        // Stinger cannot be skipped; also block exiting the app with Back.
    }

    LaunchedEffect(Unit) {
        delay(STINGER_HOLD_MS)
        latestOnFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = FinStreamColors.Accent)
    }
}
