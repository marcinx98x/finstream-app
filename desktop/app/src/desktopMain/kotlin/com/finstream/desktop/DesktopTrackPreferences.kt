package com.finstream.desktop

import com.finstream.shared.settings.DefaultAudioLanguage
import com.finstream.shared.settings.DefaultSubtitlePreference

internal fun preferredAudioTrackId(
    tracks: List<VlcTrack>,
    language: DefaultAudioLanguage,
): Int? {
    val tokens = when (language) {
        DefaultAudioLanguage.POLISH -> listOf("polski", "polish", "pol", "pl")
        DefaultAudioLanguage.ENGLISH -> listOf("english", "angielski", "eng", "en")
    }
    return tracks.firstOrNull { track -> labelMatchesLanguage(track.label, tokens) }?.id
}

internal fun preferredSubtitleTrackId(
    tracks: List<VlcTrack>,
    preference: DefaultSubtitlePreference,
): Int? {
    if (preference == DefaultSubtitlePreference.OFF) return null
    val tokens = when (preference) {
        DefaultSubtitlePreference.OFF -> emptyList()
        DefaultSubtitlePreference.POLISH -> listOf("polski", "polish", "pol", "pl")
        DefaultSubtitlePreference.ENGLISH -> listOf("english", "angielski", "eng", "en")
    }
    return tracks.firstOrNull { track -> labelMatchesLanguage(track.label, tokens) }?.id
}

private fun labelMatchesLanguage(label: String, tokens: List<String>): Boolean {
    val lower = label.lowercase()
    return tokens.any { token ->
        lower == token ||
            lower.contains("[$token]") ||
            lower.contains("($token)") ||
            Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(lower)
    }
}
