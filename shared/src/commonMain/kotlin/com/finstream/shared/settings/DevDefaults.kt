package com.finstream.shared.settings

/**
 * Domyślne wartości UI gdy użytkownik nie ma jeszcze zapisanych ustawień.
 *
 * Kolejność: wartość ze storage → lokalne [DevDefaultsLocal] (z `local.properties`) → puste.
 * Sekrety nie są w gicie — tylko w gitignorowanym `local.properties`.
 */
object DevDefaults {
    val JELLYFIN_SERVER_URL: String
        get() = DevDefaultsLocal.JELLYFIN_SERVER_URL

    val TMDB_API_KEY: String
        get() = DevDefaultsLocal.TMDB_API_KEY

    val YOUTUBE_API_KEY: String
        get() = DevDefaultsLocal.YOUTUBE_API_KEY

    val TVDB_API_KEY: String
        get() = DevDefaultsLocal.TVDB_API_KEY

    val TVDB_PIN: String
        get() = DevDefaultsLocal.TVDB_PIN

    fun jellyfinServerUrl(stored: String?): String =
        stored?.takeIf { it.isNotBlank() }
            ?: DevDefaultsLocal.JELLYFIN_SERVER_URL.takeIf { it.isNotBlank() }
            ?: ""

    fun tmdbApiKey(stored: String): String =
        stored.takeIf { it.isNotBlank() }
            ?: DevDefaultsLocal.TMDB_API_KEY.takeIf { it.isNotBlank() }
            ?: ""

    fun youtubeApiKey(stored: String): String =
        stored.takeIf { it.isNotBlank() }
            ?: DevDefaultsLocal.YOUTUBE_API_KEY.takeIf { it.isNotBlank() }
            ?: ""

    fun tvdbApiKey(stored: String): String =
        stored.takeIf { it.isNotBlank() }
            ?: DevDefaultsLocal.TVDB_API_KEY.takeIf { it.isNotBlank() }
            ?: ""

    fun tvdbPin(stored: String): String =
        stored.takeIf { it.isNotBlank() }
            ?: DevDefaultsLocal.TVDB_PIN.takeIf { it.isNotBlank() }
            ?: ""
}
