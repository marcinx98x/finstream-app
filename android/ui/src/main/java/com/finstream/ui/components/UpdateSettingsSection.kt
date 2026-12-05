package com.finstream.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.finstream.android.core.update.AppUpdateUiStatus
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

@Composable
fun UpdateSettingsSection(
    localVersionName: String,
    updateStatus: AppUpdateUiStatus,
    onCheckForUpdate: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    modifier: Modifier = Modifier,
    useTvLayout: Boolean = false,
    actionFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(
            if (useTvLayout) FinStreamDimens.TvSettingsContentWidthFraction else 1f,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!useTvLayout) {
            Text(
                text = S(Strings.StringKey.SETTINGS_TAB_UPDATE),
                style = MaterialTheme.typography.titleMedium,
                color = FinStreamColors.TextPrimary,
            )
        }
        Text(
            text = S(Strings.StringKey.UPDATE_CURRENT).format(localVersionName.ifBlank { "—" }),
            color = FinStreamColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )

        when (val status = updateStatus) {
            AppUpdateUiStatus.Idle -> Unit
            AppUpdateUiStatus.Checking -> {
                Text(
                    text = S(Strings.StringKey.UPDATE_CHECKING),
                    color = FinStreamColors.TextSecondary,
                )
            }
            AppUpdateUiStatus.UpToDate -> {
                Text(
                    text = S(Strings.StringKey.UPDATE_UP_TO_DATE),
                    color = FinStreamColors.TextSecondary,
                )
            }
            is AppUpdateUiStatus.Available -> {
                Text(
                    text = S(Strings.StringKey.UPDATE_AVAILABLE).format(status.info.versionName),
                    color = FinStreamColors.TextPrimary,
                )
                if (status.info.changelog.isNotBlank()) {
                    Text(
                        text = "${S(Strings.StringKey.UPDATE_CHANGELOG)}: ${status.info.changelog}",
                        color = FinStreamColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            is AppUpdateUiStatus.Downloading -> {
                Text(
                    text = S(Strings.StringKey.UPDATE_DOWNLOADING).format(status.progressPercent),
                    color = FinStreamColors.TextSecondary,
                )
                LinearProgressIndicator(
                    progress = { status.progressPercent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = FinStreamColors.Accent,
                    trackColor = FinStreamColors.SurfaceElevated,
                )
            }
            is AppUpdateUiStatus.ReadyToInstall -> {
                Text(
                    text = S(Strings.StringKey.UPDATE_AVAILABLE).format(status.info.versionName),
                    color = FinStreamColors.TextPrimary,
                )
            }
            is AppUpdateUiStatus.PermissionNeeded -> {
                Text(
                    text = S(Strings.StringKey.UPDATE_PERMISSION_NEEDED),
                    color = FinStreamColors.Accent,
                )
            }
            is AppUpdateUiStatus.Error -> {
                Text(
                    text = status.message,
                    color = FinStreamColors.Accent,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        val showInstall = when (updateStatus) {
            is AppUpdateUiStatus.Available,
            is AppUpdateUiStatus.ReadyToInstall,
            is AppUpdateUiStatus.PermissionNeeded -> true
            else -> false
        }
        val showCheck = when (updateStatus) {
            AppUpdateUiStatus.Idle,
            AppUpdateUiStatus.UpToDate,
            is AppUpdateUiStatus.Error -> true
            else -> false
        }
        val busyLabel = when (updateStatus) {
            is AppUpdateUiStatus.Downloading ->
                S(Strings.StringKey.UPDATE_DOWNLOADING).format(updateStatus.progressPercent)
            AppUpdateUiStatus.Checking -> S(Strings.StringKey.UPDATE_CHECKING)
            else -> null
        }
        val label = busyLabel ?: when {
            showInstall -> S(Strings.StringKey.UPDATE_INSTALL)
            showCheck -> S(Strings.StringKey.UPDATE_CHECK)
            else -> null
        }
        if (label != null) {
            val onClick: () -> Unit = when {
                busyLabel != null -> ({})
                showInstall -> onDownloadAndInstall
                else -> onCheckForUpdate
            }
            if (useTvLayout) {
                HeroPillButton(
                    text = label,
                    onClick = onClick,
                    focusRequester = actionFocusRequester,
                    focusPropertiesBlock = {
                        if (upFocusRequester != null) up = upFocusRequester
                        if (downFocusRequester != null) down = downFocusRequester
                    },
                )
            } else if (busyLabel == null) {
                FinStreamAccentButton(
                    text = label,
                    onClick = onClick,
                    focusRequester = actionFocusRequester,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
