package com.finstream.shared.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PlaybackInfoRequest(
    @SerialName("UserId") val userId: String,
    @SerialName("StartTimeTicks") val startTimeTicks: Long = 0,
    @SerialName("MaxStreamingBitrate") val maxStreamingBitrate: Long,
    @SerialName("DeviceProfile") val deviceProfile: DeviceProfile,
    @SerialName("EnableDirectPlay") val enableDirectPlay: Boolean = true,
    @SerialName("EnableDirectStream") val enableDirectStream: Boolean = true,
    @SerialName("EnableTranscoding") val enableTranscoding: Boolean = true,
    @SerialName("AllowVideoStreamCopy") val allowVideoStreamCopy: Boolean = true,
    @SerialName("AllowAudioStreamCopy") val allowAudioStreamCopy: Boolean = true,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int? = null,
    @SerialName("SubtitleStreamIndex") val subtitleStreamIndex: Int? = null,
)

@Serializable
data class DeviceProfile(
    @SerialName("Name") val name: String,
    // Jellyfin 10.10+ types DeviceProfile.Id as Guid?; non-GUID strings cause POST PlaybackInfo 400.
    @SerialName("Id") val id: String? = null,
    @SerialName("MaxStreamingBitrate") val maxStreamingBitrate: Long,
    @SerialName("MaxStaticBitrate") val maxStaticBitrate: Long,
    @SerialName("MusicStreamingTranscodingBitrate") val musicStreamingTranscodingBitrate: Long = 384_000,
    @SerialName("DirectPlayProfiles") val directPlayProfiles: List<DirectPlayProfile>,
    @SerialName("TranscodingProfiles") val transcodingProfiles: List<TranscodingProfile>,
    @SerialName("ContainerProfiles") val containerProfiles: List<ContainerProfile> = emptyList(),
    @SerialName("CodecProfiles") val codecProfiles: List<CodecProfile> = emptyList(),
    @SerialName("SubtitleProfiles") val subtitleProfiles: List<SubtitleProfile>,
    @SerialName("ResponseProfiles") val responseProfiles: List<ResponseProfile>,
)

@Serializable
data class DirectPlayProfile(
    @SerialName("Container") val container: String? = null,
    @SerialName("Type") val type: String,
    @SerialName("VideoCodec") val videoCodec: String? = null,
    @SerialName("AudioCodec") val audioCodec: String? = null,
)

@Serializable
data class TranscodingProfile(
    @SerialName("Container") val container: String? = null,
    @SerialName("Type") val type: String,
    @SerialName("VideoCodec") val videoCodec: String? = null,
    @SerialName("AudioCodec") val audioCodec: String? = null,
    @SerialName("Protocol") val protocol: String,
    @SerialName("EstimateContentLength") val estimateContentLength: Boolean = false,
    @SerialName("EnableMpegtsM2TsMode") val enableMpegtsM2TsMode: Boolean = false,
    @SerialName("TranscodeSeekInfo") val transcodeSeekInfo: String = "Auto",
    @SerialName("BreakOnNonKeyFrames") val breakOnNonKeyFrames: Boolean = false,
    @SerialName("Context") val context: String = "Streaming",
    @SerialName("MaxAudioChannels") val maxAudioChannels: String? = null,
    @SerialName("MinSegments") val minSegments: Int = 0,
    @SerialName("SegmentLength") val segmentLength: Int = 0,
)

@Serializable
data class ContainerProfile(
    @SerialName("Type") val type: String,
    @SerialName("Container") val container: String? = null,
    @SerialName("Conditions") val conditions: List<ProfileCondition> = emptyList(),
)

@Serializable
data class CodecProfile(
    @SerialName("Type") val type: String,
    @SerialName("Codec") val codec: String,
    @SerialName("Conditions") val conditions: List<ProfileCondition> = emptyList(),
    @SerialName("ApplyConditions") val applyConditions: List<ProfileCondition> = emptyList(),
)

@Serializable
data class ProfileCondition(
    @SerialName("Condition") val condition: String,
    @SerialName("Property") val property: String,
    @SerialName("Value") val value: String,
    @SerialName("IsRequired") val isRequired: Boolean = false,
)

@Serializable
data class SubtitleProfile(
    @SerialName("Format") val format: String,
    @SerialName("Method") val method: String,
)

@Serializable
data class ResponseProfile(
    @SerialName("Container") val container: String,
    @SerialName("MimeType") val mimeType: String,
    @SerialName("Type") val type: String,
)

enum class PlayMethod(val apiValue: String) {
    DirectPlay("DirectPlay"),
    DirectStream("DirectStream"),
    Transcode("Transcode"),
}
