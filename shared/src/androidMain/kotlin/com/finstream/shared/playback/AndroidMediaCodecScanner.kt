package com.finstream.shared.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import com.finstream.shared.model.CodecProfile

internal data class ScannedCodecCapabilities(
    val video: List<ContainerCodecSet>,
    val audio: List<ContainerCodecSet>,
    val codecProfiles: List<CodecProfile>,
    val hasVideoSupport: Boolean,
    val supportsHevc: Boolean,
)

private data class VideoCodecLimits(
    val maxWidth: Int,
    val maxHeight: Int,
)

internal object AndroidMediaCodecScanner {
    /**
     * Set from the Application before the profile is warmed. Without it the audio bitstream
     * formats fall back to whatever MediaCodecList reports, since passthrough cannot be probed.
     */
    @Volatile
    var appContext: Context? = null

    private const val CACHE_TTL_MS = 30L * 60L * 1000L

    @Volatile
    private var cached: ScannedCodecCapabilities? = null

    @Volatile
    private var cachedAtMs: Long = 0L

    fun invalidate() {
        cached = null
        cachedAtMs = 0L
    }

    fun getContainerCodecSets(): ScannedCodecCapabilities {
        val now = System.currentTimeMillis()
        val existing = cached
        if (existing != null && now - cachedAtMs < CACHE_TTL_MS) {
            return existing
        }
        val scanned = scanCodecs()
        cached = scanned
        cachedAtMs = now
        return scanned
    }

