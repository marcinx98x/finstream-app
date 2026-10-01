package com.finstream.shared.model

import com.finstream.shared.i18n.AppLanguage
import com.finstream.shared.settings.FinStreamGenreGroup

/**
 * Genre groups from the FinStream plugin (`GET /FinStream/Genres`), built from the genres that
 * exist in the Jellyfin library. Lookups accept a group key (`tmdb:35`) or any known spelling.
 */
class GenreCatalog(groups: List<FinStreamGenreGroup>) {
    private val groups: List<FinStreamGenreGroup> =
        groups.filter { it.key.isNotBlank() && it.names.isNotEmpty() }

    private val byKey: Map<String, FinStreamGenreGroup> = this.groups.associateBy { it.key }

    private val byName: Map<String, FinStreamGenreGroup> = buildMap {
        // Library names win over aliases when two groups claim the same spelling.
        for (group in this@GenreCatalog.groups) {
            for (name in group.names) putIfAbsent(name.trim().lowercase(), group)
        }
        for (group in this@GenreCatalog.groups) {
            for (name in group.aliases + group.labels.values + group.displayName) {
                putIfAbsent(name.trim().lowercase(), group)
            }
        }
    }

    val isEmpty: Boolean get() = groups.isEmpty()

    fun find(keyOrName: String?): FinStreamGenreGroup? {
        val trimmed = keyOrName?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return byKey[trimmed] ?: byName[trimmed.lowercase()]
    }

    fun canonicalKey(keyOrName: String): String? = find(keyOrName)?.key

    /** Groups with at least one movie ([includeMovies]) or series ([includeSeries]) in the library. */
    fun groupsFor(includeMovies: Boolean, includeSeries: Boolean): List<FinStreamGenreGroup> =
        groups.filter { (includeMovies && it.movieCount > 0) || (includeSeries && it.seriesCount > 0) }

    /** Jellyfin genre names to query for this genre; only names present in the library. */
    fun libraryNamesFor(keyOrName: String): List<String>? = find(keyOrName)?.names

    fun displayName(keyOrName: String, language: AppLanguage): String? {
        val group = find(keyOrName) ?: return null
        val code = when (language) {
            AppLanguage.ENGLISH -> "en"
            AppLanguage.POLISH -> "pl"
        }
        return group.labels[code]?.takeIf { it.isNotBlank() }
            ?: group.displayName.takeIf { it.isNotBlank() }
            ?: group.names.first()
    }
}
