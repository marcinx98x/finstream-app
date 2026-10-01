package com.finstream.shared.presentation

import com.finstream.shared.model.MediaItem

fun selectPreferredSeason(
    seasons: List<MediaItem>,
    preferredSeasonNumber: Int?,
): MediaItem? {
    if (seasons.isEmpty()) return null
    if (preferredSeasonNumber != null) {
        seasons.firstOrNull { it.indexNumber == preferredSeasonNumber }?.let { return it }
    }
    return seasons.minByOrNull { it.indexNumber ?: Int.MAX_VALUE }
}
