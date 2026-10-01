package com.finstream.shared.model

import com.finstream.shared.i18n.AppLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CountryAliasesTest {
    @Test
    fun matchesPolandAliases() {
        assertTrue(CountryAliases.matches(listOf("Poland"), "poland"))
        assertTrue(CountryAliases.matches(listOf("Polska"), "poland"))
        assertTrue(CountryAliases.matches(listOf("Kraków, Poland"), "poland"))
        assertFalse(CountryAliases.matches(listOf("Germany"), "poland"))
    }

    @Test
    fun matchesUnitedKingdomAliases() {
        assertTrue(CountryAliases.matches(listOf("United Kingdom"), "united_kingdom"))
        assertTrue(CountryAliases.matches(listOf("Great Britain"), "united_kingdom"))
        assertTrue(CountryAliases.matches(listOf("UK"), "united_kingdom"))
        assertTrue(CountryAliases.matches(listOf("London, England"), "united_kingdom"))
    }

    @Test
    fun matchesUnitedStatesAliases() {
        assertTrue(CountryAliases.matches(listOf("United States"), "united_states"))
        assertTrue(CountryAliases.matches(listOf("USA"), "united_states"))
        assertTrue(CountryAliases.matches(listOf("US"), "united_states"))
    }

    @Test
    fun normalizeIdAcceptsSpacesAndAliases() {
        assertEquals("united_kingdom", CountryAliases.normalizeId("United Kingdom"))
        assertEquals("united_states", CountryAliases.normalizeId("usa"))
        assertEquals("poland", CountryAliases.normalizeId("polska"))
    }

    @Test
    fun displayNameLocalizes() {
        assertEquals("Brytyjskie", CountryAliases.displayName("united_kingdom", AppLanguage.POLISH))
        assertEquals("British", CountryAliases.displayName("united_kingdom", AppLanguage.ENGLISH))
        assertEquals("Amerykańskie", CountryAliases.displayName("usa", AppLanguage.POLISH))
    }
}
