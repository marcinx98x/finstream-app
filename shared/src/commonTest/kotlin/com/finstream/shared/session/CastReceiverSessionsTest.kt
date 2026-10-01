package com.finstream.shared.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CastReceiverSessionsTest {
    @Test
    fun castDeviceIdIsUniquePerUser() {
        val base = "tv-device-abc"
        val a = JellyfinWebSocketSession.castDeviceId(base, "user-izabela")
        val b = JellyfinWebSocketSession.castDeviceId(base, "user-marcin")
        assertEquals("tv-device-abc:cast:user-izabela", a)
        assertEquals("tv-device-abc:cast:user-marcin", b)
        assertTrue(a != b)
    }

    @Test
    fun castDeviceIdStableForSameUser() {
        val id = JellyfinWebSocketSession.castDeviceId("dev", "juzef")
        assertEquals(id, JellyfinWebSocketSession.castDeviceId("dev", "juzef"))
    }

    @Test
    fun serverUrlsMatchIgnoresTrailingSlashAndCase() {
        val key = JellyfinWebSocketSession.normalizeServerUrl("https://Jelly.local:8096/")
        assertEquals("https://Jelly.local:8096", key)
        assertTrue(JellyfinWebSocketSession.serverUrlsMatch("https://jelly.local:8096", key))
        assertTrue(JellyfinWebSocketSession.serverUrlsMatch("https://jelly.local:8096/", key))
    }
}
