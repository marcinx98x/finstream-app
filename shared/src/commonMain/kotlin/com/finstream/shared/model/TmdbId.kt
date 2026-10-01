package com.finstream.shared.model

private val TMDB_PROVIDER_KEYS = listOf(
    "Tmdb",
    "tmdb",
    "TMDB",
    "TheMovieDb",
    "themoviedb",
)

fun tmdbIdFromProviderIds(providerIds: Map<String, String>): String? {
    for (key in TMDB_PROVIDER_KEYS) {
        val value = providerIds[key]?.trim()?.takeIf { it.isNotEmpty() }
        if (value != null) return value
    }
    return null
}

fun tmdbIdOf(item: MediaItem): String? = tmdbIdFromProviderIds(item.providerIds)
