package com.finstream.shared.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SessionInfoDto(
    @SerialName("Id") val id: String,
    @SerialName("UserId") val userId: String? = null,
    @SerialName("UserName") val userName: String? = null,
    @SerialName("Client") val client: String? = null,
    @SerialName("DeviceId") val deviceId: String? = null,
    @SerialName("DeviceName") val deviceName: String? = null,
    @SerialName("SupportsRemoteControl") val supportsRemoteControl: Boolean = false,
    @SerialName("SupportsMediaControl") val supportsMediaControl: Boolean = false,
)

@Serializable
data class ClientCapabilitiesDto(
    @SerialName("PlayableMediaTypes") val playableMediaTypes: List<String> = listOf("Video", "Audio"),
    /**
     * Must match Jellyfin [GeneralCommandType] enum names exactly.
     * Invalid values (e.g. "Playstate", "Pause") cause Capabilities/Full to 400 —
     * then SupportsRemoteControl stays false and cast discovery finds nothing.
     */
    @SerialName("SupportedCommands") val supportedCommands: List<String> = listOf(
        "Play",
        "PlayState",
        "PlayNext",
        "DisplayMessage",
    ),
    @SerialName("SupportsMediaControl") val supportsMediaControl: Boolean = true,
    @SerialName("SupportsPersistentIdentifier") val supportsPersistentIdentifier: Boolean = true,
)

/** Cast target shown in the phone/desktop picker. */
data class CastTarget(
    val sessionId: String,
    val deviceName: String,
    val deviceId: String,
    val userId: String,
    val userName: String?,
)

sealed class RemotePlaybackCommand {
    data class Play(
        val itemId: String,
        val startPositionTicks: Long,
        val controllingUserId: String?,
    ) : RemotePlaybackCommand()

    data class Playstate(
        val command: PlaystateCommand,
        val seekPositionTicks: Long? = null,
    ) : RemotePlaybackCommand()
}

enum class PlaystateCommand {
    Stop,
    Pause,
    Unpause,
    Seek,
    NextTrack,
    PreviousTrack,
    Unknown,
}
