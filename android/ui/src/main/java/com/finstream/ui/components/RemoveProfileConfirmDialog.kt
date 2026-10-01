package com.finstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

@Composable
fun RemoveProfileConfirmDialog(
    visible: Boolean,
    profileName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    useTvLayout: Boolean = false,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    if (useTvLayout) {
        TvRemoveProfileConfirmDialog(
            profileName = profileName,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            isLoading = isLoading,
            modifier = modifier,
        )
    } else {
        AlertDialog(
            onDismissRequest = {
                if (!isLoading) onDismiss()
            },
            title = {
                Text(S(Strings.StringKey.REMOVE_PROFILE))
            },
            text = {
                Column {
                    if (profileName.isNotBlank()) {
                        Text(
                            text = profileName,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Text(S(Strings.StringKey.REMOVE_PROFILE_MESSAGE))
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirm, enabled = !isLoading) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(18.dp),
                            strokeWidth = 2.dp,
                            color = FinStreamColors.Accent,
                        )
                    } else {
                        Text(S(Strings.StringKey.REMOVE_PROFILE_CONFIRM))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss, enabled = !isLoading) {
                    Text(S(Strings.StringKey.CANCEL))
                }
            },
        )
    }
}

@Composable
private fun TvRemoveProfileConfirmDialog(
    profileName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val cancelFocusRequester = remember { FocusRequester() }
    val confirmFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { cancelFocusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(FinStreamDimens.CornerMedium))
                .background(FinStreamColors.SurfaceElevated)
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = S(Strings.StringKey.REMOVE_PROFILE),
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
            )
            if (profileName.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = profileName,
                    color = FinStreamColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = S(Strings.StringKey.REMOVE_PROFILE_MESSAGE),
                color = FinStreamColors.TextSecondary,
                fontSize = 16.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                HeroPillButton(
                    text = S(Strings.StringKey.CANCEL),
                    onClick = onDismiss,
                    focusRequester = cancelFocusRequester,
                    onNavigateNext = {
                        runCatching { confirmFocusRequester.requestFocus() }
                        true
                    },
                )
                Spacer(modifier = Modifier.width(16.dp))
                HeroPillButton(
                    text = if (isLoading) "..." else S(Strings.StringKey.REMOVE_PROFILE_CONFIRM),
                    onClick = {
                        if (!isLoading) onConfirm()
                    },
                    focusRequester = confirmFocusRequester,
                    onNavigatePrevious = {
                        runCatching { cancelFocusRequester.requestFocus() }
                        true
                    },
                )
            }
        }
    }
}
