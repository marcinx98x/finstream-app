package com.finstream.shared.settings

import com.finstream.shared.model.PlayerAudioTrack
import com.finstream.shared.model.PlayerSubtitleTrack

object TrackLanguageMatcher {

    fun selectAudioTrackIndex(
        tracks: List<PlayerAudioTrack>,
        preferred: DefaultAudioLanguage,
    ): Int? {
        if (tracks.isEmpty()) return null

        val preferredSubstrings = when (preferred) {
            DefaultAudioLanguage.POLISH -> listOf("pol", "pl", "polski", "polish")
            DefaultAudioLanguage.ENGLISH -> listOf("eng", "en", "angielski", "english")
        }

        val preferredMatch = tracks.firstOrNull { track ->
            matchesAnyLanguage(track.language, track.label, preferredSubstrings)
        }

        return preferredMatch?.index
            ?: tracks.firstOrNull { it.isDefault }?.index
            ?: tracks.firstOrNull()?.index
    }

    /**
     * Prefer a stereo (or mono) track in the preferred language for tile previews.
     * Falls back to any stereo track, then normal language selection.
     */
    fun selectAudioTrackIndexPreferStereo(
        tracks: List<PlayerAudioTrack>,
        preferred: DefaultAudioLanguage,
    ): Int? {
        if (tracks.isEmpty()) return null
        val stereo = tracks.filter { it.channels != null && it.channels <= 2 }
        if (stereo.isNotEmpty()) {
            return selectAudioTrackIndex(stereo, preferred)
        }
        return selectAudioTrackIndex(tracks, preferred)
    }

    fun selectSubtitleTrackIndex(
        tracks: List<PlayerSubtitleTrack>,
        preferred: DefaultSubtitlePreference,
    ): Int? {
        if (preferred == DefaultSubtitlePreference.OFF) return null
        if (tracks.isEmpty()) return null

        val preferredSubstrings = when (preferred) {
            DefaultSubtitlePreference.POLISH -> listOf("pol", "pl", "polski", "polish")
            DefaultSubtitlePreference.ENGLISH -> listOf("eng", "en", "angielski", "english")
            DefaultSubtitlePreference.OFF -> emptyList() // unreachable
        }

        val preferredMatch = tracks.firstOrNull { track ->
            matchesAnyLanguage(track.language, track.label, preferredSubstrings)
        }

        return preferredMatch?.index
            ?: tracks.firstOrNull { it.isDefault }?.index
    }

    private fun matchesAnyLanguage(
        language: String?,
        label: String,
        substrings: List<String>,
    ): Boolean {
        val lang = language?.lowercase()?.trim().orEmpty()
        val text = label.lowercase()
        return substrings.any { sub ->
            (sub.isNotBlank() && (lang.contains(sub) || text.contains(sub)))
        }
    }
}

