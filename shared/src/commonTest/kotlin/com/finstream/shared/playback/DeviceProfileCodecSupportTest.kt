package com.finstream.shared.playback

import com.finstream.shared.model.CodecProfile
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceProfileCodecSupportTest {

    private val json = Json { encodeDefaults = true }

    @Test
    fun prefersHevcWhenSupported() {
        assertEquals("hevc,h264", preferredTranscodeVideoCodecs(supportsHevc = true))
        assertEquals("h264", preferredTranscodeVideoCodecs(supportsHevc = false))
    }

    @Test
    fun buildDeviceProfileUsesPreferredVideoCodecs() {
        val profile = buildDeviceProfile(
            name = "Test",
            maxStreamingBitrate = 40_000_000,
            videoContainers = listOf(
                ContainerCodecSet(container = "mp4", videoCodecs = "h264,hevc", audioCodecs = "aac"),
            ),
            audioContainers = emptyList(),
            preferredVideoCodecs = "hevc,h264",
        )
        val videoTranscodes = profile.transcodingProfiles.filter { it.type == "Video" }
        assertTrue(videoTranscodes.isNotEmpty())
        assertTrue(videoTranscodes.all { it.videoCodec == "hevc,h264" })
    }

    @Test
    fun buildDeviceProfileOmitsNonGuidId() {
        val profile = buildDeviceProfile(
            name = "FinStream Desktop",
            maxStreamingBitrate = 40_000_000,
            videoContainers = listOf(
                ContainerCodecSet(container = "mp4", videoCodecs = "h264", audioCodecs = "aac"),
            ),
            audioContainers = emptyList(),
        )
        assertEquals(null, profile.id)
        val encoded = json.encodeToString(com.finstream.shared.model.DeviceProfile.serializer(), profile)
        assertFalse(encoded.contains("finstream-desktop", ignoreCase = true))
        assertFalse(Regex(""""Id"\s*:\s*"[^"]+"""").containsMatchIn(encoded))
    }

    @Test
    fun codecProfileSerializesApplyConditions() {
        val profile = CodecProfile(
            type = "Video",
            codec = "hevc",
            conditions = listOf(
                com.finstream.shared.model.ProfileCondition(
                    condition = "NotEquals",
                    property = "VideoRangeType",
                    value = "DOVI",
                ),
            ),
            applyConditions = listOf(
                com.finstream.shared.model.ProfileCondition(
                    condition = "EqualsAny",
                    property = "VideoRangeType",
                    value = "DOVI",
                ),
            ),
        )
        val encoded = json.encodeToString(CodecProfile.serializer(), profile)
        assertTrue(encoded.contains("ApplyConditions"))
        val decoded = json.decodeFromString(CodecProfile.serializer(), encoded)
        assertEquals(1, decoded.applyConditions.size)
        assertEquals("DOVI", decoded.applyConditions.first().value)
    }

    @Test
    fun unsupportedHevcRangesExcludeHdrWhenMissing() {
        val ranges = unsupportedHevcRangeTypes(
            HdrCodecSupport(),
            jellyfinTenEleven = true,
        )
        assertTrue("HDR10" in ranges)
        assertTrue("HDR10Plus" in ranges)
        assertTrue("DOVI" in ranges)
        assertTrue("DOVIInvalid" in ranges)
    }

    @Test
    fun unsupportedHevcRangesKeepHdr10WhenSupported() {
        val ranges = unsupportedHevcRangeTypes(
            HdrCodecSupport(hevcHdr10 = true, hevcHdr10Plus = true, hevcDolbyVision = true, hevcDolbyVisionEL = true),
            jellyfinTenEleven = true,
        )
        assertFalse("HDR10" in ranges)
        assertFalse("DOVI" in ranges)
        assertTrue("DOVIInvalid" in ranges)
    }

    @Test
    fun atvStyleProfilesGateAv1WhenUnsupported() {
        val profiles = buildAtvStyleCodecProfiles(
            VideoCodecSupport(
                supportsAvc = true,
                supportsAvcHigh10 = false,
                avcMainLevel = 51,
                avcHigh10Level = null,
                supportsHevc = true,
                supportsHevcMain10 = true,
                hevcMainLevel = 150,
                hevcMain10Level = 153,
                supportsAv1 = false,
                supportsAv1Main10 = false,
                supportsVc1 = false,
                maxWidthByCodec = mapOf("h264" to 3840, "hevc" to 3840),
                maxHeightByCodec = mapOf("h264" to 2160, "hevc" to 2160),
            ),
        )
        val av1 = profiles.filter { it.codec == "av1" }
        assertTrue(av1.any { profile ->
            profile.conditions.any { it.property == "VideoProfile" && it.value == "none" }
        })
    }

    @Test
    fun hdrExcludeProfilesUseSingleNotEqualsPerRange() {
        val hdr = HdrCodecSupport()
        val av1Unsupported = unsupportedAv1RangeTypes(hdr, jellyfinTenEleven = true)
        val hevcUnsupported = unsupportedHevcRangeTypes(hdr, jellyfinTenEleven = true)
        val profiles = buildAtvStyleCodecProfiles(
            VideoCodecSupport(
                supportsAvc = true,
                supportsAvcHigh10 = false,
                avcMainLevel = 51,
                avcHigh10Level = null,
                supportsHevc = true,
                supportsHevcMain10 = true,
                hevcMainLevel = 150,
                hevcMain10Level = 153,
                supportsAv1 = true,
                supportsAv1Main10 = true,
                supportsVc1 = false,
                maxWidthByCodec = mapOf("h264" to 3840, "hevc" to 3840, "av1" to 3840),
                maxHeightByCodec = mapOf("h264" to 2160, "hevc" to 2160, "av1" to 2160),
                hdr = hdr,
            ),
            jellyfinTenEleven = true,
        )
        val hdrNotEquals = profiles.flatMap { profile ->
            profile.conditions.filter {
                it.condition == "NotEquals" && it.property == "VideoRangeType"
            }
        }
        assertTrue(hdrNotEquals.isNotEmpty())
        assertTrue(hdrNotEquals.none { "|" in it.value })
        val av1Hdr = profiles.filter { it.codec == "av1" }
            .flatMap { it.conditions }
            .filter { it.condition == "NotEquals" && it.property == "VideoRangeType" }
            .map { it.value }
            .toSet()
        assertEquals(av1Unsupported, av1Hdr)
        val hevcHdr = profiles.filter { it.codec == "hevc" }
            .flatMap { it.conditions }
            .filter { it.condition == "NotEquals" && it.property == "VideoRangeType" }
            .map { it.value }
            .toSet()
        assertEquals(hevcUnsupported, hevcHdr)
    }

    @Test
    fun conservativeFallbackAdvertisesH264Only() {
        val profile = conservativeH264FallbackProfile("Test", 40_000_000)
        val videoDirect = profile.directPlayProfiles.filter { it.type == "Video" }
        assertTrue(videoDirect.isNotEmpty())
        assertTrue(videoDirect.all { "h264" in (it.videoCodec ?: "") })
        assertTrue(videoDirect.none { "hevc" in (it.videoCodec ?: "") })
        assertTrue(videoDirect.none { "av1" in (it.videoCodec ?: "") })
        assertTrue(videoDirect.none { "vp9" in (it.videoCodec ?: "") })
        val videoTranscodes = profile.transcodingProfiles.filter { it.type == "Video" }
        assertTrue(videoTranscodes.all { it.videoCodec == "h264" })
    }

    @Test
    fun dolbyVisionMapperSplitsHevcAndAv1() {
        val hevcOnly = mergeDolbyVisionProfiles(
            listOf(
                DolbyVisionProfileConstants.DVHE_DER,
                DolbyVisionProfileConstants.DVHE_ST,
            ),
        )
        assertTrue(hevcOnly.hevcDolbyVision)
        assertTrue(hevcOnly.hevcDolbyVisionEL)
        assertFalse(hevcOnly.av1DolbyVision)

        val av1Only = mergeDolbyVisionProfile(
            DolbyVisionProfileConstants.DVAV_110,
            DolbyVisionFlags(),
        )
        assertFalse(av1Only.hevcDolbyVision)
        assertTrue(av1Only.av1DolbyVision)

        val avcBased = mergeDolbyVisionProfile(
            DolbyVisionProfileConstants.DVAV_PER,
            DolbyVisionFlags(),
        )
        assertFalse(avcBased.hevcDolbyVision)
        assertFalse(avcBased.av1DolbyVision)

        val both = mergeDolbyVisionProfiles(
            listOf(
                DolbyVisionProfileConstants.DVHE_DEN,
                DolbyVisionProfileConstants.DVAV_110,
            ),
        )
        assertTrue(both.hevcDolbyVision)
        assertTrue(both.av1DolbyVision)
        assertFalse(both.hevcDolbyVisionEL)
    }

    @Test
    fun hdrExcludeRespectsHevcDvWithoutAv1Dv() {
        val hdr = HdrCodecSupport(hevcDolbyVision = true, av1DolbyVision = false)
        val hevcRanges = unsupportedHevcRangeTypes(hdr, jellyfinTenEleven = true)
        val av1Ranges = unsupportedAv1RangeTypes(hdr, jellyfinTenEleven = true)
        assertFalse("DOVI" in hevcRanges)
        assertTrue("DOVI" in av1Ranges)
    }
}
