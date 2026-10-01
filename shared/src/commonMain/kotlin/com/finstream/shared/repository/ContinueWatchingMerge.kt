package com.finstream.shared.repository

import com.finstream.shared.model.JellyfinItemType
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.hasActiveResumeProgress
import com.finstream.shared.model.isFullyWatched
import kotlinx.datetime.Instant

fun MediaItem.hasPartialResume(): Boolean = hasActiveResumeProgress()

fun mergeContinueWatching(
    resume: List<MediaItem>,
    nextUp: List<MediaItem>,
): List<MediaItem> {
    val nextUpBySeries = nextUp.mapNotNull { item ->
        item.seriesId?.let { it to item }
    }.toMap()
    val seriesLastPlayedMillis = buildSeriesLastPlayedLookup(resume)

    val result = mutableListOf<MediaItem>()
    val seriesWithPartialResume = mutableSetOf<String>()
    val nextUpSlotBySeries = mutableMapOf<String, Int>()

    for (item in resume) {
        when (item.type) {
            JellyfinItemType.Movie -> {
                if (item.hasActiveResumeProgress()) {
                    result.add(item)
                }
            }
            JellyfinItemType.Episode -> {
                val seriesId = item.seriesId
                when {
                    item.hasPartialResume() -> {
                        result.add(item)
                        seriesId?.let { seriesWithPartialResume.add(it) }
                    }
                    !item.hasActiveResumeProgress() &&
                        item.isFullyWatched() &&
                        seriesId != null &&
                        seriesId in nextUpBySeries -> {
                        if (seriesId !in nextUpSlotBySeries) {
                            nextUpSlotBySeries[seriesId] = result.size
                        }
                    }
                }
            }
            else -> {
                if (item.hasActiveResumeProgress()) {
                    result.add(item)
                }
            }
        }
    }

    val pendingAppend = mutableListOf<MediaItem>()
    for ((seriesId, next) in nextUpBySeries) {
        if (seriesId in seriesWithPartialResume) continue
        if (seriesId in nextUpSlotBySeries) continue
        pendingAppend.add(next)
    }

    nextUpSlotBySeries
        .mapNotNull { (seriesId, index) ->
            nextUpBySeries[seriesId]?.let { index to it }
        }
        .sortedByDescending { it.first }
        .forEach { (index, next) ->
            result.add(index.coerceIn(0, result.size), next)
        }

    result.addAll(pendingAppend)
    return sortContinueWatchingByActivity(result, seriesLastPlayedMillis).distinctBy { it.id }
}

internal fun sortContinueWatchingByActivity(
    items: List<MediaItem>,
    seriesLastPlayedMillis: Map<String, Long> = emptyMap(),
): List<MediaItem> {
    if (items.size <= 1) return items
    return items.withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<MediaItem>> { (_, item) ->
                continueWatchingActivityMillis(item, seriesLastPlayedMillis)
            }.thenBy { (index, _) -> index },
        )
        .map { it.value }
}

internal fun continueWatchingActivityMillis(
    item: MediaItem,
    seriesLastPlayedMillis: Map<String, Long> = emptyMap(),
): Long {
    parseIsoDateMillis(item.lastPlayedDate)?.let { return it }
    item.seriesId?.let { seriesLastPlayedMillis[it] }?.let { return it }
    return parseIsoDateMillis(item.dateCreated) ?: 0L
}

internal fun buildSeriesLastPlayedLookup(resume: List<MediaItem>): Map<String, Long> =
    resume.mapNotNull { item ->
        val seriesId = item.seriesId ?: return@mapNotNull null
        val millis = continueWatchingActivityMillis(item)
        if (millis <= 0L) null else seriesId to millis
    }.groupBy({ it.first }, { it.second })
        .mapValues { (_, values) -> values.max() }

private fun parseIsoDateMillis(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return runCatching { Instant.parse(value).toEpochMilliseconds() }.getOrNull()
}
