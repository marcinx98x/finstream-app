package com.finstream.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.finstream.android.core.viewmodel.ServerConnectionTestResult
import com.finstream.android.core.viewmodel.SettingsViewModel
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.settings.MaxPlaybackResolution
import com.finstream.shared.settings.PlaybackMode
import com.finstream.ui.components.PlaybackSettingsSection
import com.finstream.ui.components.ServerConnectionTestRow
import com.finstream.ui.components.UpdateSettingsSection
import org.koin.androidx.compose.koinViewModel

@Composable
fun TvSettingsScreen(
    onBack: () -> Unit,
    onServerChanged: () -> Unit,
    onPlaybackSettingsSaved: (com.finstream.shared.settings.StoredPlaybackSettings) -> Unit = {},
    firstFocusRequester: FocusRequester? = null,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var selectedTab by remember { mutableStateOf(TvSettingsTab.Server) }

    val defaultServerTabFocus = remember { FocusRequester() }
    val serverTabFocus = firstFocusRequester ?: defaultServerTabFocus
    val tabFocusTargets = remember(serverTabFocus) {
        TvSettingsTabFocusTargets(serverTab = serverTabFocus)
    }
    val serverUrlFocus = remember { FocusRequester() }
    val testConnectionFocus = remember { FocusRequester() }
    val allowInsecureFocus = remember { FocusRequester() }
    val appLanguageFocus = remember { FocusRequester() }
    val qualityFocus = remember { FocusRequester() }
    val modeFocus = remember { FocusRequester() }
    val audioLanguageFocus = remember { FocusRequester() }
    val subtitlePrefFocus = remember { FocusRequester() }
    val autoplayNextEpisodeFocus = remember { FocusRequester() }
    val startupIntroFocus = remember { FocusRequester() }
    val audioLevelingFocus = remember { FocusRequester() }
    val frameRateFocus = remember { FocusRequester() }
    val screensaverFocus = remember { FocusRequester() }
    val videoEngineFocus = remember { FocusRequester() }
    val decoderMemoryFocus = remember { FocusRequester() }
    val updateActionFocus = remember { FocusRequester() }
    val saveFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }

    val activeTabFocus = tabFocusTargets.tabFor(selectedTab)
    val contentEntryFocus = when (selectedTab) {
        TvSettingsTab.Server -> serverUrlFocus
        TvSettingsTab.Playback -> qualityFocus
        TvSettingsTab.Update -> updateActionFocus
    }

    LaunchedEffect(Unit) {
        runCatching { serverTabFocus.requestFocus() }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == TvSettingsTab.Update) {
            viewModel.checkForUpdate()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(3f)
            .background(FinStreamColors.Background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(FinStreamDimens.ScreenPadding),
        ) {
            Text(
                text = S(Strings.StringKey.SETTINGS),
                style = MaterialTheme.typography.titleLarge,
                color = FinStreamColors.TextPrimary,
            )
            Spacer(modifier = Modifier.height(FinStreamDimens.TvSettingsVerticalSpacing))
            TvSettingsTabRow(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it },
                tabFocusTargets = tabFocusTargets,
                contentEntryFocusRequester = contentEntryFocus,
            )
            Spacer(modifier = Modifier.height(FinStreamDimens.TvSettingsVerticalSpacing))
            val contentScrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(contentScrollState),
            ) {
                when (selectedTab) {
                    TvSettingsTab.Server -> TvSettingsServerTab(
                        serverUrl = state.serverUrl,
                        allowInsecure = state.allowInsecure,
                        appLanguage = state.appLanguage,
                        serverTestResult = state.serverTestResult,
                        onServerUrlChange = viewModel::updateServerUrl,
                        onTestConnection = viewModel::testServerConnection,
                        onAllowInsecureChange = { viewModel.updateAllowInsecure(!state.allowInsecure) },
                        onAppLanguageCycle = {
                            val next = when (state.appLanguage) {
                                com.finstream.shared.i18n.AppLanguage.POLISH ->
                                    com.finstream.shared.i18n.AppLanguage.ENGLISH
                                com.finstream.shared.i18n.AppLanguage.ENGLISH ->
                                    com.finstream.shared.i18n.AppLanguage.POLISH
                            }
                            viewModel.updateAppLanguage(next)
                        },
                        serverUrlFocus = serverUrlFocus,
                        testConnectionFocus = testConnectionFocus,
                        allowInsecureFocus = allowInsecureFocus,
                        appLanguageFocus = appLanguageFocus,
                        upTabFocus = activeTabFocus,
                        downFocus = saveFocus,
                    )

                    TvSettingsTab.Playback -> TvSettingsPlaybackTab(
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
                        matchFrameRate = state.matchFrameRate,
                        onMatchFrameRateChange = viewModel::updateMatchFrameRate,
                        screensaverTimeoutMinutes = state.screensaverTimeoutMinutes,
                        onScreensaverTimeoutChange = viewModel::updateScreensaverTimeout,
                        decoderBlocklistCount = state.decoderBlocklistCount,
                        onClearDecoderBlocklist = viewModel::clearDecoderBlocklist,
                        onMaxResolutionChange = viewModel::updateMaxResolution,
                        onPlaybackModeChange = viewModel::updatePlaybackMode,
                        onDefaultAudioLanguageChange = viewModel::updateDefaultAudioLanguage,
                        onDefaultSubtitlePreferenceChange = viewModel::updateDefaultSubtitlePreference,
                        onAutoplayNextEpisodeChange = viewModel::updateAutoplayNextEpisode,
                        onStartupIntroEnabledChange = viewModel::updateStartupIntroEnabled,
                        qualityFocus = qualityFocus,
                        modeFocus = modeFocus,
                        audioLanguageFocus = audioLanguageFocus,
                        subtitlePrefFocus = subtitlePrefFocus,
                        autoplayNextEpisodeFocus = autoplayNextEpisodeFocus,
                        startupIntroFocus = startupIntroFocus,
                        audioLevelingFocus = audioLevelingFocus,
                        frameRateFocus = frameRateFocus,
                        screensaverFocus = screensaverFocus,
                        videoEngineFocus = videoEngineFocus,
                        decoderMemoryFocus = decoderMemoryFocus,
                        upTabFocus = activeTabFocus,
                        downFocus = saveFocus,
                        onNavigateUpFromQuality = {
                            runCatching { activeTabFocus.requestFocus() }
                            true
                        },
                    )

                    TvSettingsTab.Update -> UpdateSettingsSection(
                        localVersionName = state.localVersionName,
                        updateStatus = state.updateStatus,
                        onCheckForUpdate = viewModel::checkForUpdate,
                        onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(context) },
                        useTvLayout = true,
                        actionFocusRequester = updateActionFocus,
                        upFocusRequester = activeTabFocus,
                        downFocusRequester = backFocus,
                    )
                }

                state.error?.let { error ->
                    Text(
                        text = error,
                        color = FinStreamColors.Accent,
                        modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
                    )
                }

                if (state.settingsSaved) {
                    Text(
                        text = S(Strings.StringKey.SETTINGS_SAVED),
                        color = FinStreamColors.TextSecondary,
                        modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
                    )
                }
            }

            Spacer(modifier = Modifier.height(FinStreamDimens.TvSettingsFooterSpacing))

            if (!state.isLoading) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (selectedTab != TvSettingsTab.Update) {
                        HeroPillButton(
                            text = S(Strings.StringKey.SAVE),
                            onClick = {
                                viewModel.save(
                                    onServerChanged = onServerChanged,
                                    onPlaybackSettingsSaved = onPlaybackSettingsSaved,
                                )
                            },
                            focusRequester = saveFocus,
                            focusPropertiesBlock = {
                                up = when (selectedTab) {
                                    TvSettingsTab.Server -> appLanguageFocus
                                    // Has to name the row that is actually on screen, since the
                                    // memory row only exists once a codec has failed.
                                    TvSettingsTab.Playback -> if (state.decoderBlocklistCount > 0) {
                                        decoderMemoryFocus
                                    } else {
                                        videoEngineFocus
                                    }
                                    TvSettingsTab.Update -> updateActionFocus
                                }
                                down = backFocus
                                right = backFocus
                            },
                            onNavigateNext = {
                                runCatching { backFocus.requestFocus() }
                                true
                            },
                        )
                    }
                    HeroPillButton(
                        text = S(Strings.StringKey.BACK),
                        onClick = onBack,
                        focusRequester = backFocus,
                        focusPropertiesBlock = {
                            up = when (selectedTab) {
                                TvSettingsTab.Update -> updateActionFocus
                                else -> saveFocus
                            }
                            left = if (selectedTab == TvSettingsTab.Update) {
                                FocusRequester.Default
                            } else {
                                saveFocus
                            }
                        },
                        onNavigatePrevious = {
                            if (selectedTab == TvSettingsTab.Update) {
                                runCatching { updateActionFocus.requestFocus() }
                            } else {
                                runCatching { saveFocus.requestFocus() }
                            }
                            true
                        },
                    )
                }
            }
        }

        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = FinStreamColors.Accent)
            }
        }
    }
}