    private fun scanCodecs(): ScannedCodecCapabilities {
        val detectedVideoCodecs = linkedSetOf<String>()
        val detectedAudioCodecs = linkedSetOf<String>()
        val videoLimits = linkedMapOf<String, VideoCodecLimits>()

        var supportsAvc = false
        var supportsAvcHigh10 = false
        var avcMainLevel: Int? = null
        var avcHigh10Level: Int? = null
        var supportsHevc = false
        var supportsHevcMain10 = false
        var hevcMainLevel: Int? = null
        var hevcMain10Level: Int? = null
        var supportsAv1 = false
        var supportsAv1Main10 = false
        var supportsVc1 = false

        var hevcHdr10 = false
        var hevcHdr10Plus = false
        var hevcDolbyVision = false
        var hevcDolbyVisionEL = false
        var av1Hdr10 = false
        var av1Hdr10Plus = false
        var av1DolbyVision = false
        var dolbyVisionFlags = DolbyVisionFlags()

        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        for (codecInfo in codecList.codecInfos) {
            if (codecInfo.isEncoder) continue

            for (mimeType in codecInfo.supportedTypes) {
                when (mimeType) {
                    "video/dolby-vision",
                    -> {
                        val profiles = runCatching {
                            codecInfo.getCapabilitiesForType(mimeType).profileLevels.map { it.profile }
                        }.getOrElse { emptyList() }
                        dolbyVisionFlags = if (profiles.isEmpty()) {
                            // Unknown profile list: assume HEVC DV only (not AV1).
                            dolbyVisionFlags.copy(
                                hevcDolbyVision = true,
                                hevcDolbyVisionEL = dolbyVisionFlags.hevcDolbyVisionEL ||
                                    Build.VERSION.SDK_INT < Build.VERSION_CODES.R,
                            )
                        } else {
                            profiles.fold(dolbyVisionFlags) { acc, profile ->
                                mergeDolbyVisionProfile(profile, acc)
                            }
                        }
                        hevcDolbyVision = dolbyVisionFlags.hevcDolbyVision
                        hevcDolbyVisionEL = dolbyVisionFlags.hevcDolbyVisionEL
                        av1DolbyVision = dolbyVisionFlags.av1DolbyVision
                    }
                }

                mimeToVideoCodec(mimeType)?.let { codec ->
                    detectedVideoCodecs.add(codec)
                    collectVideoLimits(codecInfo, mimeType, codec, videoLimits)

                    when (codec) {
                        "h264" -> {
                            supportsAvc = true
                            runCatching {
                                val caps = codecInfo.getCapabilitiesForType(mimeType)
                                for (pl in caps.profileLevels) {
                                    when (pl.profile) {
                                        MediaCodecInfo.CodecProfileLevel.AVCProfileHigh10 -> {
                                            supportsAvcHigh10 = true
                                            avcHigh10Level = maxOf(
                                                avcHigh10Level ?: 0,
                                                avcLevelToJellyfin(pl.level),
                                            ).takeIf { it > 0 }
                                        }
                                        MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline,
                                        MediaCodecInfo.CodecProfileLevel.AVCProfileMain,
                                        MediaCodecInfo.CodecProfileLevel.AVCProfileHigh,
                                        -> {
                                            avcMainLevel = maxOf(
                                                avcMainLevel ?: 0,
                                                avcLevelToJellyfin(pl.level),
                                            ).takeIf { it > 0 }
                                        }
                                    }
                                }
                            }
                        }
                        "hevc" -> {
                            supportsHevc = true
                            runCatching {
                                val caps = codecInfo.getCapabilitiesForType(mimeType)
                                for (pl in caps.profileLevels) {
                                    when (pl.profile) {
                                        MediaCodecInfo.CodecProfileLevel.HEVCProfileMain -> {
                                            hevcMainLevel = maxOf(
                                                hevcMainLevel ?: 0,
                                                hevcLevelToJellyfin(pl.level),
                                            ).takeIf { it > 0 }
                                        }
                                        MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 -> {
                                            supportsHevcMain10 = true
                                            hevcMain10Level = maxOf(
                                                hevcMain10Level ?: 0,
                                                hevcLevelToJellyfin(pl.level),
                                            ).takeIf { it > 0 }
                                        }
                                        else -> {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                                pl.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10
                                            ) {
                                                supportsHevcMain10 = true
                                                hevcHdr10 = true
                                                hevcMain10Level = maxOf(
                                                    hevcMain10Level ?: 0,
                                                    hevcLevelToJellyfin(pl.level),
                                                ).takeIf { it > 0 }
                                            }
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                                pl.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10Plus
                                            ) {
                                                supportsHevcMain10 = true
                                                hevcHdr10Plus = true
                                                hevcMain10Level = maxOf(
                                                    hevcMain10Level ?: 0,
                                                    hevcLevelToJellyfin(pl.level),
                                                ).takeIf { it > 0 }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "av1" -> {
                            supportsAv1 = true
                            runCatching {
                                val caps = codecInfo.getCapabilitiesForType(mimeType)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    for (pl in caps.profileLevels) {
                                        when (pl.profile) {
                                            MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10 -> {
                                                supportsAv1Main10 = true
                                            }
                                            MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10HDR10 -> {
                                                supportsAv1Main10 = true
                                                av1Hdr10 = true
                                            }
                                            MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10HDR10Plus -> {
                                                supportsAv1Main10 = true
                                                av1Hdr10Plus = true
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "vc1" -> supportsVc1 = true
                    }
                }
                mimeToAudioCodec(mimeType)?.let { codec ->
                    detectedAudioCodecs.add(codec)
                }
            }
        }

        val playableAudioCodecs = detectedAudioCodecs +
            ALWAYS_PLAYABLE_AUDIO_CODECS +
            detectPassthroughAudioCodecs()

        val videoContainers = buildList {
            SUPPORTED_CONTAINER_FORMATS.forEachIndexed { index, container ->
                val codecs = AVAILABLE_VIDEO_CODECS[index]
                    .filter { detectedVideoCodecs.contains(it) }
                    .filter { codec ->
                        // Sony/Android deklaruje AV1, ale w praktyce MKV+AV1 często daje tylko dźwięk.
                        !(container == "mkv" && codec == "av1")
                    }
                    .joinToString(",")
                val audioCodecs = AVAILABLE_AUDIO_CODECS[index]
                    .filter { it in playableAudioCodecs }
                    .joinToString(",")
                if (codecs.isNotEmpty()) {
                    add(ContainerCodecSet(container = container, videoCodecs = codecs, audioCodecs = audioCodecs))
                }
            }
        }

        val audioContainers = buildList {
            SUPPORTED_CONTAINER_FORMATS.forEachIndexed { index, container ->
                val codecs = AVAILABLE_AUDIO_CODECS[index]
                    .filter { it in playableAudioCodecs }
                    .joinToString(",")
                if (codecs.isNotEmpty()) {
                    add(ContainerCodecSet(container = container, audioCodecs = codecs))
                }
            }
        }

        val support = VideoCodecSupport(
            supportsAvc = supportsAvc,
            supportsAvcHigh10 = supportsAvcHigh10,
            avcMainLevel = avcMainLevel,
            avcHigh10Level = avcHigh10Level,
            supportsHevc = supportsHevc,
            supportsHevcMain10 = supportsHevcMain10,
            hevcMainLevel = hevcMainLevel,
            hevcMain10Level = hevcMain10Level,
            supportsAv1 = supportsAv1,
            supportsAv1Main10 = supportsAv1Main10,
            supportsVc1 = supportsVc1,
            maxWidthByCodec = videoLimits.mapValues { it.value.maxWidth },
            maxHeightByCodec = videoLimits.mapValues { it.value.maxHeight },
            hdr = HdrCodecSupport(
                hevcHdr10 = hevcHdr10,
                hevcHdr10Plus = hevcHdr10Plus,
                hevcDolbyVision = hevcDolbyVision,
                hevcDolbyVisionEL = hevcDolbyVisionEL,
                av1Hdr10 = av1Hdr10,
                av1Hdr10Plus = av1Hdr10Plus,
                av1DolbyVision = av1DolbyVision,
            ),
        )

        return ScannedCodecCapabilities(
            video = videoContainers,
            audio = audioContainers,
            codecProfiles = buildAtvStyleCodecProfiles(support),
            hasVideoSupport = videoContainers.isNotEmpty(),
            supportsHevc = supportsHevc,
        )
    }

    /**
     * Bitstream formats the device cannot decode but the connected receiver/TV can accept over
     * passthrough. Without this probe the profile would either lie about DTS/TrueHD support or
     * drop it on setups that handle it fine.
     */
    private fun detectPassthroughAudioCodecs(): Set<String> {
        val context = appContext ?: return emptySet()
        val audioManager = runCatching {
            context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull() ?: return emptySet()

        val devices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull() ?: return emptySet()

        val codecs = linkedSetOf<String>()
        for (device in devices) {
            if (!device.isPassthroughCapableOutput()) continue
            for (encoding in device.encodings) {
                encodingToCodecs(encoding).forEach(codecs::add)
            }
        }
        return codecs
    }

    private fun AudioDeviceInfo.isPassthroughCapableOutput(): Boolean = when (type) {
        AudioDeviceInfo.TYPE_HDMI,
        AudioDeviceInfo.TYPE_HDMI_ARC,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_AUX_LINE,
        -> true
        else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            type == AudioDeviceInfo.TYPE_HDMI_EARC
    }

    private fun encodingToCodecs(encoding: Int): List<String> = when (encoding) {
        AudioFormat.ENCODING_AC3 -> listOf("ac3")
        AudioFormat.ENCODING_E_AC3 -> listOf("eac3")
        AudioFormat.ENCODING_DTS -> listOf("dts")
        AudioFormat.ENCODING_DTS_HD -> listOf("dts", "dtshd")
        AudioFormat.ENCODING_DOLBY_TRUEHD -> listOf("truehd", "mlp")
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            encoding == AudioFormat.ENCODING_E_AC3_JOC
        ) {
            listOf("eac3")
        } else {
            emptyList()
        }
    }

    /**
     * Keeps the best limits across every decoder that claims the codec, so a device with both a
     * 1080p and a 4K decoder is not capped to the weaker one.
     */
    private fun collectVideoLimits(
        codecInfo: MediaCodecInfo,
        mimeType: String,
        codec: String,
        videoLimits: MutableMap<String, VideoCodecLimits>,
    ) {
        runCatching {
            val video = codecInfo.getCapabilitiesForType(mimeType).videoCapabilities ?: return
            val width = video.supportedWidths.upper ?: return
            val height = video.supportedHeights.upper ?: return
            val previous = videoLimits[codec]
            videoLimits[codec] = VideoCodecLimits(
                maxWidth = maxOf(previous?.maxWidth ?: 0, width),
                maxHeight = maxOf(previous?.maxHeight ?: 0, height),
            )
        }
    }

    private fun avcLevelToJellyfin(level: Int): Int = when (level) {
        MediaCodecInfo.CodecProfileLevel.AVCLevel1 -> 10
        MediaCodecInfo.CodecProfileLevel.AVCLevel1b -> 9
        MediaCodecInfo.CodecProfileLevel.AVCLevel11 -> 11
        MediaCodecInfo.CodecProfileLevel.AVCLevel12 -> 12
        MediaCodecInfo.CodecProfileLevel.AVCLevel13 -> 13
        MediaCodecInfo.CodecProfileLevel.AVCLevel2 -> 20
        MediaCodecInfo.CodecProfileLevel.AVCLevel21 -> 21
        MediaCodecInfo.CodecProfileLevel.AVCLevel22 -> 22
        MediaCodecInfo.CodecProfileLevel.AVCLevel3 -> 30
        MediaCodecInfo.CodecProfileLevel.AVCLevel31 -> 31
        MediaCodecInfo.CodecProfileLevel.AVCLevel32 -> 32
        MediaCodecInfo.CodecProfileLevel.AVCLevel4 -> 40
        MediaCodecInfo.CodecProfileLevel.AVCLevel41 -> 41
        MediaCodecInfo.CodecProfileLevel.AVCLevel42 -> 42
        MediaCodecInfo.CodecProfileLevel.AVCLevel5 -> 50
        MediaCodecInfo.CodecProfileLevel.AVCLevel51 -> 51
        MediaCodecInfo.CodecProfileLevel.AVCLevel52 -> 52
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (level) {
                MediaCodecInfo.CodecProfileLevel.AVCLevel6 -> 60
                MediaCodecInfo.CodecProfileLevel.AVCLevel61 -> 61
                MediaCodecInfo.CodecProfileLevel.AVCLevel62 -> 62
                else -> 0
            }
        } else {
            0
        }
    }

    private fun hevcLevelToJellyfin(level: Int): Int = when (level) {
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel1,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel1,
        -> 30
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel2,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel2,
        -> 60
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel21,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel21,
        -> 63
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel3,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel3,
        -> 90
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel31,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel31,
        -> 93
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel4,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel4,
        -> 120
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel41,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel41,
        -> 123
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel5,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel5,
        -> 150
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel51,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel51,
        -> 153
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel52,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel52,
        -> 156
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel6,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel6,
        -> 180
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel61,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel61,
        -> 183
        MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel62,
        MediaCodecInfo.CodecProfileLevel.HEVCHighTierLevel62,
        -> 186
        else -> 0
    }

    private fun mimeToVideoCodec(mimeType: String): String? = when (mimeType) {
        MediaFormat.MIMETYPE_VIDEO_AVC -> "h264"
        MediaFormat.MIMETYPE_VIDEO_HEVC -> "hevc"
        MediaFormat.MIMETYPE_VIDEO_VP8 -> "vp8"
        MediaFormat.MIMETYPE_VIDEO_VP9 -> "vp9"
        MediaFormat.MIMETYPE_VIDEO_AV1 -> "av1"
        MediaFormat.MIMETYPE_VIDEO_MPEG2 -> "mpeg2video"
        MediaFormat.MIMETYPE_VIDEO_MPEG4 -> "mpeg4"
        MediaFormat.MIMETYPE_VIDEO_H263 -> "h263"
        "video/x-vnd.on2.vc1", "video/wvc1", "video/vc1" -> "vc1"
        "video/x-divx" -> "mpeg4"
        else -> null
    }

    private fun mimeToAudioCodec(mimeType: String): String? = when (mimeType) {
        MediaFormat.MIMETYPE_AUDIO_AAC -> "aac"
        MediaFormat.MIMETYPE_AUDIO_MPEG -> "mp3"
        MediaFormat.MIMETYPE_AUDIO_AC3 -> "ac3"
        MediaFormat.MIMETYPE_AUDIO_EAC3 -> "eac3"
        "audio/vnd.dts" -> "dts"
        "audio/vnd.dts.hd" -> "dtshd"
        "audio/true-hd" -> "truehd"
        MediaFormat.MIMETYPE_AUDIO_FLAC -> "flac"
        MediaFormat.MIMETYPE_AUDIO_VORBIS -> "vorbis"
        MediaFormat.MIMETYPE_AUDIO_OPUS -> "opus"
        "audio/alac" -> "alac"
        MediaFormat.MIMETYPE_AUDIO_RAW -> "pcm_s16le"
        else -> null
    }

    private val SUPPORTED_CONTAINER_FORMATS = arrayOf(
        "mp4", "fmp4", "webm", "mkv", "mp3", "ogg", "wav", "mpegts", "flv", "aac", "flac", "3gp",
    )

    private val AVAILABLE_VIDEO_CODECS = arrayOf(
        arrayOf("mpeg1video", "mpeg2video", "h263", "mpeg4", "h264", "hevc", "av1", "vp9", "vc1"),
        arrayOf("mpeg1video", "mpeg2video", "h263", "mpeg4", "h264", "hevc", "av1", "vp9", "vc1"),
        arrayOf("vp8", "vp9", "av1"),
        arrayOf("mpeg1video", "mpeg2video", "h263", "mpeg4", "h264", "hevc", "av1", "vp8", "vp9", "vc1"),
        emptyArray(),
        emptyArray(),
        emptyArray(),
        arrayOf("mpeg1video", "mpeg2video", "mpeg4", "h264", "hevc", "vc1"),
        arrayOf("mpeg4", "h264"),
        emptyArray(),
        emptyArray(),
        arrayOf("h263", "mpeg4", "h264", "hevc"),
    )

    private val PCM_CODECS = arrayOf(
        "pcm_s8", "pcm_s16be", "pcm_s16le", "pcm_s24le", "pcm_s32le", "pcm_f32le", "pcm_alaw", "pcm_mulaw",
    )

    private val AVAILABLE_AUDIO_CODECS = arrayOf(
        arrayOf("mp1", "mp2", "mp3", "aac", "alac", "ac3", "opus"),
        arrayOf("mp3", "aac", "ac3", "eac3"),
        arrayOf("vorbis", "opus"),
        arrayOf(*PCM_CODECS, "mp1", "mp2", "mp3", "aac", "vorbis", "opus", "flac", "alac", "ac3", "eac3", "dts", "mlp", "truehd"),
        arrayOf("mp3"),
        arrayOf("vorbis", "opus", "flac"),
        PCM_CODECS,
        arrayOf(*PCM_CODECS, "mp1", "mp2", "mp3", "aac", "ac3", "eac3", "dts", "mlp", "truehd"),
        arrayOf("mp3", "aac"),
        arrayOf("aac"),
        arrayOf("flac"),
        arrayOf("3gpp", "aac", "flac"),
    )

    /** PCM never needs a hardware decoder — the player decodes it in process. */
    private val ALWAYS_PLAYABLE_AUDIO_CODECS = setOf(*PCM_CODECS, "aac")
}
