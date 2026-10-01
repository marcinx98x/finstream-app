package com.finstream.shared.model

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

const val NEW_EPISODE_WINDOW_DAYS = 14
const val NEW_PREMIERE_WINDOW_DAYS = 90
const val NEW_SERIES_BADGE_LIBRARY_DAYS = 14

fun MediaItem.isNewEpisode(
    withinDays: Int = NEW_EPISODE_WINDOW_DAYS,
): Boolean = isNewEpisode(now = Clock.System.now(), withinDays = withinDays)

fun MediaItem.isNewEpisode(
    now: Instant,
    withinDays: Int = NEW_EPISODE_WINDOW_DAYS,
): Boolean {
    if (type != JellyfinItemType.Episode) return false
    if (isFullyWatched()) return false
    val created = dateCreated?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return false
    return (now - created).inWholeDays < withinDays
}

fun MediaItem.isNewByPremiere(
    withinDays: Int = NEW_PREMIERE_WINDOW_DAYS,
): Boolean = isNewByPremiere(now = Clock.System.now(), withinDays = withinDays)

fun MediaItem.isNewByPremiere(
    now: Instant,
    withinDays: Int = NEW_PREMIERE_WINDOW_DAYS,
): Boolean {
    val premiered = premiereDate?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return false
    return (now - premiered).inWholeDays < withinDays
}

/**
 * "Nowy serial" on compact tiles: freshly added to the library, and not an old show
 * whose DateCreated was refreshed by a Jellyfin rescan (premiere must also be recent or unknown).
 */
fun MediaItem.isNewSeriesForBadge(
    withinLibraryDays: Int = NEW_SERIES_BADGE_LIBRARY_DAYS,
    withinPremiereDays: Int = NEW_PREMIERE_WINDOW_DAYS,
): Boolean = isNewSeriesForBadge(
    now = Clock.System.now(),
    withinLibraryDays = withinLibraryDays,
    withinPremiereDays = withinPremiereDays,
)

fun MediaItem.isNewSeriesForBadge(
    now: Instant,
    withinLibraryDays: Int = NEW_SERIES_BADGE_LIBRARY_DAYS,
    withinPremiereDays: Int = NEW_PREMIERE_WINDOW_DAYS,
): Boolean {
    if (type != JellyfinItemType.Series) return false
    if (!isRecentlyAddedToLibrary(now = now, withinDays = withinLibraryDays)) return false
    val premiered = premiereDate?.let { runCatching { Instant.parse(it) }.getOrNull() }
        ?: return true
    return (now - premiered).inWholeDays < withinPremiereDays
}

fun MediaItem.showsNewEpisodeBadge(newEpisodeSeriesIds: Set<String>): Boolean =
    isNewEpisode() || (type == JellyfinItemType.Series && id in newEpisodeSeriesIds)

private val premiereDateComparator: Comparator<MediaItem> =
    compareByDescending<MediaItem> { it.premiereDate.orEmpty() }

private fun MediaItem.seasonNumber(): Int = parentIndexNumber ?: Int.MAX_VALUE

private fun MediaItem.episodeNumber(): Int = indexNumber ?: Int.MAX_VALUE

private fun seasonFirstEpisode(seasonEpisodes: List<MediaItem>): MediaItem? =
    seasonEpisodes.minByOrNull { it.episodeNumber() }

private fun isNewSeason(seasonEpisodes: List<MediaItem>, now: Instant): Boolean {
    val firstEpisode = seasonFirstEpisode(seasonEpisodes) ?: return false
    return firstEpisode.isNewByPremiere(now)
}

private fun firstUnwatchedInSeason(seasonEpisodes: List<MediaItem>): MediaItem? =
    seasonEpisodes
        .filterNot { it.isFullyWatched() }
        .minByOrNull { it.episodeNumber() }

private fun pickNewSeasonEpisode(seriesEpisodes: List<MediaItem>, now: Instant): MediaItem? {
    val episodesBySeason = seriesEpisodes
        .filter { it.parentIndexNumber != null }
        .groupBy { it.seasonNumber() }

    val newSeasonNumbers = episodesBySeason
        .filter { (_, seasonEpisodes) -> isNewSeason(seasonEpisodes, now) }
        .keys
        .sorted()

    val targetSeason = newSeasonNumbers.firstOrNull { season ->
        episodesBySeason[season]?.any { !it.isFullyWatched() } == true
    } ?: return null

    return episodesBySeason[targetSeason]?.let(::firstUnwatchedInSeason)
}

fun List<MediaItem>.newEpisodesForNewAndHotBrowse(
    limit: Int = 30,
    now: Instant = Clock.System.now(),
): List<MediaItem> = this
    .asSequence()
    .filter { it.type == JellyfinItemType.Episode }
    .filter { !it.seriesId.isNullOrBlank() }
    .groupBy { it.seriesId!! }
    .mapNotNull { (_, episodes) -> pickNewSeasonEpisode(episodes, now) }
    .sortedWith(premiereDateComparator)
    .take(limit)
    .toList()

fun List<MediaItem>.newMoviesForNewAndHotBrowse(
    limit: Int = 40,
    now: Instant = Clock.System.now(),
): List<MediaItem> = this
    .asSequence()
    .filter { it.type == JellyfinItemType.Movie }
    .filter { it.isNewByPremiere(now) }
    .sortedWith(premiereDateComparator)
    .take(limit)
    .toList()