@Composable
private fun TvSettingsServerTab(
    serverUrl: String,
    allowInsecure: Boolean,
    appLanguage: com.finstream.shared.i18n.AppLanguage,
    serverTestResult: ServerConnectionTestResult,
    onServerUrlChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    onAllowInsecureChange: () -> Unit,
    onAppLanguageCycle: () -> Unit,
    serverUrlFocus: FocusRequester,
    testConnectionFocus: FocusRequester,
    allowInsecureFocus: FocusRequester,
    appLanguageFocus: FocusRequester,
    upTabFocus: FocusRequester,
    downFocus: FocusRequester,
) {
    TvDeferredKeyboardTextField(
        value = serverUrl,
        onValueChange = onServerUrlChange,
        label = { Text(S(Strings.StringKey.SERVER_URL)) },
        compact = true,
        modifier = Modifier
            .fillMaxWidth(FinStreamDimens.TvSettingsContentWidthFraction)
            .focusRequester(serverUrlFocus)
            .focusProperties {
                up = upTabFocus
                down = testConnectionFocus
            },
    )
    ServerConnectionTestRow(
        testResult = serverTestResult,
        onTest = onTestConnection,
        useTvLayout = true,
        testFocusRequester = testConnectionFocus,
        upFocusRequester = serverUrlFocus,
        downFocusRequester = allowInsecureFocus,
    )
    Spacer(modifier = Modifier.height(FinStreamDimens.TvSettingsVerticalSpacing))
    SettingsCheckboxRow(
        checked = allowInsecure,
        label = S(Strings.StringKey.ALLOW_INSECURE),
        focusRequester = allowInsecureFocus,
        onClick = onAllowInsecureChange,
        upFocusRequester = testConnectionFocus,
        downFocusRequester = appLanguageFocus,
    )
    Spacer(modifier = Modifier.height(FinStreamDimens.TvSettingsVerticalSpacing))
    SettingsCheckboxRow(
        checked = appLanguage == com.finstream.shared.i18n.AppLanguage.ENGLISH,
        label = "${S(Strings.StringKey.APP_LANGUAGE)}: ${
            when (appLanguage) {
                com.finstream.shared.i18n.AppLanguage.POLISH -> S(Strings.StringKey.LANGUAGE_POLISH)
                com.finstream.shared.i18n.AppLanguage.ENGLISH -> S(Strings.StringKey.LANGUAGE_ENGLISH)
            }
        }",
        focusRequester = appLanguageFocus,
        onClick = onAppLanguageCycle,
        upFocusRequester = allowInsecureFocus,
        downFocusRequester = downFocus,
    )
}

