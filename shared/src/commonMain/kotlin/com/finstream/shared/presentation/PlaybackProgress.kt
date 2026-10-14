package com.finstream.shared.presentation

import com.finstream.shared.model.HomeScreenData
import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.isContinueWatchingRow

data class ItemPlaybackProgress(
    val playbackPositionTicks: Long,
    val playedPercentage: Double?,
    val played: Boolean,
)

data class PlaybackProgressSnapshot(
    val homeContinueWatching: List<MediaItem>,
    val moviesContinueWatching: List<MediaItem>,
    val seriesContinueWatching: List<MediaItem>,
    val progressById: Map<String, ItemPlaybackProgress>,
)

fun patchHomeScreenDataForPlayback(
    data: HomeScreenData,
    continueWatching: List<MediaItem>?,
    progressById: Map<String, ItemPlaybackProgress>,
): HomeScreenData {
    val rows = data.rows.map { row ->
        if (continueWatching != null && row.isContinueWatchingRow()) {
            row.copy(items = continueWatching)
        } else {
            row.copy(items = row.items.map { it.withPlaybackProgress(progressById) })
        }
    }
    return data.copy(
        heroItem = data.heroItem?.withPlaybackProgress(progressById),
        heroCarouselItems = data.heroCarouselItems.map { it.withPlaybackProgress(progressById) },
        rows = rows,
    )
}

private fun MediaItem.withPlaybackProgress(
    progressById: Map<String, ItemPlaybackProgress>,
): MediaItem {
    val progress = progressById[id] ?: return this
    if (
        playbackPositionTicks == progress.playbackPositionTicks &&
        playedPercentage == progress.playedPercentage &&
        played == progress.played
    ) {
        return this
    }
    return copy(
        playbackPositionTicks = progress.playbackPositionTicks,
        playedPercentage = progress.playedPercentage,
        played = progress.played,
    )
}
