package com.finstream.shared.playback

/**
 * Android [android.media.MediaCodecInfo.CodecProfileLevel] Dolby Vision profile constants
 * (mirrored so commonTest can exercise mapping without androidMain).
 *
 * Dvhe* = HEVC-based DV; Dvav* (except Dvav110) = AVC-based; Dvav110 = AV1-based (API 33+).
 */
object DolbyVisionProfileConstants {
    const val DVAV_PER = 0x1
    const val DVAV_PEN = 0x2
    const val DVHE_DER = 0x4
    const val DVHE_DEN = 0x8
    const val DVHE_DTR = 0x10
    const val DVHE_STN = 0x20
    const val DVHE_DTH = 0x40
    const val DVHE_DTB = 0x80
    const val DVHE_ST = 0x100
    const val DVAV_SE = 0x200
    /** Profile 10 — AV1 Dolby Vision (API 33+). */
    const val DVAV_110 = 0x400
}

data class DolbyVisionFlags(
    val hevcDolbyVision: Boolean = false,
    val hevcDolbyVisionEL: Boolean = false,
    val av1DolbyVision: Boolean = false,
)

/**
 * Merges one Android Dolby Vision [profile] bit into [flags].
 * Does not treat a bare `video/dolby-vision` MIME as both HEVC and AV1.
 */
fun mergeDolbyVisionProfile(profile: Int, flags: DolbyVisionFlags): DolbyVisionFlags {
    var hevc = flags.hevcDolbyVision
    var hevcEl = flags.hevcDolbyVisionEL
    var av1 = flags.av1DolbyVision

    when (profile) {
        DolbyVisionProfileConstants.DVHE_DER,
        DolbyVisionProfileConstants.DVHE_DEN,
        DolbyVisionProfileConstants.DVHE_DTR,
        DolbyVisionProfileConstants.DVHE_STN,
        DolbyVisionProfileConstants.DVHE_DTH,
        DolbyVisionProfileConstants.DVHE_DTB,
        DolbyVisionProfileConstants.DVHE_ST,
        -> {
            hevc = true
            // Profiles 7 (DTB) and 8 (ST) commonly include an enhancement layer.
            if (profile == DolbyVisionProfileConstants.DVHE_DTB ||
                profile == DolbyVisionProfileConstants.DVHE_ST
            ) {
                hevcEl = true
            }
        }
        DolbyVisionProfileConstants.DVAV_110 -> av1 = true
        // AVC-based DV (DvavPer/Pen/Se): neither HEVC nor AV1 flags.
        else -> Unit
    }

    return DolbyVisionFlags(
        hevcDolbyVision = hevc,
        hevcDolbyVisionEL = hevcEl,
        av1DolbyVision = av1,
    )
}

fun mergeDolbyVisionProfiles(profiles: Iterable<Int>): DolbyVisionFlags =
    profiles.fold(DolbyVisionFlags()) { acc, profile -> mergeDolbyVisionProfile(profile, acc) }
