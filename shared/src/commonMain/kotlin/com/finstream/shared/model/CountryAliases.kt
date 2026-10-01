package com.finstream.shared.model

import com.finstream.shared.i18n.AppLanguage

/**
 * Canonical production-country ids for browse Country rows, with aliases matching
 * common Jellyfin/TMDB [MediaItem.productionLocations] values.
 */
object CountryAliases {
    data class Country(
        val id: String,
        val english: String,
        val polish: String,
        val aliases: Set<String>,
    )

    val all: List<Country> = listOf(
        country("poland", "Polish", "Polskie", "poland", "polska", "republic of poland"),
        country(
            "united_states",
            "American",
            "Amerykańskie",
            "united states",
            "united states of america",
            "usa",
            "us",
        ),
        country(
            "united_kingdom",
            "British",
            "Brytyjskie",
            "united kingdom",
            "great britain",
            "uk",
            "britain",
            "england",
            "scotland",
            "wales",
        ),
        country("france", "French", "Francuskie", "france"),
        country("germany", "German", "Niemieckie", "germany", "deutschland"),
        country("italy", "Italian", "Włoskie", "italy", "italia"),
        country("spain", "Spanish", "Hiszpańskie", "spain", "españa", "espana"),
        country("canada", "Canadian", "Kanadyjskie", "canada"),
        country("australia", "Australian", "Australijskie", "australia"),
        country("japan", "Japanese", "Japońskie", "japan", "nippon"),
        country(
            "south_korea",
            "Korean",
            "Koreańskie",
            "south korea",
            "korea",
            "republic of korea",
            "korea, republic of",
        ),
        country("india", "Indian", "Indyjskie", "india"),
        country(
            "china",
            "Chinese",
            "Chińskie",
            "china",
            "people's republic of china",
            "peoples republic of china",
        ),
        country("sweden", "Swedish", "Szwedzkie", "sweden", "sverige"),
        country("norway", "Norwegian", "Norweskie", "norway", "norge"),
        country("denmark", "Danish", "Duńskie", "denmark", "danmark"),
        country(
            "netherlands",
            "Dutch",
            "Holenderskie",
            "netherlands",
            "holland",
            "the netherlands",
        ),
        country("belgium", "Belgian", "Belgijskie", "belgium", "belgië", "belgie"),
        country("ireland", "Irish", "Irlandzkie", "ireland", "éire", "eire"),
        country("mexico", "Mexican", "Meksykańskie", "mexico", "méxico"),
        country("brazil", "Brazilian", "Brazylijskie", "brazil", "brasil"),
        country("argentina", "Argentine", "Argentyńskie", "argentina"),
        country("russia", "Russian", "Rosyjskie", "russia", "russian federation"),
        country("turkey", "Turkish", "Tureckie", "turkey", "türkiye", "turkiye"),
        country(
            "czech_republic",
            "Czech",
            "Czeskie",
            "czech republic",
            "czechia",
            "česko",
            "cesko",
        ),
    )

    private val byId: Map<String, Country> = all.associateBy { it.id }

    private val aliasToId: Map<String, String> =
        all.flatMap { country ->
            country.aliases.map { alias -> alias to country.id } +
                listOf(country.id to country.id)
        }.toMap()

    fun normalizeId(raw: String?): String? {
        val trimmed = raw?.trim()?.lowercase()?.replace(' ', '_') ?: return null
        if (trimmed.isEmpty()) return null
        byId[trimmed]?.let { return it.id }
        return aliasToId[trimmed.replace('_', ' ')]
            ?: aliasToId[raw.trim().lowercase()]
    }

    fun displayName(idOrAlias: String, language: AppLanguage): String {
        val id = normalizeId(idOrAlias) ?: return idOrAlias.trim()
        val country = byId[id] ?: return idOrAlias.trim()
        return when (language) {
            AppLanguage.ENGLISH -> country.english
            AppLanguage.POLISH -> country.polish
        }
    }

    fun matches(productionLocations: List<String>, countryId: String): Boolean {
        val country = byId[normalizeId(countryId) ?: return false] ?: return false
        return productionLocations.any { location ->
            val normalized = location.trim().lowercase()
            if (normalized.isEmpty()) return@any false
            if (normalized in country.aliases) return@any true
            country.aliases.any { alias -> normalized.endsWith(", $alias") }
        }
    }

    fun rowTitleKey(countryId: String): String =
        "row_country_${normalizeId(countryId) ?: countryId}"

    private fun country(
        id: String,
        english: String,
        polish: String,
        vararg aliases: String,
    ): Country = Country(
        id = id,
        english = english,
        polish = polish,
        aliases = aliases.map { it.lowercase() }.toSet(),
    )
}
