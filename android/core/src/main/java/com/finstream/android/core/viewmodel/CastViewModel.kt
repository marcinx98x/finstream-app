package com.finstream.android.core.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finstream.android.core.cast.CastSessionController
import com.finstream.shared.i18n.Strings
import com.finstream.shared.model.CastTarget
import com.finstream.shared.repository.RemotePlaybackRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CastUiState(
    val isSheetOpen: Boolean = false,
    val isLoadingTargets: Boolean = false,
    val targets: List<CastTarget> = emptyList(),
    val error: String? = null,
    val activeSessionId: String? = null,
    val activeDeviceName: String? = null,
    val isRemotePaused: Boolean = false,
    val pendingItemId: String? = null,
    val pendingStartTicks: Long = 0L,
)

class CastViewModel(
    private val remotePlaybackRepository: RemotePlaybackRepository,
    private val castSessionController: CastSessionController,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CastUiState())
    val uiState: StateFlow<CastUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            castSessionController.active.collect { snap ->
                _uiState.update {
                    it.copy(
                        activeSessionId = snap?.sessionId,
                        activeDeviceName = snap?.deviceName,
                        isRemotePaused = snap?.paused == true,
                    )
                }
            }
        }
    }

    fun openCastSheet(itemId: String, startTicks: Long) {
        _uiState.value = _uiState.value.copy(
            isSheetOpen = true,
            pendingItemId = itemId,
            pendingStartTicks = startTicks,
            error = null,
        )
        refreshTargets()
    }

    fun closeCastSheet() {
        _uiState.value = _uiState.value.copy(isSheetOpen = false)
    }

    fun refreshTargets() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingTargets = true, error = null)
            runCatching { remotePlaybackRepository.listCastTargets() }
                .onSuccess { targets ->
                    _uiState.value = _uiState.value.copy(
                        isLoadingTargets = false,
                        targets = targets,
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(
                        isLoadingTargets = false,
                        error = Strings.get(Strings.StringKey.CAST_FAILED),
                    )
                }
        }
    }

    fun castTo(target: CastTarget) {
        val itemId = _uiState.value.pendingItemId ?: return
        val startTicks = _uiState.value.pendingStartTicks
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingTargets = true, error = null)
            runCatching {
                remotePlaybackRepository.playOn(
                    targetSessionId = target.sessionId,
                    itemId = itemId,
                    startPositionTicks = startTicks,
                )
            }.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isLoadingTargets = false,
                    isSheetOpen = false,
                )
                castSessionController.onCastStarted(
                    sessionId = target.sessionId,
                    deviceName = target.deviceName,
                    itemId = itemId,
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(
                    isLoadingTargets = false,
                    error = Strings.get(Strings.StringKey.CAST_FAILED),
                )
            }
        }
    }

    fun toggleRemotePause() {
        viewModelScope.launch {
            runCatching { castSessionController.togglePause() }
        }
    }

    fun stopCast() {
        viewModelScope.launch {
            runCatching { castSessionController.stop() }
        }
    }
}
