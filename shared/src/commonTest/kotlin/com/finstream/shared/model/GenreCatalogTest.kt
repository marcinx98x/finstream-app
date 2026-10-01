package com.finstream.shared.model

import com.finstream.shared.i18n.AppLanguage
import com.finstream.shared.settings.AppBrowseRowKind
import com.finstream.shared.settings.BrowseCategorySlot
import com.finstream.shared.settings.FinStreamGenreGroup
import com.finstream.shared.settings.genreLookup
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GenreCatalogTest {

    private val comedy = FinStreamGenreGroup(
        key = "tmdb:35",
        displayName = "Comedy",
        labels = mapOf("en" to "Comedy", "pl" to "Komedia"),
        names = listOf("Komedie", "Comedy"),
        aliases = listOf("Komedia", "Comedia", "Комедия"),
        movieCount = 12,
        seriesCount = 3,
        matched = true,
    )

    private val crime = FinStreamGenreGroup(
        key = "tmdb:80",
        displayName = "Crime",
        labels = mapOf("en" to "Crime", "pl" to "Kryminał"),
        names = listOf("Kryminały", "Crime"),
        aliases = listOf("Kryminał", "Crimen", "Криминал"),
        movieCount = 5,
        seriesCount = 0,
        matched = true,
    )

    private val documentary = FinStreamGenreGroup(
        key = "tmdb:99",
        displayName = "Documentary",
        labels = mapOf("en" to "Documentary", "pl" to "Dokumentalny"),
        names = listOf("Dokumentalne"),
        aliases = listOf("Documentary", "Documental"),
        movieCount = 0,
        seriesCount = 2,
        matched = true,
    )

    private val catalog = GenreCatalog(listOf(comedy, crime, documentary))

    @AfterTest
    fun clearCatalog() {
        GenreAliases.installCatalog(null)
    }

    @Test
    fun find_resolvesKeyLibraryNamesAndForeignAliases() {
        assertEquals("tmdb:35", catalog.canonicalKey("tmdb:35"))
        assertEquals("tmdb:35", catalog.canonicalKey("Komedie"))
        assertEquals("tmdb:35", catalog.canonicalKey("comedy"))
        assertEquals("tmdb:35", catalog.canonicalKey("Comedia"))
        assertEquals("tmdb:35", catalog.canonicalKey("Комедия"))
        assertEquals("tmdb:80", catalog.canonicalKey("Kryminały"))
        assertNull(catalog.find("Western"))
    }

    @Test
    fun libraryNamesFor_returnsOnlyNamesPresentInLibrary() {
        assertEquals(listOf("Komedie", "Comedy"), catalog.libraryNamesFor("Comedia"))
        assertEquals(listOf("Dokumentalne"), catalog.libraryNamesFor("Documentary"))
    }

    @Test
    fun groupsFor_filtersBySectionCounts() {
        assertEquals(listOf("tmdb:35", "tmdb:80"), catalog.groupsFor(true, false).map { it.key })
        assertEquals(listOf("tmdb:35", "tmdb:99"), catalog.groupsFor(false, true).map { it.key })
    }

    @Test
    fun displayName_followsAppLanguage() {
        assertEquals("Comedy", catalog.displayName("Komedie", AppLanguage.ENGLISH))
        assertEquals("Komedia", catalog.displayName("Comedy", AppLanguage.POLISH))
        assertEquals("Kryminał", catalog.displayName("tmdb:80", AppLanguage.POLISH))
    }

    @Test
    fun groupsWithoutLibraryNamesAreIgnored() {
        val empty = FinStreamGenreGroup(key = "tmdb:37", displayName = "Western", aliases = listOf("Western"))
        val withEmpty = GenreCatalog(listOf(comedy, empty))
        assertNull(withEmpty.find("Western"))
        assertNull(withEmpty.find("tmdb:37"))
    }

    @Test
    fun genreAliases_usesInstalledCatalog() {
        GenreAliases.installCatalog(catalog)
        assertEquals("tmdb:35", GenreAliases.canonicalKey("Komedie"))
        assertEquals(listOf("Komedie", "Comedy"), GenreAliases.aliasesFor("Comedy"))
        assertEquals("Komedia", GenreAliases.displayName("Komedie", AppLanguage.POLISH))
        assertTrue(GenreAliases.isDocumentary("Dokumentalne"))
        assertEquals(
            listOf("Comedy", "Crime"),
            GenreAliases.localizeAndDedupe(listOf("Komedie", "Comedy", "Kryminały", "Crime"), AppLanguage.ENGLISH),
        )
    }

    @Test
    fun genreAliases_fallsBackToBuiltInTableWithoutCatalog() {
        GenreAliases.installCatalog(null)
        assertEquals("action", GenreAliases.canonicalKey("Akcja"))
        assertTrue(GenreAliases.aliasesFor("Action").any { it.equals("Akcja", ignoreCase = true) })
        assertTrue(GenreAliases.isDocumentary("Dokumentalne"))
    }

    @Test
    fun installCatalog_ignoresEmptyCatalog() {
        GenreAliases.installCatalog(GenreCatalog(emptyList()))
        assertNull(GenreAliases.currentCatalog())
    }

    @Test
    fun genreLookup_prefersKnownKeyAndFallsBackToLegacyName() {
        GenreAliases.installCatalog(catalog)
        val keyed = BrowseCategorySlot(kind = AppBrowseRowKind.Genre, genreName = "Comedy", genreKey = "tmdb:35")
        assertEquals("tmdb:35", keyed.genreLookup())

        val legacy = BrowseCategorySlot(kind = AppBrowseRowKind.Genre, genreName = "Kryminały")
        assertEquals("Kryminały", legacy.genreLookup())
        assertEquals("tmdb:80", GenreAliases.canonicalKey(legacy.genreLookup()!!))

        val staleKey = BrowseCategorySlot(kind = AppBrowseRowKind.Genre, genreName = "Comedy", genreKey = "tmdb:9999")
        assertEquals("Comedy", staleKey.genreLookup())
    }
}
