package com.finstream.shared.playback

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.MediaSourceInfo
import com.finstream.shared.model.PlayMethod
import com.finstream.shared.model.PlaybackInfoResponse
import com.finstream.shared.model.UserDto
import com.finstream.shared.network.createJson
import com.finstream.shared.session.ServerSession
import com.finstream.shared.settings.MaxPlaybackResolution
import com.finstream.shared.settings.PlaybackMode
import com.finstream.shared.testing.FixtureLoader
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Contract matrix mirroring [com.finstream.shared.repository.PlaybackRepository] play-method rules
 * without spinning a full repository (no production code changes).
 */
class PlayMethodDecisionMatrixTest {
    private val json = createJson()
    private val session = ServerSession(
        serverUrl = "http://jellyfin.test",
        accessToken = "token",
        user = UserDto(id = "u1", name = "User"),
        deviceId = "d1",
        clientName = "FinStream Test",
        deviceName = "Matrix",
        clientVersion = "test",
    )
    private val api = JellyfinApiClient(HttpClient(MockEngine) {
        engine {
            addHandler {
                respond(
                    content = ByteReadChannel("""{"MediaSources":[]}"""),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }
    })

    @Test
    fun directPlayFixture_mapsToDirectPlayUrl() {
        val info = load("playback/playbackinfo-direct-play.json")
        val source = info.mediaSources.single()
        val decision = decide(
            mode = PlaybackMode.AUTO,
            forceVideoTranscode = false,
            forceMkvTranscode = false,
            maxResolution = MaxPlaybackResolution.AUTO,
            mediaSource = source,
        )
        assertEquals(PlayMethod.DirectPlay, decision.playMethod)
        assertTrue(decision.useDirectUrl)
        val url = api.buildStreamUrl(
            session = session,
            itemId = "item-1",
            mediaSourceId = source.id,
            container = source.container,
            playSessionId = info.playSessionId,
        )
        assertTrue(url.contains("/Videos/item-1/stream"))
        assertTrue(url.contains("Static=true"))
        assertFalse(url.contains("master.m3u8"))
    }

    @Test
    fun transcodeOnlyFixture_mapsToHls() {
        val info = load("playback/playbackinfo-transcode-only.json")
        val source = info.mediaSources.single()
        val decision = decide(
            mode = PlaybackMode.AUTO,
            forceVideoTranscode = false,
            forceMkvTranscode = false,
            maxResolution = MaxPlaybackResolution.AUTO,
            mediaSource = source,
        )
        assertEquals(PlayMethod.Transcode, decision.playMethod)
        assertFalse(decision.useDirectUrl)
        val url = api.buildHlsUrl(
            session = session,
            itemId = "item-1",
            mediaSourceId = source.id,
            playSessionId = info.playSessionId,
            maxStreamingBitrate = 40_000_000,
        )
        assertTrue(url.contains("/Videos/item-1/master.m3u8"))
    }

    @Test
    fun directStreamFixture_withoutDirectPlay_usesHlsNotStaticFile() {
        val info = load("playback/playbackinfo-direct-stream.json")
        val source = info.mediaSources.single()
        val decision = decide(
            mode = PlaybackMode.AUTO,
            forceVideoTranscode = false,
            forceMkvTranscode = false,
            maxResolution = MaxPlaybackResolution.AUTO,
            mediaSource = source,
        )
        // Static=true is only for true DirectPlay; DirectStream-only falls through to HLS.
        assertEquals(PlayMethod.Transcode, decision.playMethod)
        assertFalse(decision.useDirectUrl)
        val url = api.buildHlsUrl(
            session = session,
            itemId = "item-1",
            mediaSourceId = source.id,
            playSessionId = info.playSessionId,
            maxStreamingBitrate = 40_000_000,
        )
        assertTrue(url.contains("master.m3u8"))
    }

    @Test
    fun forceTranscodeMode_overridesDirectPlayCapability() {
        val info = load("playback/playbackinfo-direct-play.json")
        val source = info.mediaSources.single()
        val decision = decide(
            mode = PlaybackMode.FORCE_TRANSCODE,
            forceVideoTranscode = false,
            forceMkvTranscode = false,
            maxResolution = MaxPlaybackResolution.AUTO,
            mediaSource = source,
        )
        assertEquals(PlayMethod.Transcode, decision.playMethod)
        assertFalse(decision.useDirectUrl)
    }

    @Test
    fun resolutionCeiling_forcesTranscodeFor4kSource() {
        val info = load("playback/playbackinfo-transcode-only.json")
        val source = info.mediaSources.single()
        val decision = decide(
            mode = PlaybackMode.AUTO,
            forceVideoTranscode = false,
            forceMkvTranscode = false,
            maxResolution = MaxPlaybackResolution.P1080,
            mediaSource = source,
        )
        assertTrue(decision.forceResolutionLimit)
        assertEquals(PlayMethod.Transcode, decision.playMethod)
    }

    @Test
    fun av1Mkv_withForceMkvTranscode_skipsDirectUrl() {
        val info = load("playback/playbackinfo-av1-mkv.json")
        val source = info.mediaSources.single()
        val decision = decide(
            mode = PlaybackMode.AUTO,
            forceVideoTranscode = false,
            forceMkvTranscode = true,
            maxResolution = MaxPlaybackResolution.AUTO,
            mediaSource = source,
        )
        assertEquals(PlayMethod.Transcode, decision.playMethod)
        assertFalse(decision.useDirectUrl)
        assertEquals("av1", source.mediaStreams.first { it.type.equals("Video", true) }.codec)
        assertTrue(source.container!!.contains("mkv", ignoreCase = true))
    }

    @Test
    fun decoderBlocklistHit_forcesTranscode() {
        val info = load("playback/playbackinfo-direct-play.json")
        val source = info.mediaSources.single()
        val video = source.mediaStreams.first { it.type.equals("Video", true) }
        val signature = video.decoderSignature()
        val decision = decide(
            mode = PlaybackMode.AUTO,
            forceVideoTranscode = false,
            forceMkvTranscode = false,
            maxResolution = MaxPlaybackResolution.AUTO,
            mediaSource = source,
            decoderBlocklist = setOfNotNull(signature),
        )
        assertEquals(PlayMethod.Transcode, decision.playMethod)
        assertFalse(decision.useDirectUrl)
    }

    @Test
    fun subtitleProfiles_includeExternalTextAndEmbeddedPgs() {
        val profile = buildDeviceProfile(
            name = "CodecMatrix",
            maxStreamingBitrate = 40_000_000,
            videoContainers = listOf(
                ContainerCodecSet(container = "mkv", videoCodecs = "h264,hevc,av1", audioCodecs = "aac,ac3"),
            ),
            audioContainers = emptyList(),
            preferredVideoCodecs = "hevc,h264",
        )
        val formats = profile.subtitleProfiles.map { it.format.lowercase() }.toSet()
        assertTrue("srt" in formats || "subrip" in formats)
        assertTrue("ass" in formats || "ssa" in formats)
        assertTrue("vtt" in formats || "webvtt" in formats)
        assertTrue(profile.subtitleProfiles.any { it.format.equals("pgssub", true) && it.method == "Embed" })
        assertTrue(profile.subtitleProfiles.any { it.method == "External" })
    }

    private fun load(path: String): PlaybackInfoResponse =
        json.decodeFromString(PlaybackInfoResponse.serializer(), FixtureLoader.read(path))

    private data class Decision(
        val playMethod: PlayMethod,
        val useDirectUrl: Boolean,
        val forceResolutionLimit: Boolean,
    )

    /**
     * Mirrors PlaybackRepository.getPlaybackSession play-method selection.
     */
    private fun decide(
        mode: PlaybackMode,
        forceVideoTranscode: Boolean,
        forceMkvTranscode: Boolean,
        maxResolution: MaxPlaybackResolution,
        mediaSource: MediaSourceInfo,
        decoderBlocklist: Set<String> = emptySet(),
    ): Decision {
        val videoStream = mediaSource.mediaStreams.firstOrNull { it.type.equals("Video", true) }
        val videoSignature = videoStream?.decoderSignature()
        val forceTranscodeForDecoder = forceVideoTranscode ||
            (videoSignature != null && videoSignature in decoderBlocklist)
        val forceResolutionLimit = exceedsResolutionLimit(videoStream?.width, videoStream?.height, maxResolution)
        val forceTranscode = mode == PlaybackMode.FORCE_TRANSCODE ||
            forceTranscodeForDecoder ||
            forceResolutionLimit
        val canDirectPlay = !forceTranscode && mediaSource.supportsDirectPlay
        val skipDirectForForcedTranscode = forceMkvTranscode
        val useDirectUrl = canDirectPlay && !skipDirectForForcedTranscode
        val usesTranscodedStream = forceTranscode || !useDirectUrl
        val playMethod = when {
            forceTranscode || usesTranscodedStream -> PlayMethod.Transcode
            mediaSource.supportsDirectPlay -> PlayMethod.DirectPlay
            mediaSource.supportsDirectStream -> PlayMethod.DirectStream
            else -> PlayMethod.Transcode
        }
        return Decision(playMethod, useDirectUrl, forceResolutionLimit)
    }

    private fun exceedsResolutionLimit(
        width: Int?,
        height: Int?,
        limit: MaxPlaybackResolution,
    ): Boolean {
        val maxWidth = limit.maxWidth ?: return false
        val maxHeight = limit.maxHeight ?: return false
        val w = width?.takeIf { it > 0 } ?: return false
        val h = height?.takeIf { it > 0 } ?: return false
        return w > maxWidth || h > maxHeight
    }
}
