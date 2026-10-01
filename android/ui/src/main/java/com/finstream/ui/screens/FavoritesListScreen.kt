package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.MyListViewModel
import com.finstream.designsystem.components.PosterCard
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.DetailNavigationTarget
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resolveDetailNavigationTarget
import org.koin.androidx.compose.koinViewModel

@Composable
fun FavoritesListScreen(
    onBack: () -> Unit,
    onItemClick: (DetailNavigationTarget) -> Unit,
    showBackButton: Boolean = true,
    useTvLayout: Boolean = false,
    contentEntryFocusRequester: FocusRequester? = null,
    navFocusRequester: FocusRequester? = null,
    viewModel: MyListViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val horizontalPadding = FinStreamDimens.ScreenPadding

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (showBackButton && !useTvLayout) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
            .background(FinStreamColors.Background)
            .padding(horizontal = horizontalPadding, vertical = FinStreamDimens.ScreenPadding),
    ) {
        if (showBackButton) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = S(Strings.StringKey.BACK),
                    tint = FinStreamColors.TextPrimary,
                )
            }
        }
        Text(
            text = S(Strings.StringKey.MY_LIST),
            style = MaterialTheme.typography.headlineLarge,
            color = FinStreamColors.TextPrimary,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FinStreamColors.Accent)
            }
        } else if (state.items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = S(Strings.StringKey.NO_RESULTS), color = FinStreamColors.TextSecondary)
            }
        } else {
            LazyVerticalGrid(columns = GridCells.Adaptive(120.dp)) {
                itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                    PosterCard(
                        title = item.name,
                        imageUrl = viewModel.posterUrl(item),
                        progress = item.partialPlaybackProgress(),
                        onClick = { onItemClick(item.resolveDetailNavigationTarget()) },
                        focusRequester = if (index == 0) contentEntryFocusRequester else null,
                        focusPropertiesBlock = if (index == 0 && navFocusRequester != null) {
                            { left = navFocusRequester }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}
