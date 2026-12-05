package com.finstream.android.core.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.android.core.playback.AudioLevelingPreference
import com.finstream.android.core.playback.DecoderBlocklistStore
import com.finstream.android.core.update.AppUpdateChecker
import com.finstream.android.core.update.AppUpdateConfig
import com.finstream.android.core.update.AppUpdateDownloader
import com.finstream.android.core.update.AppUpdateInstallResult
import com.finstream.android.core.update.AppUpdateInstaller
import com.finstream.android.core.update.AppUpdatePackageInfo
import com.finstream.android.core.update.AppUpdateUiStatus
import com.finstream.shared.cache.BrowseSnapshotCache
import com.finstream.shared.i18n.Strings
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.TrailerRepository
import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.AudioLeveling
import com.finstream.shared.settings.DefaultAudioLanguage
import com.finstream.shared.settings.DefaultSubtitlePreference
import com.finstream.shared.settings.DevDefaults
import com.finstream.shared.settings.PlaybackMode
import com.finstream.shared.settings.MaxPlaybackResolution
import com.finstream.shared.settings.StoredPlaybackSettings
import com.finstream.shared.settings.VideoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ServerConnectionTestResult {
    Idle,
    Testing,
    Success,
    Failed,
}

data class SettingsUiState(
    val serverUrl: String = "",
    val allowInsecure: Boolean = false,
    val appLanguage: com.finstream.shared.i18n.AppLanguage = com.finstream.shared.i18n.AppLanguage.ENGLISH,
    val maxResolution: MaxPlaybackResolution = MaxPlaybackResolution.AUTO,
    val playbackMode: PlaybackMode = PlaybackMode.AUTO,
    val defaultAudioLanguage: DefaultAudioLanguage = DefaultAudioLanguage.POLISH,
    val defaultSubtitlePreference: DefaultSubtitlePreference = DefaultSubtitlePreference.OFF,
    val autoplayNextEpisode: Boolean = true,
    val startupIntroEnabled: Boolean = false,
    val videoEngine: VideoEngine = VideoEngine.AUTO,
    val audioLeveling: AudioLeveling = AudioLeveling.LIGHT,
    val matchFrameRate: Boolean = false,
    val screensaverTimeoutMinutes: Int = com.finstream.shared.settings.DEFAULT_SCREENSAVER_TIMEOUT_MINUTES,
    val decoderBlocklistCount: Int = 0,
    val decoderBlocklistCleared: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val serverUpdatedNeedsRelogin: Boolean = false,
    val settingsSaved: Boolean = false,
    val serverTestResult: ServerConnectionTestResult = ServerConnectionTestResult.Idle,
    val localVersionName: String = "",
    val updateStatus: AppUpdateUiStatus = AppUpdateUiStatus.Idle,
)

