package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.shared.model.UserDto
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.repository.ProfileLimitReachedException
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AddProfileUiState(
    val publicUsers: List<UserDto> = emptyList(),
    val savedUserIds: Set<String> = emptySet(),
    val selectedUser: UserDto? = null,
    val manualUsername: String = "",
    val password: String = "",
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val atProfileLimit: Boolean = false,
    val error: String? = null,
) {
    fun isUserSaved(userId: String): Boolean = userId in savedUserIds

    val selectableUsers: List<UserDto>
        get() = publicUsers.filterNot { isUserSaved(it.id) }

    val showManualLoginSection: Boolean
        get() = !atProfileLimit && !isLoading && (publicUsers.isEmpty() || selectableUsers.isEmpty())
}

class AddProfileViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AddProfileUiState())
    val uiState: StateFlow<AddProfileUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh(preselectUserId: String? = null) {
        viewModelScope.launch {
            val current = _uiState.value
            _uiState.value = current.copy(isLoading = true, error = null)
            runCatching {
                val saved = authRepository.getSavedProfilesForCurrentServer().map { it.userId }.toSet()
                val users = authRepository.getDiscoverableUsersForSavedServer()
                Triple(saved, users, saved.size >= 5)
            }.onSuccess { (saved, users, atLimit) ->
                val preselected = preselectUserId
                    ?.let { id -> users.firstOrNull { it.id == id } }
                _uiState.value = current.copy(
                    publicUsers = users,
                    savedUserIds = saved,
                    selectedUser = if (atLimit) null else preselected ?: current.selectedUser.takeUnless { preselectUserId != null },
                    isLoading = false,
                    atProfileLimit = atLimit,
                    error = null,
                )
            }.onFailure { error ->
                _uiState.value = current.copy(
                    isLoading = false,
                    error = error.message,
                )
            }
        }
    }

    fun preselectUserById(userId: String) {
        refresh(preselectUserId = userId)
    }

    fun selectUser(user: UserDto) {
        if (_uiState.value.isUserSaved(user.id) || _uiState.value.atProfileLimit) return
        _uiState.value = _uiState.value.copy(selectedUser = user, password = "", error = null)
    }

    fun clearSelectedUser() {
        _uiState.value = _uiState.value.copy(selectedUser = null, password = "", error = null)
    }

    fun updatePassword(password: String) {
        _uiState.value = _uiState.value.copy(password = password)
    }

    fun updateManualUsername(username: String) {
        _uiState.value = _uiState.value.copy(manualUsername = username)
    }

    fun loginSelectedUser(onSuccess: () -> Unit) {
        val user = _uiState.value.selectedUser ?: return
        loginWithCredentials(user.name, onSuccess)
    }

    fun loginManualUser(onSuccess: () -> Unit) {
        val username = _uiState.value.manualUsername.trim()
        if (username.isBlank()) return
        loginWithCredentials(username, onSuccess)
    }

    private fun loginWithCredentials(username: String, onSuccess: () -> Unit) {
        if (_uiState.value.atProfileLimit) {
            _uiState.value = _uiState.value.copy(
                error = S(Strings.StringKey.PROFILE_LIMIT_REACHED),
            )
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, error = null)
            runCatching {
                authRepository.addProfileOnSavedServer(username, _uiState.value.password)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(isSubmitting = false)
                onSuccess()
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    error = if (error is ProfileLimitReachedException) {
                        S(Strings.StringKey.PROFILE_LIMIT_REACHED)
                    } else {
                        error.message
                    },
                )
            }
        }
    }
}
