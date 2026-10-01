package com.finstream.shared.model

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

const val RECENTLY_ADDED_WINDOW_DAYS = 30

fun MediaItem.isRecentlyAddedToLibrary(
    withinDays: Int = RECENTLY_ADDED_WINDOW_DAYS,
): Boolean = isRecentlyAddedToLibrary(now = Clock.System.now(), withinDays = withinDays)

fun MediaItem.isRecentlyAddedToLibrary(
    now: Instant,
    withinDays: Int = RECENTLY_ADDED_WINDOW_DAYS,
): Boolean {
    if (type != JellyfinItemType.Movie && type != JellyfinItemType.Series) return false
    val created = dateCreated?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return false
    return (now - created).inWholeDays < withinDays
}
