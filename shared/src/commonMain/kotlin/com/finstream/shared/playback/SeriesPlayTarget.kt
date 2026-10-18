package com.finstream.shared.playback

import com.finstream.shared.model.MediaItem
import com.finstream.shared.model.isFullyWatched
import com.finstream.shared.model.partialPlaybackProgress
import com.finstream.shared.model.resumePlaybackTicks

data class SeriesPlayTarget(
    val episodeId: String,
    val startTicks: Long,
    val episode: MediaItem?,
)

/**
 * Picks which episode to play for a series/season list:
 * in-progress → first not fully watched → first episode.
 */
fun resolveSeriesPlayTarget(allEpisodes: List<MediaItem>): SeriesPlayTarget {
    if (allEpisodes.isEmpty()) return SeriesPlayTarget("", 0L, null)
    allEpisodes.firstOrNull { it.partialPlaybackProgress() != null }?.let { episode ->
        return SeriesPlayTarget(episode.id, episode.resumePlaybackTicks(), episode)
    }
    allEpisodes.firstOrNull { !it.isFullyWatched() }?.let { episode ->
        return SeriesPlayTarget(episode.id, 0L, episode)
    }
    val first = allEpisodes.first()
    return SeriesPlayTarget(first.id, 0L, first)
}
