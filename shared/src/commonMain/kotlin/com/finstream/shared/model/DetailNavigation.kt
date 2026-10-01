package com.finstream.shared.model

data class DetailNavigationTarget(
    val itemId: String,
    val preferredSeasonNumber: Int? = null,
    /** When opening series detail from an episode (e.g. Continue Watching), the episode to scope hero mark-watched. */
    val focusEpisodeId: String? = null,
)

fun MediaItem.resolveDetailNavigationTarget(): DetailNavigationTarget {
    if (type == JellyfinItemType.Episode) {
        val seriesId = seriesId?.takeIf { it.isNotBlank() }
        return DetailNavigationTarget(
            itemId = seriesId ?: id,
            preferredSeasonNumber = parentIndexNumber,
            focusEpisodeId = id,
        )
    }
    return DetailNavigationTarget(itemId = id)
}
