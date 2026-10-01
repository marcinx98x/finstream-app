package com.finstream.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.ui.components.JellyfinTrailerPlayer
import com.finstream.ui.components.PlayerImmersiveSystemUiEffect

@Composable
fun TrailerScreen(
    trailerItemId: String,
    title: String,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    PlayerImmersiveSystemUiEffect(statusBarVisible = true)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        JellyfinTrailerPlayer(
            trailerItemId = trailerItemId,
            modifier = Modifier.fillMaxSize(),
            showControls = true,
            useTextureView = true,
        )
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = FinStreamColors.TextPrimary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp),
            )
        }
    }
}
