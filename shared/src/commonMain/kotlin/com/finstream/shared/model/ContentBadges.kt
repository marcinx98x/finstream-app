package com.finstream.shared.model

enum class TileFocusBadgeKind {
    NewEpisode,
    RecentlyAdded,
    Top10,
    YouWillLove,
    AwardWinning,
    StellarCast,
    YouWillLike,
    WatchAgain,
}

data class TileFocusBadge(
    val kind: TileFocusBadgeKind,
    val label: String,
)

private const val RATING_LOVE = 8.5f
private const val RATING_AWARD = 8.0f
private const val RATING_LIKE_MIN = 7.0f

private val watchAgainDisplaceKinds = setOf(
    TileFocusBadgeKind.YouWillLike,
    TileFocusBadgeKind.StellarCast,
    TileFocusBadgeKind.AwardWinning,
)

fun resolveTileFocusBadges(
    item: MediaItem,
    newEpisodeSeriesIds: Set<String>,
    showNewEpisodeBadge: Boolean,
    top10RankLabel: String?,
    labelFor: (TileFocusBadgeKind) -> String,
    newContentLabels: CompactTileRibbonLabels,
    maxBadges: Int = 3,
): List<TileFocusBadge> {
    val candidates = mutableListOf<TileFocusBadge>()

    if (showNewEpisodeBadge && top10RankLabel == null) {
        resolveNewContentFocusBadge(item, newEpisodeSeriesIds, newContentLabels)?.let { candidates += it }
    }

    if (top10RankLabel != null) {
        candidates += TileFocusBadge(TileFocusBadgeKind.Top10, top10RankLabel)
    }

    if (item.isFullyWatched()) {
        candidates += TileFocusBadge(TileFocusBadgeKind.WatchAgain, labelFor(TileFocusBadgeKind.WatchAgain))
    }

    val rating = item.communityRating
    val qualifiesForLove = rating != null && rating >= RATING_LOVE || item.isFavorite
    if (qualifiesForLove) {
        candidates += TileFocusBadge(TileFocusBadgeKind.YouWillLove, labelFor(TileFocusBadgeKind.YouWillLove))
    } else if (rating != null && rating >= RATING_AWARD) {
        candidates += TileFocusBadge(TileFocusBadgeKind.AwardWinning, labelFor(TileFocusBadgeKind.AwardWinning))
    }

    if (item.hasStellarCast()) {
        candidates += TileFocusBadge(TileFocusBadgeKind.StellarCast, labelFor(TileFocusBadgeKind.StellarCast))
    }

    if (!qualifiesForLove && rating != null && rating in RATING_LIKE_MIN..<RATING_AWARD) {
        candidates += TileFocusBadge(TileFocusBadgeKind.YouWillLike, labelFor(TileFocusBadgeKind.YouWillLike))
    }

    val selected = candidates.take(maxBadges).toMutableList()
    if (item.isFullyWatched() && selected.none { it.kind == TileFocusBadgeKind.WatchAgain }) {
        val watchAgain = TileFocusBadge(TileFocusBadgeKind.WatchAgain, labelFor(TileFocusBadgeKind.WatchAgain))
        if (selected.size >= maxBadges) {
            val dropIndex = selected.indexOfLast { it.kind in watchAgainDisplaceKinds }.takeIf { it >= 0 }
                ?: selected.lastIndex
            selected.removeAt(dropIndex)
        }
        selected += watchAgain
    }
    return selected
}

/**
 * Same eligibility as [resolveCompactTileRibbon] text ribbons (excluding Top 10).
 */
internal fun resolveNewContentFocusBadge(
    item: MediaItem,
    newEpisodeSeriesIds: Set<String>,
    labels: CompactTileRibbonLabels,
): TileFocusBadge? {
    if (item.type == JellyfinItemType.Episode && item.isNewEpisode()) {
        return TileFocusBadge(TileFocusBadgeKind.NewEpisode, labels.newEpisode)
    }
    if (item.type == JellyfinItemType.Series && item.id in newEpisodeSeriesIds) {
        return TileFocusBadge(TileFocusBadgeKind.NewEpisode, labels.newSeason)
    }
    if (item.type == JellyfinItemType.Series && item.isNewSeriesForBadge()) {
        return TileFocusBadge(TileFocusBadgeKind.RecentlyAdded, labels.newSeries)
    }
    return null
}
