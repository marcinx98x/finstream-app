package com.finstream.shared.model

import com.finstream.shared.i18n.AppLanguage
import com.finstream.shared.i18n.Strings

fun formatUkAgeRating(officialRating: String?): String? {
    val raw = officialRating?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return raw
        .removePrefix("UK-")
        .removePrefix("GB-")
        .removePrefix("BBFC ")
        .trim()
        .takeIf { it.isNotBlank() }
}

fun maxVideoStreamHeight(item: MediaItem): Int? =
    item.mediaSources
        .flatMap { it.mediaStreams }
        .filter { it.type.equals("Video", ignoreCase = true) }
        .mapNotNull { it.height }
        .maxOrNull()

fun maxVideoStreamWidth(item: MediaItem): Int? =
    item.mediaSources
        .flatMap { it.mediaStreams }
        .filter { it.type.equals("Video", ignoreCase = true) }
        .mapNotNull { it.width }
        .maxOrNull()

fun videoQualityLabel(item: MediaItem): String? {
    if (item.is4K == true) return Strings.get(Strings.StringKey.UHD)
    val height = maxVideoStreamHeight(item)
    val width = maxVideoStreamWidth(item)
    if ((height != null && height >= 2160) || (width != null && width >= 3840)) {
        return Strings.get(Strings.StringKey.UHD)
    }
    if (height == null || height <= 0) return null
    return when {
        height >= 1080 -> Strings.get(Strings.StringKey.FULL_HD)
        height >= 720 -> Strings.get(Strings.StringKey.HD)
        else -> Strings.get(Strings.StringKey.SD)
    }
}

/** Movie runtime as `2h 26m` (omits zero hours / zero minutes). */
fun formatRuntimeHoursMinutes(runTimeTicks: Long?): String? {
    if (runTimeTicks == null || runTimeTicks <= 0) return null
    val totalMinutes = (runTimeTicks / 600_000_000L).toInt()
    if (totalMinutes <= 0) return null
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}

fun formatSeasonCountLabel(count: Int): String? {
    if (count <= 0) return null
    val key = when (Strings.language) {
        AppLanguage.POLISH -> {
            val mod100 = count % 100
            val mod10 = count % 10
            when {
                mod10 == 1 && mod100 != 11 -> Strings.StringKey.SEASON_COUNT_ONE
                mod10 in 2..4 && mod100 !in 12..14 -> Strings.StringKey.SEASON_COUNT_FEW
                else -> Strings.StringKey.SEASON_COUNT_MANY
            }
        }
        AppLanguage.ENGLISH -> {
            if (count == 1) Strings.StringKey.SEASON_COUNT_ONE else Strings.StringKey.SEASON_COUNT_MANY
        }
    }
    return Strings.get(key).format(count)
}

fun formatEpisodeCode(item: MediaItem): String? {
    val season = item.parentIndexNumber
    val episode = item.indexNumber
    if (season == null && episode == null) return null
    return buildString {
        if (season != null) append('S').append(season)
        if (episode != null) append('E').append(episode)
    }.ifEmpty { null }
}

/**
 * Unified metadata line for browse tiles and detail headers.
 * Missing fields are omitted. Separator is applied by [FinStreamMetadataLine] (` · `).
 */
fun buildContentMetadataParts(
    item: MediaItem,
    seriesSeasonCount: Int? = null,
    seriesGenres: List<String>? = null,
): List<String> = when (item.type) {
    JellyfinItemType.Series -> buildList {
        add(Strings.get(Strings.StringKey.TYPE_SERIES))
        item.genres.firstOrNull()?.let { add(it) }
        item.productionYear?.let { add(it.toString()) }
        formatSeasonCountLabel(seriesSeasonCount ?: 0)?.let { add(it) }
        formatUkAgeRating(item.officialRating)?.let { add(it) }
    }
    JellyfinItemType.Movie -> buildList {
        add(Strings.get(Strings.StringKey.TYPE_MOVIE))
        item.genres.firstOrNull()?.let { add(it) }
        item.productionYear?.let { add(it.toString()) }
        formatRuntimeHoursMinutes(item.runTimeTicks)?.let { add(it) }
        formatUkAgeRating(item.officialRating)?.let { add(it) }
    }
    JellyfinItemType.Episode -> buildList {
        formatEpisodeCode(item)?.let { add(it) }
        val genre = seriesGenres?.firstOrNull() ?: item.genres.firstOrNull()
        genre?.let { add(it) }
        item.productionYear?.let { add(it.toString()) }
        formatRuntimeHoursMinutes(item.runTimeTicks)?.let { add(it) }
        formatUkAgeRating(item.officialRating)?.let { add(it) }
    }
    else -> buildList {
        item.genres.firstOrNull()?.let { add(it) }
        item.productionYear?.let { add(it.toString()) }
        formatUkAgeRating(item.officialRating)?.let { add(it) }
    }
}

/** @deprecated Prefer [buildContentMetadataParts]. */
fun buildBrowseTileMetadataParts(
    item: MediaItem,
    @Suppress("UNUSED_PARAMETER") episodeLabel: String? = null,
): List<String> = buildContentMetadataParts(item)

private val audioLanguageCodeMap = mapOf(
    "pol" to "PL",
    "pl" to "PL",
    "eng" to "EN",
    "en" to "EN",
    "deu" to "DE",
    "de" to "DE",
    "fra" to "FR",
    "fr" to "FR",
    "spa" to "ES",
    "es" to "ES",
    "ita" to "IT",
    "it" to "IT",
    "jpn" to "JP",
    "ja" to "JP",
    "kor" to "KR",
    "ko" to "KR",
    "rus" to "RU",
    "ru" to "RU",
    "ukr" to "UA",
    "uk" to "UA",
    "ces" to "CZ",
    "cs" to "CZ",
    "slk" to "SK",
    "sk" to "SK",
    "hun" to "HU",
    "hu" to "HU",
    "nld" to "NL",
    "nl" to "NL",
    "swe" to "SE",
    "sv" to "SE",
    "nor" to "NO",
    "no" to "NO",
    "dan" to "DK",
    "da" to "DK",
    "fin" to "FI",
    "fi" to "FI",
    "por" to "PT",
    "pt" to "PT",
    "tur" to "TR",
    "tr" to "TR",
    "ara" to "AR",
    "ar" to "AR",
    "hin" to "HI",
    "hi" to "HI",
    "zho" to "ZH",
    "zh" to "ZH",
)

fun formatAudioLanguagesLabel(item: MediaItem): String? {
    val languages = item.mediaSources
        .flatMap { it.mediaStreams }
        .filter { it.type.equals("Audio", ignoreCase = true) }
        .mapNotNull { stream ->
            stream.language?.trim()?.takeIf { it.isNotBlank() }
                ?: stream.displayTitle?.trim()?.takeIf { it.isNotBlank() }
        }
        .distinct()
        .map { normalizeAudioLanguageCode(it) }
        .distinct()
    if (languages.isEmpty()) return null
    return languages.joinToString(", ")
}

private fun normalizeAudioLanguageCode(raw: String): String {
    val normalized = raw.trim().lowercase()
    return audioLanguageCodeMap[normalized]
        ?: raw.trim().take(3).uppercase().takeIf { it.length >= 2 }
        ?: raw.trim().uppercase()
}
