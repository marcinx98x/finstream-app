package com.finstream.shared.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest

class ServerUrlResolverTest {
    @Test
    fun candidateUrlsForHostPrefersHttpsThenHttp() {
        assertEquals(
            listOf("https://jellyfin.example.com", "http://jellyfin.example.com"),
            candidateServerUrls("jellyfin.example.com"),
        )
    }

    @Test
    fun candidateUrlsForExplicitHttps() {
        assertEquals(
            listOf("https://example.com"),
            candidateServerUrls("https://example.com"),
        )
    }

    @Test
    fun candidateUrlsForExplicitHttp() {
        assertEquals(
            listOf("http://example.com"),
            candidateServerUrls("http://example.com"),
        )
    }

    @Test
    fun candidateUrlsTrimsWhitespaceAndTrailingSlash() {
        assertEquals(
            listOf("https://jellyfin.example.com", "http://jellyfin.example.com"),
            candidateServerUrls("  jellyfin.example.com/  "),
        )
    }

    @Test
    fun resolveReachableServerUrlFallsBackToHttp() = runTest {
        val resolved = resolveReachableServerUrl("jellyfin.example.com") { url ->
            if (url.startsWith("https://")) {
                error("HTTPS unavailable")
            }
        }
        assertEquals("http://jellyfin.example.com", resolved)
    }

    @Test
    fun resolveReachableServerUrlUsesHttpsWhenAvailable() = runTest {
        val resolved = resolveReachableServerUrl("jellyfin.example.com") { url ->
            require(url.startsWith("https://"))
        }
        assertEquals("https://jellyfin.example.com", resolved)
    }

    @Test
    fun resolveReachableServerUrlThrowsWhenAllCandidatesFail() = runTest {
        assertFailsWith<IllegalStateException> {
            resolveReachableServerUrl("jellyfin.example.com") {
                error("connection failed")
            }
        }
    }
}
