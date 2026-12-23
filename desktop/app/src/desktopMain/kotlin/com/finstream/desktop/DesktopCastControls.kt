package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.CastTarget
import com.finstream.shared.repository.RemotePlaybackRepository
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.getKoin

data class DesktopCastSession(
    val sessionId: String,
    val deviceName: String,
    val isPaused: Boolean = false,
)

@Composable
fun DesktopCastIconButton(
    itemId: String,
    startTicks: Long,
    onOpenPicker: (itemId: String, startTicks: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable { onOpenPicker(itemId, startTicks) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Cast,
            contentDescription = S(Strings.StringKey.CAST_TO_DEVICE),
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun DesktopCastPickerDialog(
    itemId: String,
    startTicks: Long,
    onDismiss: () -> Unit,
    onCastStarted: (DesktopCastSession) -> Unit,
) {
    val repository = remember { getKoin().get<RemotePlaybackRepository>() }
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var targets by remember { mutableStateOf<List<CastTarget>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            runCatching { repository.listCastTargets() }
                .onSuccess {
                    targets = it
                    loading = false
                }
                .onFailure {
                    error = Strings.get(Strings.StringKey.CAST_FAILED)
                    loading = false
                }
        }
    }

    LaunchedEffect(itemId) { refresh() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = FinStreamColors.Surface,
            modifier = Modifier.widthIn(min = 320.dp, max = 420.dp),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = S(Strings.StringKey.CAST_TO_DEVICE),
                    style = MaterialTheme.typography.titleLarge,
                    color = FinStreamColors.TextPrimary,
                )
                Spacer(Modifier.height(12.dp))
                when {
                    loading -> {
                        CircularProgressIndicator(
                            color = FinStreamColors.Accent,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(24.dp),
                        )
                    }
                    targets.isEmpty() -> {
                        Text(
                            text = error ?: S(Strings.StringKey.NO_CAST_TARGETS),
                            color = FinStreamColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = S(Strings.StringKey.CAST_SELECT_PROFILE_ON_TV),
                            color = FinStreamColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { refresh() }) {
                            Text(S(Strings.StringKey.RETRY), color = FinStreamColors.Accent)
                        }
                    }
                    else -> {
                        targets.forEach { target ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            loading = true
                                            error = null
                                            runCatching {
                                                repository.playOn(
                                                    targetSessionId = target.sessionId,
                                                    itemId = itemId,
                                                    startPositionTicks = startTicks,
                                                )
                                            }.onSuccess {
                                                onCastStarted(
                                                    DesktopCastSession(
                                                        sessionId = target.sessionId,
                                                        deviceName = target.deviceName,
                                                    ),
                                                )
                                                onDismiss()
                                            }.onFailure {
                                                error = Strings.get(Strings.StringKey.CAST_FAILED)
                                                loading = false
                                            }
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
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
                        error?.let {
                            Text(
                                text = it,
                                color = FinStreamColors.Accent,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss) {
                    Text(S(Strings.StringKey.BACK), color = FinStreamColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
fun DesktopCastBar(
    session: DesktopCastSession,
    onSessionChange: (DesktopCastSession?) -> Unit,
) {
    val repository = remember { getKoin().get<RemotePlaybackRepository>() }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(FinStreamColors.Surface.copy(alpha = 0.95f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Cast,
                    contentDescription = null,
                    tint = FinStreamColors.Accent,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = S(Strings.StringKey.CASTING_TO).format(session.deviceName),
                    color = FinStreamColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (session.isPaused) {
                        S(Strings.StringKey.PLAY)
                    } else {
                        S(Strings.StringKey.PAUSE)
                    },
                    color = FinStreamColors.Accent,
                    modifier = Modifier.clickable {
                        scope.launch {
                            runCatching {
                                if (session.isPaused) repository.unpause(session.sessionId)
                                else repository.pause(session.sessionId)
                            }.onSuccess {
                                onSessionChange(session.copy(isPaused = !session.isPaused))
                            }
                        }
                    },
                )
                Text(
                    text = S(Strings.StringKey.CAST_STOP),
                    color = FinStreamColors.TextSecondary,
                    modifier = Modifier.clickable {
                        scope.launch {
                            runCatching { repository.stop(session.sessionId) }
                            onSessionChange(null)
                        }
                    },
                )
            }
        }
    }
}
