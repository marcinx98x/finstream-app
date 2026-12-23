package com.finstream.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.i18n.AppLanguage
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.TrailerRepository
import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.DefaultAudioLanguage
import com.finstream.shared.settings.DefaultSubtitlePreference
import com.finstream.shared.settings.DevDefaults
import com.finstream.shared.settings.MaxPlaybackResolution
import com.finstream.shared.settings.PlaybackMode
import com.finstream.shared.settings.StoredPlaybackSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.swing.SwingUtilities

enum class DesktopServerTestResult {
    Idle,
    Testing,
    Success,
    Failed,
}

data class DesktopSettingsUiState(
    val serverUrl: String = "",
    val allowInsecure: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val maxResolution: MaxPlaybackResolution = MaxPlaybackResolution.AUTO,
    val playbackMode: PlaybackMode = PlaybackMode.AUTO,
    val defaultAudioLanguage: DefaultAudioLanguage = DefaultAudioLanguage.POLISH,
    val defaultSubtitlePreference: DefaultSubtitlePreference = DefaultSubtitlePreference.OFF,
    val autoplayNextEpisode: Boolean = true,
    val isLoading: Boolean = false,
    val error: String? = null,
    val settingsSaved: Boolean = false,
    val serverTestResult: DesktopServerTestResult = DesktopServerTestResult.Idle,
    val localVersionName: String = DesktopAppVersion.current(),
    val updateStatus: DesktopUpdateUiStatus = DesktopUpdateUiStatus.Idle,
)

