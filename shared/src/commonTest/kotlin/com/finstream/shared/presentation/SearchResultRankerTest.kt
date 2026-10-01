package com.finstream.shared.presentation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchResultRankerTest {

    @Test
    fun normalizeStripsSpecialCharacters() {
        assertEquals("xmen", SearchResultRanker.normalize("X-Men"))
        assertEquals("spiderman", SearchResultRanker.normalize("Spider-Man"))
        assertEquals("mrrobot", SearchResultRanker.normalize("Mr. Robot"))
    }

    @Test
    fun queryXRanksXMenAboveMidWordMatch() {
        val titles = listOf("Alex Rider", "Matrix", "X-Men", "The Exorcist")
        val ranked = SearchResultRanker.rankedByTitle(titles, "x") { it }
        assertEquals("X-Men", ranked.first())
        assertTrue(ranked.indexOf("X-Men") < ranked.indexOf("Alex Rider"))
        assertTrue(ranked.indexOf("X-Men") < ranked.indexOf("The Exorcist"))
    }

    @Test
    fun queryXmKeepsXMenNearTop() {
        val titles = listOf("Xbox", "X-Men", "Max Max")
        val ranked = SearchResultRanker.rankedByTitle(titles, "xm") { it }
        assertEquals("X-Men", ranked.first())
    }

    @Test
    fun queryXmenExactNormalizedMatch() {
        val titles = listOf("Xanadu", "X-Men", "Men in Black")
        val ranked = SearchResultRanker.rankedByTitle(titles, "xmen") { it }
        assertEquals("X-Men", ranked.first())
        assertEquals(400, SearchResultRanker.score("X-Men", "xmen"))
    }

    @Test
    fun plainPrefixStillRanksNormally() {
        val titles = listOf("Batman Begins", "Avatar", "Batman")
        val ranked = SearchResultRanker.rankedByTitle(titles, "bat") { it }
        assertEquals("Batman", ranked.first())
        assertEquals("Batman Begins", ranked[1])
    }

    @Test
    fun equalScoresKeepOriginalOrder() {
        val titles = listOf("Alpha", "Alpine")
        val ranked = SearchResultRanker.rankedByTitle(titles, "alp") { it }
        assertEquals(listOf("Alpha", "Alpine"), ranked)
    }
}
