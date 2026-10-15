package com.finstream.ui.player

import android.view.ViewGroup
import com.finstream.android.core.playback.PlaybackFailure
import com.finstream.shared.model.PlayerAudioTrack
import com.finstream.shared.model.PlayerSubtitleTrack
import com.finstream.shared.settings.AudioLeveling

/**
 * Narrow playback contract shared by the ExoPlayer and MPV backends.
 *
 * Only covers what the player screen actually drives, so a backend swap never reaches the UI:
 * the controls, overlays and progress bar keep talking to the view model in milliseconds.
 */
interface PlaybackEngine {
    var listener: PlaybackEngineListener?

    /** Adds the backend's video view to [container]. The container is emptied first. */
    fun attach(container: ViewGroup)

    fun load(
        url: String,
        startPositionMs: Long,
        subtitleVttUrl: String?,
        authorizationHeader: String? = null,
    )

    fun play()

    fun pause()

    fun seekTo(positionMs: Long)

    /** Takes effect on the running stream; see [com.finstream.shared.settings.AudioLeveling]. */
    fun setAudioLeveling(mode: AudioLeveling)

    fun release()

    val currentPositionMs: Long

    /** Zero when unknown; callers fall back to the item runtime. */
    val durationMs: Long

    val bufferedPositionMs: Long

    fun applyTracks(selection: EngineTrackSelection, force: Boolean)
}

interface PlaybackEngineListener {
    fun onReady()

    fun onEnded()

    fun onPlayingChanged(isPlaying: Boolean)

    /** Fatal for this backend. The view model decides whether to fall back or surface it. */
    fun onError(failure: PlaybackFailure)

    fun onTracksAvailable()
}

data class EngineTrackSelection(
    val audioTracks: List<PlayerAudioTrack>,
    val subtitleTracks: List<PlayerSubtitleTrack>,
    val selectedAudioIndex: Int?,
    val selectedSubtitleIndex: Int?,
    val subtitlesDisabled: Boolean,
    val hasSidecarSubtitles: Boolean,
)
