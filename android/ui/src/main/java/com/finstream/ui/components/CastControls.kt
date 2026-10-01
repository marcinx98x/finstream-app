package com.finstream.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.CastViewModel
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import org.koin.androidx.compose.koinViewModel

@Composable
private fun activityCastViewModel(): CastViewModel {
    val activity = LocalContext.current as ComponentActivity
    return koinViewModel(viewModelStoreOwner = activity)
}

@Composable
fun CastIconButton(
    itemId: String,
    startTicks: Long,
    modifier: Modifier = Modifier,
    castViewModel: CastViewModel = activityCastViewModel(),
) {
    IconButton(
        onClick = { castViewModel.openCastSheet(itemId, startTicks) },
        modifier = modifier,
    ) {
        Icon(
            imageVector = Icons.Default.Cast,
            contentDescription = S(Strings.StringKey.CAST_TO_DEVICE),
            tint = FinStreamColors.TextPrimary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastOverlayHost(castViewModel: CastViewModel = activityCastViewModel()) {
    val state by castViewModel.uiState.collectAsState()
    if (state.isSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = castViewModel::closeCastSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = FinStreamColors.Surface,
        ) {
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text(
                    text = S(Strings.StringKey.CAST_TO_DEVICE),
                    style = MaterialTheme.typography.titleLarge,
                    color = FinStreamColors.TextPrimary,
                )
                Spacer(Modifier.height(12.dp))
                when {
                    state.isLoadingTargets -> {
                        CircularProgressIndicator(
                            Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(24.dp),
                            color = FinStreamColors.Accent,
                        )
                    }
                    state.targets.isEmpty() -> {
                        Text(
                            text = state.error ?: S(Strings.StringKey.NO_CAST_TARGETS),
                            color = FinStreamColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = S(Strings.StringKey.CAST_SELECT_PROFILE_ON_TV),
                            color = FinStreamColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = castViewModel::refreshTargets) {
                            Text(S(Strings.StringKey.RETRY), color = FinStreamColors.Accent)
                        }
                    }
                    else -> {
                        LazyColumn {
                            items(state.targets, key = { it.sessionId }) { target ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { castViewModel.castTo(target) }
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tv,
                                        contentDescription = null,
                                        tint = FinStreamColors.TextPrimary,
                                    )
                                    Column {
                                        Text(
                                            text = target.deviceName,
                                            color = FinStreamColors.TextPrimary,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        target.userName?.let {
                                            Text(
                                                text = it,
                                                color = FinStreamColors.TextMuted,
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        state.error?.let { message ->
                            Text(
                                text = message,
                                color = FinStreamColors.Accent,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    val deviceName = state.activeDeviceName
    val sessionId = state.activeSessionId
    if (deviceName != null && sessionId != null) {
        Surface(
            color = FinStreamColors.Surface.copy(alpha = 0.95f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Cast, contentDescription = null, tint = FinStreamColors.Accent)
                    Text(
                        text = S(Strings.StringKey.CASTING_TO).format(deviceName),
                        color = FinStreamColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                    )
                }
                Row {
                    IconButton(onClick = castViewModel::toggleRemotePause) {
                        Icon(
                            imageVector = if (state.isRemotePaused) {
                                Icons.Default.PlayArrow
                            } else {
                                Icons.Default.Pause
                            },
                            contentDescription = null,
                            tint = FinStreamColors.TextPrimary,
                        )
                    }
                    IconButton(onClick = castViewModel::stopCast) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = S(Strings.StringKey.CAST_STOP),
                            tint = FinStreamColors.TextPrimary,
                        )
                    }
                    IconButton(onClick = castViewModel::stopCast) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = FinStreamColors.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
