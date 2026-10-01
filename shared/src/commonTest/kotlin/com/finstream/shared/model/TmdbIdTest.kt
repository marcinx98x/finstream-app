package com.finstream.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TmdbIdTest {
    @Test
    fun tmdbIdFromProviderIds_readsStandardKey() {
        assertEquals("12345", tmdbIdFromProviderIds(mapOf("Tmdb" to "  12345  ")))
    }

    @Test
    fun tmdbIdFromProviderIds_readsAlternateKeys() {
        assertEquals("99", tmdbIdFromProviderIds(mapOf("themoviedb" to "99")))
        assertEquals("88", tmdbIdFromProviderIds(mapOf("TheMovieDb" to "88")))
    }

    @Test
    fun tmdbIdFromProviderIds_returnsNullWhenMissing() {
        assertNull(tmdbIdFromProviderIds(emptyMap()))
        assertNull(tmdbIdFromProviderIds(mapOf("Tmdb" to "  ")))
    }
}
