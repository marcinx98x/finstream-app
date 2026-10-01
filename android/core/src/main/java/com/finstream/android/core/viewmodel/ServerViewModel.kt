package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.shared.i18n.Strings
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.settings.DevDefaults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ServerUiState(
    val serverUrl: String = "",
    val allowInsecure: Boolean = false,
    val isLoading: Boolean = false,
    val serverName: String? = null,
    val error: String? = null,
)

class ServerViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ServerUiState())
    val uiState: StateFlow<ServerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val server = authRepository.getSavedServer()
            _uiState.value = _uiState.value.copy(
                serverUrl = DevDefaults.jellyfinServerUrl(server?.url),
                allowInsecure = server?.allowInsecureCertificates ?: false,
            )
        }
    }

    fun updateServerUrl(url: String) {
        _uiState.value = _uiState.value.copy(serverUrl = url, error = null)
    }

    fun updateAllowInsecure(allow: Boolean) {
        _uiState.value = _uiState.value.copy(allowInsecure = allow)
    }

    fun testConnection(onSuccess: (resolvedUrl: String) -> Unit) {
        val url = _uiState.value.serverUrl
        if (url.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            runCatching {
                authRepository.testServerConnection(
                    url,
                    _uiState.value.allowInsecure,
                )
            }
                .onSuccess { resolved ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        serverUrl = resolved.url,
                        serverName = resolved.info.serverName ?: resolved.info.version,
                    )
                    onSuccess(resolved.url)
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = error.message ?: Strings.get(Strings.StringKey.CONNECTION_ERROR),
                    )
                }
        }
    }
}
