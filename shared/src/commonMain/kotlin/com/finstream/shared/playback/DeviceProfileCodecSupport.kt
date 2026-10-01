package com.finstream.shared.playback

import com.finstream.shared.model.CodecProfile
import com.finstream.shared.model.ProfileCondition

/** Runtime video capability snapshot used to build ATV-style CodecProfiles. */
data class VideoCodecSupport(
    val supportsAvc: Boolean,
    val supportsAvcHigh10: Boolean,
    val avcMainLevel: Int?,
    val avcHigh10Level: Int?,
    val supportsHevc: Boolean,
    val supportsHevcMain10: Boolean,
    val hevcMainLevel: Int?,
    val hevcMain10Level: Int?,
    val supportsAv1: Boolean,
    val supportsAv1Main10: Boolean,
    val supportsVc1: Boolean,
    val maxWidthByCodec: Map<String, Int>,
    val maxHeightByCodec: Map<String, Int>,
    val hdr: HdrCodecSupport = HdrCodecSupport(),
)

data class HdrCodecSupport(
    val hevcHdr10: Boolean = false,
    val hevcHdr10Plus: Boolean = false,
    val hevcDolbyVision: Boolean = false,
    val hevcDolbyVisionEL: Boolean = false,
    val av1Hdr10: Boolean = false,
    val av1Hdr10Plus: Boolean = false,
    val av1DolbyVision: Boolean = false,
)

fun preferredTranscodeVideoCodecs(supportsHevc: Boolean): String =
    if (supportsHevc) "hevc,h264" else "h264"

/**
 * Builds Jellyfin CodecProfiles similar to Wholphin / jellyfin-androidtv:
 * profile+level gates, resolution hints, and HDR VideoRangeType exclusions.
 */
fun buildAtvStyleCodecProfiles(
    support: VideoCodecSupport,
    jellyfinTenEleven: Boolean = true,
): List<CodecProfile> = buildList {
    addAll(buildH264Profiles(support))
    addAll(buildHevcProfiles(support))
    addAll(buildAv1Profiles(support))
    addAll(buildVc1Profiles(support))
    addAll(buildResolutionProfiles(support))
    addAll(buildHdrExcludeProfiles(support.hdr, jellyfinTenEleven = jellyfinTenEleven))
}

internal fun unsupportedAv1RangeTypes(
    hdr: HdrCodecSupport,
    jellyfinTenEleven: Boolean,
): Set<String> = buildSet {
    if (jellyfinTenEleven) add("DOVIInvalid")
    if (!hdr.av1DolbyVision) {
        add("DOVI")
        if (!hdr.av1Hdr10) add("DOVIWithHDR10")
        if (jellyfinTenEleven && !hdr.av1Hdr10Plus) add("DOVIWithHDR10Plus")
    }
    if (!hdr.av1Hdr10Plus) {
        add("HDR10Plus")
        if (!hdr.av1Hdr10) add("HDR10")
    }
}

internal fun unsupportedHevcRangeTypes(
    hdr: HdrCodecSupport,
    jellyfinTenEleven: Boolean,
): Set<String> = buildSet {
    if (jellyfinTenEleven) add("DOVIInvalid")
    if (!hdr.hevcDolbyVisionEL) {
        if (jellyfinTenEleven) {
            add("DOVIWithEL")
            if (!hdr.hevcHdr10Plus) add("DOVIWithELHDR10Plus")
        }
        if (!hdr.hevcDolbyVision) {
            add("DOVI")
            if (!hdr.hevcHdr10) add("DOVIWithHDR10")
            if (jellyfinTenEleven && !hdr.hevcHdr10Plus) add("DOVIWithHDR10Plus")
        }
    }
    if (!hdr.hevcHdr10Plus) {
        add("HDR10Plus")
        if (!hdr.hevcHdr10) add("HDR10")
    }
}

private fun buildH264Profiles(support: VideoCodecSupport): List<CodecProfile> = buildList {
    add(
        CodecProfile(
            type = "Video",
            codec = "h264",
            conditions = listOf(
                when {
                    !support.supportsAvc -> condition("Equals", "VideoProfile", "none")
                    else -> condition(
                        "EqualsAny",
                        "VideoProfile",
                        listOfNotNull(
                            "high",
                            "main",
                            "baseline",
                            "constrained baseline",
                            if (support.supportsAvcHigh10) "high 10" else null,
                        ).joinToString("|"),
                    )
                },
            ),
        ),
    )
    if (support.supportsAvc) {
        support.avcMainLevel?.let { level ->
            add(
                CodecProfile(
                    type = "Video",
                    codec = "h264",
                    conditions = listOf(condition("LessThanEqual", "VideoLevel", level.toString())),
                    applyConditions = listOf(
                        condition(
                            "EqualsAny",
                            "VideoProfile",
                            "high|main|baseline|constrained baseline",
                        ),
                    ),
                ),
            )
        }
    }
    if (support.supportsAvcHigh10) {
        support.avcHigh10Level?.let { level ->
            add(
                CodecProfile(
                    type = "Video",
                    codec = "h264",
                    conditions = listOf(condition("LessThanEqual", "VideoLevel", level.toString())),
                    applyConditions = listOf(condition("Equals", "VideoProfile", "high 10")),
                ),
            )
        }
    }
    // Official ATV ref-frame soft limits for wide streams.
    add(
        CodecProfile(
            type = "Video",
            codec = "h264",
            conditions = listOf(condition("LessThanEqual", "RefFrames", "12")),
            applyConditions = listOf(condition("GreaterThanEqual", "Width", "1200")),
        ),
    )
    add(
        CodecProfile(
            type = "Video",
            codec = "h264",
            conditions = listOf(condition("LessThanEqual", "RefFrames", "4")),
            applyConditions = listOf(condition("GreaterThanEqual", "Width", "1900")),
        ),
    )
}

