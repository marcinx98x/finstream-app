package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.android.core.download.DownloadRepository
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.LibraryRepository
import com.finstream.shared.repository.SessionExpiredException
import com.finstream.shared.session.SavedProfile
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfilesUiState(
    val profiles: List<SavedProfile> = emptyList(),
    val canAddProfile: Boolean = true,
    val serverUrl: String? = null,
    val promoTitle: String? = null,
    val promoBackdropUrl: String? = null,
    val promoLogoUrl: String? = null,
    val isLoading: Boolean = true,
    val isSwitching: Boolean = false,
    val isRemoving: Boolean = false,
    val error: String? = null,
)

class ProfilesViewModel(
    private val authRepository: AuthRepository,
    private val libraryRepository: LibraryRepository,
    private val downloadRepository: DownloadRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfilesUiState())
    val uiState: StateFlow<ProfilesUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val previous = _uiState.value
            runCatching {
                val localProfiles = authRepository.getSavedProfilesForCurrentServer()
                val serverUrl = authRepository.getSavedServer()?.url
                    ?: localProfiles.firstOrNull()?.serverUrl
                    ?: previous.serverUrl
                val hasLocal = localProfiles.isNotEmpty() || previous.profiles.isNotEmpty()
                val cachedPromo = runCatching { libraryRepository.cachedProfilePickerPromo() }.getOrNull()
                _uiState.value = previous.copy(
                    profiles = localProfiles.ifEmpty { previous.profiles },
                    canAddProfile = localProfiles.size < 5,
                    serverUrl = serverUrl,
                    promoTitle = cachedPromo?.title ?: previous.promoTitle,
                    promoBackdropUrl = cachedPromo?.backdropUrl ?: previous.promoBackdropUrl,
                    promoLogoUrl = if (cachedPromo != null) cachedPromo.logoUrl else previous.promoLogoUrl,
                    isLoading = !hasLocal,
                    isRemoving = false,
                    error = null,
                )

                coroutineScope {
                    val profilesDeferred = async {
                        authRepository.syncSavedProfileAdminFlags()
                        authRepository.getSavedProfilesForCurrentServer()
                    }
                    val promoDeferred = async {
                        runCatching { libraryRepository.loadProfilePickerPromo() }.getOrNull()
                    }
                    awaitAll(profilesDeferred, promoDeferred)
                    val profiles = profilesDeferred.await()
                    val promo = promoDeferred.await()
                    val promoBaseline = _uiState.value
                    ProfilesUiState(
                        profiles = profiles,
                        canAddProfile = profiles.size < 5,
                        serverUrl = authRepository.getSavedServer()?.url
                            ?: profiles.firstOrNull()?.serverUrl
                            ?: serverUrl,
                        promoTitle = promo?.title ?: promoBaseline.promoTitle,
                        promoBackdropUrl = promo?.backdropUrl ?: promoBaseline.promoBackdropUrl,
                        promoLogoUrl = if (promo != null) promo.logoUrl else promoBaseline.promoLogoUrl,
                        isLoading = false,
                        isSwitching = previous.isSwitching,
                    )
                }
            }.onSuccess { state ->
                _uiState.value = state
            }.onFailure { error ->
                if (_uiState.value.profiles.isEmpty()) {
                    _uiState.value = ProfilesUiState(
                        isLoading = false,
                        error = error.message,
                        promoTitle = _uiState.value.promoTitle,
                        promoBackdropUrl = _uiState.value.promoBackdropUrl,
                        promoLogoUrl = _uiState.value.promoLogoUrl,
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isRemoving = false,
                        error = error.message,
                    )
                }
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun selectProfile(profile: SavedProfile, onSuccess: () -> Unit, onSessionExpired: () -> Unit = {}) {
        val current = _uiState.value
        if (current.isLoading || current.isRemoving || current.isSwitching) return

        viewModelScope.launch {
            _uiState.value = current.copy(isSwitching = true, error = null)
            runCatching { authRepository.switchProfile(profile) }
                .onSuccess {
                    authRepository.validateSwitchedProfileInBackground(viewModelScope)
                    viewModelScope.launch {
                        runCatching { authRepository.syncSavedProfileAdminFlags() }
                    }
                    _uiState.value = _uiState.value.copy(isSwitching = false)
                    onSuccess()
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isSwitching = false,
                        error = error.message,
                    )
                    if (error is SessionExpiredException) {
                        onSessionExpired()
                    }
                }
        }
    }

    fun removeProfile(profile: SavedProfile, onSuccess: (wasActiveProfile: Boolean) -> Unit) {
        if (_uiState.value.isRemoving || _uiState.value.isSwitching) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRemoving = true, error = null)
            runCatching {
                downloadRepository.removeAllForUser(profile.serverUrl, profile.userId)
                authRepository.removeSavedProfile(profile.userId)
            }.onSuccess { result ->
                refresh()
                onSuccess(result.wasActiveProfile)
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isRemoving = false,
                    error = error.message,
                )
            }
        }
    }
}
