package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.shared.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SplashUiState(
    val isLoading: Boolean = true,
    val destination: SplashDestination = SplashDestination.Server,
)

enum class SplashDestination {
    Server,
    Profiles,
    Home,
}

class SplashViewModel(
    private val authRepository: AuthRepository,
    private val preferRestoreSession: Boolean = false,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // Aktywność TV potrafi wstać od nowa w trakcie odtwarzania. Sesja jest wtedy
            // nadal w pamięci — wylogowanie zrzuciłoby użytkownika na „Kto ogląda”.
            if (authRepository.session.value != null) {
                _uiState.value = SplashUiState(
                    isLoading = false,
                    destination = SplashDestination.Home,
                )
                return@launch
            }
            val profiles = authRepository.getSavedProfiles()
            if (preferRestoreSession && profiles.isNotEmpty()) {
                val session = authRepository.restoreLastSession()
                if (session != null) {
                    authRepository.validateRestoredSessionInBackground(viewModelScope)
                    _uiState.value = SplashUiState(
                        isLoading = false,
                        destination = SplashDestination.Home,
                    )
                    return@launch
                }
            }
            // Nie restoreLastSession → Home: to blokowało intro na TV (zawsze auto-Home
            // po pierwszym wyborze profilu). Przy zapisanych profilach zawsze „Kto ogląda”,
            // chyba że deep link wymaga natychmiastowego restore (preferRestoreSession).
            val destination = when {
                profiles.isNotEmpty() -> SplashDestination.Profiles
                else -> SplashDestination.Server
            }
            if (destination == SplashDestination.Profiles) {
                authRepository.logout()
            }
            _uiState.value = SplashUiState(isLoading = false, destination = destination)
        }
    }
}
