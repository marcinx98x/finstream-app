package com.finstream.shared.model

import com.finstream.shared.i18n.AppLanguage

/**
 * Maps genre names that mean the same thing so Search shows one label per genre and rows
 * browse across all spellings. With the FinStream plugin, the server's [GenreCatalog]
 * (any language, built from the library) is used first; the built-in PL/EN table is the fallback.
 */
object GenreAliases {
    private const val DOCUMENTARY_CATALOG_KEY = "tmdb:99"

    @kotlin.concurrent.Volatile
    private var catalog: GenreCatalog? = null

    /** Installs the plugin catalog for the current server, or clears it with null. */
    fun installCatalog(value: GenreCatalog?) {
        catalog = value?.takeUnless { it.isEmpty }
    }

    fun currentCatalog(): GenreCatalog? = catalog

    fun isDocumentary(raw: String): Boolean {
        val key = canonicalKey(raw)
        return key == DOCUMENTARY_CATALOG_KEY || key == "documentary"
    }

    private data class GenreGroup(
        val id: String,
        val english: String,
        val polish: String,
        val extraAliases: List<String> = emptyList(),
    ) {
        fun allNames(): List<String> =
            (listOf(english, polish) + extraAliases)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
    }

    private val groups: List<GenreGroup> = listOf(
        GenreGroup("action", "Action", "Akcja"),
        GenreGroup("adventure", "Adventure", "Przygodowy", listOf("Adventure Film")),
        GenreGroup("animation", "Animation", "Animacja", listOf("Animated")),
        GenreGroup("comedy", "Comedy", "Komedia"),
        GenreGroup("crime", "Crime", "Kryminał", listOf("Crime Film")),
        GenreGroup("documentary", "Documentary", "Dokumentalny", listOf("Documentaries", "Dokumentalne")),
        GenreGroup("drama", "Drama", "Dramat"),
        GenreGroup("family", "Family", "Familijny", listOf("Kids", "Children", "Dla dzieci")),
        GenreGroup("fantasy", "Fantasy", "Fantastyka"),
        GenreGroup("history", "History", "Historyczny", listOf("Historical")),
        GenreGroup("horror", "Horror", "Horror"),
        GenreGroup("music", "Music", "Muzyczny", listOf("Musical", "Musical Film")),
        GenreGroup("mystery", "Mystery", "Tajemnica"),
        GenreGroup("romance", "Romance", "Romans", listOf("Romantic")),
        GenreGroup(
            "science_fiction",
            "Science Fiction",
            "Fantastyka naukowa",
            listOf("Sci-Fi", "SciFi", "SF"),
        ),
        GenreGroup("thriller", "Thriller", "Thriller"),
        GenreGroup("war", "War", "Wojenny", listOf("War Film")),
        GenreGroup("western", "Western", "Western"),
        GenreGroup("sport", "Sport", "Sportowy", listOf("Sports")),
        GenreGroup("tv_movie", "TV Movie", "Film telewizyjny"),
        GenreGroup("reality", "Reality TV", "Reality TV", listOf("Reality")),
        GenreGroup("soap", "Soap", "Opera mydlana"),
        GenreGroup("talk", "Talk", "Talk-show", listOf("Talk Show")),
        GenreGroup("news", "News", "News"),
        GenreGroup("biography", "Biography", "Biograficzny", listOf("Biographical")),
        GenreGroup("film_noir", "Film Noir", "Film noir"),
        GenreGroup("short", "Short", "Krótkometrażowy", listOf("Short Film")),
        GenreGroup("superhero", "Superhero", "Superbohaterski"),
    )

    private val aliasToGroup: Map<String, GenreGroup> =
        groups.flatMap { group ->
            group.allNames().map { name -> name.lowercase() to group }
        }.toMap()

    fun canonicalKey(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        catalog?.canonicalKey(trimmed)?.let { return it }
        return aliasToGroup[trimmed.lowercase()]?.id ?: trimmed.lowercase()
    }

    fun displayName(raw: String, language: AppLanguage): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        catalog?.displayName(trimmed, language)?.let { return it }
        val group = aliasToGroup[trimmed.lowercase()] ?: return trimmed
        return when (language) {
            AppLanguage.ENGLISH -> group.english
            AppLanguage.POLISH -> group.polish
        }
    }

    /**
     * Jellyfin genre strings to query for one logical genre. With a catalog, only names that
     * exist in the library are returned, so no request is spent on absent spellings.
     */
    fun aliasesFor(rawOrDisplay: String): List<String> {
        val trimmed = rawOrDisplay.trim()
        if (trimmed.isEmpty()) return emptyList()
        catalog?.libraryNamesFor(trimmed)?.let { return it }
        val group = aliasToGroup[trimmed.lowercase()]
            ?: return listOf(trimmed)
        return group.allNames()
    }

    /**
     * Collapse raw Jellyfin genre names to one display label per canonical genre,
     * labeled for [language], sorted A–Z.
     */
    fun localizeAndDedupe(rawNames: List<String>, language: AppLanguage): List<String> {
        val byKey = linkedMapOf<String, String>()
        for (raw in rawNames) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val key = canonicalKey(trimmed)
            byKey.putIfAbsent(key, displayName(trimmed, language))
        }
        return byKey.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
}
