package com.finstream.shared.network

import com.finstream.shared.api.JellyfinApiClient
import com.finstream.shared.model.UserDto
import com.finstream.shared.playback.ContainerCodecSet
import com.finstream.shared.playback.buildDeviceProfile
import com.finstream.shared.session.ServerSession
import com.finstream.shared.settings.FinStreamTop10Fetch
import com.finstream.shared.testing.FixtureLoader
import com.finstream.shared.testing.connectionReset
import com.finstream.shared.testing.createMockJsonClient
import com.finstream.shared.testing.delayedJsonOk
import com.finstream.shared.testing.jsonOk
import com.finstream.shared.testing.statusOnly
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class NetworkChaosTest {
    private val session = ServerSession(
        serverUrl = "http://jellyfin.test",
        accessToken = "token-test",
        user = UserDto(id = "user-1", name = "Test"),
        deviceId = "device-1",
        clientName = "FinStream Test",
        deviceName = "UnitTest",
        clientVersion = "0.0.0-test",
    )

    private val testProfile = buildDeviceProfile(
        name = "Test",
        maxStreamingBitrate = 8_000_000,
        videoContainers = listOf(
            ContainerCodecSet(container = "mp4", videoCodecs = "h264", audioCodecs = "aac"),
        ),
        audioContainers = emptyList(),
    )

    @Test
    fun top10_highLatency_stillReturnsAvailable() = runBlocking {
        // Real-time delay (not runTest virtual time) — MockEngine delay is wall-clock.
        val body = FixtureLoader.read("finstream/top10-home.json")
        val client = JellyfinApiClient(
            createMockJsonClient(responder = delayedJsonOk(body, delayMs = 1_500)),
        )
        val mark = TimeSource.Monotonic.markNow()
        val result = withTimeout(10.seconds) {
            client.getFinStreamTop10(session, "home")
        }
        assertTrue(mark.elapsedNow() >= 1.seconds)
        assertIs<FinStreamTop10Fetch.Available>(result)
        assertEquals(10, result.response.itemIds.size)
    }

    @Test
    fun top10_connectionReset_returnsUnavailable() = runTest {
        val client = JellyfinApiClient(createMockJsonClient(responder = connectionReset()))
        val result = client.getFinStreamTop10(session, "home")
        assertEquals(FinStreamTop10Fetch.Unavailable, result)
    }

    @Test
    fun top10_http503_returnsUnavailable() = runTest {
        val client = JellyfinApiClient(
            createMockJsonClient(
                expectSuccess = false,
                responder = statusOnly(HttpStatusCode.ServiceUnavailable),
            ),
        )
        val result = client.getFinStreamTop10(session, "home")
        assertEquals(FinStreamTop10Fetch.Unavailable, result)
    }

    @Test
    fun top10_http500_returnsUnavailable() = runTest {
        val client = JellyfinApiClient(
            createMockJsonClient(
                expectSuccess = false,
                responder = statusOnly(HttpStatusCode.InternalServerError),
            ),
        )
        val result = client.getFinStreamTop10(session, "movies")
        assertEquals(FinStreamTop10Fetch.Unavailable, result)
    }

    @Test
    fun unauthorized_notifiesSessionHandler() = runTest {
        val signaled = CompletableDeferred<Unit>()
        SessionUnauthorizedHandler.updateActiveSession(session.serverUrl, session.accessToken)
        SessionUnauthorizedHandler.register {
            signaled.complete(Unit)
        }
        try {
            val client = JellyfinApiClient(
                createMockJsonClient(
                    expectSuccess = false,
                    responder = statusOnly(HttpStatusCode.Unauthorized),
                ),
            )
            runCatching { client.getFinStreamBrowseConfig(session) }
            withTimeout(5.seconds) {
                signaled.await()
            }
            assertTrue(signaled.isCompleted)
        } finally {
            SessionUnauthorizedHandler.register { }
            SessionUnauthorizedHandler.clearActiveSession()
        }
    }

    @Test
    fun unauthorized_fromForeignHost_doesNotNotify() = runTest {
        var notified = false
        SessionUnauthorizedHandler.updateActiveSession(session.serverUrl, session.accessToken)
        SessionUnauthorizedHandler.register { notified = true }
        try {
            SessionUnauthorizedHandler.notifyUnauthorized(
                requestUrl = "https://api.themoviedb.org/3/movie/popular",
            )
            assertFalse(notified)
        } finally {
            SessionUnauthorizedHandler.register { }
            SessionUnauthorizedHandler.clearActiveSession()
        }
    }

    @Test
    fun ping_onDisconnect_returnsFalse() = runTest {
        val client = JellyfinApiClient(createMockJsonClient(responder = connectionReset()))
        assertFalse(client.pingFinStreamPlugin(session))
    }

    @Test
    fun browseConfig_okPayload_parses() = runTest {
        val body = FixtureLoader.read("finstream/browse-config.json")
        val client = JellyfinApiClient(createMockJsonClient(responder = jsonOk(body)))
        val config = client.getFinStreamBrowseConfig(session)
        assertTrue(config.homeSlots.isNotEmpty())
    }

    @Test
    fun playbackInfo_suddenFailure_surfacesError() = runTest {
        val client = JellyfinApiClient(createMockJsonClient(responder = connectionReset()))
        val failure = runCatching {
            client.getPlaybackInfo(
                session = session,
                itemId = "item-1",
                startPositionTicks = 0,
                maxStreamingBitrate = 8_000_000,
                deviceProfile = testProfile,
                enableDirectPlay = true,
                enableDirectStream = true,
                enableTranscoding = true,
            )
        }
        assertTrue(failure.isFailure)
    }
}
