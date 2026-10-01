package com.finstream.shared.model

import com.finstream.shared.i18n.AppLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GenreAliasesTest {

    @Test
    fun canonicalKey_mergesEnglishAndPolish() {
        assertEquals("action", GenreAliases.canonicalKey("Action"))
        assertEquals("action", GenreAliases.canonicalKey("Akcja"))
        assertEquals("action", GenreAliases.canonicalKey("akcja"))
        assertEquals("music", GenreAliases.canonicalKey("Music"))
        assertEquals("music", GenreAliases.canonicalKey("Muzyczny"))
        assertEquals("documentary", GenreAliases.canonicalKey("Dokumentalne"))
    }

    @Test
    fun canonicalKey_unknownStaysNormalized() {
        assertEquals("custom tag", GenreAliases.canonicalKey("Custom Tag"))
    }

    @Test
    fun displayName_followsAppLanguage() {
        assertEquals("Action", GenreAliases.displayName("Akcja", AppLanguage.ENGLISH))
        assertEquals("Akcja", GenreAliases.displayName("Action", AppLanguage.POLISH))
        assertEquals("Music", GenreAliases.displayName("Muzyczny", AppLanguage.ENGLISH))
        assertEquals("Muzyczny", GenreAliases.displayName("Music", AppLanguage.POLISH))
        assertEquals("Custom Tag", GenreAliases.displayName("Custom Tag", AppLanguage.ENGLISH))
    }

    @Test
    fun aliasesFor_expandsBothLanguages() {
        val action = GenreAliases.aliasesFor("Action")
        assertTrue(action.any { it.equals("Action", ignoreCase = true) })
        assertTrue(action.any { it.equals("Akcja", ignoreCase = true) })

        val music = GenreAliases.aliasesFor("Muzyczny")
        assertTrue(music.any { it.equals("Music", ignoreCase = true) })
        assertTrue(music.any { it.equals("Muzyczny", ignoreCase = true) })
    }

    @Test
    fun aliasesFor_unknownReturnsSelf() {
        assertEquals(listOf("Indie Weird"), GenreAliases.aliasesFor("Indie Weird"))
    }

    @Test
    fun localizeAndDedupe_englishAppShowsOneAction() {
        val raw = listOf("Akcja", "Action", "Music", "Muzyczny", "Indie Weird", "Adventure", "Przygodowy")
        val result = GenreAliases.localizeAndDedupe(raw, AppLanguage.ENGLISH)
        assertEquals(
            listOf("Action", "Adventure", "Indie Weird", "Music"),
            result,
        )
    }

    @Test
    fun localizeAndDedupe_polishAppShowsPolishLabels() {
        val raw = listOf("Action", "Akcja", "Music", "Muzyczny")
        val result = GenreAliases.localizeAndDedupe(raw, AppLanguage.POLISH)
        assertEquals(listOf("Akcja", "Muzyczny"), result)
    }

    @Test
    fun multiAliasBrowseExpand_mergesDistinctIds() {
        // Simulates browseByGenre merge: results from Action + Akcja queries.
        val fromAction = listOf("id-en-1", "id-shared")
        val fromAkcja = listOf("id-pl-1", "id-shared")
        val aliases = GenreAliases.aliasesFor("Action")
        assertTrue(aliases.size >= 2)

        val merged = (fromAction + fromAkcja).distinct()
        assertEquals(listOf("id-en-1", "id-shared", "id-pl-1"), merged)
    }
}