class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val appSettingsStorage: AppSettingsStorage,
    private val trailerRepository: TrailerRepository,
    private val browseSnapshotCache: BrowseSnapshotCache,
    private val decoderBlocklist: DecoderBlocklistStore,
    private val libraryRepository: LibraryRepository,
    private val audioLevelingPreference: AudioLevelingPreference,
    private val appUpdateConfig: AppUpdateConfig,
    private val appUpdateChecker: AppUpdateChecker,
    private val appUpdateDownloader: AppUpdateDownloader,
    private val appUpdateInstaller: AppUpdateInstaller,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val server = authRepository.getSavedServer()
            val playbackSettings = appSettingsStorage.getPlaybackSettings()
            val appLanguage = com.finstream.shared.i18n.AppLanguage.fromCode(
                appSettingsStorage.getAppLanguageCode(),
            )
            com.finstream.shared.i18n.Strings.language = appLanguage
            _uiState.value = _uiState.value.copy(
                serverUrl = DevDefaults.jellyfinServerUrl(server?.url),
                allowInsecure = server?.allowInsecureCertificates ?: false,
                appLanguage = appLanguage,
                maxResolution = playbackSettings.maxResolution,
                playbackMode = playbackSettings.playbackMode,
                defaultAudioLanguage = playbackSettings.defaultAudioLanguage,
                defaultSubtitlePreference = playbackSettings.defaultSubtitlePreference,
                autoplayNextEpisode = playbackSettings.autoplayNextEpisode,
                startupIntroEnabled = playbackSettings.startupIntroEnabled,
                videoEngine = playbackSettings.videoEngine,
                audioLeveling = playbackSettings.audioLeveling,
                matchFrameRate = playbackSettings.matchFrameRate,
                screensaverTimeoutMinutes = playbackSettings.screensaverTimeoutMinutes,
                decoderBlocklistCount = decoderBlocklist.signatures().size,
                decoderBlocklistCleared = false,
                error = null,
                serverUpdatedNeedsRelogin = false,
                settingsSaved = false,
                serverTestResult = ServerConnectionTestResult.Idle,
                localVersionName = appUpdateConfig.localVersionName,
                updateStatus = AppUpdateUiStatus.Idle,
            )
        }
    }

    fun checkForUpdate() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(updateStatus = AppUpdateUiStatus.Checking)
            _uiState.value = _uiState.value.copy(updateStatus = appUpdateChecker.check())
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val available = when (val status = _uiState.value.updateStatus) {
            is AppUpdateUiStatus.Available -> status.info
            is AppUpdateUiStatus.ReadyToInstall -> {
                installDownloadedUpdate(context, status.info, status.apkPath)
                return
            }
            is AppUpdateUiStatus.PermissionNeeded -> {
                installDownloadedUpdate(context, status.info, status.apkPath)
                return
            }
            else -> return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                updateStatus = AppUpdateUiStatus.Downloading(available, progressPercent = 0),
            )
            runCatching {
                val file = appUpdateDownloader.download(available) { percent ->
                    _uiState.value = _uiState.value.copy(
                        updateStatus = AppUpdateUiStatus.Downloading(available, percent),
                    )
                }
                withContext(Dispatchers.Main) {
                    installDownloadedUpdate(context, available, file.absolutePath)
                }
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    updateStatus = AppUpdateUiStatus.Error(
                        error.message ?: Strings.get(Strings.StringKey.UPDATE_FAILED),
                    ),
                )
            }
        }
    }

    private fun installDownloadedUpdate(
        context: Context,
        info: AppUpdatePackageInfo,
        apkPath: String,
    ) {
        when (appUpdateInstaller.install(context, apkPath)) {
            AppUpdateInstallResult.PermissionRequired -> {
                _uiState.value = _uiState.value.copy(
                    updateStatus = AppUpdateUiStatus.PermissionNeeded(info, apkPath),
                )
            }
            AppUpdateInstallResult.Launched -> {
                _uiState.value = _uiState.value.copy(
                    updateStatus = AppUpdateUiStatus.ReadyToInstall(info, apkPath),
                )
            }
        }
    }

    fun updateServerUrl(url: String) {
        _uiState.value = _uiState.value.copy(
            serverUrl = url,
            error = null,
            settingsSaved = false,
            serverTestResult = ServerConnectionTestResult.Idle,
        )
    }

    fun updateAllowInsecure(allow: Boolean) {
        _uiState.value = _uiState.value.copy(
            allowInsecure = allow,
            settingsSaved = false,
            serverTestResult = ServerConnectionTestResult.Idle,
        )
    }

    fun updateAppLanguage(language: com.finstream.shared.i18n.AppLanguage) {
        com.finstream.shared.i18n.Strings.language = language
        _uiState.value = _uiState.value.copy(appLanguage = language, settingsSaved = false)
        viewModelScope.launch {
            appSettingsStorage.setAppLanguageCode(language.code)
            libraryRepository.invalidateHomeSharedSnapshot()
            browseSnapshotCache.clear()
        }
    }

    fun updateMaxResolution(resolution: MaxPlaybackResolution) {
        _uiState.value = _uiState.value.copy(maxResolution = resolution, settingsSaved = false)
    }

    fun updatePlaybackMode(mode: PlaybackMode) {
        _uiState.value = _uiState.value.copy(playbackMode = mode, settingsSaved = false)
    }

    fun updateDefaultAudioLanguage(language: DefaultAudioLanguage) {
        _uiState.value = _uiState.value.copy(defaultAudioLanguage = language, settingsSaved = false)
    }

    fun updateDefaultSubtitlePreference(preference: DefaultSubtitlePreference) {
        _uiState.value = _uiState.value.copy(defaultSubtitlePreference = preference, settingsSaved = false)
    }

    fun updateAutoplayNextEpisode(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(autoplayNextEpisode = enabled, settingsSaved = false)
    }

    fun updateStartupIntroEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(startupIntroEnabled = enabled, settingsSaved = false)
    }

    fun updateVideoEngine(engine: VideoEngine) {
        _uiState.value = _uiState.value.copy(videoEngine = engine, settingsSaved = false)
    }

    fun updateAudioLeveling(mode: AudioLeveling) {
        _uiState.value = _uiState.value.copy(audioLeveling = mode, settingsSaved = false)
    }

    fun updateMatchFrameRate(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(matchFrameRate = enabled, settingsSaved = false)
    }

    fun updateScreensaverTimeout(minutes: Int) {
        _uiState.value = _uiState.value.copy(screensaverTimeoutMinutes = minutes, settingsSaved = false)
    }

    /** Applies immediately rather than on save: it clears a cache, not a preference. */
    fun clearDecoderBlocklist() {
        decoderBlocklist.clear()
        _uiState.value = _uiState.value.copy(
            decoderBlocklistCount = 0,
            decoderBlocklistCleared = true,
        )
    }

    fun testServerConnection() {
        val state = _uiState.value
        if (state.serverUrl.isBlank()) {
            _uiState.value = state.copy(serverTestResult = ServerConnectionTestResult.Failed)
            return
        }
        viewModelScope.launch {
            _uiState.value = state.copy(serverTestResult = ServerConnectionTestResult.Testing)
            val result = runCatching {
                authRepository.testServerConnection(
                    serverUrl = state.serverUrl,
                    allowInsecureCertificates = state.allowInsecure,
                )
            }
            _uiState.value = if (result.isSuccess) {
                val resolved = result.getOrThrow()
                state.copy(
                    serverUrl = resolved.url,
                    serverTestResult = ServerConnectionTestResult.Success,
                )
            } else {
                state.copy(serverTestResult = ServerConnectionTestResult.Failed)
            }
        }
    }

    fun save(
        onServerChanged: () -> Unit,
        onPlaybackSettingsSaved: (StoredPlaybackSettings) -> Unit = {},
    ) {
        val state = _uiState.value
        val playbackSettings = StoredPlaybackSettings(
            maxResolution = state.maxResolution,
            playbackMode = state.playbackMode,
            defaultAudioLanguage = state.defaultAudioLanguage,
            defaultSubtitlePreference = state.defaultSubtitlePreference,
            autoplayNextEpisode = state.autoplayNextEpisode,
            startupIntroEnabled = state.startupIntroEnabled,
            videoEngine = state.videoEngine,
            audioLeveling = state.audioLeveling,
            matchFrameRate = state.matchFrameRate,
            screensaverTimeoutMinutes = state.screensaverTimeoutMinutes,
        )
        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null, settingsSaved = false)
            val savedServer = authRepository.getSavedServer()
            val serverChanged = savedServer == null ||
                savedServer.url != state.serverUrl.trim().trimEnd('/') ||
                savedServer.allowInsecureCertificates != state.allowInsecure

            runCatching {
                appSettingsStorage.setPlaybackSettings(playbackSettings)
                audioLevelingPreference.update(playbackSettings.audioLeveling)
                trailerRepository.clearCache()
                browseSnapshotCache.clear(authRepository.session.value?.user?.id)
                if (serverChanged) {
                    authRepository.updateServerUrl(state.serverUrl, state.allowInsecure)
                }
            }.onSuccess {
                onPlaybackSettingsSaved(playbackSettings)
                if (serverChanged) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        serverUpdatedNeedsRelogin = true,
                    )
                    onServerChanged()
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        settingsSaved = true,
                    )
                }
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = error.message ?: Strings.get(Strings.StringKey.SAVE_FAILED),
                )
            }
        }
    }

    fun consumeMessages() {
        _uiState.value = _uiState.value.copy(
            serverUpdatedNeedsRelogin = false,
            settingsSaved = false,
            error = null,
        )
    }
}
