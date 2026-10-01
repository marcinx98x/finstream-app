package com.finstream.ui.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.finstream.shared.model.PlayerAudioTrack
import com.finstream.shared.model.PlayerSubtitleTrack

/**
 * Per-player memo of the last applied selection. Instance scoped so a trailer preview and the
 * main player cannot invalidate each other.
 */
class TrackApplyState {
    internal var lastAppliedTrackKey: TrackApplyKey? = null

    fun reset() {
        lastAppliedTrackKey = null
    }
}

internal data class TrackApplyKey(
    val audioIndex: Int?,
    val subtitleIndex: Int?,
    val subtitlesDisabled: Boolean,
    val hasSidecarSubtitles: Boolean,
)

fun applyJellyfinTracks(
    state: TrackApplyState,
    player: ExoPlayer,
    trackSelector: DefaultTrackSelector,
    audioTracks: List<PlayerAudioTrack>,
    subtitleTracks: List<PlayerSubtitleTrack>,
    selectedAudioIndex: Int?,
    selectedSubtitleIndex: Int?,
    subtitlesDisabled: Boolean,
    hasSidecarSubtitles: Boolean,
    force: Boolean = false,
): Boolean {
    val key = TrackApplyKey(
        audioIndex = selectedAudioIndex,
        subtitleIndex = selectedSubtitleIndex,
        subtitlesDisabled = subtitlesDisabled,
        hasSidecarSubtitles = hasSidecarSubtitles,
    )
    if (!force && key == state.lastAppliedTrackKey) return false

    val tracks = player.currentTracks
    if (tracks.isEmpty) return false

    var parametersBuilder = trackSelector.parameters.buildUpon()

    when {
        subtitlesDisabled -> {
            parametersBuilder = parametersBuilder
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
        hasSidecarSubtitles -> {
            parametersBuilder = parametersBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            parametersBuilder = selectSidecarTextTrack(parametersBuilder, tracks)
        }
        selectedSubtitleIndex != null -> {
            parametersBuilder = parametersBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            findTextTrack(tracks, subtitleTracks, selectedSubtitleIndex)?.let { (group, trackIndex) ->
                parametersBuilder = parametersBuilder.setOverrideForType(
                    TrackSelectionOverride(group.mediaTrackGroup, trackIndex),
                )
            }
        }
    }

    if (selectedAudioIndex != null) {
        findAudioTrack(tracks, audioTracks, selectedAudioIndex)?.let { (group, trackIndex) ->
            parametersBuilder = parametersBuilder.setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, trackIndex),
            )
        }
    }

    trackSelector.parameters = parametersBuilder.build()
    state.lastAppliedTrackKey = key
    return true
}

private fun selectSidecarTextTrack(
    builder: DefaultTrackSelector.Parameters.Builder,
    tracks: Tracks,
): DefaultTrackSelector.Parameters.Builder {
    for (group in tracks.groups) {
        if (group.type != C.TRACK_TYPE_TEXT) continue
        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSupported(trackIndex)) continue
            if (isSidecarSubtitleFormat(group.getTrackFormat(trackIndex))) {
                return builder
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
            }
        }
    }
    return builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
}

private fun isSidecarSubtitleFormat(format: Format): Boolean {
    val id = format.id ?: return false
    return id.contains("subtitle", ignoreCase = true) ||
        id.contains("vtt", ignoreCase = true) ||
        format.sampleMimeType == MimeTypes.TEXT_VTT
}

private fun findAudioTrack(
    tracks: Tracks,
    audioTracks: List<PlayerAudioTrack>,
    selectedAudioIndex: Int,
): Pair<Tracks.Group, Int>? {
    val sortedJellyfin = audioTracks.sortedBy { it.index }
    val targetPosition = sortedJellyfin.indexOfFirst { it.index == selectedAudioIndex }
    if (targetPosition < 0) return null

    var audioCounter = 0
    for (group in tracks.groups) {
        if (group.type != C.TRACK_TYPE_AUDIO) continue
        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSupported(trackIndex)) continue
            if (audioCounter == targetPosition) {
                return group to trackIndex
            }
            audioCounter++
        }
    }
    return null
}

private fun findTextTrack(
    tracks: Tracks,
    subtitleTracks: List<PlayerSubtitleTrack>,
    selectedSubtitleIndex: Int,
): Pair<Tracks.Group, Int>? {
    val sortedJellyfin = subtitleTracks.sortedBy { it.index }
    val targetPosition = sortedJellyfin.indexOfFirst { it.index == selectedSubtitleIndex }
    if (targetPosition < 0) return null

    var textCounter = 0
    for (group in tracks.groups) {
        if (group.type != C.TRACK_TYPE_TEXT) continue
        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSupported(trackIndex)) continue
            if (isSidecarSubtitleFormat(group.getTrackFormat(trackIndex))) continue
            if (textCounter == targetPosition) {
                return group to trackIndex
            }
            textCounter++
        }
    }
    return null
}
