package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.components.FinStreamSecondaryButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.i18n.AppLanguage
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.TrailerRepository
import com.finstream.shared.settings.AppSettingsStorage
import org.koin.java.KoinJavaComponent.getKoin

@Composable
fun DesktopSettingsScreen(
    onBack: () -> Unit,
    onServerChanged: () -> Unit,
    onExitForInstall: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val controller = remember {
        DesktopSettingsController(
            scope = scope,
            authRepository = getKoin().get<AuthRepository>(),
            appSettingsStorage = getKoin().get<AppSettingsStorage>(),
            libraryRepository = getKoin().get<LibraryRepository>(),
            browseSnapshotCache = getKoin().get<BrowseSnapshotCache>(),
            trailerRepository = getKoin().get<TrailerRepository>(),
        )
    }
    val language by Strings.languageFlow.collectAsState()
    val state = controller.uiState

    LaunchedEffect(Unit) {
        controller.load()
        controller.checkForUpdate()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onBack()
                    true
                } else {
                    false
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
    ) {
        Text(
            text = S(Strings.StringKey.SETTINGS),
            style = MaterialTheme.typography.headlineMedium,
            color = FinStreamColors.TextPrimary,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = state.serverUrl,
            onValueChange = controller::updateServerUrl,
            label = { Text(S(Strings.StringKey.SERVER_URL)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        DesktopServerTestRow(
            testResult = state.serverTestResult,
            language = language,
            onTest = controller::testServerConnection,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = state.allowInsecure,
                onCheckedChange = controller::updateAllowInsecure,
            )
            Text(
                text = S(Strings.StringKey.ALLOW_INSECURE),
                color = FinStreamColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = S(Strings.StringKey.APP_LANGUAGE),
            style = MaterialTheme.typography.titleMedium,
            color = FinStreamColors.TextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinStreamAccentButton(
                text = S(Strings.StringKey.LANGUAGE_POLISH),
                onClick = { controller.updateAppLanguage(AppLanguage.POLISH) },
                modifier = Modifier.weight(1f),
            )
            FinStreamAccentButton(
                text = S(Strings.StringKey.LANGUAGE_ENGLISH),
                onClick = { controller.updateAppLanguage(AppLanguage.ENGLISH) },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = when (language) {
                AppLanguage.POLISH -> S(Strings.StringKey.LANGUAGE_POLISH)
                AppLanguage.ENGLISH -> S(Strings.StringKey.LANGUAGE_ENGLISH)
            },
            color = FinStreamColors.TextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = S(Strings.StringKey.PLAYBACK_SETTINGS),
            style = MaterialTheme.typography.titleMedium,
            color = FinStreamColors.TextPrimary,
        )
        Text(
            text = S(Strings.StringKey.PLAYBACK_SETTINGS_HELP),
            style = MaterialTheme.typography.bodySmall,
            color = FinStreamColors.TextSecondary,
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        DesktopSettingsOptionRow(
            label = S(Strings.StringKey.STREAMING_QUALITY),
            value = Strings.maxPlaybackResolutionLabel(state.maxResolution),
            language = language,
            onClick = controller::cycleMaxResolution,
        )
        DesktopSettingsOptionRow(
            label = S(Strings.StringKey.PLAYBACK_MODE),
            value = Strings.playbackModeLabel(state.playbackMode),
            language = language,
            onClick = controller::cyclePlaybackMode,
            modifier = Modifier.padding(top = 12.dp),
        )
        DesktopSettingsOptionRow(
            label = S(Strings.StringKey.DEFAULT_AUDIO_LANGUAGE),
            value = Strings.defaultAudioLanguageLabel(state.defaultAudioLanguage),
            language = language,
            onClick = controller::cycleDefaultAudioLanguage,
            modifier = Modifier.padding(top = 12.dp),
        )
        DesktopSettingsOptionRow(
            label = S(Strings.StringKey.DEFAULT_SUBTITLE_PREFERENCE),
            value = Strings.defaultSubtitlePreferenceLabel(state.defaultSubtitlePreference),
            language = language,
            onClick = controller::cycleDefaultSubtitlePreference,
            modifier = Modifier.padding(top = 12.dp),
        )
        DesktopSettingsOptionRow(
            label = S(Strings.StringKey.AUTOPLAY_NEXT_EPISODE),
            value = Strings.autoplayNextEpisodeLabel(state.autoplayNextEpisode),
            language = language,
            onClick = controller::toggleAutoplayNextEpisode,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = S(Strings.StringKey.AUTOPLAY_NEXT_EPISODE_HELP),
            style = MaterialTheme.typography.bodySmall,
            color = FinStreamColors.TextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
        DesktopUpdateSection(
            localVersionName = state.localVersionName,
            updateStatus = state.updateStatus,
            language = language,
            onCheckForUpdate = controller::checkForUpdate,
            onDownloadAndInstall = { controller.downloadAndInstallUpdate(onExitForInstall) },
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
        Spacer(Modifier.height(24.dp))
        if (state.isLoading) {
            CircularProgressIndicator(color = FinStreamColors.Accent)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FinStreamAccentButton(
                    text = S(Strings.StringKey.SAVE),
                    onClick = { controller.save(onServerChanged) },
                )
                FinStreamSecondaryButton(
                    text = S(Strings.StringKey.BACK),
                    onClick = onBack,
                )
            }
        }
    }
}

@Composable
private fun DesktopServerTestRow(
    testResult: DesktopServerTestResult,
    language: AppLanguage,
    onTest: () -> Unit,
) {
    Row(
        modifier = Modifier.padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FinStreamAccentButton(
            text = Strings.get(Strings.StringKey.TEST_CONNECTION, language),
            onClick = {
                if (testResult != DesktopServerTestResult.Testing) onTest()
            },
        )
        when (testResult) {
            DesktopServerTestResult.Idle -> Unit
            DesktopServerTestResult.Testing -> {
                CircularProgressIndicator(
                    color = FinStreamColors.Accent,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            DesktopServerTestResult.Success -> {
                Text(
                    text = Strings.get(Strings.StringKey.CONNECTION_WORKS, language),
                    color = FinStreamColors.Success,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            DesktopServerTestResult.Failed -> {
                Text(
                    text = Strings.get(Strings.StringKey.CONNECTION_FAILED, language),
                    color = FinStreamColors.Error,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun DesktopSettingsOptionRow(
    label: String,
    value: String,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = FinStreamColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            Text(text = value, color = FinStreamColors.TextPrimary, style = MaterialTheme.typography.bodyLarge)
        }
        FinStreamAccentButton(text = Strings.get(Strings.StringKey.OK, language), onClick = onClick)
    }
}

@Composable
private fun DesktopUpdateSection(
    localVersionName: String,
    updateStatus: DesktopUpdateUiStatus,
    language: AppLanguage,
    onCheckForUpdate: () -> Unit,
    onDownloadAndInstall: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = Strings.get(Strings.StringKey.SETTINGS_TAB_UPDATE, language),
            style = MaterialTheme.typography.titleMedium,
            color = FinStreamColors.TextPrimary,
        )
        Text(
            text = Strings.get(Strings.StringKey.UPDATE_CURRENT, language).format(localVersionName.ifBlank { "—" }),
            color = FinStreamColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        when (val status = updateStatus) {
            DesktopUpdateUiStatus.Idle -> Unit
            DesktopUpdateUiStatus.Checking -> {
                Text(
                    text = Strings.get(Strings.StringKey.UPDATE_CHECKING, language),
                    color = FinStreamColors.TextSecondary,
                )
            }
            DesktopUpdateUiStatus.UpToDate -> {
                Text(
                    text = Strings.get(Strings.StringKey.UPDATE_UP_TO_DATE, language),
                    color = FinStreamColors.TextSecondary,
                )
            }
            is DesktopUpdateUiStatus.Available -> {
                Text(
                    text = Strings.get(Strings.StringKey.UPDATE_AVAILABLE, language).format(status.info.versionName),
                    color = FinStreamColors.TextPrimary,
                )
                if (status.info.changelog.isNotBlank()) {
                    Text(
                        text = "${Strings.get(Strings.StringKey.UPDATE_CHANGELOG, language)}: ${status.info.changelog}",
                        color = FinStreamColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            is DesktopUpdateUiStatus.Downloading -> {
                Text(
                    text = Strings.get(Strings.StringKey.UPDATE_DOWNLOADING, language).format(status.progressPercent),
                    color = FinStreamColors.TextSecondary,
                )
                LinearProgressIndicator(
                    progress = { status.progressPercent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = FinStreamColors.Accent,
                    trackColor = FinStreamColors.SurfaceElevated,
                )
            }
            is DesktopUpdateUiStatus.Error -> {
                Text(
                    text = status.stringKey?.let { Strings.get(it, language) } ?: status.message,
                    color = FinStreamColors.Accent,
                )
            }
        }
        val showInstall = updateStatus is DesktopUpdateUiStatus.Available
        val showCheck = updateStatus is DesktopUpdateUiStatus.Idle ||
            updateStatus is DesktopUpdateUiStatus.UpToDate ||
            updateStatus is DesktopUpdateUiStatus.Error
        val downloading = updateStatus is DesktopUpdateUiStatus.Downloading
        val checking = updateStatus is DesktopUpdateUiStatus.Checking
        if ((showInstall || showCheck) && !downloading && !checking) {
            FinStreamAccentButton(
                text = if (showInstall) {
                    Strings.get(Strings.StringKey.UPDATE_INSTALL, language)
                } else {
                    Strings.get(Strings.StringKey.UPDATE_CHECK, language)
                },
                onClick = if (showInstall) onDownloadAndInstall else onCheckForUpdate,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
