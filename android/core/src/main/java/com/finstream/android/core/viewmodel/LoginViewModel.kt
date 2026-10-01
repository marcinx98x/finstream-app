package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.shared.i18n.Strings
import com.finstream.shared.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
)

class LoginViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun updateUsername(value: String) {
        _uiState.value = _uiState.value.copy(username = value, error = null)
    }

    fun updatePassword(value: String) {
        _uiState.value = _uiState.value.copy(password = value, error = null)
    }

    fun login(serverUrl: String, allowInsecure: Boolean, onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.username.isBlank()) return
        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null)
            runCatching {
                authRepository.login(
                    serverUrl = serverUrl,
                    username = state.username,
                    password = state.password,
                    allowInsecureCertificates = allowInsecure,
                )
            }.onSuccess {
                _uiState.value = _uiState.value.copy(isLoading = false)
                onSuccess()
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = error.message ?: Strings.get(Strings.StringKey.LOGIN_FAILED),
                )
            }
        }
    }
}