@Composable
private fun TvSettingsPlaybackTab(
    maxResolution: MaxPlaybackResolution,
    playbackMode: PlaybackMode,
    defaultAudioLanguage: com.finstream.shared.settings.DefaultAudioLanguage,
    defaultSubtitlePreference: com.finstream.shared.settings.DefaultSubtitlePreference,
    autoplayNextEpisode: Boolean,
    startupIntroEnabled: Boolean,
    videoEngine: com.finstream.shared.settings.VideoEngine,
    onVideoEngineChange: (com.finstream.shared.settings.VideoEngine) -> Unit,
    audioLeveling: com.finstream.shared.settings.AudioLeveling,
    onAudioLevelingChange: (com.finstream.shared.settings.AudioLeveling) -> Unit,
    matchFrameRate: Boolean,
    onMatchFrameRateChange: (Boolean) -> Unit,
    screensaverTimeoutMinutes: Int,
    onScreensaverTimeoutChange: (Int) -> Unit,
    decoderBlocklistCount: Int,
    onClearDecoderBlocklist: () -> Unit,
    onMaxResolutionChange: (MaxPlaybackResolution) -> Unit,
    onPlaybackModeChange: (PlaybackMode) -> Unit,
    onDefaultAudioLanguageChange: (com.finstream.shared.settings.DefaultAudioLanguage) -> Unit,
    onDefaultSubtitlePreferenceChange: (com.finstream.shared.settings.DefaultSubtitlePreference) -> Unit,
    onAutoplayNextEpisodeChange: (Boolean) -> Unit,
    onStartupIntroEnabledChange: (Boolean) -> Unit,
    qualityFocus: FocusRequester,
    modeFocus: FocusRequester,
    audioLanguageFocus: FocusRequester,
    subtitlePrefFocus: FocusRequester,
    autoplayNextEpisodeFocus: FocusRequester,
    startupIntroFocus: FocusRequester,
    audioLevelingFocus: FocusRequester,
    frameRateFocus: FocusRequester,
    screensaverFocus: FocusRequester,
    videoEngineFocus: FocusRequester,
    decoderMemoryFocus: FocusRequester,
    upTabFocus: FocusRequester,
    downFocus: FocusRequester,
    onNavigateUpFromQuality: (() -> Boolean)? = null,
) {
    PlaybackSettingsSection(
        maxResolution = maxResolution,
        playbackMode = playbackMode,
        defaultAudioLanguage = defaultAudioLanguage,
        defaultSubtitlePreference = defaultSubtitlePreference,
        autoplayNextEpisode = autoplayNextEpisode,
        startupIntroEnabled = startupIntroEnabled,
        videoEngine = videoEngine,
        onVideoEngineChange = onVideoEngineChange,
        audioLeveling = audioLeveling,
        onAudioLevelingChange = onAudioLevelingChange,
        showFrameRateMatching = true,
        matchFrameRate = matchFrameRate,
        onMatchFrameRateChange = onMatchFrameRateChange,
        showScreensaver = true,
        screensaverTimeoutMinutes = screensaverTimeoutMinutes,
        onScreensaverTimeoutChange = onScreensaverTimeoutChange,
        decoderBlocklistCount = decoderBlocklistCount,
        onClearDecoderBlocklist = onClearDecoderBlocklist,
        onMaxResolutionChange = onMaxResolutionChange,
        onPlaybackModeChange = onPlaybackModeChange,
        onDefaultAudioLanguageChange = onDefaultAudioLanguageChange,
        onDefaultSubtitlePreferenceChange = onDefaultSubtitlePreferenceChange,
        onAutoplayNextEpisodeChange = onAutoplayNextEpisodeChange,
        onStartupIntroEnabledChange = onStartupIntroEnabledChange,
        showHeader = false,
        useTvLayout = true,
        qualityFocusRequester = qualityFocus,
        modeFocusRequester = modeFocus,
        audioLanguageFocusRequester = audioLanguageFocus,
        subtitlePrefFocusRequester = subtitlePrefFocus,
        autoplayNextEpisodeFocusRequester = autoplayNextEpisodeFocus,
        startupIntroFocusRequester = startupIntroFocus,
        audioLevelingFocusRequester = audioLevelingFocus,
        frameRateFocusRequester = frameRateFocus,
        screensaverFocusRequester = screensaverFocus,
        videoEngineFocusRequester = videoEngineFocus,
        decoderMemoryFocusRequester = decoderMemoryFocus,
        downFocusFromLastRow = downFocus,
        upFocusForQuality = upTabFocus,
        downFocusFromMode = audioLanguageFocus,
        downFocusFromAudioLanguage = subtitlePrefFocus,
        downFocusFromSubtitlePref = autoplayNextEpisodeFocus,
        downFocusFromAutoplayNextEpisode = downFocus,
        onNavigateUpFromQuality = onNavigateUpFromQuality,
    )
}

@Composable
private fun SettingsCheckboxRow(
    checked: Boolean,
    label: String,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    upFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(FinStreamDimens.TileCorner)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth(FinStreamDimens.TvSettingsContentWidthFraction)
            .clip(shape)
            .background(
                if (isFocused) FinStreamColors.SurfaceElevated else Color.Transparent,
            )
            .border(
                width = 2.dp,
                color = if (isFocused) FinStreamColors.TextPrimary else Color.Transparent,
                shape = shape,
            )
            .focusRequester(focusRequester)
            .focusProperties {
                up = upFocusRequester
                down = downFocusRequester
            }
            .focusableClickable(
                onClick = onClick,
                interactionSource = interactionSource,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = false,
        )
        Text(
            text = label,
            color = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
        )
    }
}
