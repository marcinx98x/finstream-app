package com.finstream.shared.network

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionUnauthorizedHostFilterTest {
    @BeforeTest
    fun setUp() {
        SessionUnauthorizedHandler.updateActiveSession(
            serverUrl = "https://jellyfin.example:8096",
            token = "active-token",
        )
    }

    @AfterTest
    fun tearDown() {
        SessionUnauthorizedHandler.clearActiveSession()
    }

    @Test
    fun jellyfinUrl_matchesActiveSession() {
        assertTrue(
            SessionUnauthorizedHandler.shouldExpireForUrl(
                "https://jellyfin.example:8096/Users/me",
            ),
        )
    }

    @Test
    fun tmdbUrl_doesNotMatch() {
        assertFalse(
            SessionUnauthorizedHandler.shouldExpireForUrl(
                "https://api.themoviedb.org/3/movie/popular?api_key=x",
            ),
        )
    }

    @Test
    fun noActiveSession_neverExpires() {
        SessionUnauthorizedHandler.clearActiveSession()
        assertFalse(
            SessionUnauthorizedHandler.shouldExpireForUrl(
                "https://jellyfin.example:8096/FinStream/Ping",
            ),
        )
    }
}
