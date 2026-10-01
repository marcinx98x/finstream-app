package com.finstream.shared.presentation

import com.finstream.shared.model.MediaItem

fun mergeEpisodePlaybackProgress(
    allEpisodes: List<MediaItem>,
    refreshedSeasonEpisodes: List<MediaItem>,
): List<MediaItem> {
    if (allEpisodes.isEmpty()) return refreshedSeasonEpisodes
    val refreshedById = refreshedSeasonEpisodes.associateBy { it.id }
    return allEpisodes.map { episode -> refreshedById[episode.id] ?: episode }
}