private fun buildHevcProfiles(support: VideoCodecSupport): List<CodecProfile> = buildList {
    add(
        CodecProfile(
            type = "Video",
            codec = "hevc",
            conditions = listOf(
                when {
                    !support.supportsHevc -> condition("Equals", "VideoProfile", "none")
                    else -> condition(
                        "EqualsAny",
                        "VideoProfile",
                        listOfNotNull(
                            "main",
                            if (support.supportsHevcMain10) "main 10" else null,
                        ).joinToString("|"),
                    )
                },
            ),
        ),
    )
    if (support.supportsHevc) {
        support.hevcMainLevel?.let { level ->
            add(
                CodecProfile(
                    type = "Video",
                    codec = "hevc",
                    conditions = listOf(condition("LessThanEqual", "VideoLevel", level.toString())),
                    applyConditions = listOf(condition("Equals", "VideoProfile", "main")),
                ),
            )
        }
    }
    if (support.supportsHevcMain10) {
        support.hevcMain10Level?.let { level ->
            add(
                CodecProfile(
                    type = "Video",
                    codec = "hevc",
                    conditions = listOf(condition("LessThanEqual", "VideoLevel", level.toString())),
                    applyConditions = listOf(condition("Equals", "VideoProfile", "main 10")),
                ),
            )
        }
    }
}

private fun buildAv1Profiles(support: VideoCodecSupport): List<CodecProfile> = listOf(
    CodecProfile(
        type = "Video",
        codec = "av1",
        conditions = listOf(
            when {
                !support.supportsAv1 -> condition("Equals", "VideoProfile", "none")
                !support.supportsAv1Main10 -> condition("NotEquals", "VideoProfile", "main 10")
                else -> condition("NotEquals", "VideoProfile", "none")
            },
        ),
    ),
)

private fun buildVc1Profiles(support: VideoCodecSupport): List<CodecProfile> = listOf(
    CodecProfile(
        type = "Video",
        codec = "vc1",
        conditions = listOf(
            if (support.supportsVc1) {
                condition("NotEquals", "VideoProfile", "none")
            } else {
                condition("Equals", "VideoProfile", "none")
            },
        ),
    ),
)

private fun buildResolutionProfiles(support: VideoCodecSupport): List<CodecProfile> =
    (support.maxWidthByCodec.keys + support.maxHeightByCodec.keys).distinct().mapNotNull { codec ->
        val width = support.maxWidthByCodec[codec] ?: return@mapNotNull null
        val height = support.maxHeightByCodec[codec] ?: return@mapNotNull null
        if (width <= 0 || height <= 0) return@mapNotNull null
        CodecProfile(
            type = "Video",
            codec = codec,
            conditions = listOf(
                condition("LessThanEqual", "Width", width.toString(), isRequired = false),
                condition("LessThanEqual", "Height", height.toString(), isRequired = false),
            ),
        )
    }

private fun buildHdrExcludeProfiles(
    hdr: HdrCodecSupport,
    jellyfinTenEleven: Boolean,
): List<CodecProfile> = buildList {
    // One NotEquals per VideoRangeType — Jellyfin only splits pipes for EqualsAny.
    for (rangeType in unsupportedAv1RangeTypes(hdr, jellyfinTenEleven)) {
        add(
            CodecProfile(
                type = "Video",
                codec = "av1",
                conditions = listOf(condition("NotEquals", "VideoRangeType", rangeType)),
            ),
        )
    }
    for (rangeType in unsupportedHevcRangeTypes(hdr, jellyfinTenEleven)) {
        add(
            CodecProfile(
                type = "Video",
                codec = "hevc",
                conditions = listOf(condition("NotEquals", "VideoRangeType", rangeType)),
            ),
        )
    }
}

private fun condition(
    condition: String,
    property: String,
    value: String,
    isRequired: Boolean = false,
) = ProfileCondition(
    condition = condition,
    property = property,
    value = value,
    isRequired = isRequired,
)
