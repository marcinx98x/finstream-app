package com.finstream.android.core.viewmodel



import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.android.core.download.DownloadRepository
import com.finstream.shared.model.ParentalRatingSettings
import com.finstream.shared.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EditProfileUiState(
    val profileName: String = "",
    val isChildProfile: Boolean = false,
    val selectedMaxAge: Int? = null,
    val blockUnrated: Boolean = false,
    val canEdit: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false,
    val affectsActiveProfile: Boolean = false,
)

class EditProfileViewModel(
    private val authRepository: AuthRepository,
    private val downloadRepository: DownloadRepository,
    private val userId: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    val ageOptions: List<Int?> = ParentalRatingSettings.ageOptions

    init {
        load()
    }



    fun load() {

        viewModelScope.launch {

            authRepository.refreshCurrentUser()

            val savedProfile = authRepository.getSavedProfiles().firstOrNull { it.userId == userId }

            val savedProfileName = savedProfile?.userName.orEmpty()

            val canEdit = authRepository.canManageUserPolicies()

            _uiState.value = EditProfileUiState(

                profileName = savedProfileName,

                canEdit = canEdit,

                isLoading = true,

            )

            if (!canEdit) {

                _uiState.value = EditProfileUiState(

                    profileName = savedProfileName,

                    canEdit = false,

                    isLoading = false,

                )

                return@launch

            }

            runCatching {

                authRepository.getUserForPolicyEdit(userId)

            }.onSuccess { user ->

                val policy = user.policy

                val maxAge = policy?.maxParentalRating

                val blockUnrated = policy?.blockUnratedItems?.isNotEmpty() == true

                _uiState.value = EditProfileUiState(

                    profileName = user.name,

                    isChildProfile = ParentalRatingSettings.isChildProfile(maxAge),

                    selectedMaxAge = maxAge ?: ParentalRatingSettings.DEFAULT_CHILD_AGE,

                    blockUnrated = blockUnrated,

                    canEdit = true,

                    isLoading = false,

                )

            }.onFailure { error ->

                _uiState.value = EditProfileUiState(

                    profileName = savedProfileName,

                    canEdit = canEdit,

                    isLoading = false,

                    error = error.message,

                )

            }

        }

    }



    fun setChildProfile(enabled: Boolean) {

        _uiState.value = _uiState.value.copy(

            isChildProfile = enabled,

            selectedMaxAge = if (enabled) {

                _uiState.value.selectedMaxAge ?: ParentalRatingSettings.DEFAULT_CHILD_AGE

            } else {

                null

            },

            error = null,

        )

    }



    fun setMaxAge(age: Int?) {

        _uiState.value = _uiState.value.copy(

            selectedMaxAge = age,

            isChildProfile = age != null,

            error = null,

        )

    }



    fun setBlockUnrated(enabled: Boolean) {

        _uiState.value = _uiState.value.copy(blockUnrated = enabled, error = null)

    }



    fun save(onSuccess: (affectsActiveProfile: Boolean) -> Unit) {

        val state = _uiState.value

        if (!state.canEdit || state.isSaving || state.isDeleting) return

        viewModelScope.launch {

            _uiState.value = state.copy(isSaving = true, error = null)

            runCatching {

                authRepository.updateProfileParentalSettings(

                    userId = userId,

                    isChildProfile = state.isChildProfile,

                    maxParentalAge = state.selectedMaxAge,

                    blockUnrated = state.blockUnrated,

                )

            }.onSuccess { affectsActiveProfile ->

                _uiState.value = state.copy(isSaving = false, saved = true)

                onSuccess(affectsActiveProfile)

            }.onFailure { error ->

                _uiState.value = state.copy(

                    isSaving = false,

                    error = error.message,

                )

            }

        }

    }



    fun deleteProfile(onSuccess: (wasActiveProfile: Boolean) -> Unit) {

        val state = _uiState.value

        if (state.isDeleting || state.isSaving) return

        viewModelScope.launch {

            _uiState.value = state.copy(isDeleting = true, error = null)

            runCatching {
                val profile = authRepository.getSavedProfiles().firstOrNull { it.userId == userId }
                if (profile != null) {
                    downloadRepository.removeAllForUser(profile.serverUrl, profile.userId)
                }
                authRepository.removeSavedProfile(userId)
            }.onSuccess { result ->
                onSuccess(result.wasActiveProfile)
            }.onFailure { error ->
                _uiState.value = state.copy(
                    isDeleting = false,
                    error = error.message,
                )
            }

        }

    }

}


