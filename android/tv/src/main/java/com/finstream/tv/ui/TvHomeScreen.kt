package com.finstream.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.finstream.android.core.viewmodel.SplashDestination
import com.finstream.android.core.viewmodel.SplashViewModel
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSplashGate(
    onReady: (SplashDestination) -> Unit,
    preferRestoreSession: Boolean = false,
    viewModel: SplashViewModel = koinViewModel(parameters = { parametersOf(preferRestoreSession) }),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.isLoading, state.destination) {
        if (!state.isLoading) {
            onReady(state.destination)
        }
    }

    if (state.isLoading) {
        Box(Modifier.fillMaxSize().background(FinStreamColors.Background)) {
            Text(
                text = S(Strings.StringKey.APP_NAME),
                modifier = Modifier.padding(FinStreamDimens.NavContentPadding),
            )
        }
    }
}
