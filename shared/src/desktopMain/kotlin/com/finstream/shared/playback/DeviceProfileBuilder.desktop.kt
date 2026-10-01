package com.finstream.shared.playback

import com.finstream.shared.model.DeviceProfile

actual fun createPlatformDeviceProfile(maxStreamingBitrate: Long): DeviceProfile =
    buildDeviceProfile(
        name = "FinStream Desktop",
        maxStreamingBitrate = maxStreamingBitrate,
        videoContainers = listOf(
            ContainerCodecSet(
                container = "mp4,fmp4,m4v,mov",
                videoCodecs = "h264,hevc,av1,vp9,mpeg4,mpeg2video,vc1",
                audioCodecs = "aac,mp3,ac3,eac3,opus,flac,alac,truehd,dtshd",
            ),
            ContainerCodecSet(
                container = "mkv",
                videoCodecs = "h264,hevc,av1,vp8,vp9,mpeg4,mpeg2video,vc1",
                audioCodecs = "aac,mp3,ac3,eac3,dts,flac,opus,vorbis,truehd,dtshd,wmapro",
            ),
            ContainerCodecSet(
                container = "webm",
                videoCodecs = "vp8,vp9,av1",
                audioCodecs = "vorbis,opus",
            ),
            ContainerCodecSet(
                container = "ts,mpegts,avi",
                videoCodecs = "h264,hevc,mpeg2video,mpeg4,vc1",
                audioCodecs = "aac,mp3,ac3,eac3,dts,truehd",
            ),
        ),
        audioContainers = listOf(
            ContainerCodecSet(container = "mp3", audioCodecs = "mp3"),
            ContainerCodecSet(container = "flac", audioCodecs = "flac"),
            ContainerCodecSet(container = "ogg", audioCodecs = "vorbis,opus,flac"),
            ContainerCodecSet(container = "wav", audioCodecs = "pcm_s16le,pcm_s24le"),
            ContainerCodecSet(container = "aac,m4a", audioCodecs = "aac,alac,wma"),
        ),
        preferredVideoCodecs = preferredTranscodeVideoCodecs(supportsHevc = true),
    )
