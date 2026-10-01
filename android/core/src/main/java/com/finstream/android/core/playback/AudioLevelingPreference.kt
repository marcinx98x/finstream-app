package com.finstream.android.core.playback

import com.finstream.shared.settings.AppSettingsStorage
import com.finstream.shared.settings.AudioLeveling
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * In-memory mirror of [com.finstream.shared.settings.StoredPlaybackSettings.audioLeveling] so
 * players and trailers already on screen pick up a change without being recreated.
 */
class AudioLevelingPreference(appSettingsStorage: AppSettingsStorage) {
    private val _mode = MutableStateFlow(AudioLeveling.LIGHT)
    val mode: StateFlow<AudioLeveling> = _mode.asStateFlow()

    /** A save that lands before the initial disk read must not be overwritten by it. */
    @Volatile
    private var userUpdated = false

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { appSettingsStorage.getPlaybackSettings().audioLeveling }
                .onSuccess { if (!userUpdated) _mode.value = it }
        }
    }

    fun update(mode: AudioLeveling) {
        userUpdated = true
        _mode.value = mode
    }
}
