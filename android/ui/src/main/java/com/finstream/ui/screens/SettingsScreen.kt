package com.finstream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.SettingsViewModel
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.ui.components.PlaybackSettingsSection
import com.finstream.ui.components.ServerConnectionTestRow
import com.finstream.ui.components.UpdateSettingsSection
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onServerChanged: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.checkForUpdate()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .background(FinStreamColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(FinStreamDimens.ScreenPadding),
    ) {
        Text(
            text = S(Strings.StringKey.SETTINGS),
            style = MaterialTheme.typography.headlineMedium,
            color = FinStreamColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = state.serverUrl,
            onValueChange = viewModel::updateServerUrl,
            label = { Text(S(Strings.StringKey.SERVER_URL)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        ServerConnectionTestRow(
            testResult = state.serverTestResult,
            onTest = viewModel::testServerConnection,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = state.allowInsecure,
                onCheckedChange = viewModel::updateAllowInsecure,
            )
            Text(
                text = S(Strings.StringKey.ALLOW_INSECURE),
                color = FinStreamColors.TextSecondary,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = S(Strings.StringKey.APP_LANGUAGE),
            style = MaterialTheme.typography.titleMedium,
            color = FinStreamColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            FinStreamAccentButton(
                text = S(Strings.StringKey.LANGUAGE_POLISH),
                onClick = {
                    viewModel.updateAppLanguage(com.finstream.shared.i18n.AppLanguage.POLISH)
                },
                modifier = Modifier.weight(1f),
            )
            FinStreamAccentButton(
                text = S(Strings.StringKey.LANGUAGE_ENGLISH),
                onClick = {
                    viewModel.updateAppLanguage(com.finstream.shared.i18n.AppLanguage.ENGLISH)
                },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = when (state.appLanguage) {
                com.finstream.shared.i18n.AppLanguage.POLISH -> S(Strings.StringKey.LANGUAGE_POLISH)
                com.finstream.shared.i18n.AppLanguage.ENGLISH -> S(Strings.StringKey.LANGUAGE_ENGLISH)
            },
            color = FinStreamColors.TextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(modifier = Modifier.height(20.dp))
        PlaybackSettingsSection(
            maxResolution = state.maxResolution,
            playbackMode = state.playbackMode,
            defaultAudioLanguage = state.defaultAudioLanguage,
            defaultSubtitlePreference = state.defaultSubtitlePreference,
            autoplayNextEpisode = state.autoplayNextEpisode,
            startupIntroEnabled = state.startupIntroEnabled,
            videoEngine = state.videoEngine,
            onVideoEngineChange = viewModel::updateVideoEngine,
            audioLeveling = state.audioLeveling,
            onAudioLevelingChange = viewModel::updateAudioLeveling,
            decoderBlocklistCount = state.decoderBlocklistCount,
            onClearDecoderBlocklist = viewModel::clearDecoderBlocklist,
            onMaxResolutionChange = viewModel::updateMaxResolution,
            onPlaybackModeChange = viewModel::updatePlaybackMode,
            onDefaultAudioLanguageChange = viewModel::updateDefaultAudioLanguage,
            onDefaultSubtitlePreferenceChange = viewModel::updateDefaultSubtitlePreference,
            onAutoplayNextEpisodeChange = viewModel::updateAutoplayNextEpisode,
            onStartupIntroEnabledChange = viewModel::updateStartupIntroEnabled,
        )
        Spacer(modifier = Modifier.height(24.dp))
        UpdateSettingsSection(
            localVersionName = state.localVersionName,
            updateStatus = state.updateStatus,
            onCheckForUpdate = viewModel::checkForUpdate,
            onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(context) },
        )
        state.error?.let { error ->
            Text(
                text = error,
                color = FinStreamColors.Accent,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        if (state.settingsSaved) {
            Text(
                text = S(Strings.StringKey.SETTINGS_SAVED),
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        if (state.isLoading) {
            CircularProgressIndicator(color = FinStreamColors.Accent)
        } else {
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                FinStreamAccentButton(
                    text = S(Strings.StringKey.SAVE),
                    onClick = { viewModel.save(onServerChanged) },
                )
                FinStreamAccentButton(
                    text = S(Strings.StringKey.BACK),
                    onClick = onBack,
                )
            }
        }
    }
}
