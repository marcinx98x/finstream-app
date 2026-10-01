package com.finstream.shared.playback

import com.finstream.shared.model.CodecProfile
import com.finstream.shared.model.ContainerProfile
import com.finstream.shared.model.DeviceProfile
import com.finstream.shared.model.DirectPlayProfile
import com.finstream.shared.model.SubtitleProfile
import com.finstream.shared.model.TranscodingProfile

internal fun buildDeviceProfile(
    name: String,
    maxStreamingBitrate: Long,
    videoContainers: List<ContainerCodecSet>,
    audioContainers: List<ContainerCodecSet>,
    codecProfiles: List<CodecProfile> = emptyList(),
    extraTranscodingProfiles: List<TranscodingProfile> = emptyList(),
    preferredVideoCodecs: String = "h264",
): DeviceProfile {
    val directPlayProfiles = buildList {
        videoContainers.forEach { set ->
            add(
                DirectPlayProfile(
                    type = "Video",
                    container = set.container,
                    videoCodec = set.videoCodecs,
                    audioCodec = set.audioCodecs,
                ),
            )
        }
        audioContainers.forEach { set ->
            add(
                DirectPlayProfile(
                    type = "Audio",
                    container = set.container,
                    audioCodec = set.audioCodecs,
                ),
            )
        }
        add(DirectPlayProfile(type = "Photo", container = "jpg,jpeg,png,gif,webp"))
    }

    val containerProfiles = buildList {
        videoContainers.forEach { set ->
            add(ContainerProfile(type = "Video", container = set.container))
        }
        audioContainers.forEach { set ->
            add(ContainerProfile(type = "Audio", container = set.container))
        }
    }

    val transcodingProfiles = buildList {
        add(
            TranscodingProfile(
                container = "ts",
                type = "Video",
                videoCodec = preferredVideoCodecs,
                audioCodec = "aac,mp3,ac3,eac3,dts,flac,opus",
                protocol = "hls",
                estimateContentLength = true,
                transcodeSeekInfo = "Auto",
                context = "Streaming",
                maxAudioChannels = "8",
                minSegments = 2,
                segmentLength = 6,
            ),
        )
        add(
            TranscodingProfile(
                container = "mkv",
                type = "Video",
                videoCodec = preferredVideoCodecs,
                audioCodec = "aac,mp3,ac3,eac3,dts,flac,opus,truehd",
                protocol = "hls",
                estimateContentLength = true,
                transcodeSeekInfo = "Auto",
                context = "Streaming",
                maxAudioChannels = "8",
                minSegments = 2,
                segmentLength = 6,
            ),
        )
        add(
            TranscodingProfile(
                container = "mp3",
                type = "Audio",
                audioCodec = "mp3",
                protocol = "http",
                context = "Streaming",
            ),
        )
        add(
            TranscodingProfile(
                container = "aac",
                type = "Audio",
                audioCodec = "aac",
                protocol = "http",
                context = "Streaming",
            ),
        )
        addAll(extraTranscodingProfiles)
    }

    return DeviceProfile(
        name = name,
        id = name.replace(" ", "-").lowercase(),
        maxStreamingBitrate = maxStreamingBitrate,
        maxStaticBitrate = maxStreamingBitrate,
        directPlayProfiles = directPlayProfiles,
        transcodingProfiles = transcodingProfiles,
        containerProfiles = containerProfiles,
        codecProfiles = codecProfiles,
        subtitleProfiles = defaultSubtitleProfiles(),
        responseProfiles = emptyList(),
    )
}

internal data class ContainerCodecSet(
    val container: String,
    val videoCodecs: String = "",
    val audioCodecs: String = "",
)

/**
 * Conservative profile when MediaCodec scan finds no video decoders.
 * Advertises H.264 only so Jellyfin will not DirectPlay HEVC/AV1 onto unknown hardware.
 */
internal fun conservativeH264FallbackProfile(
    name: String,
    maxStreamingBitrate: Long,
): DeviceProfile =
    buildDeviceProfile(
        name = name,
        maxStreamingBitrate = maxStreamingBitrate,
        videoContainers = listOf(
            ContainerCodecSet(
                container = "mp4,fmp4,m4v",
                videoCodecs = "h264,mpeg4,mpeg2video",
                audioCodecs = "aac,mp3,ac3,eac3,opus,flac,alac",
            ),
            ContainerCodecSet(
                container = "mkv",
                videoCodecs = "h264,mpeg4,mpeg2video",
                audioCodecs = "aac,mp3,ac3,eac3,dts,flac,opus,vorbis,truehd,dtshd",
            ),
            ContainerCodecSet(
                container = "ts,mpegts",
                videoCodecs = "h264,mpeg2video,mpeg4",
                audioCodecs = "aac,mp3,ac3,eac3,dts,truehd",
            ),
            ContainerCodecSet(
                container = "avi",
                videoCodecs = "h264,mpeg4,mpeg2video",
                audioCodecs = "aac,mp3,ac3",
            ),
        ),
        audioContainers = listOf(
            ContainerCodecSet(container = "mp3", audioCodecs = "mp3"),
            ContainerCodecSet(container = "flac", audioCodecs = "flac"),
            ContainerCodecSet(container = "ogg", audioCodecs = "vorbis,opus,flac"),
            ContainerCodecSet(container = "wav", audioCodecs = "pcm_s16le,pcm_s24le"),
            ContainerCodecSet(container = "aac,m4a", audioCodecs = "aac,alac"),
        ),
        preferredVideoCodecs = preferredTranscodeVideoCodecs(supportsHevc = false),
    )

private fun defaultSubtitleProfiles(): List<SubtitleProfile> = buildList {
    listOf("srt", "subrip", "ass", "ssa", "vtt", "webvtt", "sub").forEach { format ->
        add(SubtitleProfile(format = format, method = "External"))
        add(SubtitleProfile(format = format, method = "Embed"))
    }
    listOf("pgssub", "dvdsub", "dvbsub", "idx").forEach { format ->
        add(SubtitleProfile(format = format, method = "Embed"))
    }
}

expect fun createPlatformDeviceProfile(maxStreamingBitrate: Long): DeviceProfile
