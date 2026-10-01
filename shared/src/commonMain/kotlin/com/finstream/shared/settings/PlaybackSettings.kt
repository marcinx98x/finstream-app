package com.finstream.shared.settings

/**
 * Max output resolution / bitrate ceiling for streaming.
 *
 * [AUTO] does not downscale — Direct Play when possible, and forced re-encodes keep source
 * resolution (up to the bitrate cap). Lower steps exist for weaker NAS boxes; stronger hosts
 * can stay on Auto or 4K without the app silently cutting quality.
 *
 * Auto does **not** adapt mid-playback when the server struggles; the user picks a lower step.
 */
enum class MaxPlaybackResolution(
    val maxWidth: Int?,
    val maxHeight: Int?,
    val maxBitrateBps: Long,
) {
    AUTO(maxWidth = null, maxHeight = null, maxBitrateBps = 120_000_000),
    P2160(maxWidth = 3840, maxHeight = 2160, maxBitrateBps = 40_000_000),
    P1440(maxWidth = 2560, maxHeight = 1440, maxBitrateBps = 16_000_000),
    P1080(maxWidth = 1920, maxHeight = 1080, maxBitrateBps = 8_000_000),
    P720(maxWidth = 1280, maxHeight = 720, maxBitrateBps = 4_000_000),
    P480(maxWidth = 854, maxHeight = 480, maxBitrateBps = 2_000_000),
    ;

    companion object {
        fun fromName(name: String?): MaxPlaybackResolution =
            entries.find { it.name == name } ?: AUTO

        /** Maps the retired Mbps-only presets onto the resolution ladder. */
        fun fromLegacyQualityName(name: String?): MaxPlaybackResolution =
            when (StreamingQualityPreset.fromName(name)) {
                StreamingQualityPreset.AUTO -> AUTO
                StreamingQualityPreset.HIGH -> P2160
                StreamingQualityPreset.MEDIUM -> P1080
                StreamingQualityPreset.LOW -> P720
            }
    }
}

/** Kept only to migrate DataStore / desktop settings from older builds. */
enum class StreamingQualityPreset(val maxBitrateBps: Long) {
    AUTO(120_000_000),
    HIGH(40_000_000),
    MEDIUM(8_000_000),
    LOW(4_000_000),
    ;

    companion object {
        fun fromName(name: String?): StreamingQualityPreset =
            entries.find { it.name == name } ?: AUTO
    }
}

enum class PlaybackMode {
    AUTO,
    DIRECT_ONLY,
    FORCE_TRANSCODE,
    ;

    companion object {
        fun fromName(name: String?): PlaybackMode =
            entries.find { it.name == name } ?: AUTO
    }
}

enum class DefaultAudioLanguage {
    POLISH,
    ENGLISH,
    ;

    companion object {
        fun fromName(name: String?): DefaultAudioLanguage =
            entries.find { it.name == name } ?: POLISH
    }
}

enum class DefaultSubtitlePreference {
    OFF,
    POLISH,
    ENGLISH,
    ;

    companion object {
        fun fromName(name: String?): DefaultSubtitlePreference =
            entries.find { it.name == name } ?: OFF
    }
}

/**
 * Playback backend. [AUTO] starts on ExoPlayer and falls back to MPV when the hardware decoder
 * refuses the stream; MPV requires API 26 and is ignored on older devices.
 */
enum class VideoEngine {
    AUTO,
    EXOPLAYER,
    MPV,
    ;

    companion object {
        fun fromName(name: String?): VideoEngine =
            entries.find { it.name == name } ?: AUTO
    }
}

/**
 * Real-time loudness leveling applied on the device to movies and trailers. [STRONG] also
 * squeezes the gap between dialogue and loud effects (night mode).
 */
enum class AudioLeveling {
    OFF,
    LIGHT,
    STRONG,
    ;

    companion object {
        fun fromName(name: String?): AudioLeveling =
            entries.find { it.name == name } ?: LIGHT
    }
}

data class StoredPlaybackSettings(
    val maxResolution: MaxPlaybackResolution = MaxPlaybackResolution.AUTO,
    val playbackMode: PlaybackMode = PlaybackMode.AUTO,
    val defaultAudioLanguage: DefaultAudioLanguage = DefaultAudioLanguage.POLISH,
    val defaultSubtitlePreference: DefaultSubtitlePreference = DefaultSubtitlePreference.OFF,
    val autoplayNextEpisode: Boolean = true,
    val startupIntroEnabled: Boolean = false,
    val videoEngine: VideoEngine = VideoEngine.AUTO,
    val audioLeveling: AudioLeveling = AudioLeveling.LIGHT,
    /** Android TV only: switch the display refresh rate to match the video frame rate. */
    val matchFrameRate: Boolean = false,
    /** Android TV only: minutes of remote inactivity before the in-app screensaver; 0 = off. */
    val screensaverTimeoutMinutes: Int = DEFAULT_SCREENSAVER_TIMEOUT_MINUTES,
)

const val DEFAULT_SCREENSAVER_TIMEOUT_MINUTES = 5
val SCREENSAVER_TIMEOUT_OPTIONS = listOf(0, 1, 5, 10, 15, 30)