class DesktopSettingsController(
    private val scope: CoroutineScope,
    private val authRepository: AuthRepository,
    private val appSettingsStorage: AppSettingsStorage,
    private val libraryRepository: LibraryRepository,
    private val browseSnapshotCache: BrowseSnapshotCache,
    private val trailerRepository: TrailerRepository,
    private val updateChecker: DesktopUpdateChecker = DesktopUpdateChecker(),
    private val updateDownloader: DesktopUpdateDownloader = DesktopUpdateDownloader(),
) {
    var uiState by mutableStateOf(DesktopSettingsUiState())
        private set

    fun load() {
        scope.launch {
            val server = authRepository.getSavedServer()
            val playbackSettings = appSettingsStorage.getPlaybackSettings()
            val appLanguage = AppLanguage.fromCode(appSettingsStorage.getAppLanguageCode())
            Strings.language = appLanguage
            uiState = uiState.copy(
                serverUrl = DevDefaults.jellyfinServerUrl(server?.url),
                allowInsecure = server?.allowInsecureCertificates ?: false,
                appLanguage = appLanguage,
                maxResolution = playbackSettings.maxResolution,
                playbackMode = playbackSettings.playbackMode,
                defaultAudioLanguage = playbackSettings.defaultAudioLanguage,
                defaultSubtitlePreference = playbackSettings.defaultSubtitlePreference,
                autoplayNextEpisode = playbackSettings.autoplayNextEpisode,
                error = null,
                settingsSaved = false,
                serverTestResult = DesktopServerTestResult.Idle,
                localVersionName = DesktopAppVersion.current(),
            )
        }
    }

    fun updateServerUrl(url: String) {
        uiState = uiState.copy(
            serverUrl = url,
            error = null,
            settingsSaved = false,
            serverTestResult = DesktopServerTestResult.Idle,
        )
    }

    fun updateAllowInsecure(allow: Boolean) {
        uiState = uiState.copy(
            allowInsecure = allow,
            settingsSaved = false,
            serverTestResult = DesktopServerTestResult.Idle,
        )
    }

    fun updateAppLanguage(language: AppLanguage) {
        Strings.language = language
        uiState = uiState.copy(appLanguage = language, settingsSaved = false)
        scope.launch {
            appSettingsStorage.setAppLanguageCode(language.code)
            libraryRepository.invalidateHomeSharedSnapshot()
            browseSnapshotCache.clear()
        }
    }

    fun cycleMaxResolution() {
        val values = MaxPlaybackResolution.entries
        val next = values[(uiState.maxResolution.ordinal + 1) % values.size]
        uiState = uiState.copy(maxResolution = next, settingsSaved = false)
    }

    fun cyclePlaybackMode() {
        val values = PlaybackMode.entries
        val next = values[(uiState.playbackMode.ordinal + 1) % values.size]
        uiState = uiState.copy(playbackMode = next, settingsSaved = false)
    }

    fun cycleDefaultAudioLanguage() {
        val next = when (uiState.defaultAudioLanguage) {
            DefaultAudioLanguage.POLISH -> DefaultAudioLanguage.ENGLISH
            DefaultAudioLanguage.ENGLISH -> DefaultAudioLanguage.POLISH
        }
        uiState = uiState.copy(defaultAudioLanguage = next, settingsSaved = false)
    }

    fun cycleDefaultSubtitlePreference() {
        val next = when (uiState.defaultSubtitlePreference) {
            DefaultSubtitlePreference.OFF -> DefaultSubtitlePreference.POLISH
            DefaultSubtitlePreference.POLISH -> DefaultSubtitlePreference.ENGLISH
            DefaultSubtitlePreference.ENGLISH -> DefaultSubtitlePreference.OFF
        }
        uiState = uiState.copy(defaultSubtitlePreference = next, settingsSaved = false)
    }

    fun toggleAutoplayNextEpisode() {
        uiState = uiState.copy(
            autoplayNextEpisode = !uiState.autoplayNextEpisode,
            settingsSaved = false,
        )
    }

    fun testServerConnection() {
        val state = uiState
        if (state.serverUrl.isBlank()) {
            uiState = state.copy(serverTestResult = DesktopServerTestResult.Failed)
            return
        }
        scope.launch {
            uiState = state.copy(serverTestResult = DesktopServerTestResult.Testing)
            val result = runCatching {
                authRepository.testServerConnection(
                    serverUrl = state.serverUrl,
                    allowInsecureCertificates = state.allowInsecure,
                )
            }
            uiState = if (result.isSuccess) {
                val resolved = result.getOrThrow()
                uiState.copy(
                    serverUrl = resolved.url,
                    serverTestResult = DesktopServerTestResult.Success,
                )
            } else {
                uiState.copy(serverTestResult = DesktopServerTestResult.Failed)
            }
        }
    }

    fun save(onServerChanged: () -> Unit) {
        val state = uiState
        scope.launch {
            uiState = state.copy(isLoading = true, error = null, settingsSaved = false)
            val savedServer = authRepository.getSavedServer()
            val serverChanged = savedServer == null ||
                savedServer.url != state.serverUrl.trim().trimEnd('/') ||
                savedServer.allowInsecureCertificates != state.allowInsecure
            val current = appSettingsStorage.getPlaybackSettings()
            val playbackSettings = current.copy(
                maxResolution = state.maxResolution,
                playbackMode = state.playbackMode,
                defaultAudioLanguage = state.defaultAudioLanguage,
                defaultSubtitlePreference = state.defaultSubtitlePreference,
                autoplayNextEpisode = state.autoplayNextEpisode,
            )
            runCatching {
                persistPlaybackAndServer(playbackSettings, serverChanged, state)
            }.onSuccess {
                if (serverChanged) {
                    uiState = uiState.copy(isLoading = false)
                    onServerChanged()
                } else {
                    uiState = uiState.copy(isLoading = false, settingsSaved = true)
                }
            }.onFailure { error ->
                uiState = uiState.copy(
                    isLoading = false,
                    error = error.message ?: S(Strings.StringKey.SAVE_FAILED),
                )
            }
        }
    }

    private suspend fun persistPlaybackAndServer(
        playbackSettings: StoredPlaybackSettings,
        serverChanged: Boolean,
        state: DesktopSettingsUiState,
    ) {
        appSettingsStorage.setPlaybackSettings(playbackSettings)
        trailerRepository.clearCache()
        browseSnapshotCache.clear(authRepository.session.value?.user?.id)
        if (serverChanged) {
            authRepository.updateServerUrl(state.serverUrl, state.allowInsecure)
        }
    }

    fun checkForUpdate() {
        scope.launch {
            uiState = uiState.copy(updateStatus = DesktopUpdateUiStatus.Checking)
            uiState = uiState.copy(updateStatus = updateChecker.check())
        }
    }

    fun downloadAndInstallUpdate(onExitForInstall: () -> Unit) {
        val available = (uiState.updateStatus as? DesktopUpdateUiStatus.Available)?.info ?: return
        scope.launch {
            uiState = uiState.copy(
                updateStatus = DesktopUpdateUiStatus.Downloading(available, progressPercent = 0),
            )
            runCatching {
                val file = updateDownloader.download(available) { percent ->
                    SwingUtilities.invokeLater {
                        uiState = uiState.copy(
                            updateStatus = DesktopUpdateUiStatus.Downloading(available, percent),
                        )
                    }
                }
                SwingUtilities.invokeLater {
                    DesktopUpdateInstaller.launchMsi(file)
                    onExitForInstall()
                }
            }.onFailure { error ->
                uiState = uiState.copy(
                    updateStatus = DesktopUpdateUiStatus.Error(
                        message = error.message ?: S(Strings.StringKey.UPDATE_FAILED),
                        stringKey = if (error.message == null) {
                            Strings.StringKey.UPDATE_FAILED
                        } else {
                            null
                        },
                    ),
                )
            }
        }
    }
}
